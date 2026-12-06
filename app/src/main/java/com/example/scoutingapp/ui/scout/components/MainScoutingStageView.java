package com.example.scoutingapp.ui.scout.components;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.scoutingapp.R;
import com.example.scoutingapp.ui.scout.Alliance;
import com.example.scoutingapp.ui.scout.HubSide;
import com.example.scoutingapp.ui.scout.MatchClock;
import com.example.scoutingapp.ui.scout.ScoutStage;
import com.example.scoutingapp.ui.scout.ScoutUiState;

/**
 * AUTO and TELEOP scouting screen: header, TELEOP phase bar, FUEL SCORED (left) and FUEL MISSED
 * (right) counters around the field, and in TELEOP the defense and robot-disabled buttons.
 * The counters write to the AUTO or TELEOP totals depending on the stage (ScoutViewModel decides).
 * ScoutActivity keeps one instance across clock ticks and phases and calls update().
 */
public class MainScoutingStageView {

    public interface Callbacks {
        void onScored(int delta);
        void onMissed(int delta);
        void onToggleDefense();
        void onToggleDisabled();
        void onProceedToSummary();
    }

    public final View root;

    private final Context context;
    private final TextView tvTeamNumber;
    private final View teamDot;
    private final View scouterBadge;
    private final TextView tvScouterName;
    private final TextView tvPositionBadge;
    private final TextView tvMatchBadge;
    private final TextView tvClock;
    private final TextView proceedBtn;
    private final LinearLayout phaseBar;
    private final TextView[] phaseBlocks = new TextView[MatchClock.TELEOP_PHASES.length];
    private final TextView tvScored;
    private final TextView tvMissed;
    private final View rowTeleopToggles;
    private final View btnDefense;
    private final TextView tvDefenseLabel, tvDefenseSub;
    private final View btnDisabled;
    private final TextView tvDisabledLabel, tvDisabledSub;

    public MainScoutingStageView(Context context, ViewGroup container, Callbacks cb) {
        this.context = context;
        root = LayoutInflater.from(context).inflate(R.layout.stage_main_scouting, container, false);

        tvTeamNumber = root.findViewById(R.id.tv_team_number);
        teamDot = root.findViewById(R.id.team_dot);
        scouterBadge = root.findViewById(R.id.badge_scouter);
        tvScouterName = root.findViewById(R.id.tv_scouter_name);
        tvPositionBadge = root.findViewById(R.id.tv_position_badge);
        tvMatchBadge = root.findViewById(R.id.tv_match_badge);
        tvClock = root.findViewById(R.id.tv_clock);
        proceedBtn = root.findViewById(R.id.btn_proceed);
        phaseBar = root.findViewById(R.id.phase_bar);
        buildPhaseBar(context);

        proceedBtn.setOnClickListener(v -> cb.onProceedToSummary());

        View scored = root.findViewById(R.id.panel_scored);
        View missed = root.findViewById(R.id.panel_missed);
        tvScored = bindCounter(scored, "FUEL SCORED", cb::onScored);
        tvMissed = bindCounter(missed, "FUEL MISSED", cb::onMissed);

        rowTeleopToggles = root.findViewById(R.id.row_teleop_toggles);
        btnDefense = root.findViewById(R.id.btn_defense);
        tvDefenseLabel = root.findViewById(R.id.tv_defense_label);
        tvDefenseSub = root.findViewById(R.id.tv_defense_sub);
        btnDisabled = root.findViewById(R.id.btn_disabled);
        tvDisabledLabel = root.findViewById(R.id.tv_disabled_label);
        tvDisabledSub = root.findViewById(R.id.tv_disabled_sub);
        btnDefense.setOnClickListener(v -> { tick(v); cb.onToggleDefense(); });
        btnDisabled.setOnClickListener(v -> { tick(v); cb.onToggleDisabled(); });
    }

    private interface IntConsumer { void accept(int v); }

    private TextView bindCounter(View panel, String title, IntConsumer onDelta) {
        ((TextView) panel.findViewById(R.id.counter_title)).setText(title);
        panel.findViewById(R.id.btn_plus1).setOnClickListener(v -> { tick(v); onDelta.accept(1); });
        panel.findViewById(R.id.btn_plus5).setOnClickListener(v -> { tick(v); onDelta.accept(5); });
        panel.findViewById(R.id.btn_minus1).setOnClickListener(v -> { tick(v); onDelta.accept(-1); });
        return panel.findViewById(R.id.counter_value);
    }

    private static void tick(View v) {
        v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
    }

    /**
     * Refreshes everything shown from the current state, in place.
     *
     * @param summaryCountdown -1 hides Proceed to Summary; 0 shows it unlocked; N > 0 shows it
     *                         dimmed and locked as "Proceed to Summary (N)".
     * @param defenseSec       defense seconds so far, including a stretch in progress.
     */
    public void update(ScoutUiState state, String clockText, int summaryCountdown, int defenseSec) {
        ScoutStage stage = state.stage;
        Alliance alliance = state.deviceAlliance;

        tvTeamNumber.setText(state.teamLabel());
        teamDot.setBackground(circle(state.team != null ? state.team.dotColor : 0xFF9E9E9E));

        String scouterName = state.scouterName;
        if (scouterName != null && !scouterName.trim().isEmpty()) {
            scouterBadge.setVisibility(View.VISIBLE);
            tvScouterName.setText(titleCase(scouterName.replace('_', ' ')));
        } else {
            scouterBadge.setVisibility(View.GONE);
        }

        tvPositionBadge.setText(state.positionLabel);
        tvPositionBadge.setBackground(rounded(allianceColor(alliance), 8));

        tvMatchBadge.setText("Quals " + state.matchId + " - " + MatchClock.stageLabel(stage));
        tvClock.setText(clockText);

        updatePhaseBar(stage, alliance);

        boolean teleop = MatchClock.isTeleopStage(stage);
        tvScored.setText(String.valueOf(teleop ? state.teleopFuelScored : state.autoFuelScored));
        tvMissed.setText(String.valueOf(teleop ? state.teleopFuelMissed : state.autoFuelMissed));

        rowTeleopToggles.setVisibility(teleop ? View.VISIBLE : View.GONE);
        if (teleop) {
            boolean playing = stage != ScoutStage.TeleopOver;
            boolean defending = state.isDefending() && playing;
            tvDefenseLabel.setText(defending ? "Defending " + MatchClock.format(defenseSec) : "Start defense");
            tvDefenseSub.setText(defending ? "Tap to stop" : "Total " + MatchClock.format(defenseSec));
            styleToggle(btnDefense, tvDefenseLabel, tvDefenseSub, defending, 0xFFEBB302, 0xFF000000);

            tvDisabledLabel.setText("Robot disabled: " + (state.disabled ? "Yes" : "No"));
            tvDisabledSub.setText(state.disabled ? "Tap again to undo" : "Tap if it stops moving");
            styleToggle(btnDisabled, tvDisabledLabel, tvDisabledSub, state.disabled, 0xFFB71C1C, 0xFFFFFFFF);

            // Both stop at 0:00.
            btnDefense.setEnabled(playing);
            btnDisabled.setEnabled(playing);
            btnDefense.setAlpha(playing ? 1f : 0.5f);
            btnDisabled.setAlpha(playing ? 1f : 0.5f);
        }

        if (summaryCountdown < 0) {
            proceedBtn.setVisibility(View.GONE);
        } else {
            proceedBtn.setVisibility(View.VISIBLE);
            boolean ready = summaryCountdown == 0;
            proceedBtn.setText(ready ? "Proceed to Summary \u2192" : "Proceed to Summary (" + summaryCountdown + ")");
            proceedBtn.setAlpha(ready ? 1f : 0.5f);
            proceedBtn.setEnabled(ready);
        }
    }

    private void styleToggle(View button, TextView label, TextView sub, boolean on, int onColor, int onText) {
        float density = context.getResources().getDisplayMetrics().density;
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(12 * density);
        if (on) {
            bg.setColor(onColor);
        } else {
            bg.setColor(0xFF2B2B2B);
            bg.setStroke(Math.round(2 * density), 0xFF6B6B6B);
        }
        button.setBackground(bg);
        int text = on ? onText : 0xFFFFFFFF;
        label.setTextColor(text);
        sub.setTextColor((text & 0x00FFFFFF) | 0xD9000000);
    }

    private static android.graphics.drawable.GradientDrawable circle(int color) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    private void buildPhaseBar(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        for (int i = 0; i < MatchClock.TELEOP_PHASES.length; i++) {
            ScoutStage phase = MatchClock.TELEOP_PHASES[i];
            TextView block = new TextView(context);
            block.setText(phaseShortLabel(phase));
            block.setTextColor(0xFFFFFFFF);
            block.setTextSize(14);
            block.setTypeface(null, android.graphics.Typeface.BOLD);
            block.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT,
                    MatchClock.phaseLengthSec(phase));
            if (i > 0) lp.setMarginStart(Math.round(3 * density));
            block.setLayoutParams(lp);
            phaseBar.addView(block);
            phaseBlocks[i] = block;
        }
    }

    private void updatePhaseBar(ScoutStage stage, Alliance alliance) {
        boolean teleop = MatchClock.isTeleopStage(stage);
        phaseBar.setVisibility(teleop ? View.VISIBLE : View.GONE);
        if (!teleop) return;
        int current = -1;
        for (int i = 0; i < MatchClock.TELEOP_PHASES.length; i++) {
            if (MatchClock.TELEOP_PHASES[i] == stage) current = i;
        }
        if (stage == ScoutStage.TeleopOver) current = MatchClock.TELEOP_PHASES.length; // all finished
        float density = context.getResources().getDisplayMetrics().density;
        for (int i = 0; i < phaseBlocks.length; i++) {
            ScoutStage phase = MatchClock.TELEOP_PHASES[i];
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(allianceColor(HubSide.forStage(phase, alliance)));
            bg.setCornerRadius(6 * density);
            if (i == current) bg.setStroke(Math.round(3 * density), 0xFFFFFFFF);
            phaseBlocks[i].setBackground(bg);
            phaseBlocks[i].setAlpha(i == current ? 1f : (i < current ? 0.35f : 0.6f));
        }
    }

    private static String phaseShortLabel(ScoutStage phase) {
        switch (phase) {
            case Transition: return "Trans";
            case Shift1: return "Shift 1";
            case Shift2: return "Shift 2";
            case Shift3: return "Shift 3";
            case Shift4: return "Shift 4";
            case Endgame: return "Endgame";
            default: return "";
        }
    }

    /** Alliance colours used across the scouting screens (red #C8102E, blue #1565C0). */
    public static int allianceColor(Alliance alliance) {
        return alliance == Alliance.BLUE ? 0xFF1565C0 : 0xFFC8102E;
    }

    private android.graphics.drawable.GradientDrawable rounded(int color, int radiusDp) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusDp * context.getResources().getDisplayMetrics().density);
        return d;
    }

    private static String titleCase(String s) {
        StringBuilder sb = new StringBuilder();
        for (String word : s.split(" ")) {
            if (word.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.toString();
    }
}
