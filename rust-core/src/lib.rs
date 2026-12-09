use jni::objects::{JByteBuffer, JClass};
use jni::sys::{jboolean, jfloat, jint, jlong};
use jni::JNIEnv;
use std::f64::consts::PI;

const MAX_CHANNELS: usize = 8;
const DEFAULT_TARGET_LUFS: f32 = -14.0;
const GATE_LUFS: f32 = -70.0;
const MAX_BOOST_DB: f32 = 6.0;
const MAX_ATTEN_DB: f32 = -14.0;
const LIMITER_KNEE: f32 = 0.78;
const LIMITER_CEILING: f32 = 0.89125;

#[derive(Clone, Copy)]
struct Biquad {
    b0: f64,
    b1: f64,
    b2: f64,
    a1: f64,
    a2: f64,
    z1: f64,
    z2: f64,
}

impl Biquad {
    fn identity() -> Self {
        Self {
            b0: 1.0,
            b1: 0.0,
            b2: 0.0,
            a1: 0.0,
            a2: 0.0,
            z1: 0.0,
            z2: 0.0,
        }
    }

    fn k_weighting_high_shelf(sample_rate: f64) -> Self {
        let db = 3.999843853973347_f64;
        let f0 = 1681.974450955533_f64;
        let q = 0.7071752369554196_f64;
        let k = (PI * f0 / sample_rate).tan();
        let vh = 10.0_f64.powf(db / 20.0);
        let vb = vh.powf(0.4996667741545416);
        let a0 = 1.0 + k / q + k * k;
        let b0 = (vh + vb * k / q + k * k) / a0;
        let b1 = 2.0 * (k * k - vh) / a0;
        let b2 = (vh - vb * k / q + k * k) / a0;
        let a1 = 2.0 * (k * k - 1.0) / a0;
        let a2 = (1.0 - k / q + k * k) / a0;
        Self {
            b0,
            b1,
            b2,
            a1,
            a2,
            z1: 0.0,
            z2: 0.0,
        }
    }

    fn k_weighting_high_pass(sample_rate: f64) -> Self {
        let f0 = 38.13547087602444_f64;
        let q = 0.5003270373238773_f64;
        let k = (PI * f0 / sample_rate).tan();
        let a0 = 1.0 + k / q + k * k;
        let b0 = 1.0 / a0;
        let b1 = -2.0 / a0;
        let b2 = 1.0 / a0;
        let a1 = 2.0 * (k * k - 1.0) / a0;
        let a2 = (1.0 - k / q + k * k) / a0;
        Self {
            b0,
            b1,
            b2,
            a1,
            a2,
            z1: 0.0,
            z2: 0.0,
        }
    }

    #[inline]
    fn process(&mut self, input: f64) -> f64 {
        let out = self.b0 * input + self.z1;
        self.z1 = self.b1 * input - self.a1 * out + self.z2;
        self.z2 = self.b2 * input - self.a2 * out;
        out
    }

    fn reset(&mut self) {
        self.z1 = 0.0;
        self.z2 = 0.0;
    }
}

pub struct LufsNormalizer {
    channels: usize,
    target_lufs: f32,
    enabled: bool,
    shelf: [Biquad; MAX_CHANNELS],
    highpass: [Biquad; MAX_CHANNELS],
    mean_square_ema: f64,
    ema_alpha: f64,
    current_gain: f32,
    target_gain: f32,
    attack_coeff: f32,
    release_coeff: f32,
    measured_lufs: f32,
}

impl LufsNormalizer {
    pub fn new(sample_rate: u32, channels: usize, target_lufs: f32) -> Self {
        let sr = sample_rate.clamp(8_000, 384_000);
        let ch = channels.clamp(1, MAX_CHANNELS);
        let mut shelf = [Biquad::identity(); MAX_CHANNELS];
        let mut highpass = [Biquad::identity(); MAX_CHANNELS];
        let s = Biquad::k_weighting_high_shelf(sr as f64);
        let h = Biquad::k_weighting_high_pass(sr as f64);
        for i in 0..ch {
            shelf[i] = s;
            highpass[i] = h;
        }
        let window_samples = (sr as f64) * 1.2;
        let ema_alpha = 1.0 - (-1.0 / window_samples).exp();
        let attack_coeff = (1.0 - (-1.0 / ((sr as f64) * 0.08)).exp()) as f32;
        let release_coeff = (1.0 - (-1.0 / ((sr as f64) * 0.65)).exp()) as f32;
        Self {
            channels: ch,
            target_lufs: target_lufs.clamp(-24.0, -6.0),
            enabled: true,
            shelf,
            highpass,
            mean_square_ema: 10.0_f64.powf((DEFAULT_TARGET_LUFS as f64 + 0.691) / 10.0),
            ema_alpha,
            current_gain: 1.0,
            target_gain: 1.0,
            attack_coeff,
            release_coeff,
            measured_lufs: DEFAULT_TARGET_LUFS,
        }
    }

    pub fn reconfigure(&mut self, sample_rate: u32, channels: usize) {
        let enabled = self.enabled;
        let target = self.target_lufs;
        *self = Self::new(sample_rate, channels, target);
        self.enabled = enabled;
    }

    pub fn reset(&mut self) {
        for i in 0..self.channels {
            self.shelf[i].reset();
            self.highpass[i].reset();
        }
        self.mean_square_ema = 10.0_f64.powf((self.target_lufs as f64 + 0.691) / 10.0);
        self.current_gain = 1.0;
        self.target_gain = 1.0;
        self.measured_lufs = self.target_lufs;
    }

    pub fn set_enabled(&mut self, enabled: bool) {
        self.enabled = enabled;
        if !enabled {
            self.target_gain = 1.0;
        }
    }

    pub fn set_target_lufs(&mut self, target_lufs: f32) {
        self.target_lufs = target_lufs.clamp(-24.0, -6.0);
    }

    pub fn measured_lufs(&self) -> f32 {
        self.measured_lufs
    }

    pub fn current_gain_db(&self) -> f32 {
        20.0 * self.current_gain.max(1e-6).log10()
    }

    #[inline]
    fn soft_limit(sample: f32) -> f32 {
        let abs = sample.abs();
        if abs <= LIMITER_KNEE {
            return sample;
        }
        let headroom = LIMITER_CEILING - LIMITER_KNEE;
        let excess = (abs - LIMITER_KNEE) / headroom;
        let limited = LIMITER_KNEE + headroom * excess.tanh();
        limited.copysign(sample)
    }

    #[inline]
    fn step_loudness(&mut self, frame_energy: f64) {
        let inst_lufs = if frame_energy > 1e-12 {
            (-0.691 + 10.0 * frame_energy.log10()) as f32
        } else {
            -120.0
        };
        if inst_lufs > GATE_LUFS {
            self.mean_square_ema += self.ema_alpha * (frame_energy - self.mean_square_ema);
            let lufs = (-0.691 + 10.0 * self.mean_square_ema.max(1e-12).log10()) as f32;
            self.measured_lufs = lufs;
            if self.enabled {
                let delta_db = (self.target_lufs - lufs).clamp(MAX_ATTEN_DB, MAX_BOOST_DB);
                self.target_gain = 10.0_f32.powf(delta_db / 20.0);
            } else {
                self.target_gain = 1.0;
            }
        }
        let coeff = if self.target_gain < self.current_gain {
            self.attack_coeff
        } else {
            self.release_coeff
        };
        self.current_gain += coeff * (self.target_gain - self.current_gain);
    }

    pub fn process_f32(&mut self, samples: &mut [f32]) {
        let ch = self.channels;
        if ch == 0 || samples.len() < ch {
            return;
        }
        let frames = samples.len() / ch;
        for f in 0..frames {
            let base = f * ch;
            let mut energy = 0.0_f64;
            for c in 0..ch {
                let x = samples[base + c] as f64;
                let y = self.highpass[c].process(self.shelf[c].process(x));
                let weight = if ch >= 5 && (c == 3 || c == 4) { 1.41 } else { 1.0 };
                energy += weight * y * y;
            }
            self.step_loudness(energy);
            let g = self.current_gain;
            if self.enabled || (g - 1.0).abs() > 1e-4 {
                for c in 0..ch {
                    samples[base + c] = Self::soft_limit(samples[base + c] * g);
                }
            }
        }
    }

    pub fn process_pcm16_bytes(&mut self, bytes: &mut [u8]) {
        let sample_count = bytes.len() / 2;
        let ch = self.channels;
        if ch == 0 || sample_count < ch {
            return;
        }
        let frames = sample_count / ch;
        let inv_i16 = 1.0_f32 / 32768.0_f32;
        for f in 0..frames {
            let frame_byte = f * ch * 2;
            let mut energy = 0.0_f64;
            let mut tmp = [0.0_f32; MAX_CHANNELS];
            for c in 0..ch {
                let idx = frame_byte + c * 2;
                let raw = i16::from_le_bytes([bytes[idx], bytes[idx + 1]]);
                let norm = (raw as f32) * inv_i16;
                tmp[c] = norm;
                let y = self.highpass[c].process(self.shelf[c].process(norm as f64));
                let weight = if ch >= 5 && (c == 3 || c == 4) { 1.41 } else { 1.0 };
                energy += weight * y * y;
            }
            self.step_loudness(energy);
            let g = self.current_gain;
            if self.enabled || (g - 1.0).abs() > 1e-4 {
                for c in 0..ch {
                    let limited = Self::soft_limit(tmp[c] * g);
                    let scaled = (limited * 32767.0_f32).round().clamp(-32768.0, 32767.0) as i16;
                    let out = scaled.to_le_bytes();
                    let idx = frame_byte + c * 2;
                    bytes[idx] = out[0];
                    bytes[idx + 1] = out[1];
                }
            }
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeCreate(
    _env: JNIEnv,
    _class: JClass,
    sample_rate: jint,
    channels: jint,
    target_lufs: jfloat,
) -> jlong {
    let instance = Box::new(LufsNormalizer::new(
        sample_rate.max(8_000) as u32,
        channels.max(1) as usize,
        target_lufs,
    ));
    Box::into_raw(instance) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        unsafe {
            let _ = Box::from_raw(handle as *mut LufsNormalizer);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeReset(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle == 0 {
        return;
    }
    let dsp = unsafe { &mut *(handle as *mut LufsNormalizer) };
    dsp.reset();
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeReconfigure(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    sample_rate: jint,
    channels: jint,
) {
    if handle == 0 {
        return;
    }
    let dsp = unsafe { &mut *(handle as *mut LufsNormalizer) };
    dsp.reconfigure(sample_rate.max(8_000) as u32, channels.max(1) as usize);
}

#[no_mangle]
pub extern "system" fn Java_com_facet_music_core_player_RustAudioDsp_nativeSetEnabled(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    enabled: jboolean,
) {
    if handle == 0 {
        return;
    }
    let dsp = unsafe { &mut *(handle as *mut LufsNormalizer) };
    dsp.set_enabled(enabled != 0);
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
    if handle == 0 || offset < 0 || length <= 0 {
        return;
    }
    let Ok(ptr) = env.get_direct_buffer_address(&buffer) else {
        return;
    };
    let Ok(cap) = env.get_direct_buffer_capacity(&buffer) else {
        return;
    };
    let off = offset as usize;
    let len = length as usize;
    if off.saturating_add(len) > cap {
        return;
    }
    let dsp = unsafe { &mut *(handle as *mut LufsNormalizer) };
    let slice = unsafe { std::slice::from_raw_parts_mut(ptr.add(off), len) };
    dsp.process_pcm16_bytes(slice);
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
    if handle == 0 || offset < 0 || length <= 0 {
        return;
    }
    let Ok(ptr) = env.get_direct_buffer_address(&buffer) else {
        return;
    };
    let Ok(cap) = env.get_direct_buffer_capacity(&buffer) else {
        return;
    };
    let off = offset as usize;
    let len = length as usize;
    if off.saturating_add(len) > cap || len < 4 {
        return;
    }
    let dsp = unsafe { &mut *(handle as *mut LufsNormalizer) };
    let bytes = unsafe { std::slice::from_raw_parts_mut(ptr.add(off), len) };
    let float_count = len / 4;
    let mut scratch = Vec::with_capacity(float_count);
    for i in 0..float_count {
        let b = i * 4;
        scratch.push(f32::from_le_bytes([
            bytes[b],
            bytes[b + 1],
            bytes[b + 2],
            bytes[b + 3],
        ]));
    }
    dsp.process_f32(&mut scratch);
    for (i, sample) in scratch.iter().enumerate() {
        let out = sample.to_le_bytes();
        let b = i * 4;
        bytes[b] = out[0];
        bytes[b + 1] = out[1];
        bytes[b + 2] = out[2];
        bytes[b + 3] = out[3];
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
    let dsp = unsafe { &*(handle as *const LufsNormalizer) };
    dsp.measured_lufs()
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sine_stereo(sr: u32, seconds: f32, freq: f32, amp: f32) -> Vec<f32> {
        let frames = (sr as f32 * seconds) as usize;
        let mut out = Vec::with_capacity(frames * 2);
        for i in 0..frames {
            let s = (2.0 * std::f32::consts::PI * freq * (i as f32) / (sr as f32)).sin() * amp;
            out.push(s);
            out.push(s);
        }
        out
    }

    #[test]
    fn silence_is_gated_and_stays_zero() {
        let mut dsp = LufsNormalizer::new(48_000, 2, -14.0);
        let mut buf = vec![0.0_f32; 48_000 * 2];
        dsp.process_f32(&mut buf);
        assert!(buf.iter().all(|&s| s == 0.0));
        assert!((dsp.current_gain_db()).abs() < 0.05);
    }

    #[test]
    fn loud_signal_is_attenuated_toward_target_lufs() {
        let mut dsp = LufsNormalizer::new(48_000, 2, -14.0);
        let mut buf = sine_stereo(48_000, 4.0, 1000.0, 0.85);
        dsp.process_f32(&mut buf);
        assert!(dsp.measured_lufs() > -10.0);
        assert!(dsp.current_gain_db() < -3.0);
        assert!(buf.iter().all(|s| s.abs() <= LIMITER_CEILING + 1e-4));
    }

    #[test]
    fn quiet_signal_is_boosted_within_headroom() {
        let mut dsp = LufsNormalizer::new(48_000, 2, -14.0);
        let mut buf = sine_stereo(48_000, 4.0, 1000.0, 0.04);
        dsp.process_f32(&mut buf);
        assert!(dsp.measured_lufs() < -20.0);
        assert!(dsp.current_gain_db() > 2.0);
        assert!(dsp.current_gain_db() <= MAX_BOOST_DB + 0.1);
    }

    #[test]
    fn limiter_prevents_clipping_on_pcm16() {
        let mut dsp = LufsNormalizer::new(48_000, 2, -14.0);
        let mut bytes = Vec::with_capacity(48_000 * 4);
        for i in 0..48_000 {
            let s = if i % 2 == 0 { 32767_i16 } else { -32767_i16 };
            let b = s.to_le_bytes();
            bytes.extend_from_slice(&b);
            bytes.extend_from_slice(&b);
        }
        dsp.process_pcm16_bytes(&mut bytes);
        let max_abs = bytes
            .chunks_exact(2)
            .map(|c| i16::from_le_bytes([c[0], c[1]]).unsigned_abs())
            .max()
            .unwrap_or(0);
        assert!(max_abs <= 30_000);
    }
}
