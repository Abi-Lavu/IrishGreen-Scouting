package com.example.scoutingapp.ui.scout;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Upload row for one scouted robot. Step 9 settles the final column names and schema version.
 *
 * A null field is sent as JSON null. When the robot was not on the field (a no-show), every
 * robot-performance field is null so it can't drag a team's averages down with fake zeros;
 * only the alliance FUEL score and match result are filled in.
 */
public class ScoutDataPayload {
    public int matchNumber;
    /** Team enum name, e.g. "GREEN". Step 9 settles the final database column. */
    public String team;
    public String scoutingPosition;
    public String scouterName;
    public boolean onField;

    // Robot performance (all null for a no-show)
    /** FUEL preloaded, 0-10. */
    public Integer preload;
    public Integer autoFuelScored;
    public Integer autoFuelMissed;
    public Boolean autoLeave;
    public Boolean autoExtraFuel;
    public Boolean autoMalfunction;
    /** TELEOP counts include endgame FUEL. */
    public Integer teleopFuelScored;
    public Integer teleopFuelMissed;
    public Integer defenseSeconds;
    public Boolean disabled;
    public Boolean park;
    public Boolean connectionAttempted;
    public Boolean connectionSucceeded;
    public Boolean bump;
    public Boolean trench;
    public Integer driverSkill;
    /** 1-5; null when N/A (no defense played). */
    public Integer defenseEffectiveness;
    public Integer driveTeamBehavior;

    // Alliance (filled in for every record)
    public Integer allianceAutoFuelScore;
    public Integer allianceTeleopFuelScore;
    /** "WIN", "LOSS" or "TIE". */
    public String matchResult;

    public static ScoutDataPayload from(ScoutUiState s, String scoutingPosition) {
        ScoutDataPayload p = new ScoutDataPayload();
        p.matchNumber = s.matchId;
        p.team = s.team != null ? s.team.name() : null;
        p.scoutingPosition = scoutingPosition;
        p.scouterName = s.scouterName;
        p.onField = s.robotPlayed();
        p.allianceAutoFuelScore = parseIntOrNull(s.allianceAutoFuel);
        p.allianceTeleopFuelScore = parseIntOrNull(s.allianceTeleopFuel);
        p.matchResult = s.matchResult != null ? s.matchResult.name() : null;
        if (!p.onField) return p;

        p.preload = s.preloadCount;
        p.autoFuelScored = s.autoFuelScored;
        p.autoFuelMissed = s.autoFuelMissed;
        p.autoLeave = s.autoLeave;
        p.autoExtraFuel = s.autoExtraFuel;
        p.autoMalfunction = s.autoMalfunction;
        p.teleopFuelScored = s.teleopFuelScored;
        p.teleopFuelMissed = s.teleopFuelMissed;
        p.defenseSeconds = (int) (s.defenseTotalMs / 1000L);
        p.disabled = s.disabled;
        p.park = s.park;
        p.connectionAttempted = s.connectionAttempted;
        p.connectionSucceeded = s.effectiveConnectionSucceeded();
        p.bump = s.bump;
        p.trench = s.trench;
        p.driverSkill = s.driverSkill;
        p.defenseEffectiveness = (s.defenseRating == null || s.defenseRating == ScoutUiState.DEFENSE_NA)
                ? null : s.defenseRating;
        p.driveTeamBehavior = s.driveTeamBehavior;
        return p;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("match_number", matchNumber);
        o.put("team", orNull(team));
        o.put("scouting_position", orNull(scoutingPosition));
        o.put("scouter_name", orNull(scouterName));
        o.put("on_field", onField);
        o.put("preload", orNull(preload));
        o.put("auto_fuel_scored", orNull(autoFuelScored));
        o.put("auto_fuel_missed", orNull(autoFuelMissed));
        o.put("auto_leave", orNull(autoLeave));
        o.put("auto_extra_fuel", orNull(autoExtraFuel));
        o.put("auto_malfunction", orNull(autoMalfunction));
        o.put("teleop_fuel_scored", orNull(teleopFuelScored));
        o.put("teleop_fuel_missed", orNull(teleopFuelMissed));
        o.put("defense_seconds", orNull(defenseSeconds));
        o.put("disabled", orNull(disabled));
        o.put("park", orNull(park));
        o.put("connection_attempted", orNull(connectionAttempted));
        o.put("connection_succeeded", orNull(connectionSucceeded));
        o.put("bump", orNull(bump));
        o.put("trench", orNull(trench));
        o.put("driver_skill", orNull(driverSkill));
        o.put("defense_effectiveness", orNull(defenseEffectiveness));
        o.put("drive_team_behavior", orNull(driveTeamBehavior));
        o.put("alliance_auto_fuel_score", orNull(allianceAutoFuelScore));
        o.put("alliance_teleop_fuel_score", orNull(allianceTeleopFuelScore));
        o.put("match_result", orNull(matchResult));
        return o;
    }

    private static Object orNull(Object v) {
        return v != null ? v : JSONObject.NULL;
    }

    private static Integer parseIntOrNull(String v) {
        if (v == null) return null;
        try { return Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return null; }
    }
}
