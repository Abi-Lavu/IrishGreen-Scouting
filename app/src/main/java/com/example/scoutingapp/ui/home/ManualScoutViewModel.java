package com.example.scoutingapp.ui.home;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.scoutingapp.data.config.DeviceConfigStore;
import com.example.scoutingapp.data.config.Team;
import com.example.scoutingapp.data.scout.ScoutedMatchHistory;
import com.example.scoutingapp.ui.scout.Alliance;

/**
 * Match setup form. Works fully offline: there is no schedule and no online
 * "already scouted" check in BUILT. The form is valid once the match number (1 or higher),
 * team and alliance are picked; the scouter name is optional. If this tablet already saved
 * the same match + team, a warning is shown but the scout can still start.
 */
public class ManualScoutViewModel extends ViewModel {

    private final DeviceConfigStore configStore;

    private final MutableLiveData<ManualScoutState> _state = new MutableLiveData<>(new ManualScoutState());
    public final LiveData<ManualScoutState> state = _state;

    public ManualScoutViewModel(DeviceConfigStore configStore) {
        this.configStore = configStore;
        ManualScoutState s = current();
        s.scouterName = configStore.getScoutName();
        _state.setValue(s);
    }

    private ManualScoutState current() {
        ManualScoutState v = _state.getValue();
        return v != null ? v : new ManualScoutState();
    }

    public void onMatchIdChange(String value) {
        ManualScoutState s = current();
        s.matchId = value;
        publish(s);
    }

    public void onTeamChange(Team team) {
        ManualScoutState s = current();
        s.team = team;
        publish(s);
    }

    public void onScouterNameChange(String value) {
        ManualScoutState s = current();
        s.scouterName = value;
        publish(s);
    }

    public void onAllianceChange(Alliance alliance) {
        ManualScoutState s = current();
        s.alliance = alliance;
        publish(s);
    }

    /** Remember the scouter name on this tablet so the next match pre-fills it. */
    public void rememberScouterName() {
        configStore.updateScoutName(current().scouterName);
    }

    private void publish(ManualScoutState s) {
        Integer match = validMatchNumber(s.matchId);
        s.alreadyScouted = match != null && ScoutedMatchHistory.contains(match, s.team);
        s.canSubmit = match != null && s.team != null && s.alliance != null;
        _state.setValue(s);
    }

    /** The match number if it is a whole number of 1 or higher, else null. */
    static Integer validMatchNumber(String s) {
        Integer n = parseIntOrNull(s);
        return n != null && n >= 1 ? n : null;
    }

    static Integer parseIntOrNull(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return null;
        }
    }

    public static ViewModelProvider.Factory factory(DeviceConfigStore configStore) {
        return new ViewModelProvider.Factory() {
            @NonNull
            @Override
            @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                return (T) new ManualScoutViewModel(configStore);
            }
        };
    }
}
