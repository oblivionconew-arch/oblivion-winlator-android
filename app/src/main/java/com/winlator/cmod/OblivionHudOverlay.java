package com.winlator.cmod;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.winlator.cmod.core.AppUtils;
import com.winlator.cmod.widget.TouchpadView;
import com.winlator.cmod.xserver.XKeycode;
import com.winlator.cmod.xserver.XServer;

public final class OblivionHudOverlay {
    private OblivionHudOverlay() {}

    public static void attach(final XServerDisplayActivity activity, final FrameLayout rootView, final XServer xServer) {
        if (activity == null || rootView == null || xServer == null) return;

        final float density = activity.getResources().getDisplayMetrics().density;
        final int padH = (int) (12 * density);
        final int padV = (int) (8 * density);
        final int margin = (int) (6 * density);

        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setGravity(Gravity.END);
        bar.setFocusable(false);
        bar.setFocusableInTouchMode(false);

        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END
        );
        barLp.topMargin = (int) (12 * density);
        barLp.rightMargin = (int) (12 * density);

        final TextView btnKeyboard = makeButton(activity, "TECLADO", 0xCC1B1B24, 0xFFD4AF37, padH, padV, margin);
        final TextView btnEnter = makeButton(activity, "ENTER", 0xCC1B1B24, 0xFF90CAF9, padH, padV, margin);
        final TextView btnJump = makeButton(activity, "PULAR: OFF", 0xCC1B1B24, 0xFFBBBBBB, padH, padV, margin);
        final TextView btnSkill = makeButton(activity, "SKILL: OFF", 0xCC1B1B24, 0xFFBBBBBB, padH, padV, margin);

        final Runnable refreshStates = () -> {
            if (TouchpadView.sOblivionJumpMode) {
                btnJump.setText("PULAR: ON");
                stylePill(btnJump, 0xE6B71C1C, 0xFFFFD54F, density);
            } else {
                btnJump.setText("PULAR: OFF");
                stylePill(btnJump, 0xCC1B1B24, 0xFF888888, density);
            }

            if (TouchpadView.sOblivionRightClickMode) {
                btnSkill.setText("SKILL: ON");
                stylePill(btnSkill, 0xE60D47A1, 0xFF4FC3F7, density);
            } else {
                btnSkill.setText("SKILL: OFF");
                stylePill(btnSkill, 0xCC1B1B24, 0xFF888888, density);
            }
        };

        btnKeyboard.setOnClickListener(v -> AppUtils.showKeyboard(activity));

        btnEnter.setOnClickListener(v -> {
            xServer.injectKeyPress(XKeycode.KEY_ENTER);
            new Handler(Looper.getMainLooper()).postDelayed(() -> xServer.injectKeyRelease(XKeycode.KEY_ENTER), 60);
        });

        btnJump.setOnClickListener(v -> {
            TouchpadView.sOblivionJumpMode = !TouchpadView.sOblivionJumpMode;
            if (TouchpadView.sOblivionJumpMode) {
                TouchpadView.sOblivionRightClickMode = false;
            }
            refreshStates.run();
        });

        btnSkill.setOnClickListener(v -> {
            TouchpadView.sOblivionRightClickMode = !TouchpadView.sOblivionRightClickMode;
            if (TouchpadView.sOblivionRightClickMode) {
                TouchpadView.sOblivionJumpMode = false;
            }
            refreshStates.run();
        });

        refreshStates.run();

        bar.addView(btnKeyboard);
        bar.addView(btnEnter);
        bar.addView(btnJump);
        bar.addView(btnSkill);

        rootView.addView(bar, barLp);
    }

    private static TextView makeButton(XServerDisplayActivity activity, String label, int bgColor, int strokeColor, int padH, int padV, int margin) {
        float density = activity.getResources().getDisplayMetrics().density;
        TextView tv = new TextView(activity);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setPadding(padH, padV, padH, padV);
        tv.setGravity(Gravity.CENTER);
        tv.setFocusable(false);
        tv.setFocusableInTouchMode(false);
        stylePill(tv, bgColor, strokeColor, density);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = margin;
        tv.setLayoutParams(lp);
        return tv;
    }

    private static void stylePill(TextView tv, int bgColor, int strokeColor, float density) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(10 * density);
        gd.setStroke((int) Math.max(1, 1.5f * density), strokeColor);
        tv.setBackground(gd);
    }
}
