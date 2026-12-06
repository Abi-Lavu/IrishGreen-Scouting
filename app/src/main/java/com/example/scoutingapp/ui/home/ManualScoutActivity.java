package com.example.scoutingapp.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.lifecycle.ViewModelProvider;

import com.example.scoutingapp.R;
import com.example.scoutingapp.data.config.DeviceConfigStore;
import com.example.scoutingapp.data.config.Team;
import com.example.scoutingapp.ui.scout.Alliance;
import com.example.scoutingapp.ui.scout.ScoutActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

public class ManualScoutActivity extends AppCompatActivity {

    private ManualScoutViewModel viewModel;
    /** Fixed event key stored with each match until step 9 replaces the upload format. */
    private static final String EVENT_KEY = "built";

    private static final int TEAMS_PER_ROW = 4;

    private LinearLayout teamGrid;
    private LinearLayout allianceRow;
    private View warningAlreadyScouted;
    private TextView tvWarningDetail;
    private MaterialButton btnStart;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manual_scout);

        DeviceConfigStore configStore = new DeviceConfigStore(this);
        viewModel = new ViewModelProvider(this, ManualScoutViewModel.factory(configStore))
                .get(ManualScoutViewModel.class);

        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        teamGrid = findViewById(R.id.grid_team);
        allianceRow = findViewById(R.id.row_alliance);
        warningAlreadyScouted = findViewById(R.id.warning_already_scouted);
        tvWarningDetail = findViewById(R.id.tv_warning_detail);
        btnStart = findViewById(R.id.btn_start_scouting);

        TextInputEditText etMatch = findViewById(R.id.et_match_number);
        TextInputEditText etScouter = findViewById(R.id.et_scouter_name);

        ManualScoutState initial = viewModel.state.getValue();
        if (initial != null && initial.scouterName != null) etScouter.setText(initial.scouterName);

        etMatch.addTextChangedListener(watcherFor(viewModel::onMatchIdChange));
        etScouter.addTextChangedListener(watcherFor(viewModel::onScouterNameChange));

        btnStart.setOnClickListener(v -> {
            ManualScoutState s = viewModel.state.getValue();
            if (s == null || !s.canSubmit) return;
            Integer matchId = parseIntOrNull(s.matchId);
            if (matchId == null || s.team == null) return;
            viewModel.rememberScouterName();

            Intent intent = new Intent(this, ScoutActivity.class);
            intent.putExtra(ScoutActivity.EXTRA_MATCH_ID, matchId);
            intent.putExtra(ScoutActivity.EXTRA_TEAM, s.team.name());
            intent.putExtra(ScoutActivity.EXTRA_SCOUTER_NAME, s.scouterName == null ? "" : s.scouterName.trim());
            intent.putExtra(ScoutActivity.EXTRA_POSITION, allianceLabel(s.alliance));
            intent.putExtra(ScoutActivity.EXTRA_COMPETITION, EVENT_KEY);
            intent.putExtra(ScoutActivity.EXTRA_RESUME, false);
            startActivity(intent);
        });

        viewModel.state.observe(this, this::render);
    }

    private void render(ManualScoutState s) {
        if (s == null) return;

        populateTeams(s.team);
        populateAlliances(s.alliance);
        if (s.alreadyScouted) {
            tvWarningDetail.setText("Match " + s.matchId.trim() + " \u00B7 " + s.team.label
                    + " was saved here earlier. Check the match number, or tap Start Scouting to scout it again.");
            warningAlreadyScouted.setVisibility(View.VISIBLE);
        } else {
            warningAlreadyScouted.setVisibility(View.GONE);
        }
        btnStart.setEnabled(s.canSubmit);
    }

    private void populateTeams(Team selected) {
        teamGrid.removeAllViews();
        Team[] teams = Team.values();
        for (int start = 0; start < teams.length; start += TEAMS_PER_ROW) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(56));
            if (start > 0) rowParams.topMargin = dp(10);
            row.setLayoutParams(rowParams);
            for (int i = start; i < start + TEAMS_PER_ROW; i++) {
                if (i < teams.length) {
                    Team team = teams[i];
                    boolean isSelected = team == selected;
                    // Selected outline uses the team colour; grey teams use the app accent instead.
                    int accent = team.hasColor() ? team.dotColor : getColor(R.color.accent);
                    TextView chip = makeChip(team.label, accent, isSelected, getColor(R.color.text));
                    chip.setText(withDot(team.label, team.dotColor));
                    chip.setOnClickListener(v -> viewModel.onTeamChange(team));
                    row.addView(chip);
                } else {
                    View spacer = new View(this);
                    spacer.setLayoutParams(chipParams());
                    row.addView(spacer);
                }
            }
            teamGrid.addView(row);
        }
    }

    /** "●  Label", with the dot drawn in the team colour so it sits right beside the name. */
    private static CharSequence withDot(String label, int dotColor) {
        android.text.SpannableString text = new android.text.SpannableString("\u25CF  " + label);
        text.setSpan(new android.text.style.ForegroundColorSpan(dotColor), 0, 1,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private static String allianceLabel(Alliance alliance) {
        return alliance == Alliance.RED ? "Red" : "Blue";
    }

    private void populateAlliances(Alliance selected) {
        allianceRow.removeAllViews();
        for (Alliance alliance : Alliance.values()) {
            int accentColor = getColor(alliance == Alliance.RED ? R.color.alliance_red : R.color.alliance_blue);
            TextView chip = makeChip(allianceLabel(alliance), accentColor, alliance == selected, accentColor);
            chip.setOnClickListener(v -> viewModel.onAllianceChange(alliance));
            allianceRow.addView(chip);
        }
    }

    /** A selectable chip in the same style as the original alliance picker. */
    private TextView makeChip(String label, int accentColor, boolean isSelected, int selectedTextColor) {
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setGravity(android.view.Gravity.CENTER);
        chip.setTextSize(16);
        chip.setTextColor(isSelected ? selectedTextColor : getColor(R.color.text_dim));
        chip.setTypeface(null, isSelected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor(isSelected ? withAlpha(accentColor, 46) : getColor(R.color.surface));
        bg.setStroke(dp(isSelected ? 2 : 1), isSelected ? accentColor : 0xFF555555);
        chip.setBackground(bg);
        chip.setLayoutParams(chipParams());
        return chip;
    }

    private LinearLayout.LayoutParams chipParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        params.setMarginEnd(dp(10));
        return params;
    }

    private int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static Integer parseIntOrNull(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return null; }
    }

    private interface StringConsumer { void accept(String value); }

    private static TextWatcher watcherFor(StringConsumer consumer) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { consumer.accept(s.toString()); }
        };
    }
}
