package com.example.starring.court;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.example.starring.R;

/**
 * 재판장 화면 공용 UI 도우미 (화면 표시만 담당, 데이터/로직은 건드리지 않음).
 * - 상태 배지: 진행 중 / 마감 임박 / 마감됨 / 화해 완료를 색으로 구분
 * - 퍼센트 글자: "A" 작게 + "71%" 크게, A는 하늘색 / B는 분홍
 * - 투표 막대 채워지는 애니메이션, 화면 진입 시 페이드인
 */
final class CourtUi {

    private static final long BAR_DURATION_MS = 900;

    private CourtUi() {
    }

    /** 글 상태에 맞는 배지 (화해 완료 > 마감됨 > 마감 임박 > 진행 중) */
    static void bindStatus(TextView badge, CourtPost post) {
        int text;
        int bg;
        int color;
        if (post.isResolved()) {
            text = R.string.court_status_resolved;
            bg = R.drawable.court_badge_resolved;
            color = R.color.court_status_resolved;
        } else if (post.isExpired()) {
            text = R.string.court_status_expired;
            bg = R.drawable.court_badge_expired;
            color = R.color.court_status_expired;
        } else if (post.isUrgent()) {
            text = R.string.court_status_urgent;
            bg = R.drawable.court_badge_urgent;
            color = R.color.court_status_urgent;
        } else {
            text = R.string.court_status_ongoing;
            bg = R.drawable.court_badge_ongoing;
            color = R.color.court_status_ongoing;
        }
        badge.setText(text);
        badge.setBackgroundResource(bg);
        badge.setTextColor(badge.getContext().getColor(color));
    }

    /** "A 71%" → A는 작게, 숫자는 크게, 입장 색으로 */
    static CharSequence percentText(TextView view, boolean sideA, int percent, int bigSp) {
        int color = view.getContext().getColor(sideA ? R.color.court_side_a : R.color.court_side_b);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        String label = sideA ? "A  " : "B  ";
        sb.append(label);
        sb.setSpan(new ForegroundColorSpan(color), 0, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), 0, label.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int start = sb.length();
        sb.append(String.valueOf(percent)).append('%');
        sb.setSpan(new AbsoluteSizeSpan(bigSp, true), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), start, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new ForegroundColorSpan(color), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    /** 막대를 from → to로 채움 (이전 애니메이션은 취소) */
    static void animateBar(ProgressBar bar, int from, int to) {
        Object old = bar.getTag(R.id.court_bar_animator);
        if (old instanceof ValueAnimator) {
            ((ValueAnimator) old).cancel();
        }
        ObjectAnimator animator = ObjectAnimator.ofInt(bar, "progress", from, to);
        animator.setDuration(BAR_DURATION_MS);
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        bar.setTag(R.id.court_bar_animator, animator);
        animator.start();
    }

    /** 막대 + 퍼센트 숫자가 같이 올라가는 애니메이션 (투표 결과용) */
    static void animateResult(ProgressBar bar, TextView percentA, TextView percentB,
                              int fromA, int toA, int bigSp) {
        Object old = bar.getTag(R.id.court_bar_animator);
        if (old instanceof ValueAnimator) {
            ((ValueAnimator) old).cancel();
        }
        ValueAnimator animator = ValueAnimator.ofInt(fromA, toA);
        animator.setDuration(BAR_DURATION_MS);
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        animator.addUpdateListener(a -> {
            int a1 = (int) a.getAnimatedValue();
            bar.setProgress(a1);
            percentA.setText(percentText(percentA, true, a1, bigSp));
            percentB.setText(percentText(percentB, false, 100 - a1, bigSp));
        });
        bar.setTag(R.id.court_bar_animator, animator);
        animator.start();
    }

    /** 화면 진입: 내용 블록들이 차례로 떠오르며 나타남 (보이는 블록만) */
    static void enter(ViewGroup content) {
        float dy = 16f * content.getResources().getDisplayMetrics().density;
        int order = 0;
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) {
                continue;
            }
            child.setAlpha(0f);
            child.setTranslationY(dy);
            child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(60L * order++)
                    .setDuration(380)
                    .setInterpolator(new DecelerateInterpolator(1.5f))
                    .start();
        }
    }
}
