package com.example.starring.court;

import android.app.Activity;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.TextView;

import java.util.Random;

/**
 * Star Ring 채팅 화면과 색감을 맞춘 재판장 전용 UI 도우미.
 * XML/이미지 리소스 추가 없이 Java에서 배경과 공통 컴포넌트를 생성한다.
 */
final class CourtChatTheme {

    static final int BG_TOP = 0xFF1B143D;
    static final int BG_BOTTOM = 0xFF0B0920;
    static final int WHITE = 0xFFF5F1FF;
    static final int MUTED = 0xFFB9B1D4;
    static final int GOLD = 0xFFF4D394;
    static final int PURPLE = 0xFF8E78E9;
    static final int SKY = 0xFFB5C9FF;
    static final int PINK = 0xFFE5B2DC;

    private CourtChatTheme() { }

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static void configureBars(Activity activity) {
        activity.getWindow().setStatusBarColor(BG_TOP);
        activity.getWindow().setNavigationBarColor(BG_BOTTOM);
    }

    static TextView text(Context context, String value, float sp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setIncludeFontPadding(true);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    static TextView centeredText(Context context, String value, float sp, int color, boolean bold) {
        TextView view = text(context, value, sp, color, bold);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    static Drawable panel(Context context, boolean isInput) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(isInput ? 0xE02A2547 : 0xC72A2347);
        bg.setCornerRadius(dp(context, isInput ? 20 : 22));
        bg.setStroke(dp(context, 1), 0xFF5D517F);
        return bg;
    }

    static Drawable primaryButton(Context context) {
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF6550C7, 0xFF8D70EF, 0xFF9A83F0});
        bg.setCornerRadius(dp(context, 23));
        return new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), bg, null);
    }

    static Drawable tab(Context context, boolean selected) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? 0xFF6F58C4 : 0x9A25203F);
        bg.setCornerRadius(dp(context, 20));
        bg.setStroke(dp(context, 1), selected ? 0xFFAA94F5 : 0xFF4C416D);
        return bg;
    }

    static Drawable separator(Context context) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x66594B88);
        return bg;
    }

    static void styleInput(EditText edit, String hint, boolean multiline) {
        Context c = edit.getContext();
        edit.setTextColor(WHITE);
        edit.setHintTextColor(0xFF928AAC);
        edit.setTextSize(15.5f);
        edit.setHint(hint);
        edit.setSingleLine(!multiline);
        edit.setGravity(multiline ? (Gravity.TOP | Gravity.START) : Gravity.CENTER_VERTICAL);
        edit.setPadding(dp(c, 18), dp(c, 15), dp(c, 18), dp(c, 15));
        edit.setBackground(panel(c, true));
        if (multiline) {
            edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            edit.setVerticalScrollBarEnabled(false);
        }
    }

    static void enterSequential(View parent, View... parts) {
        float dy = dp(parent.getContext(), 15f);
        for (View part : parts) {
            if (part == null) continue;
            part.animate().cancel();
            part.setAlpha(0f);
            part.setTranslationY(dy);
        }
        parent.post(() -> {
            int order = 0;
            for (View part : parts) {
                if (part == null || part.getVisibility() != View.VISIBLE) continue;
                part.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay(85L * order++)
                        .setDuration(360L)
                        .setInterpolator(new DecelerateInterpolator(1.5f))
                        .start();
            }
        });
    }

    /** 과한 성운/장식 없이 채팅 화면처럼 작고 은은한 별을 배치한다. */
    static final class Starfield extends View {
        private static final int COUNT = 135;
        private final Paint bgPaint = new Paint();
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] xs = new float[COUNT];
        private final float[] ys = new float[COUNT];
        private final float[] sizes = new float[COUNT];
        private final float[] phases = new float[COUNT];
        private final int[] colors = new int[COUNT];
        private float pulse;
        private ValueAnimator animator;

        Starfield(Context context) {
            super(context);
            Random random = new Random(20261130L);
            int[] palette = {0xFFE1DEFA, 0xFFF4D394, 0xFFA39BD5, 0xFFFFFFFF};
            for (int i = 0; i < COUNT; i++) {
                xs[i] = random.nextFloat();
                ys[i] = random.nextFloat();
                sizes[i] = 0.35f + random.nextFloat() * 0.65f;
                phases[i] = random.nextFloat() * (float) (Math.PI * 2.0);
                colors[i] = palette[random.nextInt(palette.length)];
            }
            setClickable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w <= 0 || h <= 0) return;
            bgPaint.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{BG_TOP, 0xFF140F31, BG_BOTTOM}, null, Shader.TileMode.CLAMP));
            glowPaint.setShader(new RadialGradient(w * 0.80f, h * 0.12f,
                    Math.max(w, h) * 0.53f, 0x1E7C66CF, Color.TRANSPARENT,
                    Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            canvas.drawRect(0f, 0f, w, h, bgPaint);
            canvas.drawRect(0f, 0f, w, h, glowPaint);
            float density = getResources().getDisplayMetrics().density;
            for (int i = 0; i < COUNT; i++) {
                float wave = (float) Math.sin(pulse + phases[i]);
                int alpha = Math.round(30f + (wave + 1f) * 36f);
                starPaint.setColor(colors[i]);
                starPaint.setAlpha(alpha);
                canvas.drawCircle(xs[i] * w, ys[i] * h, sizes[i] * density, starPaint);
            }
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (animator != null) return;
            animator = ValueAnimator.ofFloat(0f, (float) (2.0 * Math.PI));
            animator.setDuration(6200L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new android.view.animation.LinearInterpolator());
            animator.addUpdateListener(a -> {
                pulse = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            super.onDetachedFromWindow();
        }
    }
}
