
package com.example.starring;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.starring.chat.ChatActivity;
import com.example.starring.common.BlackholeLock;
import com.example.starring.common.GalaxyDates;
import com.example.starring.common.Navigator;
import com.example.starring.court.StarConsumption;
import com.example.starring.court.CourtMainActivity;
import com.example.starring.court.CourtWriteActivity;
import com.example.starring.court.CourtNotice;
import com.example.starring.court.CourtRepository;
import com.example.starring.court.CourtPost;
import com.example.starring.court.CourtVoteActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.DocumentSnapshot;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GalaxyActivity extends Activity {

    // ====================================
    // 은하계 화면
    // ====================================

    private GalaxyView galaxyView;
    private View galaxyBackground;
    private GalaxyParallaxBackgroundView parallaxBackground;
    private FrameLayout galaxyContainer;

    // ====================================
    // 태양계 메뉴
    // ====================================

    private View solarDimOverlay;
    private SolarOrbitMenuView solarMenu;
    private ImageView btnSun;
    private View solarEdgeHandle;

    private boolean menuOpen = false;

    // 태양은 평소 왼쪽 화면 밖에 숨겨지고, 작은 엣지 손잡이만 보임
    private static final long SUN_SLIDE_MS = 300L;
    private static final float EDGE_REVEAL_DP = 120f;
    private static final float EDGE_OPEN_THRESHOLD_DP = 50f;
    private float edgeDownRawX;
    private boolean edgeWasDragged;

    // ====================================
    // 효과음 (메뉴 열기/닫기, 행성 선택)
    // ====================================

    private static final boolean SOUND_ENABLED = true;       // false 로 바꾸면 모든 효과음이 꺼짐
    private static final float SFX_OPEN_VOLUME = 0.25f;      // 메뉴 열기
    private static final float SFX_CLOSE_VOLUME = 0.45f;     // 메뉴 닫기
    private static final float SFX_SELECT_VOLUME = 0.10f;   //행성 선택

    private SoundPool soundPool;

    // ===== 배경음악(BGM) 설정 =====
    private static final boolean BGM_ENABLED = true;
    private static final float BGM_VOLUME = 0.70f;       // 평소 볼륨 (0~1)
    private static final float BGM_VOLUME_MENU = 0.35f;  // 메뉴 열렸을 때(효과음이 묻히지 않게)
    private MediaPlayer bgmPlayer;
    private int sfxOpenId;
    private int sfxCloseId;
    private int sfxSelectId;

    private static final String[] MENU_NAMES = {
            "수성", "금성", "지구", "화성",
            "목성", "토성", "천왕성", "해왕성"
    };

    // 메뉴 역할 (화면에는 안 보이고 접근성 설명에만 사용)
    private static final String[] MENU_ACTIONS = {
            "탈퇴/연결 끊기",       // 수성
            "로그아웃",       // 금성
            "은하계 이름 변경",         // 지구
            "행성 둘러보기",     // 화성
            "커플 채팅",         // 목성
            "행성 생성",  // 토성
            "우주 재판장",          // 천왕성
            "블랙홀 생성"     // 해왕성
    };

    private static final int[] MENU_IMAGES = {
            R.drawable.solar_mercury,
            R.drawable.solar_venus,
            R.drawable.solar_earth,
            R.drawable.solar_mars,
            R.drawable.solar_jupiter,
            R.drawable.solar_saturn,
            R.drawable.solar_uranus,
            R.drawable.solar_neptune
    };

    // ====================================
    // 은하계 이름 + D-day
    // ====================================

    private TextView textGalaxyName;

    private String currentGalaxyName;

    private LocalDate startDate =
            LocalDate.of(2026, 11, 19);

    private boolean hasStartDate = false;

    private ListenerRegistration galaxyInfoListener;
    private String watchedGalaxyId;

    // 정식 실행 시 임의로 날짜를 추가하지 않음
    private static final int TEST_ADD_DAYS = 0;

    // ====================================
    // Firebase 리스너
    // ====================================

    private ListenerRegistration connectionListener;

    private ListenerRegistration planetsListener;
    private int planetsListenerGeneration = 0;

    // ====================================
    // 날짜 자동 갱신
    // ====================================

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private final Runnable dateChecker =
            new Runnable() {
                @Override
                public void run() {
                    updateGalaxy();
                    handler.postDelayed(this, 60000);
                }
            };

    // ====================================
    // 재판 관련
    // ====================================

    private final Runnable courtObserver = () -> {
        refreshCourtGalaxy();
    };

    private final Runnable blackholeLabelTicker =
            new Runnable() {
                @Override
                public void run() {
                    updateBlackholeLabel();
                    handler.postDelayed(this, 1000);
                }
            };

    private CourtPost getCurrentBlackhole() {

        List<CourtPost> open =
                CourtRepository.getMyPosts(false);

        if (open.isEmpty()) {
            return null;
        }

        return open.get(0);
    }

    private void refreshCourtGalaxy() {

        if (galaxyView == null) {
            return;
        }

        CourtPost post = getCurrentBlackhole();

        galaxyView.setBlackholeVisible(post != null);

        updateBlackholeLabel();
        updateGalaxy();

        // [sh] 블랙홀 잠금: 막힌 메뉴 흐리게
        if (solarMenu != null) {
            boolean locked = BlackholeLock.isLocked();
            for (int index : BLACKHOLE_LOCKED_MENUS) {
                solarMenu.setItemLocked(index, locked);
            }
        }
    }

    // [sh] 블랙홀 잠금 대상 메뉴: 지구(행성 생성), 화성(행성 둘러보기), 토성(이름 변경)
    private static final int[] BLACKHOLE_LOCKED_MENUS = {2, 3, 5};

    private static boolean isBlackholeLockedMenu(int index) {
        for (int locked : BLACKHOLE_LOCKED_MENUS) {
            if (locked == index) {
                return true;
            }
        }
        return false;
    }

    // ====================================
    // onCreate
    // ====================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_galaxy);

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(
                        getWindow(), getWindow().getDecorView());

        controller.hide(WindowInsetsCompat.Type.navigationBars());

        controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        );

        // 상단 은하계 이름 TextView
        textGalaxyName =
                findViewById(R.id.textGalaxyName);

        // 로딩 화면에서 전달받은 은하계 이름
        // Firestore 데이터가 도착하면 최신 이름으로 교체됨
        currentGalaxyName =
                getIntent().getStringExtra(
                        GalaxyLoadingActivity.EXTRA_GALAXY_NAME
                );

        // 로딩 화면에서 전달받은 만난 날짜
        LocalDate parsedStart =
                GalaxyDates.parseDate(
                        getIntent().getStringExtra(
                                GalaxyLoadingActivity.EXTRA_START_DATE
                        )
                );

        if (parsedStart != null) {
            startDate = parsedStart;
            hasStartDate = true;
        }

        // 최초 이름 + 경과 일수 표시
        updateGalaxyNameLabel();

        // XML에 지정된 기존 PNG를 그대로 사용하여 패럴랙스 배경으로 교체
        replaceGalaxyBackground();

        galaxyContainer =
                findViewById(R.id.galaxyContainer);

        galaxyView = new GalaxyView(this);
        galaxyView.setOnCameraStateChangedListener((x, y, currentZoom) -> {
            if (parallaxBackground != null) {
                parallaxBackground.setCamera(x, y, currentZoom);
            }
        });

        // 행성 클릭 시 상세 화면
        galaxyView.setOnPlanetClickListener(planetId -> {

            // [sh] 블랙홀 잠금: 행성 보기는 허용, 편집은 상세 화면에서 막힘 → 미리 안내
            if (BlackholeLock.isLocked()) {
                Toast.makeText(this,
                        "블랙홀이 해결될 때까지 행성은 보기만 할 수 있어요.",
                        Toast.LENGTH_SHORT).show();
            }

            Intent intent = new Intent(
                    GalaxyActivity.this,
                    PlanetDetailActivity.class
            );

            intent.putExtra(
                    PlanetDetailActivity.EXTRA_PLANET_ID,
                    planetId
            );

            startActivity(intent);
        });

        // 블랙홀 클릭 시 재판 투표 화면
        galaxyView.setOnBlackholeClickListener(() -> {

            List<CourtPost> open =
                    CourtRepository.getMyPosts(false);

            if (open.isEmpty()) {
                return;
            }

            Intent intent = new Intent(
                    GalaxyActivity.this,
                    CourtVoteActivity.class
            );

            intent.putExtra(
                    CourtVoteActivity.EXTRA_POST_ID,
                    open.get(0).id
            );

            startActivity(intent);
        });

        galaxyContainer.addView(
                galaxyView,
                new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                )
        );

        // 태양계 메뉴 초기화
        initSolarMenu();
    }

    // ====================================
    // 기존 배경 PNG -> 느리게 움직이는 무한 패럴랙스 배경
    // activity_galaxy.xml의 ImageView에 지정된 drawable을 그대로 사용한다.
    // 이미지가 없거나 불러올 수 없으면 기존 ImageView를 유지한다.
    // ====================================

    private void replaceGalaxyBackground() {
        View original = findViewById(R.id.galaxyBackground);
        if (original == null) {
            throw new IllegalStateException(
                    "activity_galaxy에 galaxyBackground가 없습니다.");
        }

        galaxyBackground = original;
        if (!(original instanceof ImageView)) {
            android.util.Log.w("StarRingGalaxy",
                    "기존 배경이 ImageView가 아니므로 원본 배경을 유지합니다.");
            return;
        }

        ImageView originalImage = (ImageView) original;
        if (originalImage.getDrawable() == null
                && originalImage.getBackground() == null) {
            android.util.Log.w("StarRingGalaxy",
                    "배경 PNG가 연결되지 않아 원본 배경을 유지합니다.");
            return;
        }

        ViewGroup parent = (ViewGroup) original.getParent();
        if (parent == null) {
            return;
        }

        GalaxyParallaxBackgroundView replacement;
        try {
            // 원본 이미지/ScaleType을 복사하므로 새로운 우주 이미지를 만들지 않음
            replacement = new GalaxyParallaxBackgroundView(this, originalImage);
        } catch (RuntimeException e) {
            android.util.Log.e("StarRingGalaxy",
                    "기존 PNG로 패럴랙스 배경 생성 실패", e);
            return;
        }

        int position = parent.indexOfChild(original);
        ViewGroup.LayoutParams params = original.getLayoutParams();
        replacement.setId(R.id.galaxyBackground);
        replacement.setAlpha(original.getAlpha());
        replacement.setVisibility(original.getVisibility());
        replacement.setContentDescription("기존 이미지가 천천히 움직이는 우주 배경");
        replacement.setClickable(false);
        replacement.setFocusable(false);

        parent.removeView(original);
        parent.addView(replacement, position, params);
        parallaxBackground = replacement;
        galaxyBackground = replacement;
    }

    // ====================================
    // 은하계 이름 + 경과 일수 표시
    // ====================================

    private void updateGalaxyNameLabel() {

        if (textGalaxyName == null) {
            return;
        }

        if (currentGalaxyName == null
                || currentGalaxyName.trim().isEmpty()) {

            textGalaxyName.setVisibility(View.GONE);
            return;
        }

        String label =
                currentGalaxyName.trim() + " 은하계";

        // 실제 만난 날짜가 있는 경우에만 D-day 표시
        if (hasStartDate) {

            LocalDate today =
                    GalaxyDates.today()
                            .plusDays(TEST_ADD_DAYS);

            int days = Math.max(
                    0,
                    GalaxyDates.elapsedDays(
                            startDate,
                            today
                    )
            );

            // 예: 우리의 은하계 +34
            label += "  +" + days;
        }

        textGalaxyName.setText(label);
        textGalaxyName.setVisibility(View.VISIBLE);
    }

    // ====================================
    // 은하계 이름 실시간 감시
    // ====================================

    private void startGalaxyInfoWatcher(
            String galaxyId) {

        if (galaxyId == null || galaxyId.isEmpty()) {
            return;
        }

        // 같은 은하계를 이미 감시하고 있다면
        // 리스너를 중복 생성하지 않음
        if (galaxyInfoListener != null
                && galaxyId.equals(watchedGalaxyId)) {
            return;
        }

        stopGalaxyInfoWatcher();

        watchedGalaxyId = galaxyId;

        galaxyInfoListener =
                FirebaseFirestore.getInstance()
                        .collection("galaxies")
                        .document(galaxyId)
                        .addSnapshotListener(
                                (snapshot, error) -> {

                                    if (!galaxyId.equals(
                                            watchedGalaxyId)) {
                                        return;
                                    }

                                    if (error != null) {

                                        android.util.Log.e(
                                                "StarRingGalaxy",
                                                "은하계 이름 조회 실패",
                                                error
                                        );

                                        return;
                                    }

                                    if (snapshot == null
                                            || !snapshot.exists()) {
                                        return;
                                    }

                                    // Firestore의 최신 은하계 이름
                                    String updatedName =
                                            snapshot.getString("name");

                                    if (updatedName != null
                                            && !updatedName.trim().isEmpty()) {

                                        currentGalaxyName =
                                                updatedName;
                                    }

                                    // Firestore의 실제 만난 날짜
                                    LocalDate updatedStart =
                                            GalaxyDates.parseDate(
                                                    snapshot.getString(
                                                            "datingStartDate"
                                                    )
                                            );

                                    if (updatedStart != null) {

                                        startDate = updatedStart;
                                        hasStartDate = true;
                                    }

                                    // 화면의 이름과 D-day 갱신
                                    updateGalaxyNameLabel();

                                    // 날짜에 따른 천체도 갱신
                                    updateGalaxy();
                                }
                        );
    }

    private void stopGalaxyInfoWatcher() {

        watchedGalaxyId = null;

        if (galaxyInfoListener != null) {

            galaxyInfoListener.remove();
            galaxyInfoListener = null;
        }
    }

    // ====================================
    // 태양계 메뉴 초기화
    // ====================================

    private void initSolarMenu() {

        solarDimOverlay = findViewById(R.id.solarDimOverlay);
        solarMenu = findViewById(R.id.solarMenu);
        btnSun = findViewById(R.id.btnSun);
        solarEdgeHandle = findViewById(R.id.solarEdgeHandle);

        // 기존 태양의 최종 위치/크기는 그대로 유지
        FrameLayout.LayoutParams sunParams =
                (FrameLayout.LayoutParams) btnSun.getLayoutParams();
        sunParams.gravity = android.view.Gravity.BOTTOM
                | android.view.Gravity.START;
        sunParams.leftMargin = dp(-20);
        sunParams.rightMargin = 0;
        btnSun.setLayoutParams(sunParams);

        // 처음에는 태양을 화면 밖으로 완전히 숨김
        btnSun.setVisibility(View.INVISIBLE);
        btnSun.post(() -> btnSun.setTranslationX(hiddenSunTranslation()));
        solarEdgeHandle.setVisibility(View.VISIBLE);

        // 손잡이를 탭하면 태양과 태양계 메뉴가 한 번에 펼쳐짐
        solarEdgeHandle.setOnClickListener(v -> setMenuOpen(true));
        solarEdgeHandle.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    btnSun.animate().cancel();
                    edgeDownRawX = event.getRawX();
                    edgeWasDragged = false;
                    btnSun.setTranslationX(hiddenSunTranslation());
                    btnSun.setVisibility(View.VISIBLE);
                    return true;

                case MotionEvent.ACTION_MOVE:
                    float dx = Math.max(0f, event.getRawX() - edgeDownRawX);
                    if (dx > dp(10f)) edgeWasDragged = true;
                    float fraction = Math.min(1f, dx / dp(EDGE_REVEAL_DP));
                    btnSun.setTranslationX(hiddenSunTranslation() * (1f - fraction));
                    return true;

                case MotionEvent.ACTION_UP:
                    float moved = event.getRawX() - edgeDownRawX;
                    if (!edgeWasDragged) {
                        v.performClick();  // 접근성 클릭 이벤트도 정상 전달
                    } else if (moved >= dp(EDGE_OPEN_THRESHOLD_DP)) {
                        setMenuOpen(true);  // 드래그 성공 시에도 메뉴까지 한 번에 열기
                    } else {
                        retractSun();
                    }
                    return true;

                case MotionEvent.ACTION_CANCEL:
                    retractSun();
                    return true;
            }
            return false;
        });

        // 펼쳐진 태양을 누르면 메뉴 닫기
        btnSun.setOnClickListener(v -> setMenuOpen(!menuOpen));
        solarDimOverlay.setOnClickListener(v -> setMenuOpen(false));

        initSounds();

        // 기존 메뉴 항목과 모든 클릭 동작 유지
        List<SolarOrbitMenuView.Item> items = new ArrayList<>();
        for (int i = 0; i < MENU_NAMES.length; i++) {
            items.add(new SolarOrbitMenuView.Item(
                    MENU_IMAGES[i], MENU_NAMES[i], MENU_ACTIONS[i]));
        }
        solarMenu.setItems(items);
        solarMenu.setOnItemSelectedListener(this::onPlanetSelected);
    }

    // 현재 태양의 오른쪽 끝이 화면 왼쪽 밖으로 완전히 나가도록 이동
    private float hiddenSunTranslation() {
        return -btnSun.getRight() - dp(12f);
    }

    // 태양을 펼쳤을 때의 중심을 태양계 궤도 중심으로 정확히 전달
    private void syncSolarMenuCenter() {
        if (btnSun.getWidth() == 0 || solarMenu.getHeight() == 0) return;
        float centerX = btnSun.getX() + btnSun.getWidth() / 2f
                - solarMenu.getX();
        float centerY = btnSun.getY() + btnSun.getHeight() / 2f
                - solarMenu.getY();
        // [sh] 끊김: 애니메이션 매 프레임 불리므로 값이 바뀔 때만, requestLayout 없이 반영 (SolarOrbitMenuView.setSunCenter)
        solarMenu.setSunCenter(Math.round(centerX),
                Math.round(solarMenu.getHeight() - centerY));
    }

    // 메뉴를 닫은 뒤 또는 드래그를 취소했을 때 다시 화면 밖으로 넣음
    private void retractSun() {
        if (menuOpen) return;
        btnSun.animate().cancel();
        btnSun.animate()
                .translationX(hiddenSunTranslation())
                .setDuration(SUN_SLIDE_MS)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    if (!menuOpen) {
                        btnSun.setVisibility(View.INVISIBLE);
                        solarEdgeHandle.setVisibility(View.VISIBLE);
                    }
                })
                .start();
    }

    // ====================================
    // 태양계 메뉴 열기 / 닫기
    // ====================================

    // ====================================
    // 효과음
    // ====================================

    private void initSounds() {

        if (!SOUND_ENABLED || soundPool != null) {
            return;
        }

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        soundPool = new SoundPool.Builder()
                .setMaxStreams(3)
                .setAudioAttributes(attrs)
                .build();

        sfxOpenId = soundPool.load(this, R.raw.sun_open, 1);
        sfxCloseId = soundPool.load(this, R.raw.sun_close, 1);
        sfxSelectId = soundPool.load(this, R.raw.planet_select, 1);
    }

    // 무음·진동 모드에서는 재생하지 않음
    private void playSfx(int soundId, float volume) {

        if (!SOUND_ENABLED || soundPool == null || soundId == 0) {
            return;
        }

        AudioManager am =
                (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        if (am != null
                && am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
            return;
        }

        soundPool.play(soundId, volume, volume, 1, 0, 1f);
    }

    private void setMenuOpen(boolean open) {
        setMenuOpen(open, true);
    }

    private void setMenuOpen(boolean open, boolean withSound) {

        // 애니메이션 도중 반대로 조작해도 현재 위치부터 자연스럽게 전환
        btnSun.animate().cancel();

        if (open) {
            // 메뉴의 최초 궤도 중심을 태양의 열렸을 때 위치에 맞춘다.
            float startTranslationX = btnSun.getTranslationX();
            btnSun.setVisibility(View.VISIBLE);
            solarEdgeHandle.setVisibility(View.GONE);
            btnSun.setTranslationX(0f);
            syncSolarMenuCenter();
            btnSun.setTranslationX(startTranslationX);
        }

        // 상태가 실제로 바뀔 때만 소리 재생
        if (withSound && open != menuOpen) {
            if (open) {
                playSfx(sfxOpenId, SFX_OPEN_VOLUME);
            } else {
                playSfx(sfxCloseId, SFX_CLOSE_VOLUME);
            }
        }

        menuOpen = open;
        updateBgmVolume();

        solarDimOverlay.setVisibility(open ? View.VISIBLE : View.GONE);

        // 태양과 태양계 메뉴의 애니메이션을 같은 시점에 시작
        if (open) {
            solarMenu.open();
            btnSun.animate()
                    .translationX(0f)
                    .scaleX(6f)
                    .scaleY(6f)
                    .setDuration(SUN_SLIDE_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .setUpdateListener(animation -> syncSolarMenuCenter())
                    .withEndAction(this::syncSolarMenuCenter)
                    .start();
        } else {
            solarMenu.close();
            // 행성이 접히는 동안 태양도 동시에 작아지면서 왼쪽으로 들어간다.
            // 궤도 중심을 매 프레임 태양에 맞춰 행성이 따로 떨어져 보이지 않게 한다.
            btnSun.animate()
                    .translationX(hiddenSunTranslation())
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(solarMenu.getCloseDurationMillis())
                    .setInterpolator(new DecelerateInterpolator())
                    .setUpdateListener(animation -> syncSolarMenuCenter())
                    .withEndAction(() -> {
                        if (!menuOpen) {
                            btnSun.setVisibility(View.INVISIBLE);
                            solarEdgeHandle.setVisibility(View.VISIBLE);
                        }
                    })
                    .start();
        }

        btnSun.setContentDescription(open
                ? "태양계 메뉴 닫기"
                : "태양계 메뉴 열기");

        // Android 12 이상 블러
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (open) {
                RenderEffect blur = RenderEffect.createBlurEffect(
                        dp(12), dp(12), Shader.TileMode.CLAMP);
                galaxyBackground.setRenderEffect(blur);
                galaxyContainer.setRenderEffect(blur);
            } else {
                galaxyBackground.setRenderEffect(null);
                galaxyContainer.setRenderEffect(null);
            }
        }
    }

    // ====================================
    // 태양계 메뉴 클릭
    // ====================================

    private void onPlanetSelected(int index) {

        // [sh] 블랙홀 잠금: 해결 전에는 행성 생성·둘러보기·이름 변경 막음 (메뉴는 열어 둔 채 안내)
        if (isBlackholeLockedMenu(index)
                && BlackholeLock.blockIfLocked(this)) {
            return;
        }

        // 행성을 고르면 닫힘 소리 대신 선택음 한 번만
        setMenuOpen(false, false);
        playSfx(sfxSelectId, SFX_SELECT_VOLUME);

        switch (index) {

            case 0:
                // 수성 - 블랙홀 탈퇴/연결 끊기 (은하계 소멸)
                startActivity(
                        new Intent(
                                this,
                                GalaxyDestroyActivity.class
                        )
                );
                break;

            case 1:
                // 금성 - 로그아웃
                confirmLogout();
                break;

            case 2:
                // 지구 - 은하계 이름 변경
                startActivity(
                        new Intent(
                                this,
                                GalaxyRenameActivity.class
                        )
                );
                break;

            case 3:
                // 화성 - 행성 둘러보기
                showPlanetBrowser();
                break;

            case 4:
                // 목성 - 커플 채팅
                startActivity(
                        new Intent(
                                this,
                                ChatActivity.class
                        )
                );
                break;

            case 5:
                // 토성 - 행성 생성
                startActivity(
                        new Intent(
                                this,
                                PlanetCreateActivity.class
                        )
                );
                break;

            case 6:
                // 천왕성 - 우주 재판장
                startActivity(
                        new Intent(
                                this,
                                CourtMainActivity.class
                        )
                );
                break;

            case 7:
                // 해왕성 -블랙홀 생성
                startActivity(
                        new Intent(
                                this,
                                CourtWriteActivity.class
                        )
                );
                break;
        }
    }

    // ------------------------------------
    // 화성: 다른 은하계에서 공개한 행성만 조회
    // ------------------------------------

    private void showPlanetBrowser() {
        loadGalaxyId(myGalaxyId -> FirebaseFirestore.getInstance()
                .collectionGroup("planets")
                .whereEqualTo("isPublic", true)
                .limit(100)
                .get()
                .addOnSuccessListener(this, snapshot -> {
                    ArrayList<String> paths = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        // 같은 planetId가 여러 은하계에 있어도 전체 경로로 구별
                        com.google.firebase.firestore.DocumentReference parent =
                                doc.getReference().getParent().getParent();
                        if (parent == null) continue;
                        if (myGalaxyId.equals(parent.getId())) continue;
                        paths.add(doc.getReference().getPath());
                    }

                    if (paths.isEmpty()) {
                        Toast.makeText(this,
                                "다른 은하계에서 공개한 행성이 아직 없어요.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    Intent intent = new Intent(this, PlanetDetailActivity.class);
                    intent.putExtra(PlanetDetailActivity.EXTRA_BROWSE_MODE, true);
                    intent.putStringArrayListExtra(
                            PlanetDetailActivity.EXTRA_BROWSE_PATHS, paths);
                    startActivity(intent);
                })
                .addOnFailureListener(this, e -> {
                    android.util.Log.e("StarRingBrowse", "공개 행성 조회 실패", e);
                    Toast.makeText(this,
                            "행성 둘러보기 실패: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                }));
    }

    // 로그인한 계정의 은하계 ID 조회 (행성 둘러보기용)
    private void loadGalaxyId(java.util.function.Consumer<String> callback) {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            return;
        }

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(this, userDoc -> {

                    String galaxyId = userDoc.getString("galaxyId");

                    if (galaxyId == null) {
                        Toast.makeText(this, "은하계 정보를 찾을 수 없어요.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    callback.accept(galaxyId);
                })
                .addOnFailureListener(this, e ->
                        Toast.makeText(this, "정보를 불러오지 못했어요.",
                                Toast.LENGTH_SHORT).show());
    }

    private void showComingSoon(String name) {

        Toast.makeText(
                this,
                name + " 기능은 준비 중입니다.",
                Toast.LENGTH_SHORT
        ).show();
    }

    // ====================================
    // dp 변환
    // ====================================

    private int dp(float value) {

        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    // ====================================
    // 날짜 기반 천체 생성
    // ====================================

    private void updateGalaxy() {

        // 날짜 변경에 맞춰 D-day 갱신
        updateGalaxyNameLabel();

        LocalDate today =
                GalaxyDates.today()
                        .plusDays(TEST_ADD_DAYS);

        // 경과 일수
        int days =
                GalaxyDates.elapsedDays(
                        startDate,
                        today
                );

        // 경과 개월
        int months =
                GalaxyDates.elapsedMonths(
                        startDate,
                        today
                );

        // 매월 1일 별자리
        int constellationMask =
                GalaxyDates.constellationMask(
                        startDate,
                        today
                );

        int originalBabyStars = days;

        // 블랙홀이 삼킨 별 개수
        int swallowedStars = 0;

        CourtPost blackhole = getCurrentBlackhole();

        if (blackhole != null
                && blackhole.createdAt > 0L) {

            swallowedStars =
                    StarConsumption.swallowed(
                            blackhole.createdAt,
                            blackhole.resolvedAt,
                            System.currentTimeMillis(),
                            originalBabyStars
                    );
        }

        int remainingBabyStars = Math.max(
                0,
                originalBabyStars - swallowedStars
        );

        // 애기별 / 큰 별
        galaxyView.setStarCounts(
                remainingBabyStars,
                months
        );

        // 별자리
        galaxyView.setConstellationMask(
                constellationMask
        );

        // 초신성 / 백색왜성
        galaxyView.setSpecialBodyCounts(
                GalaxyDates.yearCount(startDate, today),
                GalaxyDates.hundredDayCount(startDate, today)
        );
    }

    // ====================================
    // 블랙홀 타이머
    // ====================================

    private void updateBlackholeLabel() {

        CourtPost post = getCurrentBlackhole();

        if (post == null) {

            galaxyView.setBlackholeLabel(
                    null,
                    false
            );

            return;
        }

        galaxyView.setBlackholeLabel(
                post.remainingClock(),
                post.isExpired() || post.isUrgent()
        );
    }

    // ====================================
    // 생명주기
    // ====================================

    @Override
    protected void onResume() {
        super.onResume();

        CourtNotice.showPendingIfAny(this);

        CourtRepository.addObserver(courtObserver);

        refreshCourtGalaxy();

        handler.removeCallbacks(blackholeLabelTicker);
        handler.post(blackholeLabelTicker);

        handler.removeCallbacks(dateChecker);
        handler.post(dateChecker);

        startPlanetsListener();

        startBgm();
    }

    @Override
    protected void onPause() {

        CourtRepository.removeObserver(courtObserver);

        handler.removeCallbacks(dateChecker);
        handler.removeCallbacks(blackholeLabelTicker);

        super.onPause();

        stopPlanetsListener();

        pauseBgm();
    }

    // 뒤로가기 시 메뉴가 열려 있으면 닫기
    @Override
    public void onBackPressed() {

        if (menuOpen) {
            setMenuOpen(false);
        } else if (btnSun != null && btnSun.getVisibility() == View.VISIBLE) {
            retractSun();
        } else {
            super.onBackPressed();
        }
    }

    // ====================================
    // 행성 Firestore 실시간 조회
    // ====================================

    private void startPlanetsListener() {

        final int generation =
                ++planetsListenerGeneration;

        FirebaseUser user =
                FirebaseAuth.getInstance()
                        .getCurrentUser();

        if (user == null) {
            return;
        }

        FirebaseFirestore db =
                FirebaseFirestore.getInstance();

        db.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(this, userDoc -> {

                    if (generation != planetsListenerGeneration) {
                        return;
                    }

                    String galaxyId =
                            userDoc.getString("galaxyId");

                    if (galaxyId == null) {

                        galaxyView.setPlanetDocuments(
                                Collections.emptyList(),
                                Collections.emptyList()
                        );

                        return;
                    }

                    planetsListener =
                            db.collection("galaxies")
                                    .document(galaxyId)
                                    .collection("planets")
                                    .orderBy(
                                            "createdAt",
                                            Query.Direction.ASCENDING
                                    )
                                    .limit(24)
                                    .addSnapshotListener(
                                            (snapshot, error) -> {

                                                if (generation
                                                        != planetsListenerGeneration) {
                                                    return;
                                                }

                                                if (error != null) {

                                                    android.util.Log.e(
                                                            "StarRingPlanets",
                                                            "행성 목록 조회 실패",
                                                            error
                                                    );

                                                    return;
                                                }

                                                if (snapshot == null) {
                                                    return;
                                                }

                                                ArrayList<String> ids =
                                                        new ArrayList<>();

                                                ArrayList<String> assets =
                                                        new ArrayList<>();

                                                for (DocumentSnapshot doc :
                                                        snapshot.getDocuments()) {

                                                    ids.add(doc.getId());

                                                    String asset =
                                                            doc.getString(
                                                                    "planetAsset"
                                                            );

                                                    assets.add(
                                                            asset == null
                                                                    ? "planet_01"
                                                                    : asset
                                                    );
                                                }

                                                galaxyView.setPlanetDocuments(
                                                        ids,
                                                        assets
                                                );
                                            }
                                    );
                })
                .addOnFailureListener(this, error -> {

                    android.util.Log.e(
                            "StarRingPlanets",
                            "은하계 정보 조회 실패",
                            error
                    );
                });
    }

    private void stopPlanetsListener() {

        planetsListenerGeneration++;

        if (planetsListener != null) {
            planetsListener.remove();
            planetsListener = null;
        }
    }

    // ====================================
    // 로그아웃
    // ====================================

    private void confirmLogout() {

        new android.app.AlertDialog.Builder(this)
                .setTitle("로그아웃")
                .setMessage("정말 로그아웃하시겠습니까?")
                .setNegativeButton("취소", null)
                .setPositiveButton(
                        "로그아웃",
                        (dialog, which) -> {

                            FirebaseAuth.getInstance()
                                    .signOut();

                            Navigator.toLogin(this);
                        }
                )
                .show();
    }

    // ====================================
    // 커플 연동 상태 실시간 감시
    // ====================================

    private void startConnectionWatcher() {

        if (connectionListener != null) {
            return;
        }

        FirebaseUser user =
                FirebaseAuth.getInstance()
                        .getCurrentUser();

        if (user == null) {
            Navigator.toLogin(this);
            return;
        }

        connectionListener =
                FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(user.getUid())
                        .addSnapshotListener(
                                (snapshot, error) -> {

                                    if (error != null
                                            || snapshot == null
                                            || !snapshot.exists()) {
                                        return;
                                    }

                                    if (snapshot.getMetadata()
                                            .hasPendingWrites()) {
                                        return;
                                    }

                                    String galaxyId =
                                            snapshot.getString(
                                                    "galaxyId"
                                            );

                                    if (galaxyId == null) {

                                        stopGalaxyInfoWatcher();
                                        stopConnectionWatcher();

                                        FirebaseAuth.getInstance()
                                                .signOut();

                                        Navigator.toLogin(this);
                                        return;
                                    }

                                    // 은하계 이름과 날짜 실시간 감시
                                    startGalaxyInfoWatcher(galaxyId);
                                }
                        );
    }

    private void stopConnectionWatcher() {

        if (connectionListener != null) {

            connectionListener.remove();
            connectionListener = null;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();

        startConnectionWatcher();
    }

    @Override
    protected void onDestroy() {

        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }

        releaseBgm();

        super.onDestroy();
    }

    // ===== BGM =====
    private void startBgm() {
        if (!BGM_ENABLED) return;
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am != null && am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
        try {
            if (bgmPlayer == null) {
                bgmPlayer = MediaPlayer.create(this, R.raw.bgm_galaxy);
                if (bgmPlayer == null) return;
                bgmPlayer.setLooping(true);
            }
            updateBgmVolume();
            if (!bgmPlayer.isPlaying()) bgmPlayer.start();
        } catch (Exception ignored) {
        }
    }

    private void pauseBgm() {
        try {
            if (bgmPlayer != null && bgmPlayer.isPlaying()) bgmPlayer.pause();
        } catch (Exception ignored) {
        }
    }

    private void releaseBgm() {
        if (bgmPlayer != null) {
            try {
                bgmPlayer.release();
            } catch (Exception ignored) {
            }
            bgmPlayer = null;
        }
    }

    private void updateBgmVolume() {
        if (bgmPlayer == null) return;
        float v = menuOpen ? BGM_VOLUME_MENU : BGM_VOLUME;
        try {
            bgmPlayer.setVolume(v, v);
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onStop() {

        stopGalaxyInfoWatcher();
        stopConnectionWatcher();

        super.onStop();
    }
}
