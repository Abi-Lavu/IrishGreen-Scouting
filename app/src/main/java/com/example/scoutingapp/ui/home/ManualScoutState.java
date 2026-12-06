package com.example.scoutingapp.ui.home;

import com.example.scoutingapp.data.config.Team;
import com.example.scoutingapp.ui.scout.Alliance;

public class ManualScoutState {
    public String matchId = "";
    /** Optional; remembered on the tablet but never required. */
    public String scouterName = "";
    /** Picked by the scout for every match; nothing is pre-selected. */
    public Team team = null;
    /** Picked by the scout for every match; there is no device default in BUILT. */
    public Alliance alliance = null;
    /** This tablet already saved the same match number for the same team. Warning only. */
    public boolean alreadyScouted = false;
    public boolean canSubmit = false;
}
