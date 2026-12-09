mod audio_tag;
mod dsp;
mod lyrics;
mod matcher;
mod wave;

use audio_tag::analyze_and_tag_file;
use dsp::{equal_power_gains, FacetAudioEngine, DEFAULT_TARGET_LUFS, EQ_BAND_COUNT};
use jni::objects::{
    JBooleanArray, JByteArray, JByteBuffer, JClass, JDoubleArray, JFloatArray, JIntArray, JString,
};
use jni::sys::{jboolean, jdouble, jfloat, jfloatArray, jint, jintArray, jlong, jstring, JNI_TRUE};
use jni::JNIEnv;
use lyrics::{lines_to_json, parse_elrc, parse_lrc, parse_ttml, synthesize_words, words_to_json};
use matcher::{jaro_winkler, score_track};
use std::path::Path;
use wave::{select_wave_mmr, WaveCandidateInput, WaveSelectionConfig};

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeCreate(
    _env: JNIEnv,
    _class: JClass,
    sample_rate: jint,
    channels: jint,
    target_lufs: jfloat,
) -> jlong {
    let target = if target_lufs.is_finite() {
        target_lufs
    } else {
        DEFAULT_TARGET_LUFS
    };
    let engine = Box::new(FacetAudioEngine::new(
        sample_rate.max(8_000) as u32,
        channels.max(1) as usize,
        target,
    ));
    Box::into_raw(engine) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        unsafe {
            let _ = Box::from_raw(handle as *mut FacetAudioEngine);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeReset(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        unsafe {
            (*((handle as usize) as *mut FacetAudioEngine)).reset();
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeResetFilters(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        unsafe {
            (*((handle as usize) as *mut FacetAudioEngine)).reset_filters();
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeReconfigure(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    sample_rate: jint,
    channels: jint,
) {
    if handle != 0 {
        unsafe {
            (*((handle as usize) as *mut FacetAudioEngine))
                .reconfigure(sample_rate.max(8_000) as u32, channels.max(1) as usize);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeSetEnabled(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    enabled: jboolean,
) {
    if handle != 0 {
        unsafe {
            (*((handle as usize) as *mut FacetAudioEngine)).set_enabled(enabled == JNI_TRUE);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeSetEqualizer(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    enabled: jboolean,
    bands: JFloatArray,
) {
    if handle == 0 {
        return;
    }
    let mut band_values = [0.0_f32; EQ_BAND_COUNT];
    if let Ok(len) = env.get_array_length(&bands) {
        let count = (len as usize).min(EQ_BAND_COUNT);
        if count > 0 {
            let _ = env.get_float_array_region(&bands, 0, &mut band_values[..count]);
        }
    }
    unsafe {
        (*((handle as usize) as *mut FacetAudioEngine))
            .set_equalizer(enabled == JNI_TRUE, &band_values);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeSetCrossfadeGain(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    target_gain: jfloat,
    ramp_ms: jfloat,
) {
    if handle != 0 {
        unsafe {
            (*((handle as usize) as *mut FacetAudioEngine))
                .set_crossfade_gain(target_gain, ramp_ms);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeEqualPowerGains(
    env: JNIEnv,
    _class: JClass,
    progress: jfloat,
) -> jfloatArray {
    let (out_gain, in_gain) = equal_power_gains(progress);
    let arr = match env.new_float_array(2) {
        Ok(a) => a,
        Err(_) => return std::ptr::null_mut(),
    };
    let _ = env.set_float_array_region(&arr, 0, &[out_gain, in_gain]);
    arr.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeProcessPcm16(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    buffer: JByteBuffer,
    offset: jint,
    length: jint,
) {
    if handle == 0 || length <= 0 || offset < 0 {
        return;
    }
    let ptr = match env.get_direct_buffer_address(&buffer) {
        Ok(p) => p,
        Err(_) => return,
    };
    let cap = match env.get_direct_buffer_capacity(&buffer) {
        Ok(c) => c,
        Err(_) => return,
    };
    let off = offset as usize;
    let len = length as usize;
    if off.saturating_add(len) > cap {
        return;
    }
    unsafe {
        let slice = std::slice::from_raw_parts_mut(ptr.add(off), len);
        (*((handle as usize) as *mut FacetAudioEngine)).process_i16_bytes(slice);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeProcessFloat(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    buffer: JByteBuffer,
    offset: jint,
    length: jint,
) {
    if handle == 0 || length < 4 || offset < 0 {
        return;
    }
    let ptr = match env.get_direct_buffer_address(&buffer) {
        Ok(p) => p,
        Err(_) => return,
    };
    let cap = match env.get_direct_buffer_capacity(&buffer) {
        Ok(c) => c,
        Err(_) => return,
    };
    let off = offset as usize;
    let len = length as usize;
    if off.saturating_add(len) > cap {
        return;
    }
    let float_count = len / 4;
    let byte_slice = unsafe { std::slice::from_raw_parts_mut(ptr.add(off), float_count * 4) };
    let mut temp = vec![0.0_f32; float_count];
    for i in 0..float_count {
        let b = i * 4;
        temp[i] = f32::from_le_bytes([
            byte_slice[b],
            byte_slice[b + 1],
            byte_slice[b + 2],
            byte_slice[b + 3],
        ]);
    }
    unsafe {
        (*((handle as usize) as *mut FacetAudioEngine)).process_f32_interleaved(&mut temp);
    }
    for i in 0..float_count {
        let b = i * 4;
        let le = temp[i].to_le_bytes();
        byte_slice[b] = le[0];
        byte_slice[b + 1] = le[1];
        byte_slice[b + 2] = le[2];
        byte_slice[b + 3] = le[3];
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeMeasuredLufs(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jfloat {
    if handle == 0 {
        return DEFAULT_TARGET_LUFS;
    }
    unsafe { (*((handle as usize) as *mut FacetAudioEngine)).measured_lufs() }
}

fn read_jstring(env: &mut JNIEnv, input: &JString) -> String {
    if input.is_null() {
        return String::new();
    }
    env.get_string(input)
        .map(|s| s.into())
        .unwrap_or_default()
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_rust_FacetRustCore_nativeJaroWinkler(
    mut env: JNIEnv,
    _class: JClass,
    left: JString,
    right: JString,
) -> jdouble {
    let a = read_jstring(&mut env, &left);
    let b = read_jstring(&mut env, &right);
    jaro_winkler(&a, &b)
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_rust_FacetRustCore_nativeScoreTrack(
    mut env: JNIEnv,
    _class: JClass,
    original_title: JString,
    original_artist: JString,
    original_duration_ms: jlong,
    original_isrc: JString,
    candidate_title: JString,
    candidate_artist: JString,
    candidate_duration_ms: jlong,
    censorship_delta: jdouble,
) -> jdouble {
    let ot = read_jstring(&mut env, &original_title);
    let oa = read_jstring(&mut env, &original_artist);
    let oi = read_jstring(&mut env, &original_isrc);
    let ct = read_jstring(&mut env, &candidate_title);
    let ca = read_jstring(&mut env, &candidate_artist);
    score_track(
        &ot,
        &oa,
        original_duration_ms,
        &oi,
        &ct,
        &ca,
        candidate_duration_ms,
        censorship_delta,
    )
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_rust_FacetRustCore_nativeSelectWaveMmr(
    env: JNIEnv,
    _class: JClass,
    artist_ids: JIntArray,
    seed_ids: JIntArray,
    genre_ids: JIntArray,
    track_ids: JIntArray,
    base_scores: JDoubleArray,
    exploration_scores: JDoubleArray,
    artist_affinities: JDoubleArray,
    flags: JBooleanArray,
    slots: JIntArray,
    recent_artists: JIntArray,
    recent_seeds: JIntArray,
    target_size: jint,
    batch_number: jint,
    is_radio: jboolean,
    radio_artist_id: jint,
    artist_window: jint,
    artist_max_per_twenty: jint,
    seed_run_max: jint,
    mmr_lambda: jdouble,
) -> jintArray {
    let count = match env.get_array_length(&artist_ids) {
        Ok(n) if n > 0 => n as usize,
        _ => {
            return env
                .new_int_array(0)
                .map(|a| a.into_raw())
                .unwrap_or(std::ptr::null_mut());
        }
    };

    let mut artists = vec![0i32; count];
    let mut seeds = vec![-1i32; count];
    let mut genres = vec![-1i32; count];
    let mut tracks = vec![0i32; count];
    let mut base = vec![0.0f64; count];
    let mut explore = vec![0.0f64; count];
    let mut affinity = vec![0.0f64; count];
    let mut raw_flags = vec![0u8; count * 4];

    if env.get_int_array_region(&artist_ids, 0, &mut artists).is_err()
        || env.get_int_array_region(&seed_ids, 0, &mut seeds).is_err()
        || env.get_int_array_region(&genre_ids, 0, &mut genres).is_err()
        || env.get_int_array_region(&track_ids, 0, &mut tracks).is_err()
        || env.get_double_array_region(&base_scores, 0, &mut base).is_err()
        || env
            .get_double_array_region(&exploration_scores, 0, &mut explore)
            .is_err()
        || env
            .get_double_array_region(&artist_affinities, 0, &mut affinity)
            .is_err()
        || env
            .get_boolean_array_region(&flags, 0, &mut raw_flags)
            .is_err()
    {
        return env
            .new_int_array(0)
            .map(|a| a.into_raw())
            .unwrap_or(std::ptr::null_mut());
    }

    let slot_len = env.get_array_length(&slots).unwrap_or(0).max(0) as usize;
    let mut slot_vec = vec![0i32; slot_len];
    if slot_len > 0 && env.get_int_array_region(&slots, 0, &mut slot_vec).is_err() {
        slot_vec.clear();
    }

    let recent_a_len = env.get_array_length(&recent_artists).unwrap_or(0).max(0) as usize;
    let mut recent_a = vec![0i32; recent_a_len];
    if recent_a_len > 0 {
        let _ = env.get_int_array_region(&recent_artists, 0, &mut recent_a);
    }

    let recent_s_len = env.get_array_length(&recent_seeds).unwrap_or(0).max(0) as usize;
    let mut recent_s = vec![0i32; recent_s_len];
    if recent_s_len > 0 {
        let _ = env.get_int_array_region(&recent_seeds, 0, &mut recent_s);
    }

    let mut items = Vec::with_capacity(count);
    for i in 0..count {
        let f = i * 4;
        items.push(WaveCandidateInput {
            artist_id: artists[i],
            seed_id: seeds[i],
            genre_id: genres[i],
            track_id: tracks[i],
            base_score: base[i],
            exploration_score: explore[i],
            artist_affinity: affinity[i],
            is_familiar: raw_flags[f] != 0,
            is_exploration: raw_flags[f + 1] != 0,
            is_new_artist: raw_flags[f + 2] != 0,
            is_related: raw_flags[f + 3] != 0,
        });
    }

    let cfg = WaveSelectionConfig {
        target_size: target_size.max(0) as usize,
        batch_number,
        is_radio: is_radio == JNI_TRUE,
        radio_artist_id,
        artist_window: artist_window.max(1) as usize,
        artist_max_per_twenty: artist_max_per_twenty.max(1) as usize,
        seed_run_max: seed_run_max.max(0) as usize,
        mmr_lambda,
    };

    let picked = select_wave_mmr(&items, &slot_vec, &recent_a, &recent_s, &cfg);
    let out = match env.new_int_array(picked.len() as i32) {
        Ok(a) => a,
        Err(_) => return std::ptr::null_mut(),
    };
    if !picked.is_empty() {
        let _ = env.set_int_array_region(&out, 0, &picked);
    }
    out.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_rust_FacetRustCore_nativeParseLrc(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let raw = read_jstring(&mut env, &input);
    let json = lines_to_json(&parse_lrc(&raw));
    env.new_string(json)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_rust_FacetRustCore_nativeParseElrc(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let raw = read_jstring(&mut env, &input);
    let json = lines_to_json(&parse_elrc(&raw));
    env.new_string(json)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_rust_FacetRustCore_nativeParseTtml(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let raw = read_jstring(&mut env, &input);
    let json = lines_to_json(&parse_ttml(&raw));
    env.new_string(json)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_rust_FacetRustCore_nativeSynthesizeWords(
    mut env: JNIEnv,
    _class: JClass,
    text: JString,
    line_start_ms: jlong,
    sung_until_ms: jlong,
    next_line_start_ms: jlong,
) -> jstring {
    let raw = read_jstring(&mut env, &text);
    let json = words_to_json(&synthesize_words(
        &raw,
        line_start_ms,
        sung_until_ms,
        next_line_start_ms,
    ));
    env.new_string(json)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_rust_FacetRustCore_nativeAnalyzeAndTagFile(
    mut env: JNIEnv,
    _class: JClass,
    file_path: JString,
    title: JString,
    artist: JString,
    artwork: JByteArray,
    artwork_mime: JString,
) -> jfloatArray {
    let path_str = read_jstring(&mut env, &file_path);
    let title_str = read_jstring(&mut env, &title);
    let artist_str = read_jstring(&mut env, &artist);
    let mime_str = read_jstring(&mut env, &artwork_mime);
    let art_bytes = if artwork.is_null() {
        None
    } else {
        env.convert_byte_array(&artwork).ok()
    };
    let Some(result) = analyze_and_tag_file(
        Path::new(&path_str),
        &title_str,
        &artist_str,
        art_bytes.as_deref(),
        &mime_str,
    ) else {
        return std::ptr::null_mut();
    };
    let arr = match env.new_float_array(3) {
        Ok(a) => a,
        Err(_) => return std::ptr::null_mut(),
    };
    let _ = env.set_float_array_region(
        &arr,
        0,
        &[result.replay_gain_db, result.track_peak, result.bpm],
    );
    arr.into_raw()
}

#[cfg(test)]
mod tests {
    use super::dsp::{equal_power_gains, FacetAudioEngine};
    use super::lyrics::{parse_elrc, parse_lrc, parse_ttml, synthesize_words};
    use super::matcher::{jaro_winkler, score_track};
    use super::wave::{select_wave_mmr, WaveCandidateInput, WaveSelectionConfig, SLOT_CORE, SLOT_EXPLORE};
    use std::f32::consts::PI;

    fn sine_stereo(freq: f32, amp: f32, sr: u32, seconds: f32) -> Vec<f32> {
        let frames = (sr as f32 * seconds) as usize;
        let mut out = Vec::with_capacity(frames * 2);
        for n in 0..frames {
            let v = amp * (2.0 * PI * freq * n as f32 / sr as f32).sin();
            out.push(v);
            out.push(v);
        }
        out
    }

    fn rms(samples: &[f32]) -> f32 {
        let sum: f64 = samples.iter().map(|&s| (s as f64) * (s as f64)).sum();
        (sum / samples.len().max(1) as f64).sqrt() as f32
    }

    #[test]
    fn silence_is_gated_and_stays_zero() {
        let mut engine = FacetAudioEngine::new(48_000, 2, -14.0);
        let mut buf = vec![0.0_f32; 48_000 * 2];
        engine.process_f32_interleaved(&mut buf);
        assert!(buf.iter().all(|&s| s == 0.0));
    }

    #[test]
    fn loud_signal_is_attenuated_toward_target_lufs() {
        let mut engine = FacetAudioEngine::new(48_000, 2, -14.0);
        let mut buf = sine_stereo(1000.0, 0.9, 48_000, 2.0);
        let before = rms(&buf[buf.len() / 2..]);
        engine.process_f32_interleaved(&mut buf);
        let after = rms(&buf[buf.len() / 2..]);
        assert!(after < before * 0.65);
    }

    #[test]
    fn quiet_signal_is_boosted_within_headroom() {
        let mut engine = FacetAudioEngine::new(48_000, 2, -14.0);
        let mut buf = sine_stereo(1000.0, 0.05, 48_000, 2.0);
        let before = rms(&buf[buf.len() / 2..]);
        engine.process_f32_interleaved(&mut buf);
        let after = rms(&buf[buf.len() / 2..]);
        assert!(after > before * 1.4);
    }

    #[test]
    fn equalizer_boosts_bass_frequency() {
        let mut engine = FacetAudioEngine::new(48_000, 2, -14.0);
        engine.set_enabled(false);
        engine.set_equalizer(true, &[8.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0]);
        let mut low = sine_stereo(60.0, 0.2, 48_000, 0.5);
        let before = rms(&low[low.len() / 2..]);
        engine.process_f32_interleaved(&mut low);
        let after = rms(&low[low.len() / 2..]);
        assert!(after > before * 1.5);
    }

    #[test]
    fn crossfade_ramp_smoothly_fades_to_target() {
        let mut engine = FacetAudioEngine::new(48_000, 2, -14.0);
        engine.set_enabled(false);
        engine.set_crossfade_gain(0.0, 50.0);
        let mut buf = sine_stereo(440.0, 0.5, 48_000, 0.2);
        engine.process_f32_interleaved(&mut buf);
        let tail = rms(&buf[buf.len() - 4800..]);
        assert!(tail < 0.005);
        let (g_out, g_in) = equal_power_gains(0.5);
        assert!((g_out - g_in).abs() < 1e-4);
        assert!(g_out > 0.5 && g_out < 0.85);
    }

    #[test]
    fn limiter_prevents_clipping_on_pcm16() {
        let mut engine = FacetAudioEngine::new(48_000, 2, -14.0);
        let mut bytes = Vec::with_capacity(4096 * 2);
        for _ in 0..4096 {
            bytes.extend_from_slice(&i16::MAX.to_le_bytes());
        }
        engine.process_i16_bytes(&mut bytes);
        for chunk in bytes.chunks_exact(2) {
            let sample = i16::from_le_bytes([chunk[0], chunk[1]]);
            assert!(sample <= 30_000);
        }
    }

    #[test]
    fn matcher_scores_exact_higher_than_remix() {
        let exact = score_track(
            "One More Time",
            "Daft Punk",
            320_000,
            "",
            "Daft Punk - One More Time (Official Audio)",
            "Daft Punk",
            321_000,
            0.0,
        );
        let remix = score_track(
            "One More Time",
            "Daft Punk",
            320_000,
            "",
            "One More Time (Nightcore Remix)",
            "Random User",
            321_000,
            0.0,
        );
        assert!(exact > 7.0);
        assert!(exact > remix + 5.0);
        assert!(jaro_winkler("daft punk", "daft punk") == 1.0);
        assert!(jaro_winkler("daft punk", "daft pnk") > 0.92);
    }

    #[test]
    fn reset_filters_preserves_lufs_gain_without_volume_jump() {
        let mut engine = FacetAudioEngine::new(48_000, 2, -14.0);
        let mut warm = sine_stereo(1000.0, 0.9, 48_000, 1.5);
        engine.process_f32_interleaved(&mut warm);
        let steady_rms = rms(&warm[warm.len() - 4800..]);
        engine.reset_filters();
        let mut after_flush = sine_stereo(1000.0, 0.9, 48_000, 0.05);
        engine.process_f32_interleaved(&mut after_flush);
        let post_flush_rms = rms(&after_flush[..2400]);
        assert!((post_flush_rms - steady_rms).abs() < 0.08);
    }

    #[test]
    fn wave_mmr_respects_artist_window_and_first_related() {
        let items = vec![
            WaveCandidateInput {
                artist_id: 1,
                seed_id: 10,
                genre_id: 1,
                track_id: 101,
                base_score: 0.9,
                exploration_score: 0.9,
                artist_affinity: 0.8,
                is_familiar: false,
                is_exploration: false,
                is_new_artist: false,
                is_related: true,
            },
            WaveCandidateInput {
                artist_id: 1,
                seed_id: 10,
                genre_id: 1,
                track_id: 102,
                base_score: 0.95,
                exploration_score: 0.95,
                artist_affinity: 0.8,
                is_familiar: false,
                is_exploration: false,
                is_new_artist: false,
                is_related: true,
            },
            WaveCandidateInput {
                artist_id: 2,
                seed_id: 11,
                genre_id: 2,
                track_id: 103,
                base_score: 0.7,
                exploration_score: 0.9,
                artist_affinity: 0.2,
                is_familiar: false,
                is_exploration: true,
                is_new_artist: true,
                is_related: false,
            },
        ];
        let cfg = WaveSelectionConfig {
            target_size: 10,
            batch_number: 0,
            is_radio: false,
            radio_artist_id: -1,
            artist_window: 5,
            artist_max_per_twenty: 2,
            seed_run_max: 3,
            mmr_lambda: 0.7,
        };
        let picked = select_wave_mmr(&items, &[SLOT_CORE, SLOT_EXPLORE], &[], &[], &cfg);
        assert_eq!(picked, vec![1, 2]);
    }

    #[test]
    fn lyrics_parsers_handle_lrc_elrc_ttml_and_synthesis() {
        let lrc = "[offset:500]\n[00:01.00][00:10.50]Hello <00:01.20>world\n";
        let parsed_lrc = parse_lrc(lrc);
        assert_eq!(parsed_lrc.len(), 2);
        assert_eq!(parsed_lrc[0].time_ms, 500);
        assert_eq!(parsed_lrc[0].text, "Hello world");
        assert_eq!(parsed_lrc[1].time_ms, 10_000);

        let elrc = "[00:01.00]<00:01.00>Hel<00:01.20>lo <00:01.50>world\n[00:03.00]<00:03.00>Next";
        let parsed_elrc = parse_elrc(elrc);
        assert_eq!(parsed_elrc.len(), 2);
        assert_eq!(parsed_elrc[0].words.len(), 2);
        assert_eq!(parsed_elrc[0].words[0].text, "Hello");
        assert_eq!(parsed_elrc[0].words[0].syllables.len(), 2);

        let ttml = "<tt><head><metadata><ttm:agent xml:id=\"v1\" type=\"person\"/><ttm:agent xml:id=\"v2\" type=\"person\"/></metadata></head><body><div><p begin=\"1.0s\" end=\"3.0s\" ttm:agent=\"v1\"><span begin=\"1.0s\" end=\"1.5s\">One </span><span begin=\"1.5s\" end=\"2.5s\">two</span><span ttm:role=\"x-bg\"><span begin=\"2.0s\" end=\"2.8s\">echo</span></span></p><p begin=\"4.0s\" end=\"5.0s\" ttm:agent=\"v2\">Reply</p></div></body></tt>";
        let parsed_ttml = parse_ttml(ttml);
        assert_eq!(parsed_ttml.len(), 2);
        assert_eq!(parsed_ttml[0].words.len(), 2);
        assert!(parsed_ttml[0].background.is_some());
        assert!(!parsed_ttml[0].align_end);
        assert!(parsed_ttml[1].align_end);

        let ttml_unclosed = "<tt><body><div><p begin=\"1.0s\" end=\"2.0s\"><span begin=\"1.0s\" end=\"2.0s\">a < b</span></p></div></body></tt>";
        let parsed_unclosed = parse_ttml(ttml_unclosed);
        assert_eq!(parsed_unclosed.len(), 1);
        assert_eq!(parsed_unclosed[0].text, "a < b");

        let synth = synthesize_words("Feel the rhythm", 1000, -1, 4000);
        assert_eq!(synth.len(), 3);
        assert_eq!(synth[0].start_ms, 1000);
        assert!(synth[2].end_ms > synth[0].start_ms);
    }
}
