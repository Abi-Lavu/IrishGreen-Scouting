package com.example.scoutingapp.ui.scout;

/**
 * Stages of one scouted match. AUTO and TELEOP each have their own countdown clock
 * (see MatchClock); the clock is stopped on Start, AutoOver and Summary.
 */
public enum ScoutStage {
    Start,       // preload + on-field, then Play starts the AUTO clock
    Auto,        // AUTO clock 0:20 -> 0:00
    AutoOver,    // end-of-AUTO overlay; clock stopped until the scout taps Continue
    Transition,  // TELEOP clock 2:20 -> 2:10
    Shift1,      // 2:10 -> 1:45
    Shift2,      // 1:45 -> 1:20
    Shift3,      // 1:20 -> 0:55
    Shift4,      // 0:55 -> 0:30
    Endgame,     // 0:30 -> 0:00
    TeleopOver,  // 3 s after 0:00 where late FUEL still counts, then Proceed to Summary
    Summary      // end of match
}
