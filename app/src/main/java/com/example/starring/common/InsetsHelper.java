package com.example.starring.common;

import android.graphics.Rect;
import android.view.View;
import android.widget.ScrollView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Edge-to-edge 환경(targetSdk 35+ 강제)에서 상태바/내비게이션바/키보드에
 * 내용이 가려지지 않도록 padding을 넣어주는 헬퍼.
 */
public final class InsetsHelper {

    private InsetsHelper() {
    }

    public static void applySystemBarsAndIme(View view) {
        applySystemBarsAndIme(view, null);
    }

    /**
     * [sh] 키보드 가림 수정: padding을 넣은 뒤(새 크기로 레이아웃이 끝난 뒤)
     * onInsetsChanged를 실행한다. 키보드가 올라오거나 내려갈 때마다 호출됨.
     */
    public static void applySystemBarsAndIme(View view, Runnable onInsetsChanged) {
        final int left = view.getPaddingLeft();
        final int top = view.getPaddingTop();
        final int right = view.getPaddingRight();
        final int bottom = view.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(left + bars.left, top + bars.top,
                    right + bars.right, bottom + bars.bottom);
            if (onInsetsChanged != null) {
                // 인셋 적용은 레이아웃 직전에 일어나므로, 레이아웃이 끝난 뒤 실행
                v.post(onInsetsChanged);
            }
            return insets;
        });
    }

    /**
     * [sh] 키보드 가림 수정: root에 시스템바+키보드 inset padding을 넣고,
     * inputs 중 포커스가 있는 입력칸부터 last(전송 버튼 등)까지 보이도록
     * 포커스가 올 때와 키보드 높이가 바뀔 때마다 scroll을 스크롤한다.
     */
    public static void applyAndRevealFocused(View root, ScrollView scroll, View last,
                                             View... inputs) {
        Runnable reveal = () -> {
            for (View input : inputs) {
                if (input.hasFocus()) {
                    scrollIntoView(scroll, input, last);
                    return;
                }
            }
        };
        applySystemBarsAndIme(root, reveal);
        for (View input : inputs) {
            input.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) v.post(reveal);
            });
        }
    }

    /**
     * [sh] 키보드 가림 수정: first(입력칸) 위쪽부터 last(버튼 등) 아래쪽까지가
     * ScrollView의 보이는 영역 안에 들어오도록 스크롤한다.
     * 둘 다 못 넣을 만큼 좁으면 first가 보이는 쪽을 우선한다.
     */
    public static void scrollIntoView(ScrollView scroll, View first, View last) {
        if (scroll.getHeight() == 0) return;

        // getDrawingRect는 EditText 가로 스크롤값이 섞이므로 0,0 기준 사각형 사용
        Rect firstRect = new Rect(0, 0, first.getWidth(), first.getHeight());
        scroll.offsetDescendantRectToMyCoords(first, firstRect);

        Rect lastRect = new Rect(0, 0, last.getWidth(), last.getHeight());
        scroll.offsetDescendantRectToMyCoords(last, lastRect);

        int margin = Math.round(12 * scroll.getResources().getDisplayMetrics().density);
        int visibleBottom = scroll.getHeight() - scroll.getPaddingBottom();

        // last 아래쪽이 보이려면 최소 이만큼 스크롤
        int minY = lastRect.bottom + margin - visibleBottom;
        // first 위쪽이 보이려면 최대 이만큼만 스크롤
        int maxY = firstRect.top - margin - scroll.getPaddingTop();

        int current = scroll.getScrollY();
        int target = current;
        if (target < minY) target = minY;
        if (target > maxY) target = maxY;
        target = Math.max(0, target);

        if (target != current) {
            scroll.smoothScrollTo(0, target);
        }
    }
}
