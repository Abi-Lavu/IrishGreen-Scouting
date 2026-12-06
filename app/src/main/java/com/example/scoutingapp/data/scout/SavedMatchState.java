package com.example.scoutingapp.data.scout;

import java.util.Map;

/**
 * Fully serializable snapshot of an in-progress scouting session.
 * Persisted to SharedPreferences (as JSON) so it survives process death.
 *
 * exitEpochMs = System.currentTimeMillis() at the moment of last save.
 * On resume the timer fast-forwards by (now - exitEpochMs) / 1000 seconds.
 * elapsedSec counts from the start of the clock the stage belongs to (AUTO or TELEOP).
 */
public class SavedMatchState {
    /** Drafts saved before the split AUTO/TELEOP clocks (step 6) have no version and are discarded. */
    public static final int CURRENT_FORMAT = 2;
    public int formatVersion;

    public String competition;
    public int matchId;
    /** Team enum name, e.g. "GREEN". Drafts without it (old REBUILT format) are discarded. */
    public String teamName;
    public String positionLabel;
    public String scouterName;

    // Timer
    public int elapsedSec;
    public long exitEpochMs;
    public boolean clockWasRunning;

    // Stage - stored as simple class name
    public String stageName;

    // AUTO results from the end-of-AUTO overlay (Booleans null = not answered yet)
    public int autoFuelScored;
    public int autoFuelMissed;
    public Boolean autoLeave;
    public Boolean autoExtraFuel;
    public Boolean autoMalfunction;
    public long autoOverStartEpochMs;

    // Time accumulators
    public Map<String, Long> timeTotals;
    public Map<String, Integer> timeCounts;

    // data map - serialized as strings to avoid dynamic-type serialization issues
    public Map<String, String> dataFields;
    public Map<String, String> dataTypes; // "bool" | "int" | "double" | "string" | "null"

    public SavedMatchState() {
        // no-arg constructor for Gson-style deserialization
    }

    public SavedMatchState(String competition, int matchId, String teamName, String positionLabel,
                            String scouterName, int elapsedSec, long exitEpochMs, boolean clockWasRunning,
                            String stageName,
                            Map<String, Long> timeTotals, Map<String, Integer> timeCounts,
                            Map<String, String> dataFields, Map<String, String> dataTypes) {
        this.competition = competition;
        this.matchId = matchId;
        this.teamName = teamName;
        this.positionLabel = positionLabel;
        this.scouterName = scouterName;
        this.elapsedSec = elapsedSec;
        this.exitEpochMs = exitEpochMs;
        this.clockWasRunning = clockWasRunning;
        this.stageName = stageName;
        this.formatVersion = CURRENT_FORMAT;
        this.timeTotals = timeTotals;
        this.timeCounts = timeCounts;
        this.dataFields = dataFields;
        this.dataTypes = dataTypes;
    }

    /** Approximate field-timer seconds left, for the home screen's resume dialog. */
    public int remainingSec() {
        if ("Auto".equals(stageName)) return Math.max(0, 20 - elapsedSec);
        if ("AutoOver".equals(stageName) || "Summary".equals(stageName) || "Start".equals(stageName)) return 0;
        return Math.max(0, 140 - elapsedSec);
    }
}
