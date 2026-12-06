package com.example.scoutingapp.ui.scout;

import com.example.scoutingapp.data.config.Team;

import java.util.HashMap;
import java.util.Map;

/**
 * Java equivalent of the Kotlin `data class ScoutUiState`. Kotlin used an immutable data
 * class mutated via `.copy()` and observed through Compose's `mutableStateOf`. Here it's a
 * plain mutable POJO: the ViewModel mutates fields directly and pushes the same reference
 * back through LiveData to trigger observers. Simpler than reimplementing structural copy().
 */
public class ScoutUiState {
    public String competition = "";
    public int matchId = 0;
    public Team team = null;
    public String scouterName = "";
    public String positionLabel = "";
    public Alliance deviceAlliance = Alliance.RED;
    public ScoutStage stage = ScoutStage.Start;
    /** Summary-screen answers, still a loose map until step 8 rebuilds the summary. */
    public Map<String, Object> data = new HashMap<>();
    public boolean isClockRunning = false;
    /** Seconds since the current clock (AUTO or TELEOP, depending on stage) started. */
    public int elapsedSec = 0;

    // Start screen. Both stay null until the scout picks them.
    /** FUEL preloaded in the robot, 0-10. */
    public Integer preloadCount = null;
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

    public boolean canSubmit() {
        boolean wonMatchFilled = data.get("won_match") instanceof Boolean;
        String autoFuel = data.get("alliance_auto_fuel_score") instanceof String ? (String) data.get("alliance_auto_fuel_score") : "";
        String teleopFuel = data.get("alliance_teleop_fuel_score") instanceof String ? (String) data.get("alliance_teleop_fuel_score") : "";
        // Fuel % defaults to 0 and the slider must be dragged at least once, so a submitted 0
        // is always a deliberate observation rather than an untouched default masquerading as one.
        boolean fuelPercentTouched = Boolean.TRUE.equals(data.get("fuel_percent_touched"));
        return wonMatchFilled && !autoFuel.trim().isEmpty() && !teleopFuel.trim().isEmpty()
                && fuelPercentTouched;
    }

    /** Shallow copy - used when the ViewModel needs to hand out a fresh snapshot. */
    public ScoutUiState copy() {
        ScoutUiState s = new ScoutUiState();
        s.competition = competition;
        s.matchId = matchId;
        s.team = team;
        s.scouterName = scouterName;
        s.positionLabel = positionLabel;
        s.deviceAlliance = deviceAlliance;
        s.stage = stage;
        s.data = new HashMap<>(data);
        s.isClockRunning = isClockRunning;
        s.elapsedSec = elapsedSec;
        s.autoFuelScored = autoFuelScored;
        s.autoFuelMissed = autoFuelMissed;
        s.autoLeave = autoLeave;
        s.autoExtraFuel = autoExtraFuel;
        s.autoMalfunction = autoMalfunction;
        s.autoOverStartEpochMs = autoOverStartEpochMs;
        s.preloadCount = preloadCount;
        s.onField = onField;
        s.teleopFuelScored = teleopFuelScored;
        s.teleopFuelMissed = teleopFuelMissed;
        s.defenseTotalMs = defenseTotalMs;
        s.defenseStartTeleopMs = defenseStartTeleopMs;
        s.disabled = disabled;
        s.isSubmitting = isSubmitting;
        s.submitSuccess = submitSuccess;
        s.submitError = submitError;
        return s;
    }
}
