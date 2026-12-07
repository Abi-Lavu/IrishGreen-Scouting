package com.example.scoutingapp.data.scout;

/**
 * Fully serializable snapshot of an in-progress scouting session.
 * Persisted to SharedPreferences (as JSON) so it survives process death.
 *
 * exitEpochMs = System.currentTimeMillis() at the moment of last save.
 * On resume the timer fast-forwards by (now - exitEpochMs) / 1000 seconds.
 * elapsedSec counts from the start of the clock the stage belongs to (AUTO or TELEOP).
 */
public class SavedMatchState {
    /** Drafts from older formats (before the record id was added) are discarded. */
    public static final int CURRENT_FORMAT = 6;
    public int formatVersion;

    /** Upload row id (UUID), made when the match started. */
    public String recordId;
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

    // Start screen (null = not picked yet)
    public Boolean preload;
    public Boolean onField;

    // TELEOP
    public int teleopFuelScored;
    public int teleopFuelMissed;
    public long defenseTotalMs;
    public long defenseStartTeleopMs = -1L;
    public boolean disabled;

    // Summary (null / "" = not answered yet)
    public Boolean park;
    public Boolean connectionAttempted;
    public Boolean connectionSucceeded;
    public Boolean bump;
    public Boolean trench;
    public Integer driverSkill;
    /** 1-5, or 0 for N/A. */
    public Integer defenseRating;
    public Integer driveTeamBehavior;
    public String allianceAutoFuel;
    public String allianceTeleopFuel;
    /** MatchResult enum name, e.g. "WIN". */
    public String matchResult;

    public SavedMatchState() {
        // no-arg constructor for Gson-style deserialization
    }

    public SavedMatchState(String recordId, int matchId, String teamName, String positionLabel,
                            String scouterName, int elapsedSec, long exitEpochMs, boolean clockWasRunning,
                            String stageName) {
        this.recordId = recordId;
        this.matchId = matchId;
        this.teamName = teamName;
        this.positionLabel = positionLabel;
        this.scouterName = scouterName;
        this.elapsedSec = elapsedSec;
        this.exitEpochMs = exitEpochMs;
        this.clockWasRunning = clockWasRunning;
        this.stageName = stageName;
        this.formatVersion = CURRENT_FORMAT;
    }

    /** Approximate field-timer seconds left, for the home screen's resume dialog. */
    public int remainingSec() {
        if ("Auto".equals(stageName)) return Math.max(0, 20 - elapsedSec);
        if ("AutoOver".equals(stageName) || "Summary".equals(stageName) || "Start".equals(stageName)) return 0;
        return Math.max(0, 140 - elapsedSec);
    }
}
