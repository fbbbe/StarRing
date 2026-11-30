
package com.example.starring;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.VelocityTracker;
import android.widget.OverScroller;
import java.util.List;

import com.example.starring.court.BlackholeEffect;   // na가 추가

import java.util.ArrayList;
import java.util.Random;

public class GalaxyView extends View {

    // 천체 유형
    private static final int CONSTELLATION = 0;
    private static final int SUPERNOVA = 1;
    private static final int WHITE_DWARF = 2;
    private static final int PLANET = 3;

    // 천체 데이터
    private final ArrayList<Star> stars = new ArrayList<>();
    private final ArrayList<Body> reservedBodies = new ArrayList<>();

    private final ArrayList<Body> constellationPositions =
            new ArrayList<>();
    private final ArrayList<Body> supernovaPositions =
            new ArrayList<>();
    private final ArrayList<Body> whiteDwarfPositions =
            new ArrayList<>();
    private final ArrayList<Body> planetPositions =
            new ArrayList<>();

    // 화면에 표시할 천체
    private final ArrayList<Body> visibleConstellations =
            new ArrayList<>();
    private final ArrayList<Body> visibleSpecialBodies =
            new ArrayList<>();
    private final ArrayList<Body> visiblePlanets =
            new ArrayList<>();

    private final Paint imagePaint = new Paint(
            Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG
    );
    // 애기별과 큰 별의 반짝임 전용 Paint
    private final Paint starPaint = new Paint(
            Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG
    );

    // 행성이 둥둥 떠 있는 정도: 위아래 폭(dp), 한 번 오르내리는 시간(ms)
    private static final float PLANET_FLOAT_DP = 5f;
    private static final float PLANET_FLOAT_MS = 4300f;
    // 메인 화면 행성 크기 배율 (1f = 기본, 2f = 2배)
    private static final float PLANET_SIZE_SCALE = 2f;

    private final RectF drawRect = new RectF();
    private final float density;

    // 이미지
    // 애기별 이미지 5종
    private final Bitmap[] babyBitmaps = new Bitmap[5];
    private final Bitmap[] bigBitmaps = new Bitmap[5];

    // [sh] 성능: 반짝임은 화면 근처 별 중 약 이만큼만 (나머지는 반짝임 범위의 가운데 투명도로 고정)
    private static final int MAX_TWINKLE_STARS = 150;
    // [sh] 성능: 줌이 멈춘 뒤 고정 별 레이어를 다시 만들기까지 기다리는 시간 (연속 줌 중 디바운스)
    private static final long ZOOM_SETTLE_MS = 150L;
    // [sh] 성능: 레이어는 화면보다 상하좌우로 이 비율만큼 넓게 그려 둠 (드래그 여유)
    private static final float LAYER_MARGIN = 0.25f;
    // [sh] 성능: true = 레이어를 GPU 텍스처로 한 번 그려 둠 (드래그 시 GPU 비용 감소, 화면 약 2.25배 크기 텍스처)
    private static final boolean USE_GPU_LAYER = true;

    // [sh] 성능: 고정 별 레이어 캐시 상태
    private Object starLayer;          // API 29+ 하드웨어 가속일 때만 StarLayer (그 외엔 직접 그림)
    private Object bodyLayer;          // [sh] 성능: 별자리·초신성·백색왜성 레이어 (StarLayer)
    private int bodiesVersion = 0;     // 별자리·특수천체 목록이 바뀌면 증가
    private int layerBodiesVersion = -1;
    private int starsVersion = 0;      // 별 목록이 바뀌면 증가
    private int layerStarsVersion = -1;
    private float layerZoom = -1f;
    private float layerOffsetX;
    private float layerOffsetY;
    private int layerWidth;
    private int layerHeight;
    private float lastDrawZoom = -1f;
    private long lastZoomChangeAt = 0L;
    private boolean zoomSettlePosted = false;
    private final ArrayList<Star> twinkleStars = new ArrayList<>();
    private float twinkleFraction = 1f;

    private final Bitmap[] supernovaBitmaps = new Bitmap[4];
    private final Bitmap[] whiteDwarfBitmaps = new Bitmap[4];

    private final int[] supernovaImageIndices = new int[GalaxyView.MAX_SPECIAL_BODIES];
    private final int[] whiteDwarfImageIndices = new int[GalaxyView.MAX_SPECIAL_BODIES];

    private final Bitmap[] constellationBitmaps = new Bitmap[12];
    private final Bitmap[] planetBitmaps = new Bitmap[6];

    // 블랙홀 (우주 재판장에서 내 블랙홀이 진행 중일 때만 표시) - na가 추가
    // 모양/움직임은 court/BlackholeEffect.java 에서 관리
    private final BlackholeEffect blackholeEffect;
    // 위치(은하계 중심 기준 dp)와 크기(dp): 자리를 바꾸려면 이 숫자만 수정 - na가 추가
    private static final float BLACKHOLE_X_DP = 0f;
    private static final float BLACKHOLE_Y_DP = -170f;
    private static final float BLACKHOLE_SIZE_DP = 600f;
    // 블랙홀을 누를 수 있는 반경(dp): 후광을 뺀 실제 모습 기준
    private static final float BLACKHOLE_TAP_DP = 110f;

    private static final int[] CONSTELLATION_RESOURCES = {
            R.drawable.constellation_01,
            R.drawable.constellation_02,
            R.drawable.constellation_03,
            R.drawable.constellation_04,
            R.drawable.constellation_05,
            R.drawable.constellation_06,
            R.drawable.constellation_07,
            R.drawable.constellation_08,
            R.drawable.constellation_09,
            R.drawable.constellation_10,
            R.drawable.constellation_11,
            R.drawable.constellation_12
    };

    private static final int[] PLANET_RESOURCES = {
            R.drawable.planet_01,
            R.drawable.planet_02,
            R.drawable.planet_03,
            R.drawable.planet_04,
            R.drawable.planet_05,
            R.drawable.planet_06
    };

    // 최소 간격 (dp)
    private static final float CONSTELLATION_MIN_GAP = 70f;
    private static final float SUPERNOVA_MIN_GAP = 100f;
    private static final float WHITE_DWARF_MIN_GAP = 80f;
    private static final float PLANET_MIN_GAP = 110f;

    // 처음 화면(핸드폰 범위) 안에 행성을 놓기 위한 영역 (가운데 기준 절반 크기, dp)
    private static final float PLANET_AREA_HALF_W = 165f;
    private static final float PLANET_AREA_HALF_H = 240f;
    // 행성이 다른 천체와 떨어져야 하는 최소 간격(dp)
    private static final float PLANET_GAP = 20f;

    // 블랙홀 주변에는 행성을 놓지 않음 (블랙홀 중심에서의 거리, dp)
    private static final float BLACKHOLE_AVOID_DP = 190f;
    // 행성 영역의 세로 중심을 아래로 내림 (dp)
    private static final float PLANET_AREA_CENTER_Y = 70f;

    // 생성 가능한 최대 개수
    private static final int MAX_SPECIAL_BODIES = 20;
    private static final int MAX_PLANETS = 24;

    // 카메라
    private float zoom = 1f;
    private float offsetX = 0f;
    private float offsetY = 0f;

    private static final float MIN_ZOOM = 0.3f;
    private static final float MAX_ZOOM = 4f;

    // 애기별/큰 별 크기만 천천히 줌: 2배 줌 시 약 1.16배 (배경 약 1.12배).
    // 별의 위치와 드래그 이동량은 기존 카메라 zoom/offset을 그대로 사용.
    private static final float STAR_ZOOM_POWER = 0.22f;

    // 배경 레이어와 동일한 카메라를 공유한다.
    public interface OnCameraStateChangedListener {
        void onCameraStateChanged(float offsetX, float offsetY, float zoom);
    }

    private OnCameraStateChangedListener cameraListener;
    private final OverScroller inertiaScroller;
    private VelocityTracker velocityTracker;
    private boolean dragged = false;
    private float cameraLimitX = 0f;
    private float cameraLimitY = 0f;

    public void setOnCameraStateChangedListener(OnCameraStateChangedListener listener) {
        cameraListener = listener;
        dispatchCameraState();
    }

    private void dispatchCameraState() {
        if (cameraListener != null) {
            cameraListener.onCameraStateChanged(offsetX, offsetY, zoom);
        }
    }

    private void releaseVelocityTracker() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }

    @Override
    public void computeScroll() {
        super.computeScroll();
        if (inertiaScroller.computeScrollOffset()) {
            offsetX = inertiaScroller.getCurrX();
            offsetY = inertiaScroller.getCurrY();
            limitCamera();
            invalidate();
            if (!inertiaScroller.isFinished()) {
                postInvalidateOnAnimation();
            }
        }
    }

    private final ScaleGestureDetector scaleDetector;
    private float lastX;
    private float lastY;
    private boolean hadMultiTouch = false;

    // 블랙홀 터치 처리 - na가 추가
    private float downX;
    private float downY;

    public interface OnBlackholeClickListener {
        void onBlackholeClick();
    }

    private OnBlackholeClickListener blackholeClickListener;

    // 현재 천체 생성 상태
    private int currentDays = -1;
    private int currentMonths = -1;
    private int currentConstellationMask = -1;

    private int supernovaCount = 0;
    private int whiteDwarfCount = 0;
    private int planetCount = 0;

    // 애기별 / 큰 별
    private static class Star {
        final float x;
        final float y;
        final float size;
        final boolean big;
        final int imageIndex;
        // [sh] 성능: 반짝일 별을 고르는 별마다 고정된 값 (0~1). 위치용 난수와 별개라 위치·모양은 그대로
        final float twinkleKey;

        Star(float x, float y, float size,
             boolean big, int imageIndex, float twinkleKey) {

            this.x = x;
            this.y = y;
            this.size = size;
            this.big = big;
            this.imageIndex = imageIndex;
            this.twinkleKey = twinkleKey;
        }
    }

    // Firestore에 저장된 실제 행성 문서 정보
    private final ArrayList<String> planetDocumentIds =
            new ArrayList<>();

    private final ArrayList<String> planetAssets =
            new ArrayList<>();

    public interface OnPlanetClickListener {
        void onPlanetClick(String planetId);
    }

    private OnPlanetClickListener planetClickListener;

    public void setOnPlanetClickListener(
            OnPlanetClickListener listener) {
        planetClickListener = listener;
    }

    // Firebase에서 받아온 행성 목록을 화면에 반영
    public void setPlanetDocuments(
            List<String> ids,
            List<String> assets) {

        planetDocumentIds.clear();
        planetAssets.clear();

        int count = Math.min(
                planetPositions.size(),
                ids.size()
        );

        for (int i = 0; i < count; i++) {
            planetDocumentIds.add(ids.get(i));

            String asset = i < assets.size()
                    ? assets.get(i)
                    : "planet_01";

            planetAssets.add(asset);
        }

        setPlanetCount(count);
        invalidate();
    }


    // 별자리 / 초신성 / 백색왜성 / 행성
    private static class Body {
        final int type;
        final int id;

        final float x;
        final float y;
        final float width;
        final float height;
        final float minGap;

        Body(int type, int id,
             float x, float y,
             float width, float height,
             float minGap) {

            this.type = type;
            this.id = id;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.minGap = minGap;
        }
    }

    public GalaxyView(Context context) {
        super(context);

        density = getResources()
                .getDisplayMetrics().density;

        inertiaScroller = new OverScroller(context);

        int[] babyResources = {
                R.drawable.star_baby1,
                R.drawable.star_baby2,
                R.drawable.star_baby3,
                R.drawable.star_baby4,
                R.drawable.star_baby5
        };

        for (int i = 0; i < babyBitmaps.length; i++) {
            babyBitmaps[i] = BitmapFactory.decodeResource(
                    getResources(),
                    babyResources[i]
            );
        }

        int[] bigResources = {
                R.drawable.star_big1,
                R.drawable.star_big2,
                R.drawable.star_big3,
                R.drawable.star_big4,
                R.drawable.star_big5
        };

        for (int i = 0; i < bigBitmaps.length; i++) {
            bigBitmaps[i] = BitmapFactory.decodeResource(
                    getResources(),
                    bigResources[i]
            );
        }

        int[] supernovaResources = {
                R.drawable.star_supernova1,
                R.drawable.star_supernova2,
                R.drawable.star_supernova3,
                R.drawable.star_supernova4
        };

        int[] whiteDwarfResources = {
                R.drawable.star_white_dwerf1,
                R.drawable.star_white_dwerf2,
                R.drawable.star_white_dwerf3,
                R.drawable.star_white_dwerf4
        };

        for (int i = 0; i < supernovaBitmaps.length; i++) {
            supernovaBitmaps[i] = BitmapFactory.decodeResource(
                    getResources(), supernovaResources[i]);
            whiteDwarfBitmaps[i] = BitmapFactory.decodeResource(
                    getResources(), whiteDwarfResources[i]);
        }

        // 별자리 이미지
        BitmapFactory.Options options =
                new BitmapFactory.Options();

        options.inSampleSize = 2;

        for (int i = 0; i < 12; i++) {
            constellationBitmaps[i] =
                    BitmapFactory.decodeResource(
                            getResources(),
                            CONSTELLATION_RESOURCES[i],
                            options
                    );
        }

        // 행성 이미지
        for (int i = 0; i < PLANET_RESOURCES.length; i++) {
            planetBitmaps[i] =
                    BitmapFactory.decodeResource(
                            getResources(),
                            PLANET_RESOURCES[i]
                    );
        }

        // 블랙홀 연출 - na가 추가
        blackholeEffect = new BlackholeEffect(this);

        // 순서가 중요함.
        // 기존 천체 위치를 먼저 확정한 뒤 행성을 배치
        createConstellationPositions();
        createSpecialPositions();
        createPlanetPositions();

        setClickable(true);

        scaleDetector = new ScaleGestureDetector(
                context,
                new ScaleGestureDetector
                        .SimpleOnScaleGestureListener() {

                    @Override
                    public boolean onScale(
                            ScaleGestureDetector detector) {

                        inertiaScroller.forceFinished(true);
                        float oldZoom = zoom;

                        // 손가락의 급격한 배율 변화를 약간 완화
                        float factor = detector.getScaleFactor();
                        zoom *= 1f + (factor - 1f) * 0.85f;

                        zoom = Math.max(
                                MIN_ZOOM,
                                Math.min(zoom, MAX_ZOOM)
                        );

                        float ratio = zoom / oldZoom;

                        float fx = detector.getFocusX()
                                - getWidth() / 2f;

                        float fy = detector.getFocusY()
                                - getHeight() / 2f;

                        offsetX = fx
                                - (fx - offsetX) * ratio;

                        offsetY = fy
                                - (fy - offsetY) * ratio;

                        limitCamera();
                        invalidate();
                        return true;
                    }
                }
        );
    }

    // -----------------------------------
    // 1. 애기별 / 큰 별
    // -----------------------------------

    public void setStarCounts(int days, int months) {

        days = Math.max(0, days);
        months = Math.max(0, months);

        if (currentDays == days &&
                currentMonths == months) {
            return;
        }

        currentDays = days;
        currentMonths = months;

        stars.clear();

        for (int i = 1; i <= days; i++) {
            stars.add(createStar(i, false));
        }

        for (int i = 1; i <= months; i++) {
            stars.add(createStar(i, true));
        }

        starsVersion++; // [sh] 성능: 고정 별 레이어 다시 만들기

        limitCamera();
        invalidate();
    }

    private Star createStar(int index, boolean big) {

        long seed = 913701L
                + (long) index * 104729L
                + (big ? 500000L : 0L);

        Random random = new Random(seed);

        int order = big ? index * 30 : index;

        float maxRadius = 50f
                + 28f * (float) Math.sqrt(order);

        float x;
        float y;

        boolean clustered = order > 20
                && random.nextFloat() < 0.38f;

        if (clustered) {

            float[][] centers = {
                    {-170f, -140f},
                    {190f, -110f},
                    {-130f, 210f},
                    {180f, 200f}
            };

            int cluster =
                    random.nextInt(centers.length);

            x = centers[cluster][0]
                    + (float) random.nextGaussian() * 90f;

            y = centers[cluster][1]
                    + (float) random.nextGaussian() * 110f;

        } else {

            double angle =
                    random.nextDouble() * Math.PI * 2;

            float distance = maxRadius
                    * (float) Math.sqrt(random.nextDouble());

            x = (float) (Math.cos(angle) * distance);
            y = (float) (Math.sin(angle) * distance);
        }

        float size = big
                ? 80f + random.nextFloat() * 86f
                : 41f + random.nextFloat() * 50f;

        // 애기별과 큰 별 모두 5개 이미지 중 하나 선택
        int imageIndex = random.nextInt(5);

        // [sh] 성능: 위치를 만든 random과 별도 시드 → 기존 위치·크기·그림은 그대로
        float twinkleKey = new Random(seed * 31L + 17L).nextFloat();

        return new Star(x, y, size, big, imageIndex, twinkleKey);
    }

    // -----------------------------------
    // 2. 천체 공통 배치
    // -----------------------------------

    // 행성 전용 배치: 처음 화면 안의 직사각형 영역에 놓음
    private Body placePlanet(int id, float width, float height, Random random) {

        float scale = 1f;

        while (true) {

            // 행성이 화면 밖으로 삐져나오지 않도록 행성 크기만큼 안쪽에서 고름
            float rangeX = Math.max(
                    10f, PLANET_AREA_HALF_W * scale - width / 2f);

            float rangeY = Math.max(
                    10f, PLANET_AREA_HALF_H * scale - height / 2f);

            for (int attempt = 0; attempt < 400; attempt++) {

                float x = (random.nextFloat() * 2f - 1f) * rangeX;
                float y = PLANET_AREA_CENTER_Y
                        + (random.nextFloat() * 2f - 1f) * rangeY;

                if (isFarEnoughForPlanet(x, y, width, height)) {

                    Body body = new Body(
                            PLANET, id, x, y, width, height, PLANET_MIN_GAP
                    );

                    reservedBodies.add(body);
                    return body;
                }
            }

            // 자리가 없으면 영역을 조금씩 넓힘 (행성이 많아졌을 때)
            scale += 0.25f;
        }
    }

    private boolean isFarEnoughForPlanet(
            float x, float y, float width, float height) {

        // 블랙홀과 너무 가까우면 제외 (행성 크기의 절반만큼 더 멀리)
        double toBlackhole = Math.hypot(
                x - BLACKHOLE_X_DP,
                y - BLACKHOLE_Y_DP
        );

        if (toBlackhole < BLACKHOLE_AVOID_DP + Math.max(width, height) / 2f) {
            return false;
        }

        for (Body other : reservedBodies) {

            // 아직 화면에 안 나오는 초신성/백색왜성(3번째 이후)은 무시
            if ((other.type == SUPERNOVA || other.type == WHITE_DWARF)
                    && other.id > 2) {
                continue;
            }

            float dx = Math.max(
                    0f,
                    Math.abs(x - other.x) - (width + other.width) / 2f
            );

            float dy = Math.max(
                    0f,
                    Math.abs(y - other.y) - (height + other.height) / 2f
            );

            if (Math.hypot(dx, dy) < PLANET_GAP) {
                return false;
            }
        }

        return true;
    }


    private Body placeBody(
            int type, int id,
            float width, float height,
            float minGap,
            Random random) {

        float radius = 550f;

        while (true) {

            for (int attempt = 0; attempt < 300; attempt++) {

                double angle =
                        random.nextDouble() * Math.PI * 2;

                float distance = radius
                        * (float) Math.sqrt(random.nextDouble());

                float x = (float)
                        (Math.cos(angle) * distance);

                float y = (float)
                        (Math.sin(angle) * distance);

                if (isFarEnough(
                        x, y, width, height, minGap)) {

                    Body body = new Body(
                            type, id,
                            x, y, width, height, minGap
                    );

                    reservedBodies.add(body);
                    return body;
                }
            }

            radius += 200f;
        }
    }

    // 이미지 표시 영역 사이 최소 거리 검사
    private boolean isFarEnough(
            float x, float y,
            float width, float height,
            float minGap) {

        for (Body other : reservedBodies) {

            float dx = Math.max(
                    0f,
                    Math.abs(x - other.x)
                            - (width + other.width) / 2f
            );

            float dy = Math.max(
                    0f,
                    Math.abs(y - other.y)
                            - (height + other.height) / 2f
            );

            double distance = Math.hypot(dx, dy);

            float requiredGap = Math.max(
                    minGap,
                    other.minGap
            );

            if (distance < requiredGap) {
                return false;
            }
        }

        return true;
    }

    // -----------------------------------
    // 3. 별자리
    // -----------------------------------

    private void createConstellationPositions() {

        Random random = new Random(20261119L);

        for (int month = 1; month <= 12; month++) {

            Bitmap bitmap =
                    constellationBitmaps[month - 1];

            if (bitmap == null) {
                continue;
            }

            float width = 95f + (month % 3) * 10f;

            float height = width
                    * bitmap.getHeight()
                    / (float) bitmap.getWidth();

            Body body = placeBody(
                    CONSTELLATION,
                    month,
                    width,
                    height,
                    CONSTELLATION_MIN_GAP,
                    random
            );

            constellationPositions.add(body);
        }
    }

    public void setConstellationMask(int mask) {

        if (currentConstellationMask == mask) {
            return;
        }

        currentConstellationMask = mask;
        visibleConstellations.clear();

        for (Body body : constellationPositions) {

            int bit = 1 << (body.id - 1);

            if ((mask & bit) != 0) {
                visibleConstellations.add(body);
            }
        }

        bodiesVersion++; // [sh] 성능: 천체 레이어 다시 만들기
        limitCamera();
        invalidate();
    }

    // -----------------------------------
    // 4. 초신성 / 백색왜성
    // -----------------------------------

    private void createSpecialPositions() {

        Random supernovaRandom = new Random(842113L);
        Random whiteDwarfRandom = new Random(934871L);

        // 배치와 별도로 고정 시드를 사용해 재실행해도 같은 이미지 유지
        Random supernovaImageRandom = new Random(742391L);
        Random whiteDwarfImageRandom = new Random(619827L);

        for (int i = 1; i <= MAX_SPECIAL_BODIES; i++) {

            float width = 50f
                    + supernovaRandom.nextFloat() * 20f;

            int imageIndex = supernovaImageRandom.nextInt(supernovaBitmaps.length);
            supernovaImageIndices[i - 1] = imageIndex;
            Bitmap bitmap = supernovaBitmaps[imageIndex];

            float height = width
                    * bitmap.getHeight()
                    / (float) bitmap.getWidth();

            Body body = placeBody(
                    SUPERNOVA,
                    i,
                    width,
                    height,
                    SUPERNOVA_MIN_GAP,
                    supernovaRandom
            );

            supernovaPositions.add(body);
        }

        for (int i = 1; i <= MAX_SPECIAL_BODIES; i++) {

            float width = 300f
                    + whiteDwarfRandom.nextFloat() * 12f;

            int imageIndex = whiteDwarfImageRandom.nextInt(whiteDwarfBitmaps.length);
            whiteDwarfImageIndices[i - 1] = imageIndex;
            Bitmap bitmap = whiteDwarfBitmaps[imageIndex];

            float height = width
                    * bitmap.getHeight()
                    / (float) bitmap.getWidth();

            Body body = placeBody(
                    WHITE_DWARF,
                    i,
                    width,
                    height,
                    WHITE_DWARF_MIN_GAP,
                    whiteDwarfRandom
            );

            whiteDwarfPositions.add(body);
        }
    }

    public void setSpecialBodyCounts(
            int supernova, int whiteDwarf) {

        supernova = Math.max(
                0, Math.min(supernova, MAX_SPECIAL_BODIES)
        );

        whiteDwarf = Math.max(
                0, Math.min(whiteDwarf, MAX_SPECIAL_BODIES)
        );

        if (supernovaCount == supernova &&
                whiteDwarfCount == whiteDwarf) {
            return;
        }

        supernovaCount = supernova;
        whiteDwarfCount = whiteDwarf;

        visibleSpecialBodies.clear();

        for (int i = 0; i < supernova; i++) {
            visibleSpecialBodies.add(
                    supernovaPositions.get(i)
            );
        }

        for (int i = 0; i < whiteDwarf; i++) {
            visibleSpecialBodies.add(
                    whiteDwarfPositions.get(i)
            );
        }

        bodiesVersion++; // [sh] 성능: 천체 레이어 다시 만들기
        limitCamera();
        invalidate();
    }

    // -----------------------------------
    // 5. 행성 생성
    // -----------------------------------

    private void createPlanetPositions() {

        // 고정 시드: 앱 재실행 후에도 동일한 배치
        Random random = new Random(552011L);

        // 기존 천체의 위치는 변경하지 않고
        // 빈 공간에 행성을 추가
        for (int i = 1; i <= MAX_PLANETS; i++) {

            Bitmap bitmap = planetBitmaps[
                    (i - 1) % planetBitmaps.length
                    ];

            if (bitmap == null) {
                continue;
            }

            // 행성 크기: 기본 35~75dp 에 배율 적용 (2배 = 70~150dp)
            float width = (35f + random.nextFloat() * 10f) * PLANET_SIZE_SCALE;

            // PNG 원본 비율 유지
            float height = width
                    * bitmap.getHeight()
                    / (float) bitmap.getWidth();

            Body body = placePlanet(i, width, height, random);

            planetPositions.add(body);
        }
    }

    // 실제 화면에 표시할 행성 개수
    public void setPlanetCount(int count) {

        count = Math.max(
                0,
                Math.min(count, MAX_PLANETS)
        );

        if (planetCount == count) {
            return;
        }

        planetCount = count;
        visiblePlanets.clear();

        for (int i = 0; i < count; i++) {
            visiblePlanets.add(planetPositions.get(i));
        }

        limitCamera();
        invalidate();
    }

    // -----------------------------------
    // 6. 화면에 천체 그리기
    // -----------------------------------

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        // 블랙홀이 있을 때 가끔 화면 전체가 흔들림 (평소엔 0)
        canvas.save();
        canvas.translate(blackholeEffect.shakeX(), blackholeEffect.shakeY());

        // [sh] 성능: 고정 별·반짝이는 별·별자리·초신성·백색왜성 (안 움직이는 건 레이어)
        drawStaticLayers(canvas);
        drawBodies(canvas, visiblePlanets);
        drawBlackhole(canvas);   // na가 추가

        canvas.restore();

        // 흔들리는 동안은 부드럽게 보이도록 프레임마다 다시 그림
        if (blackholeEffect.isShaking()) {
            postInvalidateOnAnimation();
        } else if ((!twinkleStars.isEmpty() || !visiblePlanets.isEmpty())
                && getWindowVisibility() == View.VISIBLE
                && isShown()) {
            // [sh] 성능·끊김: 별 반짝임 + 행성 둥둥 → 보이는 동안 vsync에 맞춰 매 프레임(60fps) 다시 그림.
            // 고정 별은 레이어라 다시 그리지 않고 반짝이는 별·천체만 그림.
            // (예전엔 33ms·50ms Handler 예약 두 개 → 30/20fps로 끊겨 보임.
            //  postOnAnimationDelayed는 가만히 있을 때 프레임 시작이 100ms+ 늦어져서 쓰지 않음)
            // 화면이 꺼지거나 다른 화면으로 가면 onDraw가 안 불리므로 루프도 멈춤 → 다시 보이면 onWindowVisibilityChanged에서 재시작
            postInvalidateOnAnimation();
        }
    }

    // 우주 재판장 연동: 진행 중인 내 블랙홀이 있으면 표시 - na가 추가
    // (없다가 생기는 순간에만 등장 연출이 나옴)
    public void setBlackholeVisible(boolean visible) {
        blackholeEffect.setVisible(visible);
    }

    // 블랙홀 아래 타이머 글자 (null 이면 숨김), urgent = 붉게 깜빡임 - na가 추가
    public void setBlackholeLabel(String text, boolean urgent) {
        blackholeEffect.setLabel(text, urgent);
    }

    public void setOnBlackholeClickListener(OnBlackholeClickListener listener) {
        blackholeClickListener = listener;
    }

    // 드래그가 아닌 짧은 탭이면서 블랙홀 이미지 위를 눌렀는지
    private boolean isTapOnBlackhole(float upX, float upY) {

        if (!blackholeEffect.isVisible() || blackholeClickListener == null) {
            return false;
        }

        // 10dp 이상 움직였으면 드래그로 보고 제외
        float slop = 10f * density;
        if (Math.abs(upX - downX) > slop || Math.abs(upY - downY) > slop) {
            return false;
        }

        float cx = getWidth() / 2f + offsetX
                + BLACKHOLE_X_DP * density * zoom;
        float cy = getHeight() / 2f + offsetY
                + BLACKHOLE_Y_DP * density * zoom;

        // 이미지가 작아져도 누르기 쉽게 최소 24dp 반경은 보장
        float radius = Math.max(
                BLACKHOLE_TAP_DP * density * zoom,
                24f * density);

        float dx = upX - cx;
        float dy = upY - cy;
        return dx * dx + dy * dy <= radius * radius;
    }

    private void drawBlackhole(Canvas canvas) {
        if (!blackholeEffect.isVisible()) { return; }
        float x = getWidth() / 2f + offsetX
                + BLACKHOLE_X_DP * density * zoom;
        float y = getHeight() / 2f + offsetY
                + BLACKHOLE_Y_DP * density * zoom;
        float half = BLACKHOLE_SIZE_DP * density * zoom / 2f;

        // 후광과 아래 타이머까지 감안해 넉넉하게 화면 밖 판정
        float margin = half * 1.8f + 40f * density;
        if (x + margin < 0 || x - margin > getWidth()
                || y + margin < 0 || y - margin > getHeight()) {
            return;
        }

        blackholeEffect.draw(canvas, x, y, half);
    }

    // 화면에 보일 때만 블랙홀 애니메이션 동작 (배터리 절약) - na가 추가
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        blackholeEffect.setRunning(getWindowVisibility() == View.VISIBLE);
    }

    @Override
    protected void onDetachedFromWindow() {
        blackholeEffect.setRunning(false);
        // [sh] 성능: 화면에서 빠지면 고정 별 레이어(GPU 텍스처)를 놓아 주고, 다시 붙으면 새로 만듦
        if (starLayer != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ((StarLayer) starLayer).release();
            ((StarLayer) bodyLayer).release();
        }
        layerStarsVersion = -1;
        layerBodiesVersion = -1;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        blackholeEffect.setRunning(visibility == View.VISIBLE && isAttachedToWindow());
        // [sh] 끊김: 다시 보이면 애니메이션 루프 재시작 (안 보이는 동안은 onDraw가 안 불려 자동으로 멈춤)
        if (visibility == View.VISIBLE) {
            invalidate();
        }
    }

    // [sh] 성능: 안 움직이는 것 그리기 (그리는 순서는 예전과 같음: 고정 별 → 반짝이는 별 → 별자리 → 초신성·백색왜성)
    //  - 반짝이지 않는 별(대부분)은 고정 별 레이어(RenderNode)에 한 번 그려 두고, 드래그 땐 이동만
    //  - 반짝이는 별(화면 근처 약 MAX_TWINKLE_STARS개, 별마다 고정)만 매 프레임 그림
    //  - 별자리·초신성·백색왜성은 천체 레이어(RenderNode)에 한 번 그려 두고 이동만 (반짝이는 별 위에 놓여 겹침 순서 유지)
    //  - 레이어를 못 쓰는 경우(API 28 이하·소프트웨어 Canvas)와 핀치 줌 중에는 예전처럼 직접 그림
    //  위치·크기·그림·반짝임 공식은 예전과 같음
    private void drawStaticLayers(Canvas canvas) {

        if (getWidth() == 0 || getHeight() == 0) {
            twinkleStars.clear();
            return;
        }

        long now = SystemClock.uptimeMillis();
        if (zoom != lastDrawZoom) {
            lastDrawZoom = zoom;
            lastZoomChangeAt = now;
        }

        boolean useLayer = canvas.isHardwareAccelerated()
                && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;

        if (!useLayer) {
            // 레이어 없이: 반짝일 별 선정만 화면 기준으로 갱신하고 전부 직접 그림
            if (layerStarsVersion != starsVersion || layerZoom != zoom) {
                chooseTwinkleStars(zoom, offsetX, offsetY, 0f, 0f);
                layerStarsVersion = starsVersion;
                layerZoom = zoom;
            }
            drawStaticDirect(canvas, now);
            return;
        }

        if (starLayer == null) {
            starLayer = new StarLayer("galaxyStars");
            bodyLayer = new StarLayer("galaxyBodies");
        }

        // 핀치 줌 중(줌이 바뀐 지 ZOOM_SETTLE_MS 안): 레이어를 매번 새로 만들지 않고 직접 그림.
        // 줌이 멈추면 아래에서 새 줌으로 레이어를 다시 만듦
        boolean zoomChanging = layerZoom >= 0f
                && zoom != layerZoom
                && now - lastZoomChangeAt < ZOOM_SETTLE_MS;

        if (zoomChanging) {
            if (!zoomSettlePosted) {
                zoomSettlePosted = true;
                postDelayed(() -> {
                    zoomSettlePosted = false;
                    invalidate();
                }, ZOOM_SETTLE_MS);
            }
            drawStaticDirect(canvas, now);
            return;
        }

        float marginX = getWidth() * LAYER_MARGIN;
        float marginY = getHeight() * LAYER_MARGIN;

        // 카메라가 레이어 범위를 벗어났거나 줌·크기가 바뀌면 두 레이어 모두 다시 기록
        boolean cameraMoved = layerZoom != zoom
                || layerWidth != getWidth()
                || layerHeight != getHeight()
                || Math.abs(offsetX - layerOffsetX) > marginX
                || Math.abs(offsetY - layerOffsetY) > marginY;

        if (cameraMoved) {
            layerZoom = zoom;
            layerOffsetX = offsetX;
            layerOffsetY = offsetY;
            layerWidth = getWidth();
            layerHeight = getHeight();
        }

        // 별 목록이 바뀌었을 때만 별 레이어, 별자리·특수천체가 바뀌었을 때만 천체 레이어를 다시 기록
        if (cameraMoved || layerStarsVersion != starsVersion) {
            layerStarsVersion = starsVersion;
            chooseTwinkleStars(zoom, offsetX, offsetY, marginX, marginY);
            ((StarLayer) starLayer).record(this, false, marginX, marginY);
        }
        if (cameraMoved || layerBodiesVersion != bodiesVersion) {
            layerBodiesVersion = bodiesVersion;
            ((StarLayer) bodyLayer).record(this, true, marginX, marginY);
        }

        float dx = offsetX - layerOffsetX - marginX;
        float dy = offsetY - layerOffsetY - marginY;

        if (!stars.isEmpty()) {
            canvas.save();
            canvas.translate(dx, dy);
            ((StarLayer) starLayer).draw(canvas);
            canvas.restore();

            drawTwinkleStars(canvas, now);
        }

        if (!visibleConstellations.isEmpty() || !visibleSpecialBodies.isEmpty()) {
            canvas.save();
            canvas.translate(dx, dy);
            ((StarLayer) bodyLayer).draw(canvas);
            canvas.restore();
        }
    }

    /** [sh] 성능: 레이어 없이 예전처럼 직접 그림 (같은 순서) */
    private void drawStaticDirect(Canvas canvas, long now) {
        if (!stars.isEmpty()) {
            drawStaticStarsDirect(canvas);
            drawTwinkleStars(canvas, now);
        } else {
            twinkleStars.clear();
        }
        drawBodies(canvas, visibleConstellations);
        drawBodies(canvas, visibleSpecialBodies);
    }

    /** [sh] 성능: 천체 레이어용 — 레이어 좌표(화면 + 상하좌우 여유)로 별자리·초신성·백색왜성을 그림 */
    private void drawBodiesForLayer(Canvas canvas, float marginX, float marginY) {
        drawBodiesAt(canvas, visibleConstellations,
                layerOffsetX + marginX, layerOffsetY + marginY, layerZoom, marginX, marginY);
        drawBodiesAt(canvas, visibleSpecialBodies,
                layerOffsetX + marginX, layerOffsetY + marginY, layerZoom, marginX, marginY);
    }

    /**
     * [sh] 성능: 화면(+여유) 근처 별 수를 세서 반짝일 비율을 정함 (근처 별이 MAX_TWINKLE_STARS 이하면 전부 반짝임).
     * 어느 별이 반짝일지는 별마다 고정값(twinkleKey)으로 정해서 프레임마다 바뀌지 않음.
     */
    private void chooseTwinkleStars(float z, float ox, float oy, float marginX, float marginY) {
        float centerX = getWidth() / 2f + ox;
        float centerY = getHeight() / 2f + oy;
        float sizeZoom = (float) Math.pow(z, STAR_ZOOM_POWER);
        int near = 0;
        for (Star star : stars) {
            float x = centerX + star.x * density * z;
            float y = centerY + star.y * density * z;
            float half = star.size * density * sizeZoom / 2f;
            if (x + half >= -marginX && x - half <= getWidth() + marginX
                    && y + half >= -marginY && y - half <= getHeight() + marginY) {
                near++;
            }
        }
        twinkleFraction = near <= MAX_TWINKLE_STARS
                ? 1.01f : MAX_TWINKLE_STARS / (float) near;
        twinkleStars.clear();
        for (Star star : stars) {
            if (star.twinkleKey < twinkleFraction) {
                twinkleStars.add(star);
            }
        }
    }

    /** [sh] 성능: 고정 별(반짝이지 않는 별)을 현재 카메라로 직접 그림 */
    private void drawStaticStarsDirect(Canvas canvas) {
        float centerX = getWidth() / 2f + offsetX;
        float centerY = getHeight() / 2f + offsetY;
        float sizeZoom = (float) Math.pow(zoom, STAR_ZOOM_POWER);
        for (Star star : stars) {
            if (star.twinkleKey < twinkleFraction) {
                continue;
            }
            drawOneStar(canvas, star,
                    centerX + star.x * density * zoom,
                    centerY + star.y * density * zoom,
                    sizeZoom, staticAlpha(star), 0f, 0f);
        }
    }

    /** [sh] 성능: 레이어용 — 레이어 좌표(화면 + 상하좌우 여유)로 고정 별을 그림 */
    private void drawStaticStarsForLayer(Canvas canvas, float marginX, float marginY) {
        float centerX = getWidth() / 2f + layerOffsetX + marginX;
        float centerY = getHeight() / 2f + layerOffsetY + marginY;
        float sizeZoom = (float) Math.pow(layerZoom, STAR_ZOOM_POWER);
        for (Star star : stars) {
            if (star.twinkleKey < twinkleFraction) {
                continue;
            }
            drawOneStar(canvas, star,
                    centerX + star.x * density * layerZoom,
                    centerY + star.y * density * layerZoom,
                    sizeZoom, staticAlpha(star), marginX, marginY);
        }
    }

    /** [sh] 성능: 반짝이는 별만 현재 시각 기준으로 그림 (반짝임 공식은 예전과 같음) */
    private void drawTwinkleStars(Canvas canvas, long nowMs) {
        float centerX = getWidth() / 2f + offsetX;
        float centerY = getHeight() / 2f + offsetY;
        float sizeZoom = (float) Math.pow(zoom, STAR_ZOOM_POWER);

        // 별 반짝임 애니메이션 시간
        float time = nowMs / 1000f;

        // [sh] 성능: 매 프레임 반복자 객체를 만들지 않도록 인덱스로 돎
        for (int ti = 0, tn = twinkleStars.size(); ti < tn; ti++) {
            Star star = twinkleStars.get(ti);

            // 별마다 다른 시작 위치와 반짝임 속도
            float phase = star.x * 0.037f + star.y * 0.061f;

            float speed = 0.8f + (
                    Math.abs(star.x * 0.013f + star.y * 0.017f) % 0.9f
            );

            // -1 ~ 1 사이에서 부드럽게 변화
            float twinkle = (float) Math.sin(time * speed + phase);

            // 애기별은 조금 더 반짝이고, 큰 별은 은은하게
            float minAlpha = star.big ? 0.6f : 0.5f;

            float alpha = minAlpha
                    + (1f - minAlpha) * (twinkle + 1f) / 2f;

            drawOneStar(canvas, star,
                    centerX + star.x * density * zoom,
                    centerY + star.y * density * zoom,
                    sizeZoom, alpha, 0f, 0f);
        }
    }

    /** [sh] 성능: 반짝이지 않는 별의 고정 투명도 = 반짝임 범위의 가운데 (애기별 0.75, 큰 별 0.8) */
    private static float staticAlpha(Star star) {
        float minAlpha = star.big ? 0.6f : 0.5f;
        return (minAlpha + 1f) / 2f;
    }

    /** [sh] 성능: 별 하나 그리기 (화면/레이어 밖이면 생략). 크기·비율 계산은 예전과 같음 */
    private void drawOneStar(Canvas canvas, Star star, float x, float y,
                             float sizeZoom, float alpha, float marginX, float marginY) {

        Bitmap bitmap = star.big
                ? bigBitmaps[star.imageIndex]
                : babyBitmaps[star.imageIndex];

        if (bitmap == null) {
            return;
        }

        // 원본 PNG 비율 유지
        float width = star.size * density * sizeZoom;
        float height = width * bitmap.getHeight()
                / (float) bitmap.getWidth();

        float halfW = width / 2f;
        float halfH = height / 2f;

        // 화면(레이어) 밖에 있는 별은 그리지 않음
        if (x + halfW < 0 ||
                x - halfW > getWidth() + marginX * 2f ||
                y + halfH < 0 ||
                y - halfH > getHeight() + marginY * 2f) {
            return;
        }

        drawRect.set(x - halfW, y - halfH, x + halfW, y + halfH);

        starPaint.setAlpha((int) (alpha * 255f));
        canvas.drawBitmap(bitmap, null, drawRect, starPaint);
    }

    /**
     * [sh] 성능: 고정 별 레이어 (API 29+). 고정 별을 RenderNode에 한 번 기록하고,
     * USE_GPU_LAYER면 GPU 텍스처로 한 번 그려 둬서 드래그 땐 이동만 함.
     */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private static final class StarLayer {
        private final android.graphics.RenderNode node;

        StarLayer(String name) {
            node = new android.graphics.RenderNode(name);
            node.setUseCompositingLayer(USE_GPU_LAYER, null);
        }

        /** bodies=false: 고정 별, true: 별자리·초신성·백색왜성 */
        void record(GalaxyView view, boolean bodies, float marginX, float marginY) {
            int w = Math.round(view.getWidth() + marginX * 2f);
            int h = Math.round(view.getHeight() + marginY * 2f);
            node.setPosition(0, 0, w, h);
            android.graphics.RecordingCanvas c = node.beginRecording(w, h);
            try {
                if (bodies) {
                    view.drawBodiesForLayer(c, marginX, marginY);
                } else {
                    view.drawStaticStarsForLayer(c, marginX, marginY);
                }
            } finally {
                node.endRecording();
            }
        }

        void draw(Canvas canvas) {
            canvas.drawRenderNode(node);
        }

        void release() {
            node.discardDisplayList();
        }
    }

    private void drawBodies(
            Canvas canvas, ArrayList<Body> bodies) {
        drawBodiesAt(canvas, bodies, offsetX, offsetY, zoom, 0f, 0f);
    }

    /**
     * [sh] 성능: 카메라(ox, oy, z)와 여유(margin)를 받아 그림 (레이어 기록에도 씀).
     * 매 프레임 반복자 객체를 만들지 않도록 인덱스로 돎. 위치·크기 계산은 예전과 같음
     */
    private void drawBodiesAt(Canvas canvas, ArrayList<Body> bodies,
                              float ox, float oy, float z,
                              float marginX, float marginY) {

        float centerX = getWidth() / 2f;
        float centerY = getHeight() / 2f;

        for (int bi = 0, bn = bodies.size(); bi < bn; bi++) {
            Body body = bodies.get(bi);

            Bitmap bitmap = getBodyBitmap(body);

            if (bitmap == null) {
                continue;
            }

            float x = centerX + ox
                    + body.x * density * z;

            float y = centerY + oy
                    + body.y * density * z;

            if (body.type == PLANET) {
                y += (float) Math.sin(2.0 * Math.PI
                        * (android.os.SystemClock.uptimeMillis() / PLANET_FLOAT_MS
                        + body.id * 0.37)) * PLANET_FLOAT_DP * density * z;
            }

            // 별자리·초신성·백색왜성·행성은
            // 위치와 크기 모두 줌 적용
            float width = body.width * density * z;
            float height = body.height * density * z;

            if (body.type == PLANET && bitmap.getWidth() > 0) {
                height = width * bitmap.getHeight()
                        / (float) bitmap.getWidth();
            }

            float halfW = width / 2f;
            float halfH = height / 2f;

            if (x + halfW < 0 ||
                    x - halfW > getWidth() + marginX * 2f ||
                    y + halfH < 0 ||
                    y - halfH > getHeight() + marginY * 2f) {
                continue;
            }

            drawRect.set(
                    x - halfW,
                    y - halfH,
                    x + halfW,
                    y + halfH
            );

            canvas.drawBitmap(
                    bitmap, null, drawRect, imagePaint
            );
        }
    }


    private String findTappedPlanet(float touchX, float touchY) {

        float slop = 10f * density;

        // 드래그를 클릭으로 인식하지 않음
        if (Math.abs(touchX - downX) > slop
                || Math.abs(touchY - downY) > slop) {
            return null;
        }

        // 화면에서 마지막에 그린 행성부터 확인
        for (int i = visiblePlanets.size() - 1; i >= 0; i--) {

            Body body = visiblePlanets.get(i);
            int slot = body.id - 1;

            if (slot < 0
                    || slot >= planetDocumentIds.size()) {
                continue;
            }

            Bitmap image = getBodyBitmap(body);

            if (image == null || image.getWidth() == 0) {
                continue;
            }

            float centerX = getWidth() / 2f + offsetX
                    + body.x * density * zoom;

            float centerY = getHeight() / 2f + offsetY
                    + body.y * density * zoom;

            float imageWidth =
                    body.width * density * zoom;

            float imageHeight = imageWidth
                    * image.getHeight()
                    / (float) image.getWidth();

            // 작은 행성도 터치할 수 있도록 최소 영역 확보
            float halfW = Math.max(
                    imageWidth / 2f,
                    24f * density
            );

            float halfH = Math.max(
                    imageHeight / 2f,
                    24f * density
            );

            if (Math.abs(touchX - centerX) <= halfW
                    && Math.abs(touchY - centerY) <= halfH) {

                return planetDocumentIds.get(slot);
            }
        }

        return null;
    }

    private Bitmap getBodyBitmap(Body body) {

        if (body.type == CONSTELLATION) {
            // id = 월(1~12)
            return constellationBitmaps[body.id - 1];
        }

        if (body.type == SUPERNOVA) {
            return supernovaBitmaps[supernovaImageIndices[body.id - 1]];
        }

        if (body.type == WHITE_DWARF) {
            return whiteDwarfBitmaps[whiteDwarfImageIndices[body.id - 1]];
        }

        if (body.type == PLANET) {

            int slot = body.id - 1;
            int index = slot % planetBitmaps.length;

            // 행성 문서의 planetAsset("planet_03")대로 모양을 고름
            if (slot >= 0 && slot < planetAssets.size()) {

                String asset = planetAssets.get(slot);

                if (asset != null && asset.startsWith("planet_")) {
                    try {
                        int n = Integer.parseInt(asset.substring(7));
                        if (n >= 1 && n <= planetBitmaps.length) {
                            index = n - 1;
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            return planetBitmaps[index];
        }

        return null;
    }

    // -----------------------------------
    // 7. 카메라 이동 범위
    // -----------------------------------

    private void limitCamera() {

        if (getWidth() == 0 || getHeight() == 0) {
            return;
        }

        int days = Math.max(0, currentDays);
        int months = Math.max(0, currentMonths);

        int order = Math.max(days, months * 30);

        float worldRadius = 50f
                + 28f * (float) Math.sqrt(order);

        for (Body body : visibleConstellations) {
            worldRadius = Math.max(
                    worldRadius, getBodyExtent(body)
            );
        }

        for (Body body : visibleSpecialBodies) {
            worldRadius = Math.max(
                    worldRadius, getBodyExtent(body)
            );
        }

        // 행성이 멀리 생성되어도 이동할 수 있도록
        for (Body body : visiblePlanets) {
            worldRadius = Math.max(
                    worldRadius, getBodyExtent(body)
            );
        }

        float radiusPx = worldRadius * density * zoom;

        float maxX = Math.max(
                100f * density,
                radiusPx + getWidth() * 0.25f
        );

        float maxY = Math.max(
                100f * density,
                radiusPx + getHeight() * 0.25f
        );

        cameraLimitX = maxX;
        cameraLimitY = maxY;

        offsetX = Math.max(
                -maxX,
                Math.min(offsetX, maxX)
        );

        offsetY = Math.max(
                -maxY,
                Math.min(offsetY, maxY)
        );

        dispatchCameraState();
    }

    private float getBodyExtent(Body body) {

        float extentX = Math.abs(body.x)
                + body.width / 2f;

        float extentY = Math.abs(body.y)
                + body.height / 2f;

        return Math.max(extentX, extentY) + 50f;
    }

    @Override
    protected void onSizeChanged(
            int w, int h, int oldw, int oldh) {

        super.onSizeChanged(w, h, oldw, oldh);
        limitCamera();
    }

    // -----------------------------------
    // 8. 드래그 및 핀치 줌
    // -----------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent event) {

        scaleDetector.onTouchEvent(event);

        switch (event.getActionMasked()) {

            case MotionEvent.ACTION_DOWN:
                inertiaScroller.forceFinished(true);
                releaseVelocityTracker();
                velocityTracker = VelocityTracker.obtain();
                velocityTracker.addMovement(event);

                lastX = event.getX();
                lastY = event.getY();
                downX = lastX;
                downY = lastY;
                dragged = false;
                hadMultiTouch = false;
                return true;

            case MotionEvent.ACTION_POINTER_DOWN:
                hadMultiTouch = true;
                releaseVelocityTracker();
                inertiaScroller.forceFinished(true);
                return true;

            case MotionEvent.ACTION_MOVE:
                if (!hadMultiTouch
                        && event.getPointerCount() == 1
                        && !scaleDetector.isInProgress()) {

                    float x = event.getX();
                    float y = event.getY();

                    if (velocityTracker != null) {
                        velocityTracker.addMovement(event);
                    }

                    if (Math.hypot(x - downX, y - downY) > 8f * density) {
                        dragged = true;
                    }

                    offsetX += x - lastX;
                    offsetY += y - lastY;

                    lastX = x;
                    lastY = y;

                    limitCamera();
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_POINTER_UP:
                return true;

            case MotionEvent.ACTION_UP:
                if (!hadMultiTouch) {
                    float x = event.getX();
                    float y = event.getY();

                    if (dragged) {
                        // 손을 뗐을 때 약하게 이어지는 관성 이동
                        if (velocityTracker != null) {
                            velocityTracker.addMovement(event);
                            velocityTracker.computeCurrentVelocity(1000, 6000f);

                            float vx = velocityTracker.getXVelocity() * 0.42f;
                            float vy = velocityTracker.getYVelocity() * 0.42f;

                            if (Math.hypot(vx, vy) > 120f * density) {
                                inertiaScroller.fling(
                                        Math.round(offsetX), Math.round(offsetY),
                                        Math.round(vx), Math.round(vy),
                                        -Math.round(cameraLimitX), Math.round(cameraLimitX),
                                        -Math.round(cameraLimitY), Math.round(cameraLimitY)
                                );
                                postInvalidateOnAnimation();
                            }
                        }
                    } else {
                        // 탭과 드래그가 섞이지 않도록 제스처를 구분
                        String planetId = findTappedPlanet(x, y);
                        if (planetId != null && planetClickListener != null) {
                            planetClickListener.onPlanetClick(planetId);
                        } else if (isTapOnBlackhole(x, y)
                                && blackholeClickListener != null) {
                            blackholeClickListener.onBlackholeClick();
                        }
                        performClick();
                    }
                }

                releaseVelocityTracker();
                dragged = false;
                hadMultiTouch = false;
                return true;

            case MotionEvent.ACTION_CANCEL:
                releaseVelocityTracker();
                dragged = false;
                hadMultiTouch = false;
                return true;
        }

        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
