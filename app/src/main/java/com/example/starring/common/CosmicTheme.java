package com.example.starring.common;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.view.View;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.Random;

/**
 * [sh] 행성 생성·행성 상세/둘러보기 화면용 어두운 우주 톤.
 * 블랙홀 생성·재판장·탈퇴·이름 변경 화면(court/CourtChatTheme, GalaxyDestroyActivity)과 같은 색·같은 별 배경.
 */
public final class CosmicTheme {

    public static final int BG_TOP = 0xFF1B143D;
    public static final int BG_BOTTOM = 0xFF0B0920;

    public static final int WHITE = 0xFFF5F1FF;
    public static final int MUTED = 0xFFB9B1D4;
    public static final int HINT = 0xFF928AAC;
    public static final int PANEL = 0xC72A2347;
    public static final int INPUT = 0xE02A2547;
    public static final int LINE = 0xFF5D517F;
    public static final int ACCENT = 0xFFB5A4F7;
    public static final int ACCENT_SOFT = 0x4D8E78E9;
    public static final int ACCENT_LINE = 0xFF6F5FA8;
    public static final int DANGER = 0xFFFF9EA5;

    /** 주 버튼 보라 그라데이션 (재판장 primaryButton과 같은 색) */
    public static final int[] PRIMARY_GRADIENT = {0xFF6550C7, 0xFF8D70EF, 0xFF9A83F0};

    private CosmicTheme() {
    }

    /** 창 배경을 어둡게, 상태바·내비게이션바 아이콘을 밝게 (setContentView 전에 불러도 됨) */
    public static void applyDarkWindow(Activity activity) {
        activity.getWindow().setBackgroundDrawable(new ColorDrawable(BG_BOTTOM));
        activity.getWindow().setStatusBarColor(BG_TOP);
        activity.getWindow().setNavigationBarColor(BG_BOTTOM);
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(
                activity.getWindow(), activity.getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(false);
    }

    /** 채팅·재판장 화면처럼 작고 은은한 별 배경 (CourtChatTheme.Starfield와 같은 그림) */
    public static final class Starfield extends View {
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

        public Starfield(Context context) {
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
            int w = getWidth();
            int h = getHeight();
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
