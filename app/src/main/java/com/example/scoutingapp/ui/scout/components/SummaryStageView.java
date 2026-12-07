package com.example.scoutingapp.ui.scout.components;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.example.scoutingapp.R;
import com.example.scoutingapp.ui.scout.MatchResult;
import com.example.scoutingapp.ui.scout.ScoutUiState;
import com.example.scoutingapp.ui.scout.ScoutViewModel.Count;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

/**
 * Match summary. When the robot played: correct the FUEL counts and LEAVE, then answer the
 * endgame, drove-through, rating, alliance FUEL score and match result questions. Nothing
 * is pre-filled (except Defense effectiveness = N/A when no defense was timed), and every
 * unanswered field shows its own "Required before submitting" hint, like the current app.
 *
 * When the robot was not on the field, only the alliance FUEL score and match result are asked.
 */
public class SummaryStageView {

    public interface Callbacks {
        void onAdjustCount(Count which, int delta);
        void onLeave(boolean v);
        void onPark(boolean v);
        void onConnectionAttempted(boolean v);
        void onConnectionSucceeded(boolean v);
        void onBump(boolean v);
        void onTrench(boolean v);
        void onDriverSkill(int v);
        /** 1-5, or ScoutUiState.DEFENSE_NA. */
        void onDefenseRating(int v);
        void onDriveTeamBehavior(int v);
        void onAllianceAutoFuel(String v);
        void onAllianceTeleopFuel(String v);
        void onMatchResult(MatchResult v);
        void onSubmit();
    }

    private static final int[] RATING_COLORS = {0xFFDC143C, 0xFFB05A2A, 0xFFEBB302, 0xFF7CB342, 0xFF4CAF50};
    private static final int ACCENT = 0xFFEBB302;
    private static final int TOGGLE_GRAY = 0xFF6B6B6B;
    private static final int UNSELECTED = 0xFF555555;
    private static final int GREEN = 0xFF4CAF50;
    private static final int RED = 0xFFDC143C;
    private static final int TEXT_DIM = 0xFFAAAAAA;

    public final View root;
    private final Context context;
    private final int allianceLight;
    private final Callbacks callbacks;

    private final CountRow autoScored, autoMissed, teleopScored, teleopMissed;
    private final YesNoRow leave, park, connAttempted, connSucceeded, bump, trench;
    private final RatingCard driverSkill, defense, behavior;
    private final TextInputEditText etAutoFuel, etTeleopFuel;
    private final TextView tvFuelTotal, tvFuelHint;
    private final TextView btnWin, btnLoss, btnTie, tvResultHint;
    private final MaterialButton btnSubmit;
    private final ProgressBar progressSubmitting;
    private final TextView tvSubmitLockedHint;

    private boolean suppressTextEvents = false;

    public SummaryStageView(Context context, ViewGroup container, ScoutUiState state, Callbacks callbacks) {
        this.context = context;
        this.callbacks = callbacks;
        root = LayoutInflater.from(context).inflate(R.layout.stage_summary, container, false);

        String positionLabel = state.positionLabel != null ? state.positionLabel : "";
        boolean isRed = positionLabel.toLowerCase().startsWith("red");
        allianceLight = isRed ? 0xFFFF5252 : 0xFF42A5F5;

        root.findViewById(R.id.banner).setBackgroundColor(isRed ? 0xFFDC143C : 0xFF1565C0);
        ((TextView) root.findViewById(R.id.tv_position_label)).setText(positionLabel.toUpperCase());
        ((TextView) root.findViewById(R.id.tv_team_banner)).setText(state.teamLabel());
        ((TextView) root.findViewById(R.id.tv_quals_badge)).setText("QUALS " + state.matchId);
        int dotColor = state.team != null ? state.team.dotColor : 0xFF9E9E9E;
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(dotColor);
        dot.setStroke(dp(2), 0xCCFFFFFF);
        root.findViewById(R.id.team_dot).setBackground(dot);

        autoScored = new CountRow(R.id.count_auto_scored, "FUEL scored", Count.AUTO_SCORED);
        autoMissed = new CountRow(R.id.count_auto_missed, "FUEL missed", Count.AUTO_MISSED);
        teleopScored = new CountRow(R.id.count_teleop_scored, "FUEL scored", Count.TELEOP_SCORED);
        teleopMissed = new CountRow(R.id.count_teleop_missed, "FUEL missed", Count.TELEOP_MISSED);

        leave = new YesNoRow(R.id.q_leave, "LEAVE", callbacks::onLeave);
        park = new YesNoRow(R.id.q_park, "PARK", callbacks::onPark);
        connAttempted = new YesNoRow(R.id.q_connection_attempted, "Connection attempted", callbacks::onConnectionAttempted);
        connSucceeded = new YesNoRow(R.id.q_connection_succeeded, "Connection succeeded", callbacks::onConnectionSucceeded);
        bump = new YesNoRow(R.id.q_bump, "Over the bump", callbacks::onBump);
        trench = new YesNoRow(R.id.q_trench, "Under the trench", callbacks::onTrench);

        driverSkill = new RatingCard(R.id.rating_driver_skill, "DRIVER SKILL", "Poor", "Excellent", false, callbacks::onDriverSkill);
        defense = new RatingCard(R.id.rating_defense, "DEFENSE EFFECTIVENESS", "Not effective", "Shut them down", true, callbacks::onDefenseRating);
        behavior = new RatingCard(R.id.rating_behavior, "DRIVE TEAM BEHAVIOR", "Poor sportsmanship", "Respectful", false, callbacks::onDriveTeamBehavior);

        etAutoFuel = root.findViewById(R.id.et_auto_fuel_score);
        etTeleopFuel = root.findViewById(R.id.et_teleop_fuel_score);
        tvFuelTotal = root.findViewById(R.id.tv_fuel_total);
        tvFuelHint = root.findViewById(R.id.tv_fuel_required_hint);
        etAutoFuel.addTextChangedListener(digitsOnlyWatcher(callbacks::onAllianceAutoFuel));
        etTeleopFuel.addTextChangedListener(digitsOnlyWatcher(callbacks::onAllianceTeleopFuel));

        btnWin = root.findViewById(R.id.btn_result_win);
        btnLoss = root.findViewById(R.id.btn_result_loss);
        btnTie = root.findViewById(R.id.btn_result_tie);
        tvResultHint = root.findViewById(R.id.tv_result_required_hint);
        btnWin.setOnClickListener(v -> callbacks.onMatchResult(MatchResult.WIN));
        btnLoss.setOnClickListener(v -> callbacks.onMatchResult(MatchResult.LOSS));
        btnTie.setOnClickListener(v -> callbacks.onMatchResult(MatchResult.TIE));

        btnSubmit = root.findViewById(R.id.btn_submit);
        progressSubmitting = root.findViewById(R.id.progress_submitting);
        tvSubmitLockedHint = root.findViewById(R.id.tv_submit_locked_hint);
        btnSubmit.setOnClickListener(v -> callbacks.onSubmit());

        if (!state.robotPlayed()) {
            // No-show: only the alliance FUEL score and match result, centred.
            root.findViewById(R.id.col_left).setVisibility(View.GONE);
            root.findViewById(R.id.col_middle).setVisibility(View.GONE);
            View right = root.findViewById(R.id.col_right);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(420), ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(36);
            right.setLayoutParams(lp);
            ((LinearLayout) root.findViewById(R.id.summary_body)).setGravity(Gravity.CENTER_HORIZONTAL);
            ((TextView) root.findViewById(R.id.tv_summary_title)).setText("MATCH SUMMARY · NOT ON FIELD");
        }

        render(state);
    }

    /** Refresh every field from the current state (called on each state change). */
    public void render(ScoutUiState s) {
        if (s.robotPlayed()) {
            autoScored.bind(s.autoFuelScored);
            autoMissed.bind(s.autoFuelMissed);
            teleopScored.bind(s.teleopFuelScored);
            teleopMissed.bind(s.teleopFuelMissed);
            leave.bind(s.autoLeave, false);
            park.bind(s.park, false);
            connAttempted.bind(s.connectionAttempted, false);
            // "No" attempt locks Succeeded to No; switching back to Yes unlocks it.
            connSucceeded.bind(s.effectiveConnectionSucceeded(), Boolean.FALSE.equals(s.connectionAttempted));
            bump.bind(s.bump, false);
            trench.bind(s.trench, false);
            driverSkill.bind(s.driverSkill);
            defense.bind(s.defenseRating);
            behavior.bind(s.driveTeamBehavior);
        }

        setTextIfDifferent(etAutoFuel, s.allianceAutoFuel);
        setTextIfDifferent(etTeleopFuel, s.allianceTeleopFuel);
        tvFuelTotal.setText((parseIntOrZero(s.allianceAutoFuel) + parseIntOrZero(s.allianceTeleopFuel)) + " FUEL");
        tvFuelTotal.setTextColor(allianceLight);
        tvFuelHint.setVisibility(s.allianceFuelFilled() ? View.GONE : View.VISIBLE);

        styleResult(btnWin, s.matchResult == MatchResult.WIN, GREEN, Color.BLACK);
        styleResult(btnLoss, s.matchResult == MatchResult.LOSS, RED, Color.WHITE);
        styleResult(btnTie, s.matchResult == MatchResult.TIE, ACCENT, Color.BLACK);
        tvResultHint.setVisibility(s.matchResult == null ? View.VISIBLE : View.GONE);

        boolean canSubmit = s.canSubmit();
        btnSubmit.setEnabled(!s.isSubmitting && canSubmit);
        btnSubmit.setText(s.isSubmitting ? "Submitting..." : "Submit Match Data");
        progressSubmitting.setVisibility(s.isSubmitting ? View.VISIBLE : View.GONE);
        tvSubmitLockedHint.setVisibility((!canSubmit && !s.isSubmitting) ? View.VISIBLE : View.GONE);
    }

    // ── Rows ──────────────────────────────────────────────────────────────────

    private class CountRow {
        final TextView value;

        CountRow(int id, String label, Count which) {
            View row = root.findViewById(id);
            ((TextView) row.findViewById(R.id.count_label)).setText(label);
            value = row.findViewById(R.id.count_value);
            row.findViewById(R.id.count_minus).setOnClickListener(v -> callbacks.onAdjustCount(which, -1));
            row.findViewById(R.id.count_plus).setOnClickListener(v -> callbacks.onAdjustCount(which, 1));
        }

        void bind(int count) {
            value.setText(String.valueOf(count));
        }
    }

    private class YesNoRow {
        final View row;
        final TextView yes, no, hint;
        boolean locked = false;

        YesNoRow(int id, String label, java.util.function.Consumer<Boolean> onPick) {
            View holder = root.findViewById(id);
            row = holder.findViewById(R.id.yn_row);
            ((TextView) holder.findViewById(R.id.yn_label)).setText(label);
            yes = holder.findViewById(R.id.yn_yes);
            no = holder.findViewById(R.id.yn_no);
            hint = holder.findViewById(R.id.yn_hint);
            yes.setOnClickListener(v -> { if (!locked) onPick.accept(true); });
            no.setOnClickListener(v -> { if (!locked) onPick.accept(false); });
        }

        void bind(Boolean value, boolean locked) {
            this.locked = locked;
            styleToggle(yes, Boolean.TRUE.equals(value));
            styleToggle(no, Boolean.FALSE.equals(value));
            row.setAlpha(locked ? 0.4f : 1f);
            hint.setVisibility(value == null && !locked ? View.VISIBLE : View.GONE);
        }
    }

    private class RatingCard {
        final LinearLayout buttons;
        final TextView hint;
        final boolean withNa;
        final java.util.function.IntConsumer onPick;

        RatingCard(int id, String title, String low, String high, boolean withNa, java.util.function.IntConsumer onPick) {
            View holder = root.findViewById(id);
            ((TextView) holder.findViewById(R.id.rating_title)).setText(title);
            ((TextView) holder.findViewById(R.id.rating_low)).setText(low);
            ((TextView) holder.findViewById(R.id.rating_high)).setText(high);
            buttons = holder.findViewById(R.id.rating_row);
            hint = holder.findViewById(R.id.rating_hint);
            this.withNa = withNa;
            this.onPick = onPick;
        }

        void bind(Integer value) {
            buttons.removeAllViews();
            if (withNa) {
                // N/A sits to the left of 1.
                boolean na = value != null && value == ScoutUiState.DEFENSE_NA;
                TextView btn = pill("N/A", na ? ACCENT : UNSELECTED, na ? Color.BLACK : TEXT_DIM, 18, 1.3f);
                btn.setOnClickListener(v -> onPick.accept(ScoutUiState.DEFENSE_NA));
                buttons.addView(btn);
            }
            for (int i = 1; i <= 5; i++) {
                boolean on = value != null && value != ScoutUiState.DEFENSE_NA && i <= value;
                TextView btn = pill(String.valueOf(i), on ? RATING_COLORS[i - 1] : UNSELECTED,
                        on ? Color.BLACK : TEXT_DIM, 22, 1f);
                final int level = i;
                btn.setOnClickListener(v -> onPick.accept(level));
                buttons.addView(btn);
            }
            hint.setVisibility(value == null ? View.VISIBLE : View.GONE);
        }
    }

    // ── Styling helpers ───────────────────────────────────────────────────────

    private void styleToggle(TextView view, boolean selected) {
        view.setBackground(rounded(selected ? ACCENT : TOGGLE_GRAY, 8));
        view.setTextColor(selected ? Color.BLACK : Color.WHITE);
    }

    private void styleResult(TextView btn, boolean selected, int selectedColor, int textColorWhenSelected) {
        btn.setBackground(rounded(selected ? selectedColor : UNSELECTED, 8));
        btn.setTextColor(selected ? textColorWhenSelected : TEXT_DIM);
    }

    private TextView pill(String text, int bgColor, int textColor, float textSize, float weight) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(textColor);
        tv.setTextSize(textSize);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setBackground(rounded(bgColor, 8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, weight);
        params.setMarginEnd(dp(6));
        tv.setLayoutParams(params);
        return tv;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radiusDp));
        return bg;
    }

    private int dp(int v) {
        return Math.round(v * context.getResources().getDisplayMetrics().density);
    }

    private void setTextIfDifferent(TextInputEditText et, String value) {
        String v = value != null ? value : "";
        if (!et.getText().toString().equals(v)) {
            suppressTextEvents = true;
            et.setText(v);
            et.setSelection(v.length());
            suppressTextEvents = false;
        }
    }

    private TextWatcher digitsOnlyWatcher(java.util.function.Consumer<String> consumer) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (suppressTextEvents) return;
                String text = s.toString();
                if (text.chars().allMatch(Character::isDigit)) consumer.accept(text);
            }
        };
    }

    private static int parseIntOrZero(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }
}
