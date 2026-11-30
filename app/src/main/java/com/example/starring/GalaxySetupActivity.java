package com.example.starring;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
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

import com.example.starring.common.ErrorMessages;
import com.example.starring.common.Navigator;
import com.example.starring.common.StarFieldView;
import com.example.starring.data.GalaxyRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.Calendar;
import java.util.Locale;

/**
 * 은하계 최초 설정 화면.
 * 커플 연동 선택 화면의 금색 헤더 · 연보라색 단색 버튼 · 진한 입력창과
 * 시각적 일관성을 유지한다. 별도 XML/PNG 없이 Java에서 구성한다.
 */
public class GalaxySetupActivity extends Activity {

    public static final String EXTRA_EXISTING_GALAXY_ID = "existingGalaxyId";
    public static final String EXTRA_EXISTING_GALAXY_NAME = "existingGalaxyName";

    // 참고 화면의 색상
    private static final int BG_TOP = 0xFF1B1343;
    private static final int BG_MIDDLE = 0xFF120E35;
    private static final int BG_BOTTOM = 0xFF070717;
    private static final int GOLD = 0xFFFFD97A;
    private static final int WHITE = 0xFFF4F0FF;
    private static final int MUTED = 0xFFB6AECF;
    private static final int INPUT_BG = 0xFF29283D;
    private static final int INPUT_BORDER = 0xFF36314D;
    private static final int PRIMARY_LAVENDER = 0xFFA998FF;
    private static final int PRIMARY_TEXT = 0xFF1B163E;
    private static final int OUTLINE = 0xFFA7A0B5;
    private static final int OUTLINE_TEXT = 0xFFB6A2FF;
    private static final int ERROR = 0xFFFF91A7;

    private static final long ENTRANCE_STAGGER_MS = 85L;
    private static final long ENTRANCE_DURATION_MS = 360L;

    private EditText editGalaxyName;
    private Button btnDate;
    private Button btnCreate;
    private Button btnJoin;
    private TextView textError;
    private TextView nameCounter;

    private String selectedDate;
    private String existingGalaxyId;

    private final GalaxyRepository repository = new GalaxyRepository();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Navigator.toLogin(this);
            return;
        }

        existingGalaxyId = getIntent().getStringExtra(EXTRA_EXISTING_GALAXY_ID);
        String existingName = getIntent().getStringExtra(EXTRA_EXISTING_GALAXY_NAME);

        getWindow().setStatusBarColor(BG_TOP);
        getWindow().setNavigationBarColor(BG_BOTTOM);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        final int match = ViewGroup.LayoutParams.MATCH_PARENT;
        final int wrap = ViewGroup.LayoutParams.WRAP_CONTENT;

        FrameLayout screen = new FrameLayout(this);
        screen.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{BG_TOP, BG_MIDDLE, BG_BOTTOM}
        ));

        // 현재 앱에서 사용하는 별 배경을 재사용한다.
        StarFieldView starfield = new StarFieldView(this);
        starfield.setClickable(false);
        screen.addView(starfield, new FrameLayout.LayoutParams(match, match));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        screen.addView(scroll, new FrameLayout.LayoutParams(match, match));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(27), dp(36), dp(27), dp(36));
        scroll.addView(content, new ScrollView.LayoutParams(match, wrap));

        // 참고 이미지처럼 왼쪽 정렬 + 금색 제목
        TextView title = new TextView(this);
        title.setText("우리만의 은하계");
        title.setTextSize(30);
        title.setTextColor(GOLD);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        content.addView(title, new LinearLayout.LayoutParams(match, wrap));

        TextView description = new TextView(this);
        description.setText("은하계 이름과 만난 날짜를 설정해주세요.");
        description.setTextSize(14.5f);
        description.setTextColor(MUTED);
        description.setGravity(Gravity.START);
        description.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams descParams = new LinearLayout.LayoutParams(match, wrap);
        descParams.topMargin = dp(10);
        descParams.bottomMargin = dp(39);
        content.addView(description, descParams);

        editGalaxyName = new EditText(this);
        editGalaxyName.setHint("은하계 이름");
        editGalaxyName.setSingleLine(true);
        editGalaxyName.setTextSize(17);
        editGalaxyName.setTextColor(WHITE);
        editGalaxyName.setHintTextColor(0xFFB9B4C4);
        editGalaxyName.setPadding(dp(17), 0, dp(17), 0);
        editGalaxyName.setBackground(inputBackground());
        editGalaxyName.setBackgroundTintList(null);
        content.addView(editGalaxyName, new LinearLayout.LayoutParams(match, dp(62)));

        // 참고 이미지의 '0/6'처럼 이름 길이 표시
        nameCounter = new TextView(this);
        nameCounter.setText("0/20");
        nameCounter.setTextSize(12);
        nameCounter.setGravity(Gravity.END);
        nameCounter.setTextColor(MUTED);
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(match, wrap);
        countParams.topMargin = dp(7);
        content.addView(nameCounter, countParams);
        editGalaxyName.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                nameCounter.setText(s.length() + "/20");
                nameCounter.setTextColor(s.length() > 20 ? ERROR : MUTED);
                hideError();
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        btnDate = new Button(this);
        btnDate.setText("만난 날짜 선택");
        styleButton(btnDate, 0);
        btnDate.setOnClickListener(v -> showDatePicker());
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(match, dp(62));
        dateParams.topMargin = dp(15);
        content.addView(btnDate, dateParams);

        textError = new TextView(this);
        textError.setTextColor(ERROR);
        textError.setTextSize(13.5f);
        textError.setGravity(Gravity.START);
        textError.setVisibility(View.GONE);
        LinearLayout.LayoutParams errorParams = new LinearLayout.LayoutParams(match, wrap);
        errorParams.topMargin = dp(12);
        content.addView(textError, errorParams);

        // 참고 화면의 밝은 연보라색 메인 버튼
        btnCreate = new Button(this);
        btnCreate.setText(existingGalaxyId == null ? "은하계 만들기" : "만난 날짜 저장");
        styleButton(btnCreate, 1);
        LinearLayout.LayoutParams createParams = new LinearLayout.LayoutParams(match, dp(59));
        createParams.topMargin = dp(30);
        content.addView(btnCreate, createParams);

        TextView orText = new TextView(this);
        orText.setText("또는");
        orText.setTextSize(14.5f);
        orText.setGravity(Gravity.CENTER);
        orText.setTextColor(MUTED);
        LinearLayout.LayoutParams orParams = new LinearLayout.LayoutParams(match, wrap);
        orParams.topMargin = dp(24);
        orParams.bottomMargin = dp(24);
        content.addView(orText, orParams);

        // 채팅 캡처처럼 속이 비어 있는 테두리형 버튼
        btnJoin = new Button(this);
        btnJoin.setText("초대코드로 합류하기");
        styleButton(btnJoin, 2);
        content.addView(btnJoin, new LinearLayout.LayoutParams(match, dp(57)));

        if (existingGalaxyId != null) {
            editGalaxyName.setText(existingName == null ? "" : existingName);
            editGalaxyName.setEnabled(false);
            orText.setVisibility(View.GONE);
            btnJoin.setVisibility(View.GONE);
        }

        btnCreate.setOnClickListener(v -> submit(user));
        btnJoin.setOnClickListener(v -> Navigator.toCoupleLink(this));

        setContentView(screen);
        enterSequential(scroll, title, description, editGalaxyName,
                nameCounter, btnDate, btnCreate, orText, btnJoin);
    }

    /** mode: 0 = 날짜 입력형, 1 = 메인 단색 버튼, 2 = 테두리형 보조 버튼 */
    private void styleButton(Button button, int mode) {
        GradientDrawable bg = new GradientDrawable();
        if (mode == 1) {
            bg.setColor(PRIMARY_LAVENDER);
            bg.setCornerRadius(dp(34));
            button.setTextColor(PRIMARY_TEXT);
        } else if (mode == 2) {
            bg.setColor(0x00000000);
            bg.setCornerRadius(dp(34));
            bg.setStroke(dp(1.25f), OUTLINE);
            button.setTextColor(OUTLINE_TEXT);
        } else {
            bg.setColor(INPUT_BG);
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(1), INPUT_BORDER);
            button.setTextColor(WHITE);
        }
        button.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x30FFFFFF), bg, null));
        button.setBackgroundTintList(null);
        button.setTextSize(mode == 1 ? 16.5f : 15.5f);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setMinHeight(0);
        button.setMinWidth(0);
        button.setStateListAnimator(null);
        button.setPadding(dp(14), 0, dp(14), 0);
    }

    private GradientDrawable inputBackground() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(INPUT_BG);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), INPUT_BORDER);
        return bg;
    }

    private void enterSequential(View parent, View... views) {
        final float dy = dp(14);
        for (View view : views) {
            if (view == null || view.getVisibility() != View.VISIBLE) continue;
            view.animate().cancel();
            view.setAlpha(0f);
            view.setTranslationY(dy);
        }
        parent.post(() -> {
            int order = 0;
            for (View view : views) {
                if (view == null || view.getVisibility() != View.VISIBLE) continue;
                view.animate().alpha(1f).translationY(0f)
                        .setStartDelay(ENTRANCE_STAGGER_MS * order++)
                        .setDuration(ENTRANCE_DURATION_MS)
                        .setInterpolator(new DecelerateInterpolator(1.5f))
                        .start();
            }
        });
    }

    private void showError(String message) {
        textError.setText(message);
        textError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        if (textError != null) {
            textError.setText("");
            textError.setVisibility(View.GONE);
        }
    }

    private void showDatePicker() {
        Calendar today = Calendar.getInstance();
        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, day) -> {
                    selectedDate = String.format(Locale.US,
                            "%04d-%02d-%02d", year, month + 1, day);
                    btnDate.setText("만난 날짜: " + selectedDate);
                    hideError();
                },
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH)
        );
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }

    private void submit(FirebaseUser user) {
        String name = editGalaxyName.getText().toString().trim();

        if (name.isEmpty() || name.length() > 20) {
            showError("은하계 이름은 1~20자로 입력해주세요.");
            return;
        }
        if (selectedDate == null) {
            showError("만난 날짜를 선택해주세요.");
            return;
        }

        hideError();
        btnCreate.setEnabled(false);
        btnJoin.setEnabled(false);

        // 기존 은하계의 날짜만 설정할 때 사용하는 저장 경로 유지
        if (existingGalaxyId != null) {
            repository.setDatingStartDateForExistingGalaxy(
                    user.getUid(), existingGalaxyId, selectedDate
            ).addOnSuccessListener(this, unused -> {
                Navigator.toMain(this);
            }).addOnFailureListener(this, e -> {
                btnCreate.setEnabled(true);
                showError(ErrorMessages.toMessage(e));
            });
            return;
        }

        // 기존 Firestore 생성 및 커플 연동 흐름 유지
        repository.createGalaxy(user.getUid(), name, selectedDate)
                .addOnSuccessListener(this, galaxyId -> {
                    Navigator.toCoupleLink(this);
                }).addOnFailureListener(this, e -> {
                    btnCreate.setEnabled(true);
                    btnJoin.setEnabled(true);
                    showError(ErrorMessages.toMessage(e));
                });
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
