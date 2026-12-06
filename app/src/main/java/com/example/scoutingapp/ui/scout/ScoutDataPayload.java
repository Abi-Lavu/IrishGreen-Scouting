package com.example.scoutingapp.ui.scout;

import org.json.JSONException;
import org.json.JSONObject;

/** Upload row for one scouted robot. Step 9 settles the final column names and schema version. */
public class ScoutDataPayload {
    public final int matchNumber;
    /** Team enum name, e.g. "GREEN". Step 9 settles the final database column. */
    public final String team;
    public final String scoutingPosition;
    public final String scouterName;
    /** FUEL preloaded, 0-10. */
    public final int preload;
    public final boolean onField;
    public final boolean bump;
    public final boolean trench;
    public final boolean groundIntake;
    public final boolean station;
    public final int driverSkill;
    public final int fuelPercent;
    public final int allianceAutoFuelScore;
    public final int allianceTeleopFuelScore;
    public final boolean wonMatch;
    // AUTO (Booleans are null when not answered, e.g. robot not on the field)
    public final int autoFuelScored;
    public final int autoFuelMissed;
    public final Boolean autoLeave;
    public final Boolean autoExtraFuel;
    public final Boolean autoMalfunction;
    // TELEOP (endgame FUEL is included in the TELEOP counts)
    public final int teleopFuelScored;
    public final int teleopFuelMissed;
    public final int defenseSeconds;
    public final boolean disabled;

    public ScoutDataPayload(int matchNumber, String team, String scoutingPosition, String scouterName,
                             int preload, boolean onField, boolean bump, boolean trench,
                             boolean groundIntake, boolean station, int driverSkill, int fuelPercent,
                             int allianceAutoFuelScore, int allianceTeleopFuelScore, boolean wonMatch,
                             int autoFuelScored, int autoFuelMissed,
                             Boolean autoLeave, Boolean autoExtraFuel, Boolean autoMalfunction,
                             int teleopFuelScored, int teleopFuelMissed,
                             int defenseSeconds, boolean disabled) {
        this.matchNumber = matchNumber;
        this.team = team;
        this.scoutingPosition = scoutingPosition;
        this.scouterName = scouterName;
        this.preload = preload;
        this.onField = onField;
        this.bump = bump;
        this.trench = trench;
        this.groundIntake = groundIntake;
        this.station = station;
        this.driverSkill = driverSkill;
        this.fuelPercent = fuelPercent;
        this.allianceAutoFuelScore = allianceAutoFuelScore;
        this.allianceTeleopFuelScore = allianceTeleopFuelScore;
        this.wonMatch = wonMatch;
        this.autoFuelScored = autoFuelScored;
        this.autoFuelMissed = autoFuelMissed;
        this.autoLeave = autoLeave;
        this.autoExtraFuel = autoExtraFuel;
        this.autoMalfunction = autoMalfunction;
        this.teleopFuelScored = teleopFuelScored;
        this.teleopFuelMissed = teleopFuelMissed;
        this.defenseSeconds = defenseSeconds;
        this.disabled = disabled;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("match_number", matchNumber);
        o.put("team", team);
        o.put("scouting_position", scoutingPosition);
        o.put("scouter_name", scouterName);
        o.put("preload", preload);
        o.put("on_field", onField);
        o.put("bump", bump);
        o.put("trench", trench);
        o.put("ground_intake", groundIntake);
        o.put("station", station);
        o.put("driver_skill", driverSkill);
        o.put("fuel_percent", fuelPercent);
        o.put("alliance_auto_fuel_score", allianceAutoFuelScore);
        o.put("alliance_teleop_fuel_score", allianceTeleopFuelScore);
        o.put("won_match", wonMatch);
        o.put("auto_fuel_scored", autoFuelScored);
        o.put("auto_fuel_missed", autoFuelMissed);
        o.put("auto_leave", autoLeave != null ? autoLeave : JSONObject.NULL);
        o.put("auto_extra_fuel", autoExtraFuel != null ? autoExtraFuel : JSONObject.NULL);
        o.put("auto_malfunction", autoMalfunction != null ? autoMalfunction : JSONObject.NULL);
        o.put("teleop_fuel_scored", teleopFuelScored);
        o.put("teleop_fuel_missed", teleopFuelMissed);
        o.put("defense_seconds", defenseSeconds);
        o.put("disabled", disabled);
        return o;
    }
}
