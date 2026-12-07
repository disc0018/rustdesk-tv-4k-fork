//! Minimal safety policy for the opt-in Android Surface experiment.
pub fn fallback_fps(maximum: usize) -> usize { maximum.min(5) }

pub fn pending_fps(current: Option<usize>, maximum: usize) -> Option<usize> {
    let safe = fallback_fps(maximum);
    (current != Some(safe)).then_some(safe)
}

pub fn user_cap_update(current: Option<usize>, maximum: usize) -> Option<usize> {
    (current != Some(maximum)).then_some(maximum)
}

pub fn keep_fast_during_switch(registered: bool, ever_presented: bool) -> bool {
    registered && ever_presented
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn startup_is_limited_and_active_surface_uses_the_user_cap() {
        assert_eq!(fallback_fps(30), 5);
        assert_eq!(fallback_fps(3), 3);
        assert_eq!(pending_fps(None, 40), Some(5));
        assert_eq!(pending_fps(Some(40), 40), Some(5));
        assert_eq!(pending_fps(Some(5), 40), None);
        assert_eq!(pending_fps(None, 3), Some(3));
        assert_eq!(user_cap_update(Some(5), 40), Some(40));
        assert_eq!(user_cap_update(Some(40), 15), Some(15));
        assert_eq!(user_cap_update(Some(40), 40), None);
        assert_eq!(user_cap_update(None, 40), Some(40));
        assert!(!keep_fast_during_switch(true, false)); // cold start
        assert!(keep_fast_during_switch(true, true)); // presented or switching
        assert!(!keep_fast_during_switch(false, true)); // failed / unregistered
    }
}
