package com.example.scoutingapp.ui.scout;

import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.scoutingapp.data.config.Team;
import com.example.scoutingapp.data.scout.MatchStateStore;
import com.example.scoutingapp.data.scout.PendingUploadStore;
import com.example.scoutingapp.data.scout.SavedMatchState;
import com.example.scoutingapp.data.scout.ScoutedMatchHistory;
import com.example.scoutingapp.data.supabase.PostgrestClient;
import com.example.scoutingapp.sync.SyncManager;
import com.example.scoutingapp.util.AppExecutors;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class ScoutViewModel extends ViewModel {

    public interface OnSuccess { void run(); }

    private final PostgrestClient postgrest = new PostgrestClient();
    private final MatchStateStore matchStateStore;

    private final MutableLiveData<ScoutUiState> _uiState = new MutableLiveData<>(new ScoutUiState());
    public final LiveData<ScoutUiState> uiState = _uiState;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> timerTask;
    private ScheduledFuture<?> periodicSaveTask;
    private long startMillis = 0L;
    private boolean initialized = false;

    /** Placeholder upload target until step 9 builds the real BUILT table and sync. */
    static final String UPLOAD_TABLE = "scouting_records";

    public ScoutViewModel(MatchStateStore matchStateStore) {
        this.matchStateStore = matchStateStore;
    }

    private ScoutUiState state() {
        ScoutUiState v = _uiState.getValue();
        return v != null ? v : new ScoutUiState();
    }

    /** Mutate the current state in place, then notify observers. Must run on main thread. */
    private void update(java.util.function.Consumer<ScoutUiState> mutator) {
        ScoutUiState s = state();
        mutator.accept(s);
        _uiState.setValue(s);
    }

    // ── Init ──────────────────────────────────────────────────────────────────

    public void initialize(String competition, int matchId, Team team, String positionLabel, String scouterName) {
        if (initialized) return;
        initialized = true;

        cancelTimer();
        cancelPeriodicSave();

        ScoutUiState s = new ScoutUiState();
        s.competition = competition;
        s.matchId = matchId;
        s.team = team;
        s.positionLabel = positionLabel;
        s.deviceAlliance = Alliance.fromLabel(positionLabel);
        s.scouterName = scouterName != null ? scouterName : "";
        s.stage = ScoutStage.Start;
        s.data = new HashMap<>();
        s.data.put("bump", false);
        s.data.put("trench", false);
        s.data.put("ground_intake", false);
        s.data.put("station", false);
        s.data.put("driver_skill", 3);
        s.data.put("fuel_percent", 0);
        s.data.put("alliance_auto_fuel_score", "");
        s.data.put("alliance_teleop_fuel_score", "");
        s.data.put("won_match", null);
        s.data.put("fuel_percent_touched", false);

        _uiState.setValue(s);
        Log.d("ScoutVM", "initialized: match=" + matchId + " team=" + team + " scouter=" + scouterName);
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    // ── Resume ────────────────────────────────────────────────────────────────

    public void restoreFrom(SavedMatchState saved) {
        Log.d("ScoutVM", "restoring scouterName=" + saved.scouterName);
        cancelTimer();
        cancelPeriodicSave();

        Map<String, Object> data = new HashMap<>();
        if (saved.dataFields != null) {
            for (Map.Entry<String, String> e : saved.dataFields.entrySet()) {
                String key = e.getKey();
                String strVal = e.getValue();
                String type = saved.dataTypes != null ? saved.dataTypes.get(key) : null;
                Object value = null;
                if (type != null && strVal != null) {
                    switch (type) {
                        case "bool": value = Boolean.parseBoolean(strVal); break;
                        case "int":
                            try { value = Integer.parseInt(strVal); } catch (NumberFormatException ignored) {}
                            break;
                        case "double":
                            try { value = Double.parseDouble(strVal); } catch (NumberFormatException ignored) {}
                            break;
                        case "string": value = strVal; break;
                        default: value = null;
                    }
                }
                data.put(key, value);
            }
        }

        ScoutStage stage = stageFromName(saved.stageName);
        int elapsed = saved.elapsedSec;
        boolean running = saved.clockWasRunning;
        long autoOverStart = saved.autoOverStartEpochMs;
        if (running) {
            // Fast-forward the running clock by the time the app was closed.
            elapsed += (int) Math.max(0, (System.currentTimeMillis() - saved.exitEpochMs) / 1000L);
            if (stage == ScoutStage.Auto && elapsed >= MatchClock.AUTO_SEC) {
                // AUTO ran out while the app was closed: land on the end-of-AUTO overlay.
                stage = ScoutStage.AutoOver;
                elapsed = MatchClock.AUTO_SEC;
                running = false;
                if (autoOverStart == 0L) autoOverStart = System.currentTimeMillis();
            } else if (MatchClock.isTeleopStage(stage)) {
                elapsed = Math.min(elapsed, MatchClock.TELEOP_SEC + MatchClock.LATE_FUEL_SEC);
                stage = MatchClock.teleopStageAt(elapsed);
                if (elapsed >= MatchClock.TELEOP_SEC + MatchClock.LATE_FUEL_SEC) running = false;
            }
        }

        ScoutUiState s = new ScoutUiState();
        s.competition = saved.competition;
        s.matchId = saved.matchId;
        s.team = Team.fromName(saved.teamName);
        s.scouterName = saved.scouterName != null ? saved.scouterName : "";
        s.positionLabel = saved.positionLabel;
        s.deviceAlliance = Alliance.fromLabel(saved.positionLabel);
        s.stage = stage;
        s.data = data;
        s.isClockRunning = running;
        s.elapsedSec = elapsed;
        s.autoFuelScored = Math.max(0, saved.autoFuelScored);
        s.autoFuelMissed = Math.max(0, saved.autoFuelMissed);
        s.autoLeave = saved.autoLeave;
        s.autoExtraFuel = saved.autoExtraFuel;
        s.autoMalfunction = saved.autoMalfunction;
        s.autoOverStartEpochMs = autoOverStart;
        s.preloadCount = saved.preloadCount;
        s.onField = saved.onField;
        s.teleopFuelScored = Math.max(0, saved.teleopFuelScored);
        s.teleopFuelMissed = Math.max(0, saved.teleopFuelMissed);
        s.defenseTotalMs = Math.max(0L, saved.defenseTotalMs);
        s.defenseStartTeleopMs = saved.defenseStartTeleopMs;
        s.disabled = saved.disabled;
        if (MatchClock.isTeleopStage(stage) && !running) {
            // The TELEOP clock has finished: close any open defense stretch at 0:00.
            stopDefense(s, MatchClock.TELEOP_SEC * 1000L);
        }

        _uiState.setValue(s);

        if (running) {
            startMillis = SystemClock.elapsedRealtime() - (elapsed * 1000L);
            launchTimerLoop();
            startPeriodicSave();
        }
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    // ── Mutations ─────────────────────────────────────────────────────────────

    public void updateField(String field, Object value) {
        update(s -> s.data.put(field, value));
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    public void setStage(ScoutStage stage) {
        update(s -> s.stage = stage);
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    // ── Start screen ──────────────────────────────────────────────────────────

    public void setPreloadCount(int count) {
        update(s -> s.preloadCount = Math.max(0, Math.min(10, count)));
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    public void setOnField(boolean v) {
        update(s -> s.onField = v);
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    /** ▶ on the Start screen: only when the preload is picked and the robot is on the field. */
    public void onPlayFromStart() {
        ScoutUiState cur = state();
        if (cur.stage != ScoutStage.Start || cur.preloadCount == null || !Boolean.TRUE.equals(cur.onField)) return;
        update(s -> s.stage = ScoutStage.Auto);
        startClock();
    }

    /** Robot not on the field (after the scout confirms): skip AUTO and TELEOP. */
    public void skipToSummaryNotOnField() {
        if (state().stage != ScoutStage.Start) return;
        cancelTimer();
        update(s -> { s.onField = false; s.stage = ScoutStage.Summary; s.isClockRunning = false; });
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    // ── FUEL counters (AUTO or TELEOP, by stage). Counts never go below 0. ───

    public void addFuelScored(int delta) {
        ScoutStage stage = state().stage;
        if (stage == ScoutStage.Auto || stage == ScoutStage.AutoOver) addAutoFuelScored(delta);
        else if (MatchClock.isTeleopStage(stage)) {
            update(s -> s.teleopFuelScored = Math.max(0, s.teleopFuelScored + delta));
            AppExecutors.runBackground(this::saveSnapshotBlocking);
        }
    }

    public void addFuelMissed(int delta) {
        ScoutStage stage = state().stage;
        if (stage == ScoutStage.Auto || stage == ScoutStage.AutoOver) addAutoFuelMissed(delta);
        else if (MatchClock.isTeleopStage(stage)) {
            update(s -> s.teleopFuelMissed = Math.max(0, s.teleopFuelMissed + delta));
            AppExecutors.runBackground(this::saveSnapshotBlocking);
        }
    }

    // ── Defense and disabled (TELEOP only, until the clock hits 0:00) ─────────

    /** Milliseconds on the TELEOP clock, capped at 2:20. */
    private long teleopClockMs() {
        ScoutUiState s = state();
        if (!s.isClockRunning) return Math.min(s.elapsedSec * 1000L, MatchClock.TELEOP_SEC * 1000L);
        return Math.min(SystemClock.elapsedRealtime() - startMillis, MatchClock.TELEOP_SEC * 1000L);
    }

    private boolean teleopPlaying() {
        ScoutUiState s = state();
        return MatchClock.isTeleopStage(s.stage) && s.stage != ScoutStage.TeleopOver && s.isClockRunning;
    }

    public void toggleDefense() {
        if (!teleopPlaying()) return;
        long now = teleopClockMs();
        update(s -> {
            if (s.isDefending()) stopDefense(s, now);
            else s.defenseStartTeleopMs = now;
        });
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    public void toggleDisabled() {
        if (!teleopPlaying()) return;
        long now = teleopClockMs();
        update(s -> {
            s.disabled = !s.disabled;
            // A disabled robot can't be defending.
            if (s.disabled) stopDefense(s, now);
        });
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    /** Defense seconds to show, including the stretch in progress. */
    public int defenseSecondsNow() {
        ScoutUiState s = state();
        long ms = s.defenseTotalMs;
        if (s.isDefending()) ms += Math.max(0L, teleopClockMs() - s.defenseStartTeleopMs);
        return (int) (ms / 1000L);
    }

    private static void stopDefense(ScoutUiState s, long nowTeleopMs) {
        if (!s.isDefending()) return;
        s.defenseTotalMs += Math.max(0L, Math.min(nowTeleopMs, MatchClock.TELEOP_SEC * 1000L) - s.defenseStartTeleopMs);
        s.defenseStartTeleopMs = -1L;
    }

    // End-of-AUTO overlay answers. Counts never go below 0.

    public void addAutoFuelScored(int delta) {
        update(s -> s.autoFuelScored = Math.max(0, s.autoFuelScored + delta));
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    public void addAutoFuelMissed(int delta) {
        update(s -> s.autoFuelMissed = Math.max(0, s.autoFuelMissed + delta));
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    public void setAutoLeave(boolean v) {
        update(s -> s.autoLeave = v);
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    public void setAutoExtraFuel(boolean v) {
        update(s -> s.autoExtraFuel = v);
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    public void setAutoMalfunction(boolean v) {
        update(s -> s.autoMalfunction = v);
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    /** Seconds left on the end-of-AUTO overlay's mandatory countdown. */
    public int autoOverCountdownLeft() {
        long start = state().autoOverStartEpochMs;
        if (start == 0L) return MatchClock.LATE_FUEL_SEC;
        long passedMs = System.currentTimeMillis() - start;
        return (int) Math.max(0, (MatchClock.LATE_FUEL_SEC * 1000L - passedMs + 999L) / 1000L);
    }

    /** "Continue scouting" on the overlay: only after the countdown and all three answers. */
    public void continueToTeleop() {
        ScoutUiState s = state();
        if (s.stage != ScoutStage.AutoOver) return;
        if (autoOverCountdownLeft() > 0 || !s.autoQuestionsAnswered()) return;
        update(st -> { st.stage = ScoutStage.Transition; st.elapsedSec = 0; });
        startClock();
    }

    /** "Proceed to Summary": unlocked 3 s after the TELEOP clock reaches 0:00. */
    public boolean canGoToSummary() {
        ScoutUiState s = state();
        return s.stage == ScoutStage.TeleopOver
                && s.elapsedSec >= MatchClock.TELEOP_SEC + MatchClock.LATE_FUEL_SEC;
    }

    public void goToSummary() {
        if (!canGoToSummary()) return;
        cancelTimer();
        update(s -> { s.stage = ScoutStage.Summary; s.isClockRunning = false; });
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    public String formatClock() {
        return MatchClock.format(state().getRemainingSec());
    }

    public void clearSubmitError() {
        update(s -> s.submitError = null);
    }

    // ── Timer ─────────────────────────────────────────────────────────────────

    /** Starts the clock for the current stage (AUTO or TELEOP) from its beginning. */
    private void startClock() {
        cancelTimer();
        startMillis = SystemClock.elapsedRealtime();
        update(s -> { s.isClockRunning = true; s.elapsedSec = 0; });
        launchTimerLoop();
        startPeriodicSave();
        AppExecutors.runBackground(this::saveSnapshotBlocking);
    }

    private void launchTimerLoop() {
        timerTask = scheduler.scheduleWithFixedDelay(() -> {
            int elapsed = (int) ((SystemClock.elapsedRealtime() - startMillis) / 1000L);
            AppExecutors.runOnMain(() -> onClockTick(elapsed));
        }, 250, 250, TimeUnit.MILLISECONDS);
    }

    /** Runs on the main thread for every timer tick. */
    private void onClockTick(int elapsed) {
        ScoutUiState current = state();
        if (!current.isClockRunning) return;
        if (current.stage == ScoutStage.Auto) {
            if (elapsed >= MatchClock.AUTO_SEC) {
                // AUTO is over: stop the clock and open the end-of-AUTO overlay.
                cancelTimer();
                update(s -> {
                    s.elapsedSec = MatchClock.AUTO_SEC;
                    s.isClockRunning = false;
                    s.stage = ScoutStage.AutoOver;
                    s.autoOverStartEpochMs = System.currentTimeMillis();
                });
                AppExecutors.runBackground(this::saveSnapshotBlocking);
            } else if (elapsed != current.elapsedSec) {
                update(s -> s.elapsedSec = elapsed);
            }
        } else if (MatchClock.isTeleopStage(current.stage)) {
            int capped = Math.min(elapsed, MatchClock.TELEOP_SEC + MatchClock.LATE_FUEL_SEC);
            ScoutStage next = MatchClock.teleopStageAt(capped);
            if (capped != current.elapsedSec || next != current.stage) {
                update(s -> {
                    s.elapsedSec = capped;
                    s.stage = next;
                    // TELEOP clock hit 0:00: defense stops by itself.
                    if (next == ScoutStage.TeleopOver) stopDefense(s, MatchClock.TELEOP_SEC * 1000L);
                });
            } else if (current.isDefending()) {
                update(s -> {}); // refresh the running defense time on screen
            }
            if (capped >= MatchClock.TELEOP_SEC + MatchClock.LATE_FUEL_SEC) {
                // Late-FUEL window over: stop the clock; Proceed to Summary is now unlocked.
                cancelTimer();
                update(s -> s.isClockRunning = false);
                AppExecutors.runBackground(this::saveSnapshotBlocking);
            }
        }
    }

    private void cancelTimer() {
        if (timerTask != null) {
            timerTask.cancel(false);
            timerTask = null;
        }
    }

    private void startPeriodicSave() {
        cancelPeriodicSave();
        periodicSaveTask = scheduler.scheduleWithFixedDelay(this::saveSnapshotBlocking, 3, 3, TimeUnit.SECONDS);
    }

    private void cancelPeriodicSave() {
        if (periodicSaveTask != null) {
            periodicSaveTask.cancel(false);
            periodicSaveTask = null;
        }
    }

    // ── Snapshot ──────────────────────────────────────────────────────────────

    /** Runs on a background thread (called from the scheduler or AppExecutors.runBackground). */
    private void saveSnapshotBlocking() {
        ScoutUiState s = state();
        Map<String, String> fields = new HashMap<>();
        Map<String, String> types = new HashMap<>();
        for (Map.Entry<String, Object> e : s.data.entrySet()) {
            Object value = e.getValue();
            String key = e.getKey();
            if (value == null) { fields.put(key, null); types.put(key, "null"); }
            else if (value instanceof Boolean) { fields.put(key, value.toString()); types.put(key, "bool"); }
            else if (value instanceof Integer) { fields.put(key, value.toString()); types.put(key, "int"); }
            else if (value instanceof Double) { fields.put(key, value.toString()); types.put(key, "double"); }
            else { fields.put(key, value.toString()); types.put(key, "string"); }
        }

        SavedMatchState saved = new SavedMatchState(
                s.competition, s.matchId, s.team != null ? s.team.name() : null, s.positionLabel, s.scouterName,
                s.elapsedSec, System.currentTimeMillis(), s.isClockRunning,
                s.stage.name(),
                fields, types
        );
        saved.autoFuelScored = s.autoFuelScored;
        saved.autoFuelMissed = s.autoFuelMissed;
        saved.autoLeave = s.autoLeave;
        saved.autoExtraFuel = s.autoExtraFuel;
        saved.autoMalfunction = s.autoMalfunction;
        saved.autoOverStartEpochMs = s.autoOverStartEpochMs;
        saved.preloadCount = s.preloadCount;
        saved.onField = s.onField;
        saved.teleopFuelScored = s.teleopFuelScored;
        saved.teleopFuelMissed = s.teleopFuelMissed;
        saved.defenseTotalMs = s.defenseTotalMs;
        saved.defenseStartTeleopMs = s.defenseStartTeleopMs;
        saved.disabled = s.disabled;
        matchStateStore.save(saved);
    }

    private static ScoutStage stageFromName(String name) {
        if (name != null) {
            for (ScoutStage stage : ScoutStage.values()) {
                if (stage.name().equals(name)) return stage;
            }
        }
        return ScoutStage.Start;
    }

    // ── Submit ────────────────────────────────────────────────────────────────

    public void submitData(OnSuccess onSuccess) {
        ScoutUiState current = state();
        if (!current.canSubmit()) {
            update(s -> s.submitError = "Please fill in Won Match and Alliance Fuel Score before submitting.");
            return;
        }

        update(s -> { s.isSubmitting = true; s.submitError = null; });

        AppExecutors.runBackground(() -> {
            ScoutUiState s = state();
            Map<String, Object> d = s.data;
            // BUILT has no driver-station slots; until step 9 replaces this field, send the alliance.
            String positionStr = s.deviceAlliance != null ? s.deviceAlliance.name().toLowerCase() : "";

            ScoutDataPayload payload = new ScoutDataPayload(
                    s.matchId,
                    s.team != null ? s.team.name() : null,
                    positionStr,
                    s.scouterName,
                    s.preloadCount != null ? s.preloadCount : 0,
                    !Boolean.FALSE.equals(s.onField),
                    boolOrDefault(d.get("bump"), false),
                    boolOrDefault(d.get("trench"), false),
                    boolOrDefault(d.get("ground_intake"), false),
                    boolOrDefault(d.get("station"), false),
                    intOrDefault(d.get("driver_skill"), 3),
                    intOrDefault(d.get("fuel_percent"), 0),
                    parseIntOrDefault(d.get("alliance_auto_fuel_score"), 0),
                    parseIntOrDefault(d.get("alliance_teleop_fuel_score"), 0),
                    boolOrDefault(d.get("won_match"), false),
                    s.autoFuelScored, s.autoFuelMissed,
                    s.autoLeave, s.autoExtraFuel, s.autoMalfunction,
                    s.teleopFuelScored, s.teleopFuelMissed,
                    (int) (s.defenseTotalMs / 1000L), s.disabled
            );
            String tableName = UPLOAD_TABLE;

            // Offline-first: the match is queued to disk before anything else, so it is never
            // lost even if the device has no signal at all or the app is killed right after.
            // SyncManager then makes a best-effort immediate upload attempt and keeps retrying
            // automatically (once Wi-Fi is available) until it succeeds.
            try {
                PendingUploadStore.PendingUpload upload = new PendingUploadStore.PendingUpload(
                        UUID.randomUUID().toString(),
                        s.competition,
                        tableName,
                        payload.matchNumber,
                        positionStr,
                        payload.toJson().toString(),
                        System.currentTimeMillis());
                PendingUploadStore.add(upload);
                ScoutedMatchHistory.record(s.matchId, s.team);
            } catch (Exception e) {
                Log.e("ScoutVM", "Failed to queue submission: " + e.getMessage());
                AppExecutors.runOnMain(() -> update(st -> {
                    st.isSubmitting = false;
                    st.submitError = "Failed to save match locally: " + e.getMessage();
                }));
                return;
            }

            Log.d("ScoutVM", "Match queued for upload: " + tableName + " match=" + payload.matchNumber);
            AppExecutors.runOnMain(() -> onSubmitSuccess(onSuccess));
            SyncManager.flushNow(null);
        });
    }

    private void onSubmitSuccess(OnSuccess onSuccess) {
        cancelTimer();
        cancelPeriodicSave();

        AppExecutors.runBackground(matchStateStore::clear);

        update(st -> { st.isSubmitting = false; st.submitSuccess = true; });
        onSuccess.run();
    }

    private static boolean boolOrDefault(Object v, boolean def) {
        return v instanceof Boolean ? (Boolean) v : def;
    }

    private static int intOrDefault(Object v, int def) {
        return v instanceof Integer ? (Integer) v : def;
    }

    private static int parseIntOrDefault(Object v, int def) {
        if (v instanceof String) {
            try { return Integer.parseInt((String) v); } catch (NumberFormatException ignored) {}
        }
        return def;
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        cancelTimer();
        cancelPeriodicSave();
        scheduler.shutdownNow();
    }

    public static ViewModelProvider.Factory factory(MatchStateStore matchStateStore) {
        return new ViewModelProvider.Factory() {
            @NonNull
            @Override
            @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
                return (T) new ScoutViewModel(matchStateStore);
            }
        };
    }
}
