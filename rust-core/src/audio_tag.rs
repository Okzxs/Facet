use crate::dsp::{Biquad, DEFAULT_TARGET_LUFS, MAX_CHANNELS};
use lofty::config::WriteOptions;
use lofty::file::TaggedFileExt;
use lofty::picture::{MimeType, Picture, PictureType};
use lofty::prelude::{Accessor, ItemKey, TagExt};
use lofty::probe::Probe;
use lofty::tag::{ItemValue, Tag, TagItem};
use std::fs::File;
use std::path::Path;
use symphonia::core::audio::SampleBuffer;
use symphonia::core::codecs::{DecoderOptions, CODEC_TYPE_NULL};
use symphonia::core::errors::Error as SymphoniaError;
use symphonia::core::formats::FormatOptions;
use symphonia::core::io::MediaSourceStream;
use symphonia::core::meta::MetadataOptions;
use symphonia::core::probe::Hint;

pub struct AudioAnalysis {
    pub replay_gain_db: f32,
    pub track_peak: f32,
    pub bpm: f32,
}

const MAX_ANALYSIS_SECONDS: f64 = 90.0;
const ONSET_HOP_MS: f64 = 20.0;

pub fn analyze_audio_file(path: &Path) -> Option<AudioAnalysis> {
    let file = File::open(path).ok()?;
    let mss = MediaSourceStream::new(Box::new(file), Default::default());
    let mut hint = Hint::new();
    if let Some(ext) = path.extension().and_then(|e| e.to_str()) {
        hint.with_extension(ext);
    }
    let probed = symphonia::default::get_probe()
        .format(
            &hint,
            mss,
            &FormatOptions::default(),
            &MetadataOptions::default(),
        )
        .ok()?;

    let mut format = probed.format;
    let track = format
        .tracks()
        .iter()
        .find(|t| t.codec_params.codec != CODEC_TYPE_NULL)?;
    let track_id = track.id;
    let mut decoder = symphonia::default::get_codecs()
        .make(&track.codec_params, &DecoderOptions::default())
        .ok()?;

    let mut sample_rate = track.codec_params.sample_rate.unwrap_or(44_100) as usize;
    let mut channels = track
        .codec_params
        .channels
        .map(|c| c.count())
        .unwrap_or(2)
        .clamp(1, MAX_CHANNELS);

    let mut shelf = [Biquad::k_weighting_high_shelf(sample_rate as f64); MAX_CHANNELS];
    let mut highpass = [Biquad::k_weighting_high_pass(sample_rate as f64); MAX_CHANNELS];
    let mut filters_initialized = false;

    let mut total_weighted_energy = 0.0_f64;
    let mut total_frames = 0u64;
    let mut max_peak = 0.0_f32;
    let max_frames = (sample_rate as f64 * MAX_ANALYSIS_SECONDS) as u64;

    let mut hop_samples = ((sample_rate as f64 * ONSET_HOP_MS) / 1000.0).max(1.0) as usize;
    let mut hop_acc = 0.0_f64;
    let mut hop_count = 0usize;
    let mut energies: Vec<f32> = Vec::with_capacity(4500);
    let mut sample_buf: Option<SampleBuffer<f32>> = None;
    let mut sample_buf_frames: usize = 0;
    let mut sample_buf_channels: usize = 0;
    let mut sample_buf_rate: u32 = 0;

    loop {
        let packet = match format.next_packet() {
            Ok(p) => p,
            Err(SymphoniaError::IoError(_)) | Err(SymphoniaError::ResetRequired) => break,
            Err(_) => break,
        };
        if packet.track_id() != track_id {
            continue;
        }
        let decoded = match decoder.decode(&packet) {
            Ok(d) => d,
            Err(SymphoniaError::DecodeError(_)) => continue,
            Err(_) => break,
        };
        let spec = *decoded.spec();
        if !filters_initialized {
            sample_rate = spec.rate.max(8_000) as usize;
            channels = spec.channels.count().clamp(1, MAX_CHANNELS);
            let s = Biquad::k_weighting_high_shelf(sample_rate as f64);
            let h = Biquad::k_weighting_high_pass(sample_rate as f64);
            for i in 0..channels {
                shelf[i] = s;
                highpass[i] = h;
            }
            hop_samples = ((sample_rate as f64 * ONSET_HOP_MS) / 1000.0).max(1.0) as usize;
            filters_initialized = true;
        }

        let needed_frames = decoded.frames().max(decoded.capacity());
        let spec_ch = spec.channels.count().max(1);
        let need_realloc = sample_buf.is_none()
            || needed_frames > sample_buf_frames
            || spec_ch != sample_buf_channels
            || spec.rate != sample_buf_rate;
        if need_realloc {
            sample_buf = Some(SampleBuffer::<f32>::new(needed_frames as u64, spec));
            sample_buf_frames = needed_frames;
            sample_buf_channels = spec_ch;
            sample_buf_rate = spec.rate;
        }
        let buf = sample_buf.as_mut().unwrap();
        buf.copy_interleaved_ref(decoded);
        let samples = buf.samples();
        let ch = spec.channels.count().max(1);
        let frames = samples.len() / ch;

        for f in 0..frames {
            let base = f * ch;
            let mut mono_sq = 0.0_f64;
            let mut frame_k_energy = 0.0_f64;
            for c in 0..ch.min(channels) {
                let s = samples[base + c];
                let a = s.abs();
                if a > max_peak {
                    max_peak = a;
                }
                let x = s as f64;
                mono_sq += x * x;
                let s1 = shelf[c].process(x);
                let s2 = highpass[c].process(s1);
                let weight = if c >= 3 && ch >= 5 { 1.41 } else { 1.0 };
                frame_k_energy += weight * s2 * s2;
            }
            total_weighted_energy += frame_k_energy;
            total_frames += 1;

            hop_acc += mono_sq / ch.min(channels) as f64;
            hop_count += 1;
            if hop_count >= hop_samples {
                energies.push((hop_acc / hop_count as f64).sqrt() as f32);
                hop_acc = 0.0;
                hop_count = 0;
            }
        }

        if total_frames >= max_frames {
            break;
        }
    }

    if total_frames == 0 {
        return None;
    }

    let mean_sq = total_weighted_energy / total_frames as f64;
    let lufs = if mean_sq > 1e-10 {
        (-0.691 + 10.0 * mean_sq.log10()) as f32
    } else {
        DEFAULT_TARGET_LUFS
    };
    let replay_gain_db = (DEFAULT_TARGET_LUFS - lufs).clamp(-18.0, 12.0);
    let bpm = estimate_bpm(&energies, ONSET_HOP_MS);

    Some(AudioAnalysis {
        replay_gain_db,
        track_peak: max_peak.clamp(0.0, 1.0),
        bpm,
    })
}

fn estimate_bpm(energies: &[f32], hop_ms: f64) -> f32 {
    if energies.len() < 120 {
        return 0.0;
    }
    let mut onset = Vec::with_capacity(energies.len() - 1);
    for i in 1..energies.len() {
        let diff = (energies[i] - energies[i - 1]).max(0.0);
        onset.push(diff);
    }
    let mean = onset.iter().sum::<f32>() / onset.len() as f32;
    if mean <= 1e-6 {
        return 0.0;
    }
    for v in &mut onset {
        *v = (*v - mean).max(0.0);
    }

    let frames_per_sec = 1000.0 / hop_ms;
    let min_lag = ((60.0 / 190.0) * frames_per_sec).round().max(1.0) as usize;
    let max_lag = ((60.0 / 60.0) * frames_per_sec)
        .round()
        .min((onset.len() / 2) as f64) as usize;
    if min_lag >= max_lag {
        return 0.0;
    }

    let mut best_lag = min_lag;
    let mut best_score = 0.0_f64;
    for lag in min_lag..=max_lag {
        let mut sum = 0.0_f64;
        let count = onset.len() - lag;
        for i in 0..count {
            sum += (onset[i] as f64) * (onset[i + lag] as f64);
        }
        let norm = sum / count as f64;
        if norm > best_score {
            best_score = norm;
            best_lag = lag;
        }
    }
    if best_score <= 0.0 {
        return 0.0;
    }
    let raw_bpm = (60.0 * frames_per_sec / best_lag as f64) as f32;
    raw_bpm.round().clamp(60.0, 190.0)
}

pub fn analyze_and_tag_file(
    path: &Path,
    title: &str,
    artist: &str,
    artwork: Option<&[u8]>,
    artwork_mime: &str,
) -> Option<AudioAnalysis> {
    let analysis = analyze_audio_file(path).unwrap_or(AudioAnalysis {
        replay_gain_db: 0.0,
        track_peak: 1.0,
        bpm: 0.0,
    });

    let mut tagged_file = Probe::open(path).ok()?.read().ok()?;
    let tag_type = tagged_file.primary_tag_type();
    if tagged_file.primary_tag_mut().is_none() {
        tagged_file.insert_tag(Tag::new(tag_type));
    }
    let tag = tagged_file.primary_tag_mut()?;

    if !title.trim().is_empty() {
        tag.set_title(title.to_string());
    }
    if !artist.trim().is_empty() {
        tag.set_artist(artist.to_string());
    }
    if analysis.bpm >= 60.0 {
        tag.insert_text(ItemKey::Bpm, format!("{}", analysis.bpm.round() as i32));
    }
    tag.insert(TagItem::new(
        ItemKey::ReplayGainTrackGain,
        ItemValue::Text(format!("{:+.2} dB", analysis.replay_gain_db)),
    ));
    tag.insert(TagItem::new(
        ItemKey::ReplayGainTrackPeak,
        ItemValue::Text(format!("{:.6}", analysis.track_peak)),
    ));

    if let Some(bytes) = artwork {
        if !bytes.is_empty() {
            let mime = match artwork_mime {
                "image/png" => MimeType::Png,
                "image/webp" => MimeType::Unknown("image/webp".to_string()),
                _ => MimeType::Jpeg,
            };
            let pic = Picture::new_unchecked(
                PictureType::CoverFront,
                Some(mime),
                None,
                bytes.to_vec(),
            );
            tag.remove_picture_type(PictureType::CoverFront);
            tag.push_picture(pic);
        }
    }

    tag.save_to_path(path, WriteOptions::default()).ok()?;
    Some(analysis)
}

#[cfg(test)]
mod tests {
    use super::*;
    use lofty::prelude::{Accessor, TaggedFileExt};
    use std::fs;
    use std::io::Write;

    fn write_pulsed_wav(path: &Path, sample_rate: u32, seconds: u32, bpm: f32) {
        let channels: u16 = 2;
        let bits_per_sample: u16 = 16;
        let num_frames = (sample_rate * seconds) as usize;
        let data_bytes = (num_frames * channels as usize * 2) as u32;
        let mut buf = Vec::with_capacity(44 + data_bytes as usize);
        buf.extend_from_slice(b"RIFF");
        buf.extend_from_slice(&(36 + data_bytes).to_le_bytes());
        buf.extend_from_slice(b"WAVE");
        buf.extend_from_slice(b"fmt ");
        buf.extend_from_slice(&16u32.to_le_bytes());
        buf.extend_from_slice(&1u16.to_le_bytes());
        buf.extend_from_slice(&channels.to_le_bytes());
        buf.extend_from_slice(&sample_rate.to_le_bytes());
        let byte_rate = sample_rate * channels as u32 * (bits_per_sample as u32 / 8);
        buf.extend_from_slice(&byte_rate.to_le_bytes());
        let block_align = channels * (bits_per_sample / 8);
        buf.extend_from_slice(&block_align.to_le_bytes());
        buf.extend_from_slice(&bits_per_sample.to_le_bytes());
        buf.extend_from_slice(b"data");
        buf.extend_from_slice(&data_bytes.to_le_bytes());

        let beat_period = 60.0 / bpm as f64;
        for i in 0..num_frames {
            let t = i as f64 / sample_rate as f64;
            let phase_in_beat = t % beat_period;
            let env = if phase_in_beat < 0.06 {
                (-phase_in_beat * 28.0).exp()
            } else {
                0.02
            };
            let sample = (env * (2.0 * std::f64::consts::PI * 220.0 * t).sin() * 0.75 * 32767.0)
                .clamp(-32767.0, 32767.0) as i16;
            buf.extend_from_slice(&sample.to_le_bytes());
            buf.extend_from_slice(&sample.to_le_bytes());
        }

        let mut file = fs::File::create(path).unwrap();
        file.write_all(&buf).unwrap();
    }

    #[test]
    fn analyzes_and_tags_real_wav_fixture() {
        let mut path = std::env::temp_dir();
        path.push(format!("facet_audio_tag_test_{}.wav", std::process::id()));
        write_pulsed_wav(&path, 44_100, 6, 120.0);

        let direct = analyze_audio_file(&path).expect("analyze_audio_file returned None");
        assert!(direct.track_peak > 0.2 && direct.track_peak < 0.9);
        assert!(
            direct.bpm >= 115.0 && direct.bpm <= 125.0,
            "expected ~120 BPM, got {}",
            direct.bpm
        );

        let result = analyze_and_tag_file(&path, "Pulse Track", "Facet Tester", None, "image/jpeg");
        assert!(result.is_some(), "analyze_and_tag_file returned None");
        let analysis = result.unwrap();
        assert!(analysis.replay_gain_db.is_finite());
        assert!(analysis.track_peak > 0.2 && analysis.track_peak <= 1.0);
        assert!(
            analysis.bpm >= 115.0 && analysis.bpm <= 125.0,
            "expected ~120 BPM, got {}",
            analysis.bpm
        );

        let tagged = Probe::open(&path).unwrap().read().unwrap();
        let tag = tagged.primary_tag().expect("primary tag missing");
        assert_eq!(tag.title().as_deref(), Some("Pulse Track"));
        assert_eq!(tag.artist().as_deref(), Some("Facet Tester"));

        let _ = fs::remove_file(&path);
    }
}
