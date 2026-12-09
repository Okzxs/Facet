use std::collections::HashSet;

const ARTIST_MATCH: f64 = 3.0;
const ARTIST_IN_TITLE: f64 = 2.0;
const ARTIST_MISMATCH: f64 = 1.0;
const TITLE_MATCH: f64 = 3.0;
const DURATION_CLOSE: f64 = 2.0;
const DURATION_NEAR: f64 = 1.0;
const DURATION_FAR: f64 = -3.0;
const VERSION_PENALTY: f64 = 5.0;
const LIVE_PENALTY: f64 = 4.0;
const SPEED_PENALTY: f64 = 4.0;
const MAX_MARKER_PENALTY: f64 = 8.0;
const GOOD_MARKER_BONUS: f64 = 1.0;
const ISRC_MATCH: f64 = 4.0;
const MAX_DURATION_DELTA_SECONDS: f64 = 7.0;
const MAX_DURATION_DELTA_MS: i64 = 7_000;

const BAD_MARKERS: [&str; 16] = [
    "cover",
    "кавер",
    "remix",
    "ремикс",
    "slowed",
    "speed up",
    "sped up",
    "nightcore",
    "karaoke",
    "караоке",
    "instrumental",
    "минус",
    "live",
    "reaction",
    "tutorial",
    "8d",
];

const GOOD_MARKERS: [&str; 3] = ["official", "topic", "audio"];

pub fn jaro_winkler(left: &str, right: &str) -> f64 {
    if left == right {
        return 1.0;
    }
    let a: Vec<char> = left.chars().collect();
    let b: Vec<char> = right.chars().collect();
    if a.is_empty() || b.is_empty() {
        return 0.0;
    }
    let max_dist = (a.len().max(b.len()) / 2).saturating_sub(1);
    let mut a_matched = vec![false; a.len()];
    let mut b_matched = vec![false; b.len()];
    let mut matches = 0usize;

    for (i, &ca) in a.iter().enumerate() {
        let start = i.saturating_sub(max_dist);
        let end = (i + max_dist + 1).min(b.len());
        for j in start..end {
            if !b_matched[j] && ca == b[j] {
                a_matched[i] = true;
                b_matched[j] = true;
                matches += 1;
                break;
            }
        }
    }
    if matches == 0 {
        return 0.0;
    }

    let mut transpositions = 0usize;
    let mut k = 0usize;
    for i in 0..a.len() {
        if !a_matched[i] {
            continue;
        }
        while !b_matched[k] {
            k += 1;
        }
        if a[i] != b[k] {
            transpositions += 1;
        }
        k += 1;
    }

    let m = matches as f64;
    let jaro = (m / a.len() as f64 + m / b.len() as f64 + (m - (transpositions as f64) / 2.0) / m)
        / 3.0;
    let prefix = a
        .iter()
        .zip(b.iter())
        .take(4)
        .take_while(|(ca, cb)| ca == cb)
        .count() as f64;
    (jaro + prefix * 0.1 * (1.0 - jaro)).clamp(0.0, 1.0)
}

pub fn normalize_text(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len());
    let mut prev_space = true;
    for ch in raw.chars() {
        for lower in ch.to_lowercase() {
            if lower.is_alphanumeric() {
                out.push(lower);
                prev_space = false;
            } else if !prev_space {
                out.push(' ');
                prev_space = true;
            }
        }
    }
    while out.ends_with(' ') {
        out.pop();
    }
    out
}

fn title_similarity(a: &str, b: &str) -> f64 {
    if a.is_empty() || b.is_empty() {
        return 0.0;
    }
    let left: HashSet<&str> = a.split(' ').filter(|s| !s.is_empty()).collect();
    let right: HashSet<&str> = b.split(' ').filter(|s| !s.is_empty()).collect();
    if left.is_empty() || right.is_empty() {
        return 0.0;
    }
    let matched = left.iter().filter(|tok| right.contains(*tok)).count();
    let token_ratio = matched as f64 / left.len() as f64;
    if token_ratio > 0.0 {
        token_ratio
    } else {
        let jw = jaro_winkler(a, b);
        if jw >= 0.88 {
            jw * 0.85
        } else {
            0.0
        }
    }
}

pub fn duration_fits(original_ms: i64, candidate_ms: i64) -> bool {
    if original_ms <= 0 || candidate_ms <= 0 {
        return true;
    }
    (original_ms - candidate_ms).abs() <= MAX_DURATION_DELTA_MS
}

pub fn score_track(
    original_title_raw: &str,
    original_artist_raw: &str,
    original_duration_ms: i64,
    original_isrc: &str,
    candidate_title_raw: &str,
    candidate_artist_raw: &str,
    candidate_duration_ms: i64,
    censorship_delta: f64,
) -> f64 {
    if !duration_fits(original_duration_ms, candidate_duration_ms) {
        return 0.0;
    }
    let original_title = normalize_text(original_title_raw);
    let candidate_title = normalize_text(candidate_title_raw);
    let original_artist = normalize_text(original_artist_raw);
    let candidate_artist = normalize_text(candidate_artist_raw);

    let mut score = 0.0;

    if !original_artist.is_empty() {
        if candidate_artist.contains(&original_artist)
            || original_artist.contains(&candidate_artist)
        {
            score += ARTIST_MATCH;
        } else if candidate_title.contains(&original_artist) {
            score += ARTIST_IN_TITLE;
        } else {
            score -= ARTIST_MISMATCH;
        }
    }

    score += TITLE_MATCH * title_similarity(&original_title, &candidate_title);

    if original_duration_ms > 0 && candidate_duration_ms > 0 {
        let delta_sec = (original_duration_ms - candidate_duration_ms).abs() as f64 / 1000.0;
        if delta_sec <= 2.0 {
            score += DURATION_CLOSE;
        } else if delta_sec <= MAX_DURATION_DELTA_SECONDS {
            score += DURATION_NEAR;
        } else {
            score += DURATION_FAR;
        }
    }

    let original_haystack = format!("{original_title} {original_artist}");
    let candidate_haystack = format!("{candidate_title} {candidate_artist}");
    let mut marker_penalty = 0.0;
    for marker in BAD_MARKERS {
        if candidate_haystack.contains(marker) && !original_haystack.contains(marker) {
            marker_penalty += match marker {
                "live" => LIVE_PENALTY,
                "cover" | "remix" | "nightcore" | "karaoke" => VERSION_PENALTY,
                _ => SPEED_PENALTY,
            };
        }
    }
    score -= marker_penalty.min(MAX_MARKER_PENALTY);

    if GOOD_MARKERS
        .iter()
        .any(|marker| candidate_haystack.contains(marker))
    {
        score += GOOD_MARKER_BONUS;
    }

    score += censorship_delta;

    let isrc_trimmed = original_isrc.trim();
    if !isrc_trimmed.is_empty()
        && candidate_title_raw
            .to_lowercase()
            .contains(&isrc_trimmed.to_lowercase())
    {
        score += ISRC_MATCH;
    }

    score
}
