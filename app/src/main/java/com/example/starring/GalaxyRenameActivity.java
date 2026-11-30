package com.example.starring;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.example.starring.common.BlackholeLock;
import com.example.starring.common.InsetsHelper;
import com.example.starring.couple.CoupleInputValidator;
import java.util.ArrayList;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

public class GalaxyRenameActivity extends Activity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private DocumentReference galaxyRef;
    private ListenerRegistration nameListener;
    private TextView currentNameView;
    private EditText editName;
    private Button btnSave;
    private String currentName;
    private boolean initialized = false;
    private boolean saving = false;

    private final ArrayList<View> entranceViews = new ArrayList<>();
    private static final long ENTRANCE_STAGGER_MS = 85L;
    private static final long ENTRANCE_DURATION_MS = 360L;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(0xFF1B143C);
        getWindow().setNavigationBarColor(0xFF0C0B24);
        // 기존 블랙홀 잠금 로직 유지.
        BlackholeLock.guardScreen(this, () -> !saving);
        createScreen();
        loadGalaxy();
    }

    private void createScreen() {
        FrameLayout screen = new FrameLayout(this);
        screen.addView(new StarfieldBackground(this),
                new FrameLayout.LayoutParams(-1, -1));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        screen.addView(root, new FrameLayout.LayoutParams(-1, -1));

        root.addView(createHeader("은하계 이름 변경", "우리만의 우주에 새로운 이름을"),
                new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(24), dp(42), dp(24), dp(28));
        scroll.addView(body);

        TextView symbol = createText("✦", 39, 0xFFF4D394, false);
        symbol.setGravity(Gravity.CENTER);
        symbol.setShadowLayer(dp(17), 0f, 0f, 0x558F75E8);
        body.addView(symbol);
        queueEntrance(symbol);
        addSpacer(body, 13);

        TextView title = createText("새로운 이름으로 빛나는 은하계", 22,
                0xFFF5F1FF, true);
        title.setGravity(Gravity.CENTER);
        body.addView(title);
        queueEntrance(title);
        addSpacer(body, 12);

        TextView description = createText(
                "우리만의 은하계에 새로운 이름을 지어주세요.\n"
                        + "변경한 이름은 두 사람 모두에게 적용됩니다.",
                14, 0xFFBFB8D8, false);
        description.setGravity(Gravity.CENTER);
        description.setLineSpacing(dp(3), 1.05f);
        body.addView(description);
        addSpacer(body, 36);

        TextView currentLabel = createText("현재 은하계 이름", 14,
                0xFFF4D394, true);
        body.addView(currentLabel);
        queueEntrance(currentLabel);
        addSpacer(body, 12);

        currentNameView = createText("불러오는 중...", 20,
                0xFFF5F1FF, true);
        currentNameView.setGravity(Gravity.CENTER);
        currentNameView.setPadding(dp(18), dp(16), dp(18), dp(16));
        currentNameView.setBackground(panelBackground(0xB52B244B, 0xFF574D80, 23));
        body.addView(currentNameView, new LinearLayout.LayoutParams(-1, dp(76)));
        queueEntrance(currentNameView);
        addSpacer(body, 31);

        TextView newNameLabel = createText("새로운 은하계 이름", 14,
                0xFFF4D394, true);
        body.addView(newNameLabel);
        queueEntrance(newNameLabel);
        addSpacer(body, 12);

        editName = new EditText(this);
        editName.setSingleLine(true);
        editName.setTextSize(16);
        editName.setTextColor(Color.WHITE);
        editName.setHintTextColor(0xFF9088B1);
        editName.setHint("새로운 은하계 이름 입력");
        editName.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)});
        editName.setPadding(dp(18), dp(12), dp(18), dp(12));
        editName.setBackground(panelBackground(0xD02D274A, 0xFF605684, 24));
        body.addView(editName, new LinearLayout.LayoutParams(-1, dp(56)));
        queueEntrance(editName);
        addSpacer(body, 11);

        TextView guide = createText("1~20자 이내로 입력해주세요.", 12,
                0xFFA9A0C6, false);
        body.addView(guide);
        queueEntrance(guide);

        LinearLayout bottomArea = new LinearLayout(this);
        bottomArea.setPadding(dp(24), dp(12), dp(24), dp(17));
        bottomArea.setBackgroundColor(0xAA100D28);
        btnSave = createPrimaryButton("은하계 이름 변경하기");
        bottomArea.addView(btnSave, new LinearLayout.LayoutParams(-1, dp(57)));
        root.addView(bottomArea, new LinearLayout.LayoutParams(-1, -2));
        // 버튼 자체의 disabled alpha는 유지하고 바 전체만 등장 애니메이션 처리.
        queueEntrance(bottomArea);

        btnSave.setEnabled(false);
        btnSave.setAlpha(0.5f);
        btnSave.setOnClickListener(v -> saveName());

        setContentView(screen);
        Runnable revealInput = () -> {
            if (editName.hasFocus()) {
                InsetsHelper.scrollIntoView(scroll, editName, editName);
            }
        };
        InsetsHelper.applySystemBarsAndIme(root, revealInput);
        editName.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) v.post(revealInput);
        });
        // 첫 화면 진입 시 위에서 아래로 순차 등장.
        root.post(this::startEntranceAnimation);
    }

    private boolean isBusyForBack() { return saving; }

    private void loadGalaxy() {

        FirebaseUser user = FirebaseAuth
                .getInstance()
                .getCurrentUser();

        if (user == null) {
            message("로그인이 필요합니다.");
            finish();
            return;
        }

        db.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(this, userDoc -> {

                    if (!userDoc.exists()) {
                        message("회원 정보를 찾을 수 없습니다.");
                        finish();
                        return;
                    }

                    String galaxyId =
                            userDoc.getString("galaxyId");

                    if (galaxyId == null
                            || galaxyId.isEmpty()) {

                        message("연결된 은하계가 없습니다.");
                        finish();
                        return;
                    }

                    galaxyRef = db.collection("galaxies")
                            .document(galaxyId);

                    startNameListener();
                })
                .addOnFailureListener(this, e -> {

                    message(
                            "은하계 조회 실패: "
                                    + e.getMessage()
                    );
                });
    }

    // ==========================================
    // 은하계 이름 실시간 조회
    // ==========================================

    private void startNameListener() {

        if (galaxyRef == null
                || nameListener != null) {
            return;
        }

        nameListener = galaxyRef.addSnapshotListener(
                (snapshot, error) -> {

                    if (error != null) {
                        message(
                                "이름 조회 실패: "
                                        + error.getMessage()
                        );
                        return;
                    }

                    if (snapshot == null
                            || !snapshot.exists()) {
                        return;
                    }

                    if (!"active".equals(
                            snapshot.getString("status"))) {

                        message("활성화된 은하계가 아닙니다.");
                        finish();
                        return;
                    }

                    String name =
                            snapshot.getString("name");

                    if (name == null) {
                        name = "";
                    }

                    currentName = name;
                    currentNameView.setText(name);

                    // 처음 한 번만 입력칸에 기존 이름 표시
                    if (!initialized) {
                        initialized = true;
                        editName.setText(name);
                        editName.setSelection(
                                editName.length()
                        );
                    }

                    refreshButton();
                }
        );
    }

    // ==========================================
    // 은하계 이름 저장
    // ==========================================

    private void saveName() {

        if (saving || galaxyRef == null
                || currentName == null) {
            return;
        }

        // [sh] 블랙홀 잠금: 화면을 연 뒤 블랙홀이 생긴 경우
        if (BlackholeLock.blockIfLocked(this)) return;

        String newName = editName
                .getText()
                .toString()
                .trim();

        String error =
                CoupleInputValidator.validateGalaxyName(
                        newName
                );

        if (error != null) {
            editName.setError(error);
            return;
        }

        if (TextUtils.equals(newName, currentName)) {
            message("기존 이름과 동일합니다.");
            return;
        }

        saving = true;
        editName.setEnabled(false);
        btnSave.setText("변경 중...");
        refreshButton();

        // name 필드만 변경
        galaxyRef.update("name", newName)
                .addOnSuccessListener(this, unused -> {
                    // 공개된 행성에는 은하계 이름을 복사해서 보여주므로 함께 갱신
                    galaxyRef.collection("planets")
                            .whereEqualTo("isPublic", true)
                            .get()
                            .addOnSuccessListener(this, snapshot -> {
                                com.google.firebase.firestore.WriteBatch batch = db.batch();
                                for (com.google.firebase.firestore.DocumentSnapshot doc
                                        : snapshot.getDocuments()) {
                                    batch.update(doc.getReference(), "publicGalaxyName", newName);
                                }
                                batch.commit().addOnCompleteListener(this, task -> {
                                    saving = false;
                                    if (task.isSuccessful()) {
                                        message("은하계 이름이 변경되었습니다.");
                                    } else {
                                        message("이름은 변경됐지만 공개 행성 표시는 갱신되지 않았어요.");
                                    }
                                    finish();
                                });
                            })
                            .addOnFailureListener(this, e -> {
                                saving = false;
                                message("이름은 변경됐지만 공개 행성 표시를 확인하지 못했어요.");
                                finish();
                            });
                })
                .addOnFailureListener(this, e -> {

                    saving = false;
                    editName.setEnabled(true);
                    btnSave.setText(
                            "은하계 이름 변경하기"
                    );
                    refreshButton();

                    message(
                            "이름 변경 실패: "
                                    + e.getMessage()
                    );
                });
    }

    private void refreshButton() {

        if (btnSave == null) return;

        boolean enabled =
                !saving
                        && galaxyRef != null
                        && currentName != null;

        btnSave.setEnabled(enabled);
        btnSave.setAlpha(enabled ? 1f : 0.5f);
    }

    // ==========================================
    // UI 공통 함수
    // ==========================================


    // 화면 요소들이 위에서 아래로 약간의 간격을 두고 나타나게 등록.
    private void queueEntrance(View view) {
        view.setAlpha(0f);
        view.setTranslationY(dp(12));
        entranceViews.add(view);
    }

    private void startEntranceAnimation() {
        for (int i = 0; i < entranceViews.size(); i++) {
            View view = entranceViews.get(i);
            view.animate().cancel();
            view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(i * ENTRANCE_STAGGER_MS)
                    .setDuration(ENTRANCE_DURATION_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private LinearLayout createHeader(String title, String subtitle) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(0x72120F2D);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(dp(14), dp(8), dp(18), dp(8));

        TextView back = createText("‹", 38, 0xFFF3EDFF, false);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("뒤로가기");
        back.setClickable(true);
        back.setFocusable(true);
        back.setOnClickListener(v -> onHeaderBack());
        titleRow.addView(back, new LinearLayout.LayoutParams(dp(54), dp(62)));
        queueEntrance(back);

        LinearLayout headerText = new LinearLayout(this);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleView = createText(title, 22, 0xFFF7F3FF, true);
        headerText.addView(titleView);
        queueEntrance(titleView);
        TextView subtitleView = createText(subtitle, 12, 0xFFF4D394, false);
        subtitleView.setPadding(0, dp(3), 0, 0);
        headerText.addView(subtitleView);
        queueEntrance(subtitleView);
        titleRow.addView(headerText, new LinearLayout.LayoutParams(0, -2, 1f));
        header.addView(titleRow, new LinearLayout.LayoutParams(-1, dp(78)));

        View line = new View(this);
        line.setBackgroundColor(0x524F427B);
        header.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        queueEntrance(line);
        return header;
    }

    private void onHeaderBack() {
        if (!isBusyForBack()) finish();
    }

    private GradientDrawable panelBackground(int color, int border, float radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radiusDp));
        if (border != 0) bg.setStroke(dp(1), border);
        return bg;
    }

    private GradientDrawable primaryButtonBackground() {
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF9B74EF, 0xFF7961EA});
        bg.setCornerRadius(dp(28));
        return bg;
    }

    private Button createPrimaryButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(16);
        button.setAllCaps(false);
        button.setTypeface(null, Typeface.BOLD);
        button.setTextColor(0xFFFDFBFF);
        button.setBackgroundTintList(null);
        button.setBackground(primaryButtonBackground());
        button.setElevation(dp(3));
        return button;
    }

    private void addSpacer(LinearLayout parent, int heightDp) {
        View spacer = new View(this);
        parent.addView(spacer, new LinearLayout.LayoutParams(1, dp(heightDp)));
    }

    // 채팅 화면의 짙은 남보라 우주 배경을 리소스 없이 직접 그리는 뷰.
    private static class StarfieldBackground extends View {
        private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] starX = new float[115];
        private final float[] starY = new float[115];
        private final float[] starSize = new float[115];
        private final int[] starAlpha = new int[115];
        private final int[] starColor = new int[115];
        private final float density;

        StarfieldBackground(Context context) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            java.util.Random random = new java.util.Random(20261130L);
            for (int i = 0; i < starX.length; i++) {
                starX[i] = random.nextFloat();
                starY[i] = random.nextFloat();
                starSize[i] = 0.45f + random.nextFloat() * 0.75f;
                starAlpha[i] = 45 + random.nextInt(125);
                starColor[i] = i % 9 == 0 ? 0xFFF3D89C : 0xFFE5DFFF;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            backgroundPaint.setShader(new LinearGradient(
                    0f, 0f, 0f, h,
                    new int[]{0xFF1B143C, 0xFF140F31, 0xFF0C0B24},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, backgroundPaint);
            backgroundPaint.setShader(null);

            // 눈에 띄는 성운 대신 매우 연한 보랏빛으로 깊이감만 추가.
            float glowRadius = Math.max(w, h) * 0.65f;
            accentPaint.setShader(new RadialGradient(
                    w * 0.83f, h * 0.30f, glowRadius,
                    new int[]{0x182D205D, 0x002D205D},
                    null, Shader.TileMode.CLAMP));
            canvas.drawCircle(w * 0.83f, h * 0.30f, glowRadius, accentPaint);
            accentPaint.setShader(null);

            for (int i = 0; i < starX.length; i++) {
                starPaint.setColor(starColor[i]);
                starPaint.setAlpha(starAlpha[i]);
                canvas.drawCircle(starX[i] * w, starY[i] * h,
                        starSize[i] * density, starPaint);
            }
        }
    }

    private TextView createText(
            String text,
            int size,
            int color,
            boolean bold) {

        TextView view = new TextView(this);

        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);

        if (bold) {
            view.setTypeface(
                    null,
                    Typeface.BOLD
            );
        }

        return view;
    }

    private GradientDrawable roundedBackground(
            int color,
            int strokeColor) {

        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(color);
        drawable.setCornerRadius(dp(14));

        if (strokeColor != 0) {
            drawable.setStroke(
                    dp(1),
                    strokeColor
            );
        }

        return drawable;
    }

    private int dp(float value) {
        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    private void message(String text) {
        Toast.makeText(
                this,
                text,
                Toast.LENGTH_SHORT
        ).show();
    }

    // ==========================================
    // 생명주기
    // ==========================================

    @Override
    protected void onStart() {
        super.onStart();
        startNameListener();
    }

    @Override
    protected void onStop() {

        if (nameListener != null) {
            nameListener.remove();
            nameListener = null;
        }

        super.onStop();
    }
}
