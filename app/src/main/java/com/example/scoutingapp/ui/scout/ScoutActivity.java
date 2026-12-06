package com.example.scoutingapp.ui.scout;

import android.content.Intent;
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
import com.example.scoutingapp.ui.home.HomeActivity;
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
 * ScoutViewModel's timer loop pushes a new uiState several times a second (clock tick), so while
 * we stay within the "main scouting" stage group (Auto/AutoOver/TELEOP phases) the existing
 * MainScoutingStageView is reused and refreshed in place via update(); it is only rebuilt when
 * entering or leaving that group (e.g. Start -> Auto, or TeleopOver -> Summary). That keeps a
 * button press from being interrupted by a view teardown mid-tap.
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
        // last render: refresh the existing view in place instead of tearing it down.
        if (isMainScoutingStage(state.stage) && currentMainView != null) {
            updateMainView(state);
            syncOverlay(state);
            lastRenderedStage = state.stage;
            return;
        }

        // Same treatment as the main scouting stage above: every summary edit (including each
        // typed digit of the alliance FUEL score) pushes a new uiState. Rebuilding the view each
        // time would reset the text fields' focus and keyboard, so once we're in Summary, reuse
        // the existing view and just refresh its fields in place.
        if (state.stage == ScoutStage.Summary && lastRenderedStage == ScoutStage.Summary && currentSummaryView != null) {
            currentSummaryView.render(state);
            lastRenderedStage = state.stage;
            return;
        }

        container.removeAllViews();
        currentMainView = null;
        currentOverlay = null;
        currentSummaryView = null;

        switch (state.stage) {
            case Start: {
                StartStageView view = new StartStageView(this, container, state.teamLabel(),
                        state.team != null ? state.team.dotColor : 0xFF9E9E9E, state.matchId,
                        state.positionLabel, viewModel.formatClock(), state.scouterName,
                        state.preloadCount, state.onField, new StartStageView.Callbacks() {
                    @Override public void onPreload(int count) { viewModel.setPreloadCount(count); }
                    @Override public void onOnField(boolean onField) { viewModel.setOnField(onField); }
                    @Override public void onPlay() { viewModel.onPlayFromStart(); }
                    @Override public void onNotOnFieldConfirmed() { viewModel.skipToSummaryNotOnField(); }
                });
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
                MainScoutingStageView view = new MainScoutingStageView(this, container,
                        new MainScoutingStageView.Callbacks() {
                    @Override public void onScored(int delta) { viewModel.addFuelScored(delta); }
                    @Override public void onMissed(int delta) { viewModel.addFuelMissed(delta); }
                    @Override public void onToggleDefense() { viewModel.toggleDefense(); }
                    @Override public void onToggleDisabled() { viewModel.toggleDisabled(); }
                    @Override public void onProceedToSummary() { viewModel.goToSummary(); }
                });
                container.addView(view.root);
                currentMainView = view;
                updateMainView(state);
                syncOverlay(state);
                break;
            }
            case Summary: {
                SummaryStageView view = new SummaryStageView(this, container, state, new SummaryStageView.Callbacks() {
                    @Override public void onAdjustCount(ScoutViewModel.Count which, int delta) { viewModel.adjustCount(which, delta); }
                    @Override public void onLeave(boolean v) { viewModel.editSummary(s -> s.autoLeave = v); }
                    @Override public void onPark(boolean v) { viewModel.editSummary(s -> s.park = v); }
                    @Override public void onConnectionAttempted(boolean v) { viewModel.setConnectionAttempted(v); }
                    @Override public void onConnectionSucceeded(boolean v) { viewModel.setConnectionSucceeded(v); }
                    @Override public void onBump(boolean v) { viewModel.editSummary(s -> s.bump = v); }
                    @Override public void onTrench(boolean v) { viewModel.editSummary(s -> s.trench = v); }
                    @Override public void onDriverSkill(int v) { viewModel.editSummary(s -> s.driverSkill = v); }
                    @Override public void onDefenseRating(int v) { viewModel.editSummary(s -> s.defenseRating = v); }
                    @Override public void onDriveTeamBehavior(int v) { viewModel.editSummary(s -> s.driveTeamBehavior = v); }
                    @Override public void onAllianceAutoFuel(String v) { viewModel.editSummary(s -> s.allianceAutoFuel = v); }
                    @Override public void onAllianceTeleopFuel(String v) { viewModel.editSummary(s -> s.allianceTeleopFuel = v); }
                    @Override public void onMatchResult(MatchResult v) { viewModel.editSummary(s -> s.matchResult = v); }
                    @Override public void onSubmit() { viewModel.submitData(ScoutActivity.this::goHomeAfterSubmit); }
                });
                container.addView(view.root);
                currentSummaryView = view;
                break;
            }
        }

        lastRenderedStage = state.stage;
    }

    /** After a submit, go back to the home screen (the "Scout a match" landing page), closing
     *  the match setup screen too so Back doesn't return to it. */
    private void goHomeAfterSubmit() {
        Intent home = new Intent(this, HomeActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(home);
        finish();
    }

    private static boolean isMainScoutingStage(ScoutStage stage) {
        return stage == ScoutStage.Auto || stage == ScoutStage.AutoOver || MatchClock.isTeleopStage(stage);
    }

    private void updateMainView(ScoutUiState state) {
        currentMainView.update(state, viewModel.formatClock(), summaryCountdown(state),
                viewModel.defenseSecondsNow());
    }

    /** -1 hides Proceed to Summary; otherwise seconds left of the late-FUEL window (0 = unlocked). */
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
}
