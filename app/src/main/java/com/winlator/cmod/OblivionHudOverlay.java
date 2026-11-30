package com.winlator.cmod;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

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
        final Handler uiHandler = new Handler(Looper.getMainLooper());

        // 1. Barra flutuante de digitacao (100% compativel com Samsung Keyboard / Gboard / Android 16)
        final LinearLayout inputBar = new LinearLayout(activity);
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setGravity(Gravity.CENTER_VERTICAL);
        inputBar.setPadding((int) (10 * density), (int) (6 * density), (int) (10 * density), (int) (6 * density));
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(0xEE14141C);
        barBg.setCornerRadius(12 * density);
        barBg.setStroke((int) Math.max(1, 1.5f * density), 0xFFD4AF37);
        inputBar.setBackground(barBg);
        inputBar.setVisibility(View.GONE);

        final EditText editText = new EditText(activity);
        editText.setHint("Digite aqui (Login / Senha / Chat)...");
        editText.setHintTextColor(0xFF9999AA);
        editText.setTextColor(Color.WHITE);
        editText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        editText.setSingleLine(true);
        editText.setBackgroundColor(Color.TRANSPARENT);
        editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editText.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editText.setPadding((int) (8 * density), (int) (6 * density), (int) (8 * density), (int) (6 * density));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams((int) (260 * density), LinearLayout.LayoutParams.WRAP_CONTENT);
        editText.setLayoutParams(etLp);

        final TextView btnBksp = makeInlineButton(activity, "DEL", 0xCC332222, 0xFFEF9A9A, density);
        final TextView btnSend = makeInlineButton(activity, "ENVIAR", 0xE6B71C1C, 0xFFFFD54F, density);
        final TextView btnClose = makeInlineButton(activity, "X", 0xCC22222E, 0xFFAAAAAA, density);

        inputBar.addView(editText);
        inputBar.addView(btnBksp);
        inputBar.addView(btnSend);
        inputBar.addView(btnClose);

        FrameLayout.LayoutParams inputBarLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL
        );
        inputBarLp.topMargin = (int) (10 * density);

        final Runnable hideInputBar = () -> {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(editText.getWindowToken(), 0);
                imm.hideSoftInputFromWindow(rootView.getWindowToken(), 0);
            }
            editText.clearFocus();
            inputBar.setVisibility(View.GONE);
            rootView.requestFocus();
        };

        final Runnable sendCurrentText = () -> {
            final String text = editText.getText() != null ? editText.getText().toString() : "";
            editText.setText("");
            hideInputBar.run();
            if (!text.isEmpty()) {
                injectTextToXServer(xServer, uiHandler, text);
            }
        };

        btnBksp.setOnClickListener(v -> {
            if (editText.getText() != null && editText.getText().length() > 0) {
                int len = editText.getText().length();
                editText.getText().delete(len - 1, len);
            } else {
                xServer.injectKeyPress(XKeycode.KEY_BKSP);
                uiHandler.postDelayed(() -> xServer.injectKeyRelease(XKeycode.KEY_BKSP), 40);
            }
        });

        btnSend.setOnClickListener(v -> sendCurrentText.run());
        btnClose.setOnClickListener(v -> hideInputBar.run());

        editText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                sendCurrentText.run();
                return true;
            }
            return false;
        });

        // 2. Botoes flutuantes no canto superior direito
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

        btnKeyboard.setOnClickListener(v -> {
            if (inputBar.getVisibility() == View.VISIBLE) {
                hideInputBar.run();
            } else {
                inputBar.setVisibility(View.VISIBLE);
                editText.requestFocus();
                uiHandler.postDelayed(() -> {
                    InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT);
                    }
                }, 80);
            }
        });

        btnEnter.setOnClickListener(v -> {
            xServer.injectKeyPress(XKeycode.KEY_ENTER);
            uiHandler.postDelayed(() -> xServer.injectKeyRelease(XKeycode.KEY_ENTER), 60);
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
        rootView.addView(inputBar, inputBarLp);
    }

    private static void injectTextToXServer(final XServer xServer, final Handler handler, final String text) {
        long delay = 350L;
        for (int i = 0; i < text.length(); i++) {
            final char ch = text.charAt(i);
            final XKeycode kc = mapCharToKeycode(ch);
            final boolean needShift = needsShift(ch);
            if (kc == null) continue;

            final long pressAt = delay;
            final long releaseAt = delay + 30L;
            handler.postDelayed(() -> {
                if (needShift) xServer.injectKeyPress(XKeycode.KEY_SHIFT_L);
                xServer.injectKeyPress(kc, (int) ch);
            }, pressAt);
            handler.postDelayed(() -> {
                xServer.injectKeyRelease(kc);
                if (needShift) xServer.injectKeyRelease(XKeycode.KEY_SHIFT_L);
            }, releaseAt);
            delay += 65L;
        }
    }

    private static boolean needsShift(char ch) {
        if (ch >= 'A' && ch <= 'Z') return true;
        switch (ch) {
            case '!': case '@': case '#': case '$': case '%': case '^':
            case '&': case '*': case '(': case ')': case '_': case '+':
            case ':': case '?': case '<': case '>':
                return true;
            default:
                return false;
        }
    }

    private static XKeycode mapCharToKeycode(char ch) {
        char lower = Character.toLowerCase(ch);
        switch (lower) {
            case 'a': return XKeycode.KEY_A;
            case 'b': return XKeycode.KEY_B;
            case 'c': return XKeycode.KEY_C;
            case 'd': return XKeycode.KEY_D;
            case 'e': return XKeycode.KEY_E;
            case 'f': return XKeycode.KEY_F;
            case 'g': return XKeycode.KEY_G;
            case 'h': return XKeycode.KEY_H;
            case 'i': return XKeycode.KEY_I;
            case 'j': return XKeycode.KEY_J;
            case 'k': return XKeycode.KEY_K;
            case 'l': return XKeycode.KEY_L;
            case 'm': return XKeycode.KEY_M;
            case 'n': return XKeycode.KEY_N;
            case 'o': return XKeycode.KEY_O;
            case 'p': return XKeycode.KEY_P;
            case 'q': return XKeycode.KEY_Q;
            case 'r': return XKeycode.KEY_R;
            case 's': return XKeycode.KEY_S;
            case 't': return XKeycode.KEY_T;
            case 'u': return XKeycode.KEY_U;
            case 'v': return XKeycode.KEY_V;
            case 'w': return XKeycode.KEY_W;
            case 'x': return XKeycode.KEY_X;
            case 'y': return XKeycode.KEY_Y;
            case 'z': return XKeycode.KEY_Z;
            case '0': case ')': return XKeycode.KEY_0;
            case '1': case '!': return XKeycode.KEY_1;
            case '2': case '@': return XKeycode.KEY_2;
            case '3': case '#': return XKeycode.KEY_3;
            case '4': case '$': return XKeycode.KEY_4;
            case '5': case '%': return XKeycode.KEY_5;
            case '6': case '^': return XKeycode.KEY_6;
            case '7': case '&': return XKeycode.KEY_7;
            case '8': case '*': return XKeycode.KEY_8;
            case '9': case '(': return XKeycode.KEY_9;
            case ' ': return XKeycode.KEY_SPACE;
            case '-': case '_': return XKeycode.KEY_MINUS;
            case '=': case '+': return XKeycode.KEY_EQUAL;
            case '.': case '>': return XKeycode.KEY_PERIOD;
            case ',': case '<': return XKeycode.KEY_COMMA;
            case '/': case '?': return XKeycode.KEY_SLASH;
            case ';': case ':': return XKeycode.KEY_SEMICOLON;
            default: return null;
        }
    }

    private static TextView makeInlineButton(XServerDisplayActivity activity, String label, int bgColor, int strokeColor, float density) {
        TextView tv = new TextView(activity);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setPadding((int) (10 * density), (int) (7 * density), (int) (10 * density), (int) (7 * density));
        tv.setGravity(Gravity.CENTER);
        tv.setFocusable(false);
        tv.setFocusableInTouchMode(false);
        stylePill(tv, bgColor, strokeColor, density);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.leftMargin = (int) (6 * density);
        tv.setLayoutParams(lp);
        return tv;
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
