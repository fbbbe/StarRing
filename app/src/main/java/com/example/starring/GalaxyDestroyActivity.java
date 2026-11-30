package com.example.starring;

import android.app.Activity;
import android.app.AlertDialog;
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
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.example.starring.common.InsetsHelper;
import com.example.starring.common.Navigator;
import com.example.starring.data.GalaxyRepository;
import java.util.ArrayList;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class GalaxyDestroyActivity extends Activity {

    // 입력 문구와 소멸 처리 절차는 기존 코드와 동일하게 유지.
    private static final String CONFIRM_TEXT = "은하계 소멸시키기";
    private EditText editConfirm;
    private Button btnDestroy;
    private boolean busy = false;

    private final ArrayList<View> entranceViews = new ArrayList<>();
    private static final long ENTRANCE_STAGGER_MS = 85L;
    private static final long ENTRANCE_DURATION_MS = 360L;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(0xFF1B143C);
        getWindow().setNavigationBarColor(0xFF0C0B24);
        createScreen();
    }

    private void createScreen() {
        FrameLayout screen = new FrameLayout(this);
        screen.addView(new StarfieldBackground(this),
                new FrameLayout.LayoutParams(-1, -1));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        screen.addView(root, new FrameLayout.LayoutParams(-1, -1));

        root.addView(createHeader("은하계 소멸", "함께 만든 우주의 연결을 종료합니다"),
                new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(24), dp(36), dp(24), dp(26));
        scroll.addView(body);

        TextView symbol = createText("✦", 44, 0xFFF4D394, false);
        symbol.setGravity(Gravity.CENTER);
        symbol.setShadowLayer(dp(18), 0f, 0f, 0x558F75E8);
        body.addView(symbol);
        queueEntrance(symbol);
        addSpacer(body, 13);

        TextView title = createText("우리의 은하계를 떠나시겠어요?", 22,
                0xFFF5F1FF, true);
        title.setGravity(Gravity.CENTER);
        body.addView(title);
        queueEntrance(title);
        addSpacer(body, 14);

        TextView description = createText(
                "두 사람이 함께 만들어온 은하계의 연결을 종료합니다.\n\n"
                        + "한 명만 소멸을 실행해도 두 사람 모두 "
                        + "기존 은하계에서 연동 해제됩니다.\n\n"
                        + "기존 로그인 계정과 비밀번호는 유지되며 "
                        + "다시 새로운 은하계를 만들 수 있습니다.",
                14, 0xFFBFB8D8, false);
        description.setGravity(Gravity.CENTER);
        description.setLineSpacing(dp(3), 1.08f);
        body.addView(description, new LinearLayout.LayoutParams(-1, -2));
        queueEntrance(description);
        addSpacer(body, 25);

        TextView guide = createText("계속하려면 아래 문구를 정확하게 입력하세요.",
                14, 0xFFF1EDFF, true);
        guide.setGravity(Gravity.CENTER);
        body.addView(guide, new LinearLayout.LayoutParams(-1, -2));
        queueEntrance(guide);
        addSpacer(body, 11);

        TextView confirmLabel = createText(CONFIRM_TEXT, 17, 0xFFF4D394, true);
        confirmLabel.setGravity(Gravity.CENTER);
        body.addView(confirmLabel);
        queueEntrance(confirmLabel);
        addSpacer(body, 15);

        editConfirm = new EditText(this);
        editConfirm.setSingleLine(true);
        editConfirm.setTextSize(15);
        editConfirm.setTextColor(Color.WHITE);
        editConfirm.setHintTextColor(0xFF8981AA);
        editConfirm.setHint("확인 문구 입력");
        editConfirm.setPadding(dp(18), dp(12), dp(18), dp(12));
        editConfirm.setBackground(panelBackground(0xD02D274A, 0xFF605684, 24));
        body.addView(editConfirm, new LinearLayout.LayoutParams(-1, dp(56)));
        queueEntrance(editConfirm);

        // 채팅 화면의 하단 입력 영역과 같은 반투명 바에 확인 버튼 배치.
        LinearLayout bottomArea = new LinearLayout(this);
        bottomArea.setOrientation(LinearLayout.VERTICAL);
        bottomArea.setPadding(dp(24), dp(12), dp(24), dp(17));
        bottomArea.setBackgroundColor(0xAA100D28);
        btnDestroy = createPrimaryButton("은하계 소멸하기");
        bottomArea.addView(btnDestroy, new LinearLayout.LayoutParams(-1, dp(57)));
        root.addView(bottomArea, new LinearLayout.LayoutParams(-1, -2));
        // 버튼 자체의 disabled alpha는 유지하고 바 전체만 등장 애니메이션 처리.
        queueEntrance(bottomArea);

        editConfirm.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshButton();
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        btnDestroy.setOnClickListener(v -> showFinalConfirmation());

        setContentView(screen);
        Runnable revealInput = () -> {
            if (editConfirm.hasFocus()) {
                InsetsHelper.scrollIntoView(scroll, editConfirm, editConfirm);
            }
        };
        InsetsHelper.applySystemBarsAndIme(root, revealInput);
        editConfirm.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) v.post(revealInput);
        });
        refreshButton();
        // 첫 화면 진입 시 위에서 아래로 순차 등장.
        root.post(this::startEntranceAnimation);
    }

    private boolean isBusyForBack() { return busy; }

    private void refreshButton() {

        boolean valid = CONFIRM_TEXT.equals(
                editConfirm.getText().toString()
        );

        btnDestroy.setEnabled(valid && !busy);
        btnDestroy.setAlpha(
                valid && !busy ? 1f : 0.4f
        );
    }

    private void showFinalConfirmation() {

        if (busy || !CONFIRM_TEXT.equals(
                editConfirm.getText().toString())) {
            return;
        }

        AlertDialog dialog = new AlertDialog.Builder(
                this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("은하계를 소멸시키겠습니까?")
                .setMessage(
                        "상대방의 동의 없이도 두 사람의 "
                                + "커플 연동이 해제됩니다.\n\n"
                                + "기존 로그인 계정은 유지됩니다."
                )
                .setNegativeButton("취소", null)
                .setPositiveButton("소멸시키기",
                        (d, which) -> dissolveGalaxy())
                .create();
        dialog.setOnShowListener(ignored -> {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(
                        panelBackground(0xFF211A3F, 0xFF695983, 22));
            }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                    .setTextColor(0xFFD7CEF8);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setTextColor(0xFFFFB9C9);
        });
        dialog.show();
    }

    private void dissolveGalaxy() {

        if (busy) return;

        FirebaseUser user = FirebaseAuth
                .getInstance()
                .getCurrentUser();

        if (user == null) {
            Toast.makeText(
                    this,
                    "로그인이 필요합니다.",
                    Toast.LENGTH_SHORT
            ).show();

            Navigator.toLogin(this);
            return;
        }

        busy = true;
        editConfirm.setEnabled(false);
        btnDestroy.setText("소멸 처리 중...");
        refreshButton();

        new GalaxyRepository()
                .dissolveGalaxy(user.getUid())
                .addOnSuccessListener(this, unused -> {

                    // 계정은 삭제하지 않고 로그아웃만 수행
                    FirebaseAuth.getInstance().signOut();

                    // 로그인 화면 이동
                    Navigator.toLogin(this);
                })
                .addOnFailureListener(this, error -> {

                    busy = false;
                    editConfirm.setEnabled(true);
                    btnDestroy.setText("은하계 소멸하기");
                    refreshButton();

                    Toast.makeText(
                            this,
                            "연동 해제 실패: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }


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
            String value,
            int size,
            int color,
            boolean bold) {

        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);

        if (bold) {
            view.setTypeface(null, Typeface.BOLD);
        }

        return view;
    }

    private int dp(float value) {

        return Math.round(
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    @Override
    public void onBackPressed() {

        if (!busy) {
            super.onBackPressed();
        }
    }
}
