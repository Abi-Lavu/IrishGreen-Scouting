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

public class MainScoutingStageView {

    public interface OnTimeUpdate {
        void update(String action, long additionalMs);
    }

    public final View root;

    private final Context context;
    private final TextView tvTeamNumber;
    private final View scouterBadge;
    private final TextView tvScouterName;
    private final TextView tvPositionBadge;
    private final TextView tvMatchBadge;
    private final TextView tvClock;
    private final TextView proceedBtn;
    private final LinearLayout phaseBar;
    private final TextView[] phaseBlocks = new TextView[MatchClock.TELEOP_PHASES.length];

    private Runnable onProceedToSummary;

    public MainScoutingStageView(Context context, ViewGroup container, String teamLabel, int matchId,
                                  String positionLabel, ScoutStage stage, Alliance alliance, String clockText,
                                  String scouterName, int summaryCountdown,
                                  OnTimeUpdate onTimeUpdate, Runnable onProceedToSummary) {
        this.context = context;
        this.onProceedToSummary = onProceedToSummary;
        root = LayoutInflater.from(context).inflate(R.layout.stage_main_scouting, container, false);

        tvTeamNumber = root.findViewById(R.id.tv_team_number);
        scouterBadge = root.findViewById(R.id.badge_scouter);
        tvScouterName = root.findViewById(R.id.tv_scouter_name);
        tvPositionBadge = root.findViewById(R.id.tv_position_badge);
        tvMatchBadge = root.findViewById(R.id.tv_match_badge);
        tvClock = root.findViewById(R.id.tv_clock);
        proceedBtn = root.findViewById(R.id.btn_proceed);
        phaseBar = root.findViewById(R.id.phase_bar);
        buildPhaseBar(context);

        proceedBtn.setOnClickListener(v -> {
            if (this.onProceedToSummary != null) this.onProceedToSummary.run();
        });

        LinearLayout holdButtonsContainer = root.findViewById(R.id.hold_timer_buttons_container);
        holdButtonsContainer.addView(makeSpacedHoldButton(context, "Intake", 0xFFEBB302, android.graphics.Color.BLACK,
                ms -> onTimeUpdate.update("intake", ms), false));
        holdButtonsContainer.addView(makeSpacedHoldButton(context, "Shoot", 0xFFEBB302, android.graphics.Color.BLACK,
                ms -> onTimeUpdate.update("shoot", ms), true));
        holdButtonsContainer.addView(makeSpacedHoldButton(context, "Defend", 0xFF6B6B6B, android.graphics.Color.WHITE,
                ms -> onTimeUpdate.update("defend", ms), true));

        update(teamLabel, matchId, positionLabel, stage, alliance, clockText, scouterName, summaryCountdown, onProceedToSummary);
    }

    /**
     * Refreshes the cosmetic/text parts of this view (team, badges, clock, phase bar, summary
     * button) in place, without touching the hold-timer buttons or their view instances. Call this
     * instead of constructing a new MainScoutingStageView when the stage "kind" hasn't changed
     * (e.g. on a clock tick, or when moving between TELEOP phases), so an in-progress button hold
     * is not interrupted by a view teardown.
     *
     * @param summaryCountdown -1 hides the Go to summary button; 0 shows it unlocked; N > 0 shows
     *                         it disabled as "Go to summary in N s".
     */
    public void update(String teamLabel, int matchId, String positionLabel, ScoutStage stage, Alliance alliance,
                       String clockText, String scouterName, int summaryCountdown, Runnable onProceedToSummary) {
        this.onProceedToSummary = onProceedToSummary;

        tvTeamNumber.setText(teamLabel);

        if (scouterName != null && !scouterName.trim().isEmpty()) {
            scouterBadge.setVisibility(View.VISIBLE);
            tvScouterName.setText(titleCase(scouterName.replace('_', ' ')));
        } else {
            scouterBadge.setVisibility(View.GONE);
        }

        tvPositionBadge.setText(positionLabel);
        tvPositionBadge.setBackground(rounded(allianceColor(alliance), 8));

        tvMatchBadge.setText("Quals " + matchId + " - " + MatchClock.stageLabel(stage));
        tvClock.setText(clockText);

        updatePhaseBar(stage, alliance);

        if (summaryCountdown < 0) {
            proceedBtn.setVisibility(View.GONE);
        } else {
            proceedBtn.setVisibility(View.VISIBLE);
            boolean ready = summaryCountdown == 0;
            proceedBtn.setText(ready ? "Go to summary" : "Go to summary in " + summaryCountdown + " s");
            proceedBtn.setTextColor(ready ? 0xFF000000 : 0xFFAAAAAA);
            proceedBtn.setBackground(rounded(ready ? 0xFFEBB302 : 0xFF555555, 12));
            proceedBtn.setEnabled(ready);
        }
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

    private HoldTimerButtonView makeSpacedHoldButton(Context context, String label, int bgColor, int textColor,
                                                      HoldTimerButtonView.OnTimeUpdate listener, boolean marginStart) {
        HoldTimerButtonView button = new HoldTimerButtonView(context, label, bgColor, textColor);
        button.setOnTimeUpdate(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (marginStart) params.setMarginStart(Math.round(16 * context.getResources().getDisplayMetrics().density));
        button.setLayoutParams(params);
        return button;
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
