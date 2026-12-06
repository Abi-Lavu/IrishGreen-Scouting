package com.example.scoutingapp.ui.scout;

import android.os.Bundle;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.scoutingapp.R;
import com.example.scoutingapp.data.config.Team;
import com.example.scoutingapp.data.scout.MatchStateStore;
import com.example.scoutingapp.data.scout.SavedMatchState;
import com.example.scoutingapp.ui.scout.components.AutoOverOverlayView;
import com.example.scoutingapp.ui.scout.components.MainScoutingStageView;
import com.example.scoutingapp.ui.scout.components.StartStageView;
import com.example.scoutingapp.ui.scout.components.SummaryStageView;

/**
 * Java equivalent of ScoutScreen.kt. Instead of Compose's declarative recomposition,
 * this Activity rebuilds the single content container each time ScoutUiState.stage
 * (or other relevant fields) change, by inflating the matching stage view.
 *
 * The end-of-AUTO overlay (AutoOver) is drawn on top of the AUTO scouting screen, so the
 * scouting screen stays faintly visible behind it.
 *
 * IMPORTANT: ScoutViewModel's timer loop pushes a new uiState several times a second (for the
 * clock tick), not just when the stage actually changes. Auto/Transition/Shift1-4/Endgame all
 * render via the same MainScoutingStageView, which hosts the hold-to-track Intake/Shoot/Defend
 * buttons. If we unconditionally tore down and rebuilt that view on every uiState emission, an
 * in-progress button hold would be interrupted every ~500ms (and definitely at every shift
 * transition), since the buttons' press state lives on the view instance. To avoid that, while
 * we're within that "main scouting" stage group we reuse the existing MainScoutingStageView and
 * just refresh its text/clock fields in place via update(); we only tear down and reconstruct
 * when actually leaving/entering that stage group (e.g. Start -> Auto, or Endgame -> Summary).
 */
public class ScoutActivity extends AppCompatActivity {

    public static final String EXTRA_MATCH_ID = "match_id";
    /** Team enum name, e.g. "GREEN". */
    public static final String EXTRA_TEAM = "team";
    public static final String EXTRA_SCOUTER_NAME = "scouter_name";
    public static final String EXTRA_POSITION = "position";
    public static final String EXTRA_COMPETITION = "competition";
    public static final String EXTRA_RESUME = "is_resume";

    private ScoutViewModel viewModel;
    private FrameLayout container;
    private AlertDialog submitErrorDialog;

    private ScoutStage lastRenderedStage = null;
    private MainScoutingStageView currentMainView = null;
    private AutoOverOverlayView currentOverlay = null;
    private SummaryStageView currentSummaryView = null;
    private boolean initialized = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scout);
        container = findViewById(R.id.scout_container);

        MatchStateStore matchStateStore = new MatchStateStore(this);
        viewModel = new ViewModelProvider(this, ScoutViewModel.factory(matchStateStore)).get(ScoutViewModel.class);

        String competition = getIntent().getStringExtra(EXTRA_COMPETITION);
        int matchId = getIntent().getIntExtra(EXTRA_MATCH_ID, 0);
        Team team = Team.fromName(getIntent().getStringExtra(EXTRA_TEAM));
        String scouterName = getIntent().getStringExtra(EXTRA_SCOUTER_NAME);
        String position = getIntent().getStringExtra(EXTRA_POSITION);
        boolean isResume = getIntent().getBooleanExtra(EXTRA_RESUME, false);

        // The scouter name is optional in BUILT, so nothing here is gated on it being filled in.
        if (!initialized) {
            if (isResume) {
                SavedMatchState saved = matchStateStore.getSavedStateNow();
                if (saved != null) {
                    initialized = true;
                    if (saved.scouterName == null || saved.scouterName.trim().isEmpty()) {
                        saved.scouterName = scouterName != null ? scouterName : "";
                    }
                    viewModel.restoreFrom(saved);
                } else if (team != null) {
                    initialized = true;
                    viewModel.initialize(competition, matchId, team, position, scouterName);
                }
            } else if (team != null) {
                initialized = true;
                viewModel.initialize(competition, matchId, team, position, scouterName);
            }
        }

        viewModel.uiState.observe(this, this::render);
    }

    private void render(ScoutUiState state) {
        if (state == null) return;

        if (state.submitError != null) {
            if (submitErrorDialog == null || !submitErrorDialog.isShowing()) {
                submitErrorDialog = new AlertDialog.Builder(this)
                        .setTitle("Submission Error")
                        .setMessage(state.submitError)
                        .setPositiveButton("OK", (d, w) -> viewModel.clearSubmitError())
                        .setOnDismissListener(d -> viewModel.clearSubmitError())
                        .create();
                submitErrorDialog.show();
            }
        } else if (submitErrorDialog != null) {
            submitErrorDialog.dismiss();
            submitErrorDialog = null;
        }

        // Still inside the same "main scouting" stage group (Auto/AutoOver/TELEOP phases) as
        // last render: refresh the existing view in place instead of tearing it down, so any
        // in-progress hold-timer button press survives clock ticks and shift transitions.
        if (isMainScoutingStage(state.stage) && currentMainView != null) {
            updateMainView(state);
            syncOverlay(state);
            lastRenderedStage = state.stage;
            return;
        }

        // Same treatment as the main scouting stage above: Summary hosts the fuel-percent
        // SeekBar, and every field edit (including each tick of a slider drag) pushes a new
        // uiState. If we tore down and reinflated the whole SummaryStageView (and its SeekBar)
        // on every one of those emissions, an in-progress drag would have its View destroyed
        // mid-gesture and the system would drop the rest of the touch stream - the slider would
        // move a few points and then stop responding. So once we're in Summary, reuse the
        // existing view and just refresh its fields in place instead of rebuilding it.
        if (state.stage == ScoutStage.Summary && lastRenderedStage == ScoutStage.Summary && currentSummaryView != null) {
            currentSummaryView.render(summaryFieldsFrom(state));
            lastRenderedStage = state.stage;
            return;
        }

        container.removeAllViews();
        currentMainView = null;
        currentOverlay = null;
        currentSummaryView = null;

        switch (state.stage) {
            case Start: {
                Boolean preload = state.data.get("preload") instanceof Boolean ? (Boolean) state.data.get("preload") : null;
                Boolean onField = state.data.get("on_field") instanceof Boolean ? (Boolean) state.data.get("on_field") : null;
                StartStageView view = new StartStageView(this, container, state.teamLabel(), state.matchId,
                        state.positionLabel, viewModel.formatClock(), state.scouterName, preload, onField,
                        viewModel::onPlayFromStart);
                container.addView(view.root);
                break;
            }
            case Auto:
            case AutoOver:
            case Transition:
            case Shift1:
            case Shift2:
            case Shift3:
            case Shift4:
            case Endgame:
            case TeleopOver: {
                MainScoutingStageView view = new MainScoutingStageView(this, container, state.teamLabel(), state.matchId,
                        state.positionLabel, state.stage, state.deviceAlliance, viewModel.formatClock(),
                        state.scouterName, summaryCountdown(state), viewModel::addTime, viewModel::goToSummary);
                container.addView(view.root);
                currentMainView = view;
                syncOverlay(state);
                break;
            }
            case Summary: {
                SummaryStageView.Fields fields = summaryFieldsFrom(state);

                SummaryStageView view = new SummaryStageView(this, container, state.teamLabel(), state.matchId,
                        state.positionLabel, fields, new SummaryStageView.Callbacks() {
                    @Override public void onBumpChange(boolean v) { viewModel.updateField("bump", v); }
                    @Override public void onTrenchChange(boolean v) { viewModel.updateField("trench", v); }
                    @Override public void onGroundIntakeChange(boolean v) { viewModel.updateField("ground_intake", v); }
                    @Override public void onStationChange(boolean v) { viewModel.updateField("station", v); }
                    @Override public void onDriverSkillChange(int v) { viewModel.updateField("driver_skill", v); }
                    @Override public void onFuelPercentChange(int v) {
                        viewModel.updateField("fuel_percent", v);
                        viewModel.updateField("fuel_percent_touched", true);
                    }
                    @Override public void onAutoFuelScoreChange(String v) { viewModel.updateField("alliance_auto_fuel_score", v); }
                    @Override public void onTeleopFuelScoreChange(String v) { viewModel.updateField("alliance_teleop_fuel_score", v); }
                    @Override public void onWonMatchChange(boolean v) { viewModel.updateField("won_match", v); }
                    @Override public void onSubmit() { viewModel.submitData(ScoutActivity.this::finish); }
                });
                container.addView(view.root);
                currentSummaryView = view;
                break;
            }
        }

        lastRenderedStage = state.stage;
    }

    private static SummaryStageView.Fields summaryFieldsFrom(ScoutUiState state) {
        SummaryStageView.Fields fields = new SummaryStageView.Fields();
        fields.bump = boolField(state, "bump");
        fields.trench = boolField(state, "trench");
        fields.groundIntake = boolField(state, "ground_intake");
        fields.station = boolField(state, "station");
        fields.driverSkill = intField(state, "driver_skill", 3);
        fields.fuelPercent = intField(state, "fuel_percent", 0);
        fields.fuelPercentTouched = boolField(state, "fuel_percent_touched");
        fields.allianceAutoFuelScore = stringField(state, "alliance_auto_fuel_score");
        fields.allianceTeleopFuelScore = stringField(state, "alliance_teleop_fuel_score");
        fields.wonMatch = state.data.get("won_match") instanceof Boolean ? (Boolean) state.data.get("won_match") : null;
        fields.isSubmitting = state.isSubmitting;
        fields.canSubmit = state.canSubmit();
        return fields;
    }

    private static boolean isMainScoutingStage(ScoutStage stage) {
        return stage == ScoutStage.Auto || stage == ScoutStage.AutoOver || MatchClock.isTeleopStage(stage);
    }

    private void updateMainView(ScoutUiState state) {
        currentMainView.update(state.teamLabel(), state.matchId, state.positionLabel, state.stage,
                state.deviceAlliance, viewModel.formatClock(), state.scouterName, summaryCountdown(state),
                viewModel::goToSummary);
    }

    /** -1 hides Go to summary; otherwise seconds left of the late-FUEL window (0 = unlocked). */
    private static int summaryCountdown(ScoutUiState state) {
        if (state.stage != ScoutStage.TeleopOver) return -1;
        return Math.max(0, MatchClock.TELEOP_SEC + MatchClock.LATE_FUEL_SEC - state.elapsedSec);
    }

    /** Adds, refreshes or removes the end-of-AUTO overlay on top of the scouting screen. */
    private void syncOverlay(ScoutUiState state) {
        if (state.stage == ScoutStage.AutoOver) {
            if (currentOverlay == null) {
                currentOverlay = new AutoOverOverlayView(this, container, viewModel::autoOverCountdownLeft,
                        new AutoOverOverlayView.Callbacks() {
                            @Override public void onLeave(boolean v) { viewModel.setAutoLeave(v); }
                            @Override public void onExtraFuel(boolean v) { viewModel.setAutoExtraFuel(v); }
                            @Override public void onMalfunction(boolean v) { viewModel.setAutoMalfunction(v); }
                            @Override public void onLateScored() { viewModel.addAutoFuelScored(1); }
                            @Override public void onLateMissed() { viewModel.addAutoFuelMissed(1); }
                            @Override public void onContinue() { viewModel.continueToTeleop(); }
                        });
                container.addView(currentOverlay.root);
            }
            currentOverlay.bind(state);
        } else if (currentOverlay != null) {
            container.removeView(currentOverlay.root);
            currentOverlay = null;
        }
    }

    private static boolean boolField(ScoutUiState state, String key) {
        Object v = state.data.get(key);
        return v instanceof Boolean && (Boolean) v;
    }

    private static int intField(ScoutUiState state, String key, int def) {
        Object v = state.data.get(key);
        return v instanceof Integer ? (Integer) v : def;
    }

    private static String stringField(ScoutUiState state, String key) {
        Object v = state.data.get(key);
        return v instanceof String ? (String) v : "";
    }
}
