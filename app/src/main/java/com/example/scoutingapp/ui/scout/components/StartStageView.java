package com.example.scoutingapp.ui.scout.components;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.scoutingapp.R;

/**
 * Start screen: FUEL preload (0-10) and On Field (Yes/No). Nothing is picked at first.
 * ▶ starts the AUTO clock once both are answered and the robot is on the field. If On Field is
 * No, ▶ is hidden and "Robot not on field: go to summary" appears instead, behind a warning.
 */
public class StartStageView {

    public interface Callbacks {
        void onPreload(int count);
        void onOnField(boolean onField);
        void onPlay();
        void onNotOnFieldConfirmed();
    }

    private static final int ACCENT = 0xFFEBB302;
    private static final int GRAY = 0xFF6B6B6B;

    private final Context context;
    public final View root;

    public StartStageView(Context context, ViewGroup container, String teamLabel, int teamDotColor, int matchId,
                           String positionLabel, String clockText, String scouterName,
                           Integer preloadCount, Boolean onField, Callbacks cb) {
        this.context = context;
        this.root = LayoutInflater.from(context).inflate(R.layout.stage_start, container, false);

        ((TextView) root.findViewById(R.id.tv_team_number)).setText(teamLabel);
        root.findViewById(R.id.team_dot).setBackground(circle(teamDotColor));

        View scouterBadge = root.findViewById(R.id.badge_scouter);
        if (scouterName != null && !scouterName.trim().isEmpty()) {
            scouterBadge.setVisibility(View.VISIBLE);
            ((TextView) root.findViewById(R.id.tv_scouter_name)).setText(titleCase(scouterName.replace('_', ' ')));
        } else {
            scouterBadge.setVisibility(View.GONE);
        }

        boolean isRed = positionLabel != null && positionLabel.toLowerCase().startsWith("red");
        TextView positionBadge = root.findViewById(R.id.tv_position_badge);
        positionBadge.setText(positionLabel);
        positionBadge.setBackground(rounded(isRed ? 0xFFDC143C : 0xFF1565C0, 8));

        ((TextView) root.findViewById(R.id.tv_match_badge)).setText("Quals " + matchId + " - Start");
        ((TextView) root.findViewById(R.id.tv_clock)).setText(clockText);

        boolean notOnField = Boolean.FALSE.equals(onField);
        boolean ready = preloadCount != null && Boolean.TRUE.equals(onField);

        // ▶ : hidden when the robot isn't on the field, grey until everything is answered.
        TextView btnPlay = root.findViewById(R.id.btn_play);
        btnPlay.setVisibility(notOnField ? View.INVISIBLE : View.VISIBLE);
        btnPlay.setTextColor(ready ? Color.BLACK : 0xFF9E9E9E);
        btnPlay.setBackground(rounded(ready ? ACCENT : GRAY, 8));
        btnPlay.setOnClickListener(v -> {
            if (ready) cb.onPlay();
            else showMissing(preloadCount == null);
        });

        // Preload chips 0..10
        View preloadGroup = root.findViewById(R.id.group_preload);
        preloadGroup.setAlpha(notOnField ? 0.35f : 1f);
        LinearLayout chips = root.findViewById(R.id.preload_chips);
        float density = context.getResources().getDisplayMetrics().density;
        for (int n = 0; n <= 10; n++) {
            final int count = n;
            boolean selected = preloadCount != null && preloadCount == n;
            TextView chip = new TextView(context);
            chip.setText(String.valueOf(n));
            chip.setGravity(Gravity.CENTER);
            chip.setTextSize(16);
            chip.setTypeface(null, android.graphics.Typeface.BOLD);
            chip.setTextColor(selected ? Color.BLACK : Color.WHITE);
            chip.setBackground(rounded(selected ? ACCENT : GRAY, 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.round(56 * density),
                    LinearLayout.LayoutParams.MATCH_PARENT);
            if (n > 0) lp.setMarginStart(Math.round(8 * density));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> cb.onPreload(count));
            chips.addView(chip);
        }

        // On Field Yes/No
        View selectorOnField = root.findViewById(R.id.selector_on_field);
        ((TextView) selectorOnField.findViewById(R.id.selector_label)).setText("On Field");
        TextView yes = selectorOnField.findViewById(R.id.btn_yes);
        TextView no = selectorOnField.findViewById(R.id.btn_no);
        styleOption(yes, Boolean.TRUE.equals(onField));
        styleOption(no, notOnField);
        yes.setOnClickListener(v -> cb.onOnField(true));
        no.setOnClickListener(v -> cb.onOnField(false));

        // Not on field: go to summary, after a warning.
        TextView btnNotOnField = root.findViewById(R.id.btn_not_on_field);
        btnNotOnField.setVisibility(notOnField ? View.VISIBLE : View.GONE);
        btnNotOnField.setOnClickListener(v -> new AlertDialog.Builder(context)
                .setTitle("Are you sure this robot is not on the field?")
                .setMessage("Match " + matchId + ", " + teamLabel + ". AUTO and TELEOP are skipped and you go straight to the summary.")
                .setNegativeButton("No, go back", null)
                .setPositiveButton("Yes, go to summary", (d, w) -> cb.onNotOnFieldConfirmed())
                .show());
    }

    private void styleOption(TextView view, boolean selected) {
        view.setBackground(rounded(selected ? ACCENT : GRAY, 8));
        view.setTextColor(selected ? Color.BLACK : Color.WHITE);
    }

    private void showMissing(boolean preloadMissing) {
        new AlertDialog.Builder(context)
                .setTitle("Selection Required")
                .setMessage(preloadMissing
                        ? "Please pick the FUEL Preload and On Field before starting the match."
                        : "Please pick On Field before starting the match.")
                .setPositiveButton("OK", null)
                .show();
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusDp * context.getResources().getDisplayMetrics().density);
        return d;
    }

    private static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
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
