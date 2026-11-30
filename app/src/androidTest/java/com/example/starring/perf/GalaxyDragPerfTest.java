package com.example.starring.perf;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.view.FrameMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.starring.GalaxyActivity;
import com.example.starring.GalaxyView;
import com.example.starring.common.GalaxyDates;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

/**
 * [sh] 성능: 만난 날이 오래됐을 때 메인 화면(GalaxyView) 프레임 측정 (측정 전용, 서버 쓰기 없음).
 *
 * 실제 GalaxyActivity를 띄우고 GalaxyView에 N일치 값을 GalaxyActivity.updateGalaxy와 같은 호출로 넣는다
 * (만난 날은 실서버에 쓰지 않음). 줌은 리플렉션으로 바꾼다.
 * 경우마다 (a) 가만히 3초 (b) 드래그 3초 동안 모든 프레임의 FrameMetrics.TOTAL_DURATION
 * (= gfxinfo framestats의 IntendedVsync → FrameCompleted)을 모아 p50/p90/p99, jank(>16.7ms) 비율, 프레임 수를 낸다.
 * 드래그는 Instrumentation으로 터치를 넣어 매번 같은 궤적(가로 왕복, 16ms 간격)으로 한다.
 *
 * 실행: ./gradlew installDebug installDebugAndroidTest
 *   adb shell am instrument -w -e class com.example.starring.perf.GalaxyDragPerfTest \
 *       com.example.starring.test/androidx.test.runner.AndroidJUnitRunner
 * 결과: logcat 태그 "DragPerf"
 */
@RunWith(AndroidJUnit4.class)
public class GalaxyDragPerfTest {

    private static final String TAG = "DragPerf";
    // -e days 1000,2000,3650  -e zooms 1,0.3 로 바꿀 수 있음
    private static final String DEFAULT_DAYS = "1000,2000,3650";
    private static final String DEFAULT_ZOOMS = "1,0.3";
    private static final long WINDOW_MS = 3000;

    @Test
    public void measureIdleAndDrag() throws Exception {
        Log.i(TAG, "days|stars|zoom|mode|frames|fps|p50ms|p90ms|p99ms|jank%");
        try (ActivityScenario<GalaxyActivity> scenario = ActivityScenario.launch(GalaxyActivity.class)) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            SystemClock.sleep(4000); // Firestore 첫 스냅샷 반영 대기 (이후 덮어쓰기 방지)

            AtomicReference<GalaxyView> viewRef = new AtomicReference<>();
            AtomicReference<Activity> actRef = new AtomicReference<>();
            scenario.onActivity(a -> {
                actRef.set(a);
                viewRef.set(find(a.getWindow().getDecorView()));
            });
            GalaxyView view = viewRef.get();
            Window window = actRef.get().getWindow();

            android.os.Bundle args = InstrumentationRegistry.getArguments();
            if (args.containsKey("hold")) {
                hold(view, Integer.parseInt(args.getString("days", "2000").split(",")[0].trim()),
                        Float.parseFloat(args.getString("zooms", "1").split(",")[0].trim()),
                        Integer.parseInt(args.getString("hold")));
                return;
            }
            String[] dayArgs = args.getString("days", DEFAULT_DAYS).split(",");
            String[] zoomArgs = args.getString("zooms", DEFAULT_ZOOMS).split(",");
            for (String dayArg : dayArgs) {
                int n = Integer.parseInt(dayArg.trim());
                LocalDate today = GalaxyDates.today();
                LocalDate start = today.minusDays(n);
                int days = GalaxyDates.elapsedDays(start, today);
                int months = GalaxyDates.elapsedMonths(start, today);
                int mask = GalaxyDates.constellationMask(start, today);
                Runnable apply = () -> {
                    view.setStarCounts(days, months);
                    view.setConstellationMask(mask);
                    view.setSpecialBodyCounts(
                            GalaxyDates.yearCount(start, today),
                            GalaxyDates.hundredDayCount(start, today));
                };
                int expected = days + months;
                for (String zoomArg : zoomArgs) {
                    float zoom = Float.parseFloat(zoomArg.trim());
                    // GalaxyActivity가 주기적으로 실제 값으로 되돌릴 수 있어 측정 직전마다 다시 넣음
                    runOnMain(apply);
                    runOnMain(() -> setCamera(view, zoom));
                    SystemClock.sleep(800);
                    List<Long> idle = collect(window, null);
                    report(n, view, zoom, "idle", idle, expected);

                    runOnMain(apply);
                    runOnMain(() -> setCamera(view, zoom));
                    SystemClock.sleep(300);
                    List<Long> drag = collect(window, view);
                    report(n, view, zoom, "drag", drag, expected);

                    runOnMain(apply);
                    isolated(view, n, zoom, false, expected);
                    runOnMain(apply);
                    isolated(view, n, zoom, true, expected);
                }
            }
        }
    }

    /**
     * GalaxyView만 따로 실제 GPU로 그리는 시간 (화면의 다른 요소·합성 제외).
     * HardwareRenderer + ImageReader로 GalaxyView.draw()만 기록해 그리고, GPU가 끝날 때까지 기다린 시간(ms).
     * 그동안 실제 화면의 GalaxyView는 INVISIBLE로 둬서 GPU를 같이 쓰지 않게 함.
     * drag=true면 프레임마다 offsetX를 바꿈 (드래그와 같은 그리기 경로).
     */
    private void isolated(GalaxyView view, int n, float zoom, boolean drag, int expected) throws Exception {
        final int frames = 40;
        int w = view.getWidth();
        int h = view.getHeight();
        android.media.ImageReader reader = android.media.ImageReader.newInstance(
                w, h, android.graphics.PixelFormat.RGBA_8888, 3,
                android.hardware.HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE
                        | android.hardware.HardwareBuffer.USAGE_GPU_COLOR_OUTPUT);
        android.graphics.HardwareRenderer renderer = new android.graphics.HardwareRenderer();
        renderer.setSurface(reader.getSurface());
        android.graphics.RenderNode root = new android.graphics.RenderNode("isolated");
        root.setPosition(0, 0, w, h);
        renderer.setContentRoot(root);
        renderer.setLightSourceGeometry(0, 0, 0, 0);

        runOnMain(() -> {
            setCamera(view, zoom);
            view.setVisibility(View.INVISIBLE);
        });
        List<Long> rec = new ArrayList<>();
        List<Long> total = new ArrayList<>();
        try {
            for (int i = -5; i < frames; i++) { // 앞 5프레임은 워밍업
                final int k = i;
                long[] t = new long[2];
                runOnMain(() -> {
                    if (drag) {
                        // 화면 폭의 ±30%를 왕복 (프레임당 약 15px)
                        float amp = w * 0.3f;
                        float off = (float) Math.sin((k + 5) * 0.05 * Math.PI) * amp;
                        setOffset(view, off);
                    }
                    long t0 = System.nanoTime();
                    android.graphics.RecordingCanvas c = root.beginRecording();
                    view.draw(c);
                    root.endRecording();
                    t[0] = System.nanoTime() - t0;
                    long t1 = System.nanoTime();
                    renderer.createRenderRequest()
                            .setWaitForPresent(true)
                            .syncAndDraw();
                    t[1] = System.nanoTime() - t1;
                });
                android.media.Image img = reader.acquireLatestImage();
                if (img != null) img.close();
                if (i >= 0) {
                    rec.add(t[0]);
                    total.add(t[0] + t[1]);
                }
                SystemClock.sleep(16);
            }
        } finally {
            runOnMain(() -> {
                view.setVisibility(View.VISIBLE);
                setCamera(view, zoom);
            });
            renderer.destroy();
            reader.close();
        }
        Collections.sort(rec);
        Collections.sort(total);
        int stars = starCount(view);
        Log.i(TAG, String.format(Locale.US,
                "ISO %d|%d|%.1f|%s|record p50=%.2f|frame p50=%.1f p90=%.1f p99=%.1f%s",
                n, stars, zoom, drag ? "drag" : "idle",
                pct(rec, 0.5), pct(total, 0.5), pct(total, 0.9), pct(total, 0.99),
                stars == expected ? "" : " (값 덮어써짐! expected " + expected + ")"));
    }

    /**
     * 유지 모드 (-e hold 초): 값을 넣고 그 시간 동안 화면을 띄워 둠 → 바깥에서 adb swipe + dumpsys gfxinfo로 측정.
     * GalaxyActivity가 실제 값으로 되돌리지 않도록 0.5초마다 다시 넣음 (값이 같으면 setStarCounts는 바로 반환).
     */
    private void hold(GalaxyView view, int n, float zoom, int seconds) {
        LocalDate today = GalaxyDates.today();
        LocalDate start = today.minusDays(n);
        int days = GalaxyDates.elapsedDays(start, today);
        int months = GalaxyDates.elapsedMonths(start, today);
        int mask = GalaxyDates.constellationMask(start, today);
        Runnable apply = () -> {
            view.setStarCounts(days, months);
            view.setConstellationMask(mask);
            view.setSpecialBodyCounts(
                    GalaxyDates.yearCount(start, today),
                    GalaxyDates.hundredDayCount(start, today));
        };
        runOnMain(apply);
        runOnMain(() -> setCamera(view, zoom));
        Log.i(TAG, "HOLD ready days=" + n + " zoom=" + zoom);
        long end = SystemClock.uptimeMillis() + seconds * 1000L;
        while (SystemClock.uptimeMillis() < end) {
            SystemClock.sleep(500);
            runOnMain(apply);
        }
        Log.i(TAG, "HOLD end stars=" + starCount(view));
    }

    private static void setOffset(GalaxyView view, float x) {
        try {
            Field ox = GalaxyView.class.getDeclaredField("offsetX");
            ox.setAccessible(true);
            ox.setFloat(view, x);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** WINDOW_MS 동안 모든 프레임 시간을 모음. dragView가 있으면 그동안 가로 왕복 드래그 */
    private List<Long> collect(Window window, View dragView) throws Exception {
        List<Long> totals = Collections.synchronizedList(new ArrayList<>());
        HandlerThread ht = new HandlerThread("frameMetrics");
        ht.start();
        parts.clear();
        Window.OnFrameMetricsAvailableListener listener = (w, metrics, dropped) -> {
            totals.add(metrics.getMetric(FrameMetrics.TOTAL_DURATION));
            long[] p = new long[PART_IDS.length];
            for (int i = 0; i < PART_IDS.length; i++) {
                p[i] = metrics.getMetric(PART_IDS[i]);
            }
            parts.add(p);
        };
        runOnMain(() -> window.addOnFrameMetricsAvailableListener(listener, new Handler(ht.getLooper())));

        long end = SystemClock.uptimeMillis() + WINDOW_MS;
        if (dragView != null) {
            drag(dragView, end);
        } else {
            SystemClock.sleep(WINDOW_MS);
        }
        SystemClock.sleep(100);
        runOnMain(() -> window.removeOnFrameMetricsAvailableListener(listener));
        ht.quitSafely();
        return new ArrayList<>(totals);
    }

    /** 화면 40% 높이에서 가로로 ±(폭 30%) 왕복 드래그 (16ms마다 MOVE, 끝은 멈춘 뒤 UP → 관성 없음) */
    private void drag(View view, long endUptime) {
        Instrumentation inst = InstrumentationRegistry.getInstrumentation();
        int[] loc = new int[2];
        view.getLocationOnScreen(loc);
        float cx = loc[0] + view.getWidth() / 2f;
        float cy = loc[1] + view.getHeight() * 0.4f;
        float amp = view.getWidth() * 0.3f;

        long downTime = SystemClock.uptimeMillis();
        inst.sendPointerSync(MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, cx, cy, 0));
        float x = cx;
        long t;
        while ((t = SystemClock.uptimeMillis()) < endUptime) {
            double phase = (t - downTime) / 1000.0 * Math.PI; // 2초에 한 번 왕복
            x = cx + (float) Math.sin(phase) * amp;
            inst.sendPointerSync(MotionEvent.obtain(downTime, t, MotionEvent.ACTION_MOVE, x, cy, 0));
            SystemClock.sleep(16);
        }
        // 관성 이동이 안 생기도록 잠깐 멈춘 뒤 손 뗌
        for (int i = 0; i < 6; i++) {
            t = SystemClock.uptimeMillis();
            inst.sendPointerSync(MotionEvent.obtain(downTime, t, MotionEvent.ACTION_MOVE, x, cy, 0));
            SystemClock.sleep(20);
        }
        t = SystemClock.uptimeMillis();
        inst.sendPointerSync(MotionEvent.obtain(downTime, t, MotionEvent.ACTION_UP, x, cy, 0));
    }

    // 단계별 시간: UI 스레드(입력+애니메이션+레이아웃+onDraw 기록) / sync / GPU 명령 발행 / swap / GPU
    private static final int[] PART_IDS = {
            FrameMetrics.INPUT_HANDLING_DURATION, FrameMetrics.ANIMATION_DURATION,
            FrameMetrics.LAYOUT_MEASURE_DURATION, FrameMetrics.DRAW_DURATION,
            FrameMetrics.SYNC_DURATION, FrameMetrics.COMMAND_ISSUE_DURATION,
            FrameMetrics.SWAP_BUFFERS_DURATION, FrameMetrics.GPU_DURATION,
            FrameMetrics.UNKNOWN_DELAY_DURATION};
    private static final String[] PART_NAMES = {
            "input", "anim", "layout", "draw", "sync", "cmd", "swap", "gpu", "delay"};
    private final List<long[]> parts = Collections.synchronizedList(new ArrayList<>());

    private void report(int n, GalaxyView view, float zoom, String mode, List<Long> v, int expected) {
        StringBuilder sb = new StringBuilder();
        List<long[]> ps = new ArrayList<>(parts);
        for (int i = 0; i < PART_IDS.length; i++) {
            List<Long> col = new ArrayList<>();
            for (long[] p : ps) col.add(p[i]);
            Collections.sort(col);
            sb.append(PART_NAMES[i]).append('=').append(String.format(Locale.US, "%.1f", pct(col, 0.5))).append(' ');
        }
        Log.i(TAG, "PARTS(p50ms) " + n + " " + zoom + " " + mode + " " + sb);
        int stars = starCount(view);
        Collections.sort(v);
        int frames = v.size();
        int jank = 0;
        for (long x : v) {
            if (x > 16_700_000L) jank++;
        }
        Log.i(TAG, String.format(Locale.US, "%d|%d|%.1f|%s|%d|%.1f|%.1f|%.1f|%.1f|%.0f%s",
                n, stars, zoom, mode, frames, frames * 1000.0 / WINDOW_MS,
                pct(v, 0.5), pct(v, 0.9), pct(v, 0.99),
                frames == 0 ? 0 : 100.0 * jank / frames,
                stars == expected ? "" : " (값 덮어써짐! expected " + expected + ")"));
    }

    private static double pct(List<Long> sorted, double p) {
        if (sorted.isEmpty()) return 0;
        return sorted.get(Math.min(sorted.size() - 1, (int) Math.floor(p * sorted.size()))) / 1e6;
    }

    private static int starCount(GalaxyView view) {
        try {
            Field f = GalaxyView.class.getDeclaredField("stars");
            f.setAccessible(true);
            return ((List<?>) f.get(view)).size();
        } catch (Exception e) {
            return -1;
        }
    }

    /** 줌 설정 + 화면 가운데로 */
    private static void setCamera(GalaxyView view, float zoom) {
        try {
            Field z = GalaxyView.class.getDeclaredField("zoom");
            z.setAccessible(true);
            z.setFloat(view, zoom);
            Field ox = GalaxyView.class.getDeclaredField("offsetX");
            ox.setAccessible(true);
            ox.setFloat(view, 0f);
            Field oy = GalaxyView.class.getDeclaredField("offsetY");
            oy.setAccessible(true);
            oy.setFloat(view, 0f);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        view.invalidate();
    }

    private static GalaxyView find(View v) {
        if (v instanceof GalaxyView) return (GalaxyView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                GalaxyView found = find(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void runOnMain(Runnable r) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(r);
    }
}
