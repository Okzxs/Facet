use std::f64::consts::PI;

pub const MAX_CHANNELS: usize = 8;
pub const EQ_BAND_COUNT: usize = 7;
pub const EQ_FREQS_HZ: [f64; EQ_BAND_COUNT] = [
    60.0, 150.0, 400.0, 1000.0, 2400.0, 6000.0, 12000.0,
];
pub const DEFAULT_TARGET_LUFS: f32 = -14.0;
const GATE_LUFS: f32 = -70.0;
const MAX_BOOST_DB: f32 = 6.0;
const MAX_ATTEN_DB: f32 = -14.0;
const LIMITER_KNEE: f32 = 0.78;
const LIMITER_CEILING: f32 = 0.89125;

#[derive(Clone, Copy)]
pub struct Biquad {
    b0: f64,
    b1: f64,
    b2: f64,
    a1: f64,
    a2: f64,
    z1: f64,
    z2: f64,
}

impl Biquad {
    pub fn identity() -> Self {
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

    pub fn k_weighting_high_shelf(sample_rate: f64) -> Self {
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

    pub fn k_weighting_high_pass(sample_rate: f64) -> Self {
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

    pub fn set_peaking_eq(&mut self, sample_rate: f64, freq_hz: f64, q: f64, gain_db: f64) {
        if gain_db.abs() < 0.05 || freq_hz >= sample_rate * 0.48 {
            self.b0 = 1.0;
            self.b1 = 0.0;
            self.b2 = 0.0;
            self.a1 = 0.0;
            self.a2 = 0.0;
            return;
        }
        let a = 10.0_f64.powf(gain_db / 40.0);
        let w0 = 2.0 * PI * freq_hz / sample_rate;
        let cos_w0 = w0.cos();
        let alpha = w0.sin() / (2.0 * q);
        let a0 = 1.0 + alpha / a;
        self.b0 = (1.0 + alpha * a) / a0;
        self.b1 = (-2.0 * cos_w0) / a0;
        self.b2 = (1.0 - alpha * a) / a0;
        self.a1 = (-2.0 * cos_w0) / a0;
        self.a2 = (1.0 - alpha / a) / a0;
    }

    pub fn set_low_shelf(&mut self, sample_rate: f64, freq_hz: f64, gain_db: f64) {
        if gain_db.abs() < 0.05 || freq_hz >= sample_rate * 0.48 {
            self.b0 = 1.0;
            self.b1 = 0.0;
            self.b2 = 0.0;
            self.a1 = 0.0;
            self.a2 = 0.0;
            return;
        }
        let a = 10.0_f64.powf(gain_db / 40.0);
        let w0 = 2.0 * PI * freq_hz / sample_rate;
        let cos_w0 = w0.cos();
        let alpha = w0.sin() / 2.0 * 2.0_f64.sqrt();
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;
        let a0 = (a + 1.0) + (a - 1.0) * cos_w0 + two_sqrt_a_alpha;
        self.b0 = (a * ((a + 1.0) - (a - 1.0) * cos_w0 + two_sqrt_a_alpha)) / a0;
        self.b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cos_w0)) / a0;
        self.b2 = (a * ((a + 1.0) - (a - 1.0) * cos_w0 - two_sqrt_a_alpha)) / a0;
        self.a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cos_w0)) / a0;
        self.a2 = ((a + 1.0) + (a - 1.0) * cos_w0 - two_sqrt_a_alpha) / a0;
    }

    pub fn set_high_shelf(&mut self, sample_rate: f64, freq_hz: f64, gain_db: f64) {
        if gain_db.abs() < 0.05 || freq_hz >= sample_rate * 0.48 {
            self.b0 = 1.0;
            self.b1 = 0.0;
            self.b2 = 0.0;
            self.a1 = 0.0;
            self.a2 = 0.0;
            return;
        }
        let a = 10.0_f64.powf(gain_db / 40.0);
        let w0 = 2.0 * PI * freq_hz / sample_rate;
        let cos_w0 = w0.cos();
        let alpha = w0.sin() / 2.0 * 2.0_f64.sqrt();
        let two_sqrt_a_alpha = 2.0 * a.sqrt() * alpha;
        let a0 = (a + 1.0) - (a - 1.0) * cos_w0 + two_sqrt_a_alpha;
        self.b0 = (a * ((a + 1.0) + (a - 1.0) * cos_w0 + two_sqrt_a_alpha)) / a0;
        self.b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cos_w0)) / a0;
        self.b2 = (a * ((a + 1.0) + (a - 1.0) * cos_w0 - two_sqrt_a_alpha)) / a0;
        self.a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cos_w0)) / a0;
        self.a2 = ((a + 1.0) - (a - 1.0) * cos_w0 - two_sqrt_a_alpha) / a0;
    }

    #[inline]
    pub fn process(&mut self, input: f64) -> f64 {
        let out = self.b0 * input + self.z1;
        self.z1 = self.b1 * input - self.a1 * out + self.z2;
        self.z2 = self.b2 * input - self.a2 * out;
        out
    }

    pub fn reset(&mut self) {
        self.z1 = 0.0;
        self.z2 = 0.0;
    }
}

pub fn equal_power_gains(progress: f32) -> (f32, f32) {
    let p = progress.clamp(0.0, 1.0);
    let angle = p * (std::f32::consts::PI * 0.5);
    let out_raw = angle.cos().clamp(0.0, 1.0);
    let in_raw = angle.sin().clamp(0.0, 1.0);
    let sum = (out_raw + in_raw).max(1.0);
    let headroom = 1.0 / sum.sqrt();
    (
        (out_raw * headroom).clamp(0.0, 1.0),
        (in_raw * headroom).clamp(0.0, 1.0),
    )
}

pub struct FacetAudioEngine {
    sample_rate: u32,
    channels: usize,
    target_lufs: f32,
    lufs_enabled: bool,
    eq_enabled: bool,
    eq_bands_db: [f32; EQ_BAND_COUNT],
    eq_filters: [[Biquad; EQ_BAND_COUNT]; MAX_CHANNELS],
    shelf: [Biquad; MAX_CHANNELS],
    highpass: [Biquad; MAX_CHANNELS],
    mean_square_ema: f64,
    ema_alpha: f64,
    current_gain: f32,
    target_gain: f32,
    attack_coeff: f32,
    release_coeff: f32,
    measured_lufs: f32,
    crossfade_gain: f32,
    crossfade_target: f32,
    crossfade_step: f32,
}

impl FacetAudioEngine {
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
        let sr_f = sr as f64;
        let ema_alpha = 1.0 - (-1.0 / (0.40 * sr_f)).exp();
        let attack_coeff = (1.0 - (-1.0 / (0.045 * sr_f)).exp()) as f32;
        let release_coeff = (1.0 - (-1.0 / (0.65 * sr_f)).exp()) as f32;
        Self {
            sample_rate: sr,
            channels: ch,
            target_lufs: target_lufs.clamp(-24.0, -6.0),
            lufs_enabled: true,
            eq_enabled: false,
            eq_bands_db: [0.0; EQ_BAND_COUNT],
            eq_filters: [[Biquad::identity(); EQ_BAND_COUNT]; MAX_CHANNELS],
            shelf,
            highpass,
            mean_square_ema: 0.0,
            ema_alpha,
            current_gain: 1.0,
            target_gain: 1.0,
            attack_coeff,
            release_coeff,
            measured_lufs: target_lufs,
            crossfade_gain: 1.0,
            crossfade_target: 1.0,
            crossfade_step: 0.0,
        }
    }

    pub fn reconfigure(&mut self, sample_rate: u32, channels: usize) {
        let sr = sample_rate.clamp(8_000, 384_000);
        let ch = channels.clamp(1, MAX_CHANNELS);
        self.sample_rate = sr;
        self.channels = ch;
        let s = Biquad::k_weighting_high_shelf(sr as f64);
        let h = Biquad::k_weighting_high_pass(sr as f64);
        for i in 0..MAX_CHANNELS {
            self.shelf[i] = s;
            self.highpass[i] = h;
            for b in 0..EQ_BAND_COUNT {
                self.eq_filters[i][b].reset();
            }
        }
        let sr_f = sr as f64;
        self.ema_alpha = 1.0 - (-1.0 / (0.40 * sr_f)).exp();
        self.attack_coeff = (1.0 - (-1.0 / (0.045 * sr_f)).exp()) as f32;
        self.release_coeff = (1.0 - (-1.0 / (0.65 * sr_f)).exp()) as f32;
        self.rebuild_eq_coeffs();
        self.reset();
    }

    pub fn reset_filters(&mut self) {
        for i in 0..MAX_CHANNELS {
            self.shelf[i].reset();
            self.highpass[i].reset();
            for b in 0..EQ_BAND_COUNT {
                self.eq_filters[i][b].reset();
            }
        }
    }

    pub fn reset(&mut self) {
        self.reset_filters();
        self.mean_square_ema = 0.0;
        self.current_gain = 1.0;
        self.target_gain = 1.0;
        self.measured_lufs = self.target_lufs;
    }

    pub fn set_enabled(&mut self, enabled: bool) {
        if self.lufs_enabled != enabled {
            self.lufs_enabled = enabled;
            if !enabled {
                self.target_gain = 1.0;
                self.current_gain = 1.0;
            }
        }
    }

    pub fn set_equalizer(&mut self, enabled: bool, bands_db: &[f32]) {
        let was_enabled = self.eq_enabled;
        self.eq_enabled = enabled;
        for i in 0..EQ_BAND_COUNT {
            let db = bands_db.get(i).copied().unwrap_or(0.0).clamp(-12.0, 12.0);
            self.eq_bands_db[i] = db;
        }
        if !was_enabled && enabled {
            for ch in 0..MAX_CHANNELS {
                for b in 0..EQ_BAND_COUNT {
                    self.eq_filters[ch][b].reset();
                }
            }
        }
        self.rebuild_eq_coeffs();
    }

    pub fn set_crossfade_gain(&mut self, target_gain: f32, ramp_ms: f32) {
        let clamped = target_gain.clamp(0.0, 1.0);
        self.crossfade_target = clamped;
        if ramp_ms <= 0.5 {
            self.crossfade_gain = clamped;
            self.crossfade_step = 0.0;
        } else {
            let samples = ((self.sample_rate as f32) * (ramp_ms / 1000.0)).max(1.0);
            self.crossfade_step = (clamped - self.crossfade_gain) / samples;
        }
    }

    pub fn measured_lufs(&self) -> f32 {
        self.measured_lufs
    }

    fn rebuild_eq_coeffs(&mut self) {
        let sr = self.sample_rate as f64;
        for band in 0..EQ_BAND_COUNT {
            let db = if self.eq_enabled {
                self.eq_bands_db[band] as f64
            } else {
                0.0
            };
            let freq = EQ_FREQS_HZ[band];
            for ch in 0..MAX_CHANNELS {
                match band {
                    0 => self.eq_filters[ch][band].set_low_shelf(sr, freq, db),
                    6 => self.eq_filters[ch][band].set_high_shelf(sr, freq, db),
                    _ => self.eq_filters[ch][band].set_peaking_eq(sr, freq, 1.15, db),
                }
            }
        }
    }

    #[inline]
    fn needs_processing(&self) -> bool {
        self.lufs_enabled
            || self.eq_enabled
            || (self.crossfade_gain - 1.0).abs() > 1e-4
            || (self.crossfade_target - 1.0).abs() > 1e-4
    }

    #[inline]
    fn step_crossfade(&mut self) -> f32 {
        if self.crossfade_step != 0.0 {
            let next = self.crossfade_gain + self.crossfade_step;
            let reached = (self.crossfade_step > 0.0 && next >= self.crossfade_target)
                || (self.crossfade_step < 0.0 && next <= self.crossfade_target);
            if reached {
                self.crossfade_gain = self.crossfade_target;
                self.crossfade_step = 0.0;
            } else {
                self.crossfade_gain = next;
            }
        }
        self.crossfade_gain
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
    fn update_lufs_gain(&mut self, frame_energy: f64) -> f32 {
        if !self.lufs_enabled {
            return 1.0;
        }
        self.mean_square_ema += self.ema_alpha * (frame_energy - self.mean_square_ema);
        if self.mean_square_ema > 1e-10 {
            let lufs = (-0.691 + 10.0 * self.mean_square_ema.log10()) as f32;
            self.measured_lufs = lufs;
            if lufs > GATE_LUFS {
                let delta_db = (self.target_lufs - lufs).clamp(MAX_ATTEN_DB, MAX_BOOST_DB);
                self.target_gain = 10.0_f32.powf(delta_db / 20.0);
            }
        }
        let coeff = if self.target_gain < self.current_gain {
            self.attack_coeff
        } else {
            self.release_coeff
        };
        self.current_gain += coeff * (self.target_gain - self.current_gain);
        self.current_gain
    }

    pub fn process_f32_interleaved(&mut self, samples: &mut [f32]) {
        if !self.needs_processing() || samples.is_empty() {
            return;
        }
        let ch = self.channels;
        let frames = samples.len() / ch;
        let apply_limiter = self.lufs_enabled || self.eq_enabled;

        for frame in 0..frames {
            let base = frame * ch;
            let mut frame_energy = 0.0_f64;

            for c in 0..ch {
                let mut x = samples[base + c] as f64;
                if self.eq_enabled {
                    for band in 0..EQ_BAND_COUNT {
                        x = self.eq_filters[c][band].process(x);
                        if !x.is_finite() {
                            x = 0.0;
                            self.eq_filters[c][band].reset();
                        }
                    }
                    samples[base + c] = x as f32;
                }
                if self.lufs_enabled {
                    let s1 = self.shelf[c].process(x);
                    let s2 = self.highpass[c].process(s1);
                    if s2.is_finite() {
                        let weight = if c >= 3 && ch >= 5 { 1.41 } else { 1.0 };
                        frame_energy += weight * s2 * s2;
                    }
                }
            }

            let lufs_gain = self.update_lufs_gain(frame_energy);
            let xfade_gain = self.step_crossfade();
            let total_gain = lufs_gain * xfade_gain;

            for c in 0..ch {
                let scaled = samples[base + c] * total_gain;
                samples[base + c] = if apply_limiter {
                    Self::soft_limit(scaled)
                } else {
                    scaled.clamp(-1.0, 1.0)
                };
            }
        }
    }

    pub fn process_i16_bytes(&mut self, bytes: &mut [u8]) {
        if !self.needs_processing() || bytes.len() < 2 {
            return;
        }
        let ch = self.channels;
        let frame_bytes = ch * 2;
        let frames = bytes.len() / frame_bytes;
        let inv_scale = 1.0_f32 / 32768.0_f32;
        let apply_limiter = self.lufs_enabled || self.eq_enabled;
        let mut frame_buf = [0.0_f32; MAX_CHANNELS];

        for frame in 0..frames {
            let base = frame * frame_bytes;
            let mut frame_energy = 0.0_f64;

            for c in 0..ch {
                let idx = base + c * 2;
                let raw = i16::from_le_bytes([bytes[idx], bytes[idx + 1]]);
                let mut x = (raw as f32 * inv_scale) as f64;
                if self.eq_enabled {
                    for band in 0..EQ_BAND_COUNT {
                        x = self.eq_filters[c][band].process(x);
                        if !x.is_finite() {
                            x = 0.0;
                            self.eq_filters[c][band].reset();
                        }
                    }
                }
                frame_buf[c] = x as f32;
                if self.lufs_enabled {
                    let s1 = self.shelf[c].process(x);
                    let s2 = self.highpass[c].process(s1);
                    if s2.is_finite() {
                        let weight = if c >= 3 && ch >= 5 { 1.41 } else { 1.0 };
                        frame_energy += weight * s2 * s2;
                    }
                }
            }

            let lufs_gain = self.update_lufs_gain(frame_energy);
            let xfade_gain = self.step_crossfade();
            let total_gain = lufs_gain * xfade_gain;

            for c in 0..ch {
                let scaled = frame_buf[c] * total_gain;
                let out = if apply_limiter {
                    Self::soft_limit(scaled)
                } else {
                    scaled.clamp(-1.0, 1.0)
                };
                let quantized = (out * 32767.0_f32).round().clamp(-32768.0, 32767.0) as i16;
                let le = quantized.to_le_bytes();
                let idx = base + c * 2;
                bytes[idx] = le[0];
                bytes[idx + 1] = le[1];
            }
        }
    }
}
