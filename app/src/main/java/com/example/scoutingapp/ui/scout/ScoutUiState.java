package com.example.scoutingapp.ui.scout;

import com.example.scoutingapp.data.config.Team;

/**
 * Java equivalent of the Kotlin `data class ScoutUiState`. Kotlin used an immutable data
 * class mutated via `.copy()` and observed through Compose's `mutableStateOf`. Here it's a
 * plain mutable POJO: the ViewModel mutates fields directly and pushes the same reference
 * back through LiveData to trigger observers. Simpler than reimplementing structural copy().
 */
public class ScoutUiState {
    /** Unique id for this scouted match, made when the match starts. It becomes the
     *  database row's primary key, so a retried upload can never add a second row. */
    public String recordId = "";
    public int matchId = 0;
    public Team team = null;
    public String scouterName = "";
    public String positionLabel = "";
    public Alliance deviceAlliance = Alliance.RED;
    public ScoutStage stage = ScoutStage.Start;
    public boolean isClockRunning = false;
    /** Seconds since the current clock (AUTO or TELEOP, depending on stage) started. */
    public int elapsedSec = 0;

    // Start screen. Both stay null until the scout picks them.
    /** Robot started with FUEL preloaded (Yes/No, as in the current app). */
    public Boolean preload = null;
    public Boolean onField = null;

    // AUTO results (end-of-AUTO overlay). Booleans stay null until the scout answers.
    public int autoFuelScored = 0;
    public int autoFuelMissed = 0;
    public Boolean autoLeave = null;
    public Boolean autoExtraFuel = null;
    public Boolean autoMalfunction = null;
    /** Wall-clock time the end-of-AUTO overlay opened (0 = not yet), for its 3 s countdown. */
    public long autoOverStartEpochMs = 0L;

    // TELEOP. Counters never go below 0; endgame FUEL is counted in the same counters.
    public int teleopFuelScored = 0;
    public int teleopFuelMissed = 0;
    /** Completed defense time, in ms of TELEOP clock. */
    public long defenseTotalMs = 0L;
    /** TELEOP clock time (ms) when the current defense stretch started; -1 = not defending. */
    public long defenseStartTeleopMs = -1L;
    /** "Robot disabled" toggle: saved as yes/no. */
    public boolean disabled = false;

    // Summary. Everything stays null/empty until the scout answers (nothing is pre-filled,
    // except Defense effectiveness = N/A when the defense timer was never used).
    public Boolean park = null;
    public Boolean connectionAttempted = null;
    /** Only asked when connectionAttempted is true; a "No" attempt means it did not succeed. */
    public Boolean connectionSucceeded = null;
    public Boolean bump = null;
    public Boolean trench = null;
    /** 1-5. */
    public Integer driverSkill = null;
    /** 1-5, or {@link #DEFENSE_NA} when no defense was played. */
    public Integer defenseRating = null;
    /** 1-5. */
    public Integer driveTeamBehavior = null;
    /** Alliance FUEL points as typed (digits only); "" = not filled in. */
    public String allianceAutoFuel = "";
    public String allianceTeleopFuel = "";
    public MatchResult matchResult = null;

    public boolean isSubmitting = false;
    public boolean submitSuccess = false;
    public String submitError = null;

    /** Team name shown in screen headers, e.g. "Green". */
    public String teamLabel() {
        return team != null ? team.label : "";
    }

    public boolean isDefending() {
        return defenseStartTeleopMs >= 0;
    }

    /** Seconds left on the field timer for the current stage. */
    public int getRemainingSec() {
        return MatchClock.remainingSec(stage, elapsedSec);
    }

    /** All three end-of-AUTO questions answered. */
    public boolean autoQuestionsAnswered() {
        return autoLeave != null && autoExtraFuel != null && autoMalfunction != null;
    }

    /** Defense effectiveness value meaning N/A (no defense played). */
    public static final int DEFENSE_NA = 0;

    /** False only when the scout confirmed the robot was not on the field (a no-show). */
    public boolean robotPlayed() {
        return !Boolean.FALSE.equals(onField);
    }

    /** Connection succeeded as saved: always No when no connection was attempted. */
    public Boolean effectiveConnectionSucceeded() {
        if (Boolean.FALSE.equals(connectionAttempted)) return Boolean.FALSE;
        return connectionSucceeded;
    }

    public boolean allianceFuelFilled() {
        return !allianceAutoFuel.trim().isEmpty() && !allianceTeleopFuel.trim().isEmpty();
    }

    /** Every summary field answered. A no-show only needs the alliance FUEL score and result. */
    public boolean canSubmit() {
        boolean allianceDone = allianceFuelFilled() && matchResult != null;
        if (!robotPlayed()) return allianceDone;
        return allianceDone
                && autoLeave != null
                && park != null && connectionAttempted != null && effectiveConnectionSucceeded() != null
                && bump != null && trench != null
                && driverSkill != null && defenseRating != null && driveTeamBehavior != null;
    }

    /** Shallow copy - used when the ViewModel needs to hand out a fresh snapshot. */
    public ScoutUiState copy() {
        ScoutUiState s = new ScoutUiState();
        s.recordId = recordId;
        s.matchId = matchId;
        s.team = team;
        s.scouterName = scouterName;
        s.positionLabel = positionLabel;
        s.deviceAlliance = deviceAlliance;
        s.stage = stage;
        s.isClockRunning = isClockRunning;
        s.elapsedSec = elapsedSec;
        s.autoFuelScored = autoFuelScored;
        s.autoFuelMissed = autoFuelMissed;
        s.autoLeave = autoLeave;
        s.autoExtraFuel = autoExtraFuel;
        s.autoMalfunction = autoMalfunction;
        s.autoOverStartEpochMs = autoOverStartEpochMs;
        s.preload = preload;
        s.onField = onField;
        s.teleopFuelScored = teleopFuelScored;
        s.teleopFuelMissed = teleopFuelMissed;
        s.defenseTotalMs = defenseTotalMs;
        s.defenseStartTeleopMs = defenseStartTeleopMs;
        s.disabled = disabled;
        s.park = park;
        s.connectionAttempted = connectionAttempted;
        s.connectionSucceeded = connectionSucceeded;
        s.bump = bump;
        s.trench = trench;
        s.driverSkill = driverSkill;
        s.defenseRating = defenseRating;
        s.driveTeamBehavior = driveTeamBehavior;
        s.allianceAutoFuel = allianceAutoFuel;
        s.allianceTeleopFuel = allianceTeleopFuel;
        s.matchResult = matchResult;
        s.isSubmitting = isSubmitting;
        s.submitSuccess = submitSuccess;
        s.submitError = submitError;
        return s;
    }
}
