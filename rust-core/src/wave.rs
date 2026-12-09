pub const SLOT_CORE: i32 = 0;
pub const SLOT_EXPLORE: i32 = 1;
pub const SLOT_FAMILIAR: i32 = 2;

const RADIO_ARTIST_SHARE: f64 = 0.25;
const RADIO_ARTIST_WINDOW: usize = 4;
const ROLLING_TWENTY: usize = 20;
const FIRST_TRACK_AFFINITY_BONUS: f64 = 0.45;

pub struct WaveCandidateInput {
    pub artist_id: i32,
    pub seed_id: i32,
    pub genre_id: i32,
    pub track_id: i32,
    pub base_score: f64,
    pub exploration_score: f64,
    pub artist_affinity: f64,
    pub is_familiar: bool,
    pub is_exploration: bool,
    pub is_new_artist: bool,
    pub is_related: bool,
}

pub struct WaveSelectionConfig {
    pub target_size: usize,
    pub batch_number: i32,
    pub is_radio: bool,
    pub radio_artist_id: i32,
    pub artist_window: usize,
    pub artist_max_per_twenty: usize,
    pub seed_run_max: usize,
    pub mmr_lambda: f64,
}

fn max_similarity(
    cand: &WaveCandidateInput,
    selected: &[usize],
    items: &[WaveCandidateInput],
) -> f64 {
    let mut best = 0.0_f64;
    for &idx in selected {
        let other = &items[idx];
        let sim = if other.artist_id == cand.artist_id {
            1.0
        } else if cand.seed_id >= 0 && cand.seed_id == other.seed_id {
            0.5
        } else if cand.genre_id >= 0 && cand.genre_id == other.genre_id {
            0.3
        } else {
            0.0
        };
        if sim > best {
            best = sim;
        }
    }
    best
}

fn allowed_by_limits(
    cand: &WaveCandidateInput,
    selected: &[usize],
    items: &[WaveCandidateInput],
    recent_artists: &[i32],
    recent_seeds: &[i32],
    cfg: &WaveSelectionConfig,
    artist_limit: usize,
) -> bool {
    let artist = cand.artist_id;
    let batch_count = selected
        .iter()
        .filter(|&&idx| items[idx].artist_id == artist)
        .count();

    if cfg.is_radio && cfg.radio_artist_id >= 0 && cfg.radio_artist_id == artist {
        let radio_cap = ((cfg.target_size as f64) * RADIO_ARTIST_SHARE)
            .ceil()
            .max(1.0) as usize;
        if batch_count >= radio_cap {
            return false;
        }
        let win = RADIO_ARTIST_WINDOW.saturating_sub(1);
        if in_tail_artists(recent_artists, selected, items, win, artist) {
            return false;
        }
    } else {
        let rolling = count_tail_artists(
            recent_artists,
            selected,
            items,
            ROLLING_TWENTY.saturating_sub(1),
            artist,
        );
        if batch_count >= artist_limit || rolling >= cfg.artist_max_per_twenty {
            return false;
        }
        let win = cfg.artist_window.saturating_sub(1);
        if in_tail_artists(recent_artists, selected, items, win, artist) {
            return false;
        }
    }

    if cand.seed_id >= 0 && cfg.seed_run_max > 0 {
        let mut run = 0usize;
        for &idx in selected.iter().rev() {
            let sid = items[idx].seed_id;
            if sid < 0 {
                continue;
            }
            if sid == cand.seed_id {
                run += 1;
                if run >= cfg.seed_run_max {
                    return false;
                }
            } else {
                return true;
            }
        }
        let recent_start = recent_seeds
            .len()
            .saturating_sub(cfg.seed_run_max.saturating_sub(1));
        for &sid in recent_seeds[recent_start..].iter().rev() {
            if sid == cand.seed_id {
                run += 1;
                if run >= cfg.seed_run_max {
                    return false;
                }
            } else {
                break;
            }
        }
    }

    true
}

fn in_tail_artists(
    recent_artists: &[i32],
    selected: &[usize],
    items: &[WaveCandidateInput],
    limit: usize,
    target_artist: i32,
) -> bool {
    if limit == 0 {
        return false;
    }
    let mut checked = 0usize;
    for &idx in selected.iter().rev() {
        if checked >= limit {
            return false;
        }
        if items[idx].artist_id == target_artist {
            return true;
        }
        checked += 1;
    }
    for &artist in recent_artists.iter().rev() {
        if checked >= limit {
            return false;
        }
        if artist == target_artist {
            return true;
        }
        checked += 1;
    }
    false
}

fn count_tail_artists(
    recent_artists: &[i32],
    selected: &[usize],
    items: &[WaveCandidateInput],
    limit: usize,
    target_artist: i32,
) -> usize {
    if limit == 0 {
        return 0;
    }
    let mut checked = 0usize;
    let mut count = 0usize;
    for &idx in selected.iter().rev() {
        if checked >= limit {
            return count;
        }
        if items[idx].artist_id == target_artist {
            count += 1;
        }
        checked += 1;
    }
    for &artist in recent_artists.iter().rev() {
        if checked >= limit {
            return count;
        }
        if artist == target_artist {
            count += 1;
        }
        checked += 1;
    }
    count
}

fn pick_from_pool(
    pool: &[usize],
    used_tracks: &[bool],
    selected: &[usize],
    items: &[WaveCandidateInput],
    recent_artists: &[i32],
    recent_seeds: &[i32],
    cfg: &WaveSelectionConfig,
    exploration_slot: bool,
    first_of_session: bool,
) -> Option<usize> {
    let artist_limit = if cfg.target_size >= 20 {
        cfg.artist_max_per_twenty
    } else {
        1
    };
    let mut allowed: Vec<usize> = Vec::with_capacity(pool.len());
    for &idx in pool {
        if used_tracks[idx] {
            continue;
        }
        if allowed_by_limits(
            &items[idx],
            selected,
            items,
            recent_artists,
            recent_seeds,
            cfg,
            artist_limit,
        ) {
            allowed.push(idx);
        }
    }
    if allowed.is_empty() {
        return None;
    }

    if first_of_session {
        let related: Vec<usize> = allowed
            .iter()
            .copied()
            .filter(|&idx| items[idx].is_related)
            .collect();
        let confident: Vec<usize> = related
            .iter()
            .copied()
            .filter(|&idx| items[idx].artist_affinity > 0.0)
            .collect();
        let eligible = if !confident.is_empty() {
            &confident
        } else if !related.is_empty() {
            &related
        } else {
            &allowed
        };
        return eligible.iter().copied().max_by(|&a, &b| {
            let sa = items[a].base_score + items[a].artist_affinity * FIRST_TRACK_AFFINITY_BONUS;
            let sb = items[b].base_score + items[b].artist_affinity * FIRST_TRACK_AFFINITY_BONUS;
            sa.total_cmp(&sb)
        });
    }

    let lambda = cfg.mmr_lambda;
    let div_weight = 1.0 - lambda;
    allowed.iter().copied().max_by(|&a, &b| {
        let score_a = if exploration_slot {
            items[a].exploration_score
        } else {
            items[a].base_score
        };
        let score_b = if exploration_slot {
            items[b].exploration_score
        } else {
            items[b].base_score
        };
        let mmr_a = lambda * score_a - div_weight * max_similarity(&items[a], selected, items);
        let mmr_b = lambda * score_b - div_weight * max_similarity(&items[b], selected, items);
        mmr_a.total_cmp(&mmr_b)
    })
}

pub fn select_wave_mmr(
    items: &[WaveCandidateInput],
    slots: &[i32],
    recent_artists: &[i32],
    recent_seeds: &[i32],
    cfg: &WaveSelectionConfig,
) -> Vec<i32> {
    if items.is_empty() || slots.is_empty() || cfg.target_size == 0 {
        return Vec::new();
    }

    let mut familiar_pool = Vec::new();
    let mut core_pool = Vec::new();
    let mut primary_core_pool = Vec::new();
    let mut exploration_pool = Vec::new();

    for (idx, item) in items.iter().enumerate() {
        if item.is_familiar {
            familiar_pool.push(idx);
        } else {
            core_pool.push(idx);
            if item.is_exploration {
                exploration_pool.push(idx);
            } else {
                primary_core_pool.push(idx);
            }
        }
    }
    if exploration_pool.is_empty() {
        for &idx in &core_pool {
            if items[idx].is_new_artist {
                exploration_pool.push(idx);
            }
        }
    }
    if core_pool.is_empty() && familiar_pool.is_empty() {
        return Vec::new();
    }

    let mut used = vec![false; items.len()];
    let mut selected: Vec<usize> = Vec::with_capacity(slots.len());

    for (index, &slot) in slots.iter().enumerate() {
        let first = index == 0 && cfg.batch_number == 0;
        let pick = match slot {
            SLOT_CORE => pick_from_pool(
                &primary_core_pool,
                &used,
                &selected,
                items,
                recent_artists,
                recent_seeds,
                cfg,
                false,
                first,
            )
            .or_else(|| {
                pick_from_pool(
                    &core_pool,
                    &used,
                    &selected,
                    items,
                    recent_artists,
                    recent_seeds,
                    cfg,
                    false,
                    first,
                )
            }),
            SLOT_EXPLORE => pick_from_pool(
                &exploration_pool,
                &used,
                &selected,
                items,
                recent_artists,
                recent_seeds,
                cfg,
                true,
                first,
            )
            .or_else(|| {
                pick_from_pool(
                    &primary_core_pool,
                    &used,
                    &selected,
                    items,
                    recent_artists,
                    recent_seeds,
                    cfg,
                    false,
                    false,
                )
            })
            .or_else(|| {
                pick_from_pool(
                    &core_pool,
                    &used,
                    &selected,
                    items,
                    recent_artists,
                    recent_seeds,
                    cfg,
                    false,
                    false,
                )
            }),
            SLOT_FAMILIAR => pick_from_pool(
                &familiar_pool,
                &used,
                &selected,
                items,
                recent_artists,
                recent_seeds,
                cfg,
                false,
                first,
            )
            .or_else(|| {
                pick_from_pool(
                    &primary_core_pool,
                    &used,
                    &selected,
                    items,
                    recent_artists,
                    recent_seeds,
                    cfg,
                    false,
                    false,
                )
            })
            .or_else(|| {
                pick_from_pool(
                    &core_pool,
                    &used,
                    &selected,
                    items,
                    recent_artists,
                    recent_seeds,
                    cfg,
                    false,
                    false,
                )
            }),
            _ => None,
        };

        let Some(picked_idx) = pick else {
            break;
        };
        selected.push(picked_idx);
        let picked_track_id = items[picked_idx].track_id;
        for (i, item) in items.iter().enumerate() {
            if item.track_id == picked_track_id {
                used[i] = true;
            }
        }
    }

    selected.into_iter().map(|idx| idx as i32).collect()
}
