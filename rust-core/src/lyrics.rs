use std::collections::HashMap;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Syllable {
    pub start_ms: i64,
    pub end_ms: i64,
    pub start_char: usize,
    pub end_char: usize,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Word {
    pub start_ms: i64,
    pub end_ms: i64,
    pub text: String,
    pub syllables: Vec<Syllable>,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Line {
    pub time_ms: i64,
    pub text: String,
    pub words: Vec<Word>,
    pub sung_until_ms: Option<i64>,
    pub background: Option<Box<Line>>,
    pub align_end: bool,
}

struct TimedRun<'a> {
    start_ms: i64,
    end_ms: i64,
    raw: &'a str,
}

fn parse_u64_digits(bytes: &[u8]) -> Option<i64> {
    if bytes.is_empty() {
        return None;
    }
    let mut acc = 0i64;
    for &b in bytes {
        if !b.is_ascii_digit() {
            return None;
        }
        acc = acc.checked_mul(10)?.checked_add((b - b'0') as i64)?;
    }
    Some(acc)
}

fn parse_bracket_stamp(s: &str, open: u8, close: u8) -> Option<(i64, usize)> {
    let bytes = s.as_bytes();
    if bytes.first().copied() != Some(open) {
        return None;
    }
    let close_idx = bytes.iter().position(|&b| b == close)?;
    let inner = &bytes[1..close_idx];
    let colon = inner.iter().position(|&b| b == b':')?;
    if colon == 0 || colon > 3 {
        return None;
    }
    let mins = parse_u64_digits(&inner[..colon])?;
    let rest = &inner[colon + 1..];
    let sep = rest.iter().position(|&b| b == b'.' || b == b':');
    let (sec_bytes, frac_bytes) = match sep {
        Some(idx) => (&rest[..idx], Some(&rest[idx + 1..])),
        None => (rest, None),
    };
    if sec_bytes.is_empty() || sec_bytes.len() > 2 {
        return None;
    }
    let secs = parse_u64_digits(sec_bytes)?;
    let frac_ms = match frac_bytes {
        Some(fb) if !fb.is_empty() && fb.len() <= 3 => {
            let v = parse_u64_digits(fb)?;
            match fb.len() {
                1 => v * 100,
                2 => v * 10,
                _ => v,
            }
        }
        None => 0,
        _ => return None,
    };
    Some((mins * 60_000 + secs * 1_000 + frac_ms, close_idx + 1))
}

fn parse_offset_tag(line: &str) -> Option<i64> {
    let b = line.as_bytes();
    if b.len() < 9 || b[0] != b'[' {
        return None;
    }
    let end = b.iter().position(|&c| c == b']')?;
    let head = &line[1..end];
    let colon = head.find(':')?;
    if !head[..colon].eq_ignore_ascii_case("offset") {
        return None;
    }
    head[colon + 1..].trim().parse::<i64>().ok()
}

fn strip_inline_word_tags(s: &str, out: &mut String) {
    out.clear();
    let mut i = 0;
    let bytes = s.as_bytes();
    while i < bytes.len() {
        if bytes[i] == b'<' {
            if let Some((_, consumed)) = parse_bracket_stamp(&s[i..], b'<', b'>') {
                i += consumed;
                continue;
            }
        }
        let ch = s[i..].chars().next().unwrap();
        out.push(ch);
        i += ch.len_utf8();
    }
}

pub fn parse_lrc(lrc: &str) -> Vec<Line> {
    let mut offset = 0i64;
    let mut timed: Vec<(i64, String)> = Vec::new();
    let mut times_buf: Vec<i64> = Vec::with_capacity(4);
    let mut scratch = String::new();

    for raw_line in lrc.lines() {
        let line = raw_line.trim();
        if line.is_empty() {
            continue;
        }
        if let Some(off) = parse_offset_tag(line) {
            offset = off;
            continue;
        }
        times_buf.clear();
        let mut pos = 0;
        while pos < line.len() {
            if let Some((ms, consumed)) = parse_bracket_stamp(&line[pos..], b'[', b']') {
                times_buf.push(ms);
                pos += consumed;
            } else {
                break;
            }
        }
        if times_buf.is_empty() {
            continue;
        }
        strip_inline_word_tags(&line[pos..], &mut scratch);
        let content = scratch.trim();
        for &t in &times_buf {
            timed.push(((t - offset).max(0), content.to_string()));
        }
    }

    if timed.is_empty() {
        return Vec::new();
    }
    timed.sort_by_key(|item| item.0);

    let last_idx = timed.len() - 1;
    let mut cleaned: Vec<Line> = Vec::with_capacity(timed.len());
    for (i, (time_ms, text)) in timed.into_iter().enumerate() {
        if text.is_empty()
            && (cleaned.is_empty() || cleaned.last().unwrap().text.is_empty() || i == last_idx)
        {
            continue;
        }
        cleaned.push(Line {
            time_ms,
            text,
            words: Vec::new(),
            sung_until_ms: None,
            background: None,
            align_end: false,
        });
    }
    cleaned
}

pub fn decode_entities(text: &str) -> String {
    if !text.contains('&') {
        return text.to_string();
    }
    let mut out = String::with_capacity(text.len());
    let mut i = 0;
    let bytes = text.as_bytes();
    while i < bytes.len() {
        if bytes[i] == b'&' {
            if let Some(semi_rel) = bytes[i + 1..].iter().position(|&b| b == b';') {
                let entity = &text[i + 1..i + 1 + semi_rel];
                let decoded = match entity {
                    "apos" => Some('\''),
                    "quot" => Some('"'),
                    "nbsp" => Some(' '),
                    "lt" => Some('<'),
                    "gt" => Some('>'),
                    "amp" => Some('&'),
                    _ if entity.starts_with("#x") || entity.starts_with("#X") => {
                        u32::from_str_radix(&entity[2..], 16)
                            .ok()
                            .and_then(char::from_u32)
                    }
                    _ if entity.starts_with('#') => {
                        entity[1..].parse::<u32>().ok().and_then(char::from_u32)
                    }
                    _ => None,
                };
                if let Some(ch) = decoded {
                    out.push(ch);
                    i += semi_rel + 2;
                    continue;
                }
            }
        }
        let ch = text[i..].chars().next().unwrap();
        out.push(ch);
        i += ch.len_utf8();
    }
    out
}

fn is_unspaced_script(c: char) -> bool {
    matches!(
        c as u32,
        0x3400..=0x9FFF | 0x3040..=0x30FF | 0x3000..=0x303F | 0xFF00..=0xFFEF | 0x0E00..=0x0E7F
    )
}

fn normalize_syllables(parts: &[Syllable], utf16_len: usize) -> Vec<Syllable> {
    let mut usable: Vec<Syllable> = parts
        .iter()
        .filter(|p| p.end_char > p.start_char && p.start_char < utf16_len)
        .cloned()
        .collect();
    usable.sort_by_key(|p| p.start_char);
    if usable.len() < 2 {
        return Vec::new();
    }
    let n = usable.len();
    let mut out = Vec::with_capacity(n);
    for i in 0..n {
        let p = &usable[i];
        let start_char = if i == 0 { 0 } else { p.start_char };
        let end_char = if i + 1 < n {
            usable[i + 1].start_char
        } else {
            utf16_len
        };
        out.push(Syllable {
            start_ms: p.start_ms,
            end_ms: p.start_ms.max(p.end_ms),
            start_char,
            end_char,
        });
    }
    out
}

fn words_from_runs(runs: &[TimedRun<'_>]) -> Vec<Word> {
    let glue = runs.iter().any(|r| r.raw.chars().any(char::is_whitespace));
    let mut words: Vec<Word> = Vec::new();
    let mut current = String::new();
    let mut current_utf16_len = 0usize;
    let mut parts: Vec<Syllable> = Vec::new();
    let mut start = 0i64;
    let mut end = 0i64;

    let flush = |words: &mut Vec<Word>,
                 current: &mut String,
                 current_utf16_len: &mut usize,
                 parts: &mut Vec<Syllable>,
                 start: i64,
                 end: i64| {
        if !current.is_empty() {
            let text = std::mem::take(current);
            let syllables = normalize_syllables(parts, *current_utf16_len);
            words.push(Word {
                start_ms: start,
                end_ms: start.max(end),
                text,
                syllables,
            });
            *current_utf16_len = 0;
            parts.clear();
        }
    };

    for run in runs {
        let content = run.raw.trim();
        if content.is_empty() {
            flush(&mut words, &mut current, &mut current_utf16_len, &mut parts, start, end);
            continue;
        }
        let first_raw_ws = run.raw.chars().next().map(char::is_whitespace).unwrap_or(false);
        let last_cur_unspaced = current.chars().last().map(is_unspaced_script).unwrap_or(false);
        let first_content_unspaced = content.chars().next().map(is_unspaced_script).unwrap_or(false);
        let joins = glue && !current.is_empty() && !first_raw_ws && !last_cur_unspaced && !first_content_unspaced;
        if !joins {
            flush(&mut words, &mut current, &mut current_utf16_len, &mut parts, start, end);
        }
        if current.is_empty() {
            start = run.start_ms;
            end = run.start_ms;
        }
        let from = current_utf16_len;
        current.push_str(content);
        current_utf16_len += content.encode_utf16().count();
        let run_end = run.start_ms.max(run.end_ms);
        parts.push(Syllable {
            start_ms: run.start_ms,
            end_ms: run_end,
            start_char: from,
            end_char: current_utf16_len,
        });
        end = end.max(run_end);
        let last_raw_ws = run.raw.chars().last().map(char::is_whitespace).unwrap_or(false);
        if !glue || last_raw_ws {
            flush(&mut words, &mut current, &mut current_utf16_len, &mut parts, start, end);
        }
    }
    flush(&mut words, &mut current, &mut current_utf16_len, &mut parts, start, end);
    words
}

pub fn parse_elrc(lrc: &str) -> Vec<Line> {
    struct ElrcRow {
        time_ms: i64,
        stamps: Vec<(i64, String)>,
        plain: String,
    }

    let mut rows: Vec<ElrcRow> = Vec::new();
    for raw_line in lrc.lines() {
        let line = raw_line.trim();
        let Some((time_ms, consumed)) = parse_bracket_stamp(line, b'[', b']') else {
            continue;
        };
        let body = &line[consumed..];
        let mut stamps: Vec<(i64, String)> = Vec::new();
        let mut i = 0;
        let bytes = body.as_bytes();
        while i < bytes.len() {
            if bytes[i] == b'<' {
                if let Some((w_ms, w_len)) = parse_bracket_stamp(&body[i..], b'<', b'>') {
                    let text_start = i + w_len;
                    let text_end = bytes[text_start..]
                        .iter()
                        .position(|&b| b == b'<')
                        .map(|rel| text_start + rel)
                        .unwrap_or(bytes.len());
                    stamps.push((w_ms, decode_entities(&body[text_start..text_end])));
                    i = text_end;
                    continue;
                }
            }
            i += 1;
        }
        rows.push(ElrcRow {
            time_ms,
            stamps,
            plain: body.trim().to_string(),
        });
    }

    if !rows.iter().any(|r| !r.stamps.is_empty()) {
        return Vec::new();
    }
    rows.sort_by_key(|r| r.time_ms);

    let mut out = Vec::with_capacity(rows.len());
    for idx in 0..rows.len() {
        let row = &rows[idx];
        if row.stamps.is_empty() {
            let text = decode_entities(&row.plain);
            if !text.is_empty() {
                out.push(Line {
                    time_ms: row.time_ms,
                    text,
                    words: Vec::new(),
                    sung_until_ms: None,
                    background: None,
                    align_end: false,
                });
            }
            continue;
        }
        let line_end = rows
            .get(idx + 1)
            .map(|r| r.time_ms)
            .unwrap_or_else(|| row.stamps.last().unwrap().0 + 800);
        let mut runs: Vec<TimedRun<'_>> = Vec::with_capacity(row.stamps.len());
        for (i, (w_start, w_text)) in row.stamps.iter().enumerate() {
            let w_end = row.stamps.get(i + 1).map(|s| s.0).unwrap_or(line_end);
            runs.push(TimedRun {
                start_ms: *w_start,
                end_ms: w_end,
                raw: w_text.as_str(),
            });
        }
        let words = words_from_runs(&runs);
        if words.is_empty() {
            continue;
        }
        let joined = words
            .iter()
            .map(|w| w.text.as_str())
            .collect::<Vec<_>>()
            .join(" ");
        let start_ms = row.time_ms.min(words[0].start_ms);
        out.push(Line {
            time_ms: start_ms,
            text: joined,
            words,
            sung_until_ms: None,
            background: None,
            align_end: false,
        });
    }
    out
}

pub fn parse_ttml_time(value: &str) -> Option<i64> {
    let raw = value.trim();
    if raw.is_empty() {
        return None;
    }
    if let Some(ms_part) = raw.strip_suffix("ms") {
        return ms_part.parse::<f64>().ok().map(|v| v as i64);
    }
    let stripped = raw.strip_suffix('s').unwrap_or(raw);
    let mut parts = stripped.split(':');
    let p0 = parts.next()?.parse::<f64>().ok()?;
    let seconds = match (parts.next(), parts.next(), parts.next()) {
        (None, None, None) => p0,
        (Some(s1), None, None) => p0 * 60.0 + s1.parse::<f64>().ok()?,
        (Some(s1), Some(s2), None) => p0 * 3600.0 + s1.parse::<f64>().ok()? * 60.0 + s2.parse::<f64>().ok()?,
        _ => return None,
    };
    Some((seconds * 1000.0) as i64)
}

enum TtmlPiece {
    Text(String),
    Timed { text: String, start: i64, end: i64 },
}

fn find_attr<'a>(attrs: &'a str, target: &str) -> Option<&'a str> {
    let local = target.rsplit_once(':').map(|(_, r)| r).unwrap_or(target);
    let bytes = attrs.as_bytes();
    let mut i = 0;
    while i < bytes.len() {
        while i < bytes.len() && bytes[i].is_ascii_whitespace() {
            i += 1;
        }
        let name_start = i;
        while i < bytes.len() && !bytes[i].is_ascii_whitespace() && bytes[i] != b'=' && bytes[i] != b'/' {
            i += 1;
        }
        let name = &attrs[name_start..i];
        while i < bytes.len() && bytes[i].is_ascii_whitespace() {
            i += 1;
        }
        if i >= bytes.len() || bytes[i] != b'=' {
            i += 1;
            continue;
        }
        i += 1;
        while i < bytes.len() && bytes[i].is_ascii_whitespace() {
            i += 1;
        }
        if i >= bytes.len() {
            break;
        }
        let quote = bytes[i];
        if quote != b'"' && quote != b'\'' {
            continue;
        }
        i += 1;
        let val_start = i;
        while i < bytes.len() && bytes[i] != quote {
            i += 1;
        }
        let val = &attrs[val_start..i];
        if i < bytes.len() {
            i += 1;
        }
        if name == target || name == local || name.ends_with(&format!(":{local}")) {
            return Some(val);
        }
    }
    None
}

fn merge_ttml_pieces(pieces: &[TtmlPiece]) -> Vec<Word> {
    let mut words = Vec::new();
    let mut current = String::new();
    let mut current_utf16 = 0usize;
    let mut syllables: Vec<Syllable> = Vec::new();
    let mut start = 0i64;
    let mut end = 0i64;
    let mut timed = false;

    let flush = |words: &mut Vec<Word>,
                 current: &mut String,
                 current_utf16: &mut usize,
                 syllables: &mut Vec<Syllable>,
                 start: i64,
                 end: i64,
                 timed: &mut bool| {
        let trimmed = current.trim().to_string();
        current.clear();
        *current_utf16 = 0;
        if !trimmed.is_empty() && *timed {
            let trimmed_utf16 = trimmed.encode_utf16().count();
            let norm = normalize_syllables(syllables, trimmed_utf16);
            words.push(Word {
                start_ms: start,
                end_ms: start.max(end),
                text: trimmed,
                syllables: norm,
            });
        }
        syllables.clear();
        *timed = false;
    };

    for piece in pieces {
        match piece {
            TtmlPiece::Text(t) => {
                if t.trim().is_empty() {
                    flush(&mut words, &mut current, &mut current_utf16, &mut syllables, start, end, &mut timed);
                } else if timed {
                    current.push_str(t);
                    current_utf16 += t.encode_utf16().count();
                }
            }
            TtmlPiece::Timed { text, start: ps, end: pe } => {
                if text.trim().is_empty() {
                    continue;
                }
                if text.chars().next().map(char::is_whitespace).unwrap_or(false) {
                    flush(&mut words, &mut current, &mut current_utf16, &mut syllables, start, end, &mut timed);
                }
                if current.is_empty() {
                    start = *ps;
                }
                let from = current_utf16;
                let trimmed = text.trim();
                current.push_str(trimmed);
                current_utf16 += trimmed.encode_utf16().count();
                syllables.push(Syllable {
                    start_ms: *ps,
                    end_ms: *pe,
                    start_char: from,
                    end_char: current_utf16,
                });
                end = *pe;
                timed = true;
                if text.chars().last().map(char::is_whitespace).unwrap_or(false) {
                    flush(&mut words, &mut current, &mut current_utf16, &mut syllables, start, end, &mut timed);
                }
            }
        }
    }
    flush(&mut words, &mut current, &mut current_utf16, &mut syllables, start, end, &mut timed);
    words
}

fn extract_tag_body<'a>(src: &'a str, tag_name: &str, open_end: usize) -> Option<(&'a str, usize)> {
    let mut depth = 1usize;
    let mut i = open_end;
    let bytes = src.as_bytes();
    while i < bytes.len() {
        let Some(lt_rel) = bytes[i..].iter().position(|&b| b == b'<') else {
            return None;
        };
        let lt = i + lt_rel;
        let next_byte = bytes.get(lt + 1).copied().unwrap_or(0);
        if !(next_byte.is_ascii_alphabetic() || next_byte == b'/' || next_byte == b'!' || next_byte == b'?') {
            i = lt + 1;
            continue;
        }
        if src[lt..].starts_with("<!--") {
            let end = src[lt + 4..].find("-->")? + lt + 7;
            i = end;
            continue;
        }
        let gt = bytes[lt..].iter().position(|&b| b == b'>')? + lt;
        let inner = src[lt + 1..gt].trim();
        let is_closing = inner.starts_with('/');
        let is_self_closing = inner.ends_with('/');
        let raw_name = inner
            .trim_start_matches('/')
            .split(|c: char| c.is_ascii_whitespace() || c == '/')
            .next()
            .unwrap_or("");
        let local = raw_name.rsplit_once(':').map(|(_, r)| r).unwrap_or(raw_name);
        if local == tag_name {
            if is_closing {
                depth -= 1;
                if depth == 0 {
                    return Some((&src[open_end..lt], gt + 1));
                }
            } else if !is_self_closing {
                depth += 1;
            }
        }
        i = gt + 1;
    }
    None
}

fn strip_tags_text(xml: &str) -> String {
    let mut out = String::new();
    let mut i = 0;
    let bytes = xml.as_bytes();
    while i < bytes.len() {
        if bytes[i] == b'<' {
            if let Some(gt) = bytes[i..].iter().position(|&b| b == b'>') {
                i += gt + 1;
                continue;
            }
            out.push_str(&decode_entities(&xml[i..]));
            break;
        }
        let next_lt = bytes[i..].iter().position(|&b| b == b'<').unwrap_or(bytes.len() - i);
        out.push_str(&decode_entities(&xml[i..i + next_lt]));
        i += next_lt;
    }
    out
}

fn collect_ttml_nodes(xml: &str, out: &mut Vec<TtmlPiece>, backing: &mut Vec<TtmlPiece>, in_bg: bool) {
    let mut i = 0;
    let bytes = xml.as_bytes();
    while i < bytes.len() {
        let Some(lt_rel) = bytes[i..].iter().position(|&b| b == b'<') else {
            let txt = decode_entities(&xml[i..]);
            if !txt.is_empty() {
                if in_bg {
                    backing.push(TtmlPiece::Text(txt));
                } else {
                    out.push(TtmlPiece::Text(txt));
                }
            }
            break;
        };
        if lt_rel > 0 {
            let txt = decode_entities(&xml[i..i + lt_rel]);
            if !txt.is_empty() {
                if in_bg {
                    backing.push(TtmlPiece::Text(txt));
                } else {
                    out.push(TtmlPiece::Text(txt));
                }
            }
        }
        let lt = i + lt_rel;
        if xml[lt..].starts_with("<!--") {
            if let Some(end_rel) = xml[lt + 4..].find("-->") {
                i = lt + 4 + end_rel + 3;
                continue;
            }
            break;
        }
        let Some(gt_rel) = bytes[lt..].iter().position(|&b| b == b'>') else {
            break;
        };
        let gt = lt + gt_rel;
        let inner = xml[lt + 1..gt].trim();
        if inner.starts_with('/') || inner.starts_with('?') || inner.starts_with('!') {
            i = gt + 1;
            continue;
        }
        let self_closing = inner.ends_with('/');
        let clean = inner.trim_end_matches('/').trim();
        let (raw_name, attrs) = match clean.find(|c: char| c.is_ascii_whitespace()) {
            Some(pos) => (&clean[..pos], &clean[pos..]),
            None => (clean, ""),
        };
        let local = raw_name.rsplit_once(':').map(|(_, r)| r).unwrap_or(raw_name);
        if self_closing {
            i = gt + 1;
            continue;
        }
        let Some((body, next_i)) = extract_tag_body(xml, local, gt + 1) else {
            i = gt + 1;
            continue;
        };
        i = next_i;
        let role = find_attr(attrs, "ttm:role").unwrap_or("");
        if role == "x-translation" || role == "x-roman" {
            continue;
        }
        let target_bg = in_bg || role == "x-bg";
        let begin = find_attr(attrs, "begin").and_then(parse_ttml_time);
        let end = find_attr(attrs, "end").and_then(parse_ttml_time);
        let has_timed_child = body.contains("begin=");
        if let (Some(b), Some(e)) = (begin, end) {
            if !has_timed_child {
                let text = strip_tags_text(body);
                let piece = TtmlPiece::Timed { text, start: b, end: e };
                if target_bg {
                    backing.push(piece);
                } else {
                    out.push(piece);
                }
                continue;
            }
        }
        collect_ttml_nodes(body, out, backing, target_bg);
    }
}

pub fn parse_ttml(ttml: &str) -> Vec<Line> {
    let mut agent_types: HashMap<String, String> = HashMap::new();
    let mut i = 0;
    let bytes = ttml.as_bytes();
    while i < bytes.len() {
        let Some(lt_rel) = bytes[i..].iter().position(|&b| b == b'<') else {
            break;
        };
        let lt = i + lt_rel;
        let Some(gt_rel) = bytes[lt..].iter().position(|&b| b == b'>') else {
            break;
        };
        let gt = lt + gt_rel;
        let inner = ttml[lt + 1..gt].trim().trim_end_matches('/').trim();
        let (raw_name, attrs) = match inner.find(|c: char| c.is_ascii_whitespace()) {
            Some(pos) => (&inner[..pos], &inner[pos..]),
            None => (inner, ""),
        };
        let local = raw_name.rsplit_once(':').map(|(_, r)| r).unwrap_or(raw_name);
        if local == "agent" {
            if let (Some(id), Some(kind)) = (find_attr(attrs, "xml:id"), find_attr(attrs, "type")) {
                if !id.is_empty() && !kind.is_empty() {
                    agent_types.insert(id.to_string(), kind.to_string());
                }
            }
        }
        i = gt + 1;
    }

    let mut sung: Vec<(Line, Option<String>)> = Vec::new();
    i = 0;
    while i < bytes.len() {
        let Some(lt_rel) = bytes[i..].iter().position(|&b| b == b'<') else {
            break;
        };
        let lt = i + lt_rel;
        if ttml[lt..].starts_with("<!--") {
            if let Some(end_rel) = ttml[lt + 4..].find("-->") {
                i = lt + 4 + end_rel + 3;
                continue;
            }
            break;
        }
        let Some(gt_rel) = bytes[lt..].iter().position(|&b| b == b'>') else {
            break;
        };
        let gt = lt + gt_rel;
        let inner = ttml[lt + 1..gt].trim();
        if inner.starts_with('/') || inner.starts_with('?') || inner.starts_with('!') || inner.ends_with('/') {
            i = gt + 1;
            continue;
        }
        let (raw_name, attrs) = match inner.find(|c: char| c.is_ascii_whitespace()) {
            Some(pos) => (&inner[..pos], &inner[pos..]),
            None => (inner, ""),
        };
        let local = raw_name.rsplit_once(':').map(|(_, r)| r).unwrap_or(raw_name);
        if local != "p" {
            i = gt + 1;
            continue;
        }
        let Some((body, next_i)) = extract_tag_body(ttml, "p", gt + 1) else {
            i = gt + 1;
            continue;
        };
        i = next_i;

        let mut pieces = Vec::new();
        let mut backing_pieces = Vec::new();
        collect_ttml_nodes(body, &mut pieces, &mut backing_pieces, false);
        let words = merge_ttml_pieces(&pieces);
        let bg_words = merge_ttml_pieces(&backing_pieces);
        let background = if !bg_words.is_empty() {
            let bg_text = bg_words
                .iter()
                .map(|w| w.text.as_str())
                .collect::<Vec<_>>()
                .join(" ");
            Some(Box::new(Line {
                time_ms: bg_words[0].start_ms,
                text: bg_text,
                words: bg_words,
                sung_until_ms: None,
                background: None,
                align_end: false,
            }))
        } else {
            None
        };

        let p_begin = find_attr(attrs, "begin").and_then(parse_ttml_time);
        let p_end = find_attr(attrs, "end").and_then(parse_ttml_time);
        let agent = find_attr(attrs, "ttm:agent")
            .filter(|a| !a.is_empty())
            .map(|a| a.to_string());

        let line = if words.is_empty() {
            let text = strip_tags_text(body).trim().to_string();
            let Some(begin) = p_begin else { continue };
            if text.is_empty() {
                continue;
            }
            Line {
                time_ms: begin,
                text,
                words: Vec::new(),
                sung_until_ms: p_end.filter(|&e| e > begin),
                background,
                align_end: false,
            }
        } else {
            let begin = p_begin.unwrap_or(words[0].start_ms);
            let joined = words
                .iter()
                .map(|w| w.text.as_str())
                .collect::<Vec<_>>()
                .join(" ");
            Line {
                time_ms: begin.min(words[0].start_ms),
                text: joined,
                words,
                sung_until_ms: p_end.filter(|&e| e > begin),
                background,
                align_end: false,
            }
        };
        sung.push((line, agent));
    }

    sung.sort_by_key(|(line, _)| line.time_ms);

    let mut left = true;
    let mut last_voice: Option<String> = None;
    let mut rightward = 0usize;
    let mut placed = 0usize;
    let mut sides: Vec<bool> = Vec::with_capacity(sung.len());

    for (_, singer) in &sung {
        let Some(s) = singer else {
            sides.push(false);
            continue;
        };
        let kind = agent_types
            .get(s)
            .map(String::as_str)
            .unwrap_or(match s.as_str() {
                "v1000" => "group",
                "v2000" => "other",
                _ => "person",
            });
        placed += 1;
        if kind == "group" {
            sides.push(false);
            continue;
        }
        match &last_voice {
            None => left = kind != "other",
            Some(prev) if prev != s => left = !left,
            _ => {}
        }
        last_voice = Some(s.clone());
        if !left {
            rightward += 1;
        }
        sides.push(!left);
    }

    let flip = placed > 0 && (rightward as f32 / placed as f32) >= 0.85;
    sung.into_iter()
        .enumerate()
        .map(|(idx, (mut line, _))| {
            line.align_end = if flip { !sides[idx] } else { sides[idx] };
            line
        })
        .collect()
}

pub fn synthesize_words(
    text: &str,
    line_start_ms: i64,
    sung_until_ms: i64,
    next_line_start_ms: i64,
) -> Vec<Word> {
    let tokens: Vec<&str> = text.split_whitespace().collect();
    if tokens.is_empty() {
        return Vec::new();
    }
    let start_ms = line_start_ms.max(0);
    let char_len = text.encode_utf16().count() as i64;
    let natural_duration = (char_len * 105).clamp(1_400, 6_500);
    let raw_span = if sung_until_ms > start_ms + 250 {
        sung_until_ms - start_ms
    } else if next_line_start_ms > start_ms + 250 {
        let gap = ((next_line_start_ms - start_ms) as f64 * 0.92) as i64;
        gap.min(natural_duration.max(3_200))
    } else {
        natural_duration
    }
    .max(450);

    let weights: Vec<f32> = tokens
        .iter()
        .map(|tok| tok.encode_utf16().count() as f32 + 1.4)
        .collect();
    let total_weight = weights.iter().sum::<f32>().max(1.0);
    let mut cursor = start_ms as f32;
    let last_idx = tokens.len() - 1;
    let mut words = Vec::with_capacity(tokens.len());

    for (idx, token) in tokens.iter().enumerate() {
        let share = (raw_span as f32) * (weights[idx] / total_weight);
        let word_start = cursor as i64;
        let word_end = if idx == last_idx {
            start_ms + raw_span
        } else {
            ((cursor + share) as i64).max(word_start + 40)
        };
        cursor += share;
        words.push(Word {
            start_ms: word_start,
            end_ms: word_end,
            text: (*token).to_string(),
            syllables: Vec::new(),
        });
    }
    words
}

fn push_json_str(out: &mut String, s: &str) {
    out.push('"');
    for ch in s.chars() {
        match ch {
            '"' => out.push_str("\\\""),
            '\\' => out.push_str("\\\\"),
            '\n' => out.push_str("\\n"),
            '\r' => out.push_str("\\r"),
            '\t' => out.push_str("\\t"),
            c if (c as u32) < 0x20 => {
                use std::fmt::Write;
                let _ = write!(out, "\\u{:04x}", c as u32);
            }
            c => out.push(c),
        }
    }
    out.push('"');
}

fn write_word_json(out: &mut String, w: &Word) {
    use std::fmt::Write;
    let _ = write!(out, "{{\"startMs\":{},\"endMs\":{},\"text\":", w.start_ms, w.end_ms);
    push_json_str(out, &w.text);
    if !w.syllables.is_empty() {
        out.push_str(",\"syllables\":[");
        for (i, s) in w.syllables.iter().enumerate() {
            if i > 0 {
                out.push(',');
            }
            let _ = write!(
                out,
                "{{\"startMs\":{},\"endMs\":{},\"startChar\":{},\"endChar\":{}}}",
                s.start_ms, s.end_ms, s.start_char, s.end_char
            );
        }
        out.push(']');
    }
    out.push('}');
}

fn write_line_json(out: &mut String, line: &Line) {
    use std::fmt::Write;
    let _ = write!(out, "{{\"timeMs\":{},\"text\":", line.time_ms);
    push_json_str(out, &line.text);
    if !line.words.is_empty() {
        out.push_str(",\"words\":[");
        for (i, w) in line.words.iter().enumerate() {
            if i > 0 {
                out.push(',');
            }
            write_word_json(out, w);
        }
        out.push(']');
    }
    if let Some(until) = line.sung_until_ms {
        let _ = write!(out, ",\"sungUntilMs\":{}", until);
    }
    if let Some(bg) = &line.background {
        out.push_str(",\"background\":");
        write_line_json(out, bg);
    }
    if line.align_end {
        out.push_str(",\"alignment\":\"End\"");
    }
    out.push('}');
}

pub fn lines_to_json(lines: &[Line]) -> String {
    let mut out = String::with_capacity(lines.len() * 64 + 2);
    out.push('[');
    for (i, line) in lines.iter().enumerate() {
        if i > 0 {
            out.push(',');
        }
        write_line_json(&mut out, line);
    }
    out.push(']');
    out
}

pub fn words_to_json(words: &[Word]) -> String {
    let mut out = String::with_capacity(words.len() * 40 + 2);
    out.push('[');
    for (i, w) in words.iter().enumerate() {
        if i > 0 {
            out.push(',');
        }
        write_word_json(&mut out, w);
    }
    out.push(']');
    out
}
