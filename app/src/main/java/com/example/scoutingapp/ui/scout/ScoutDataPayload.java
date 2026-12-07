package com.example.scoutingapp.ui.scout;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Upload row for one scouted robot: one row of the scouting_records table
 * (see supabase/schema.sql, which must stay in step with toJson()).
 *
 * A null field is sent as JSON null. When the robot was not on the field (a no-show), every
 * robot-performance field is null so it can't drag a team's averages down with fake zeros;
 * only the alliance FUEL score and match result are filled in.
 */
public class ScoutDataPayload {
    /** Bump when the columns change, together with supabase/schema.sql. */
    public static final int SCHEMA_VERSION = 2;

    /** UUID made when the match started; the table's primary key. */
    public String recordId;
    /** Tablet clock when Submit was tapped, ISO-8601 UTC. */
    public String scoutedAt;
    public int matchNumber;
    /** Team enum name, e.g. "GREEN". */
    public String team;
    /** "RED" or "BLUE". */
    public String alliance;
    /** Optional; null when left empty. */
    public String scouterName;
    public boolean onField;

    // Robot performance (all null for a no-show)
    /** Robot started with FUEL preloaded (Yes/No, as in the current app). */
    public Boolean preload;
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
    public Integer allianceAutoFuel;
    public Integer allianceTeleopFuel;
    /** "WIN", "LOSS" or "TIE". */
    public String matchResult;

    public static ScoutDataPayload from(ScoutUiState s, long submittedAtEpochMs) {
        ScoutDataPayload p = new ScoutDataPayload();
        p.recordId = s.recordId;
        p.scoutedAt = isoUtc(submittedAtEpochMs);
        p.matchNumber = s.matchId;
        p.team = s.team != null ? s.team.name() : null;
        p.alliance = s.deviceAlliance != null ? s.deviceAlliance.name() : null;
        String name = s.scouterName != null ? s.scouterName.trim() : "";
        p.scouterName = name.isEmpty() ? null : name;
        p.onField = s.robotPlayed();
        p.allianceAutoFuel = parseIntOrNull(s.allianceAutoFuel);
        p.allianceTeleopFuel = parseIntOrNull(s.allianceTeleopFuel);
        p.matchResult = s.matchResult != null ? s.matchResult.name() : null;
        if (!p.onField) return p;

        p.preload = s.preload;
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
        o.put("record_id", recordId);
        o.put("schema_version", SCHEMA_VERSION);
        o.put("scouted_at", orNull(scoutedAt));
        o.put("match_number", matchNumber);
        o.put("team", orNull(team));
        o.put("alliance", orNull(alliance));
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
        o.put("alliance_auto_fuel", orNull(allianceAutoFuel));
        o.put("alliance_teleop_fuel", orNull(allianceTeleopFuel));
        o.put("match_result", orNull(matchResult));
        return o;
    }

    private static Object orNull(Object v) {
        return v != null ? v : JSONObject.NULL;
    }

    private static String isoUtc(long epochMs) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(epochMs));
    }

    private static Integer parseIntOrNull(String v) {
        if (v == null) return null;
        try { return Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return null; }
    }
}
