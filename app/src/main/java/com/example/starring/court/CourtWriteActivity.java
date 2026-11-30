
package com.example.starring.court;

import android.os.Bundle;
import android.view.View;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.starring.R;
import com.example.starring.common.InsetsHelper;

public class CourtWriteActivity extends AppCompatActivity {

    private static final int MAX_TITLE = 100;
    private static final int MAX_SITUATION = 2000;
    private static final int MAX_POSITION = 1000;

    private EditText editTitle;
    private EditText editSituation;
    private EditText editMyPosition;
    private EditText editOtherPosition;

    private View btnSend;
    private boolean saving = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CourtChatTheme.configureBars(this);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        createScreen();

        editTitle = findViewById(R.id.editTitle);
        editSituation = findViewById(R.id.editSituation);
        editMyPosition = findViewById(R.id.editMyPosition);
        editOtherPosition = findViewById(R.id.editOtherPosition);
        btnSend = findViewById(R.id.btnSend);

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            if (!saving) finish();
        });
        btnSend.setOnClickListener(v -> send());

        // 입력칸은 writeScroll 내부지만 제출 버튼은 스크롤 밖의 고정 footer에 있다.
        // 버튼을 ScrollView의 자식으로 취급하는 스크롤 헬퍼를 사용하면
        // IllegalArgumentException(자식 View 아님)으로 종료될 수 있으므로 제외한다.
        // 시스템 바 및 키보드 높이만 root에 안전하게 반영한다.
        InsetsHelper.applySystemBarsAndIme(findViewById(R.id.writeRoot));

        // 키보드가 나타날 때는 ScrollView 안에 있는 입력칸만 화면으로 이동한다.
        View.OnFocusChangeListener revealInput = (view, hasFocus) -> {
            if (!hasFocus) return;
            view.postDelayed(() -> {
                if (!view.isAttachedToWindow()) return;
                // requestRectangleOnScreen은 자식인 입력칸에서 호출하므로 안전하다.
                android.graphics.Rect rect = new android.graphics.Rect(
                        0, 0, view.getWidth(), view.getHeight());
                view.requestRectangleOnScreen(rect, false);
            }, 220L);
        };
        editTitle.setOnFocusChangeListener(revealInput);
        editSituation.setOnFocusChangeListener(revealInput);
        editMyPosition.setOnFocusChangeListener(revealInput);
        editOtherPosition.setOnFocusChangeListener(revealInput);
    }

    /**
     * 채팅 화면 테마의 블랙홀 생성 화면.
     * 입력 항목 ID를 기존과 동일하게 유지하여 Firestore 저장 로직을 그대로 사용한다.
     * 기존 activity_court_write.xml은 삭제하거나 수정할 필요가 없다.
     */
    private void createScreen() {
        final int match = ViewGroup.LayoutParams.MATCH_PARENT;
        FrameLayout screen = new FrameLayout(this);
        screen.addView(new CourtChatTheme.Starfield(this),
                new FrameLayout.LayoutParams(match, match));

        LinearLayout root = new LinearLayout(this);
        root.setId(R.id.writeRoot);
        root.setOrientation(LinearLayout.VERTICAL);
        screen.addView(root, new FrameLayout.LayoutParams(match, match));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(19), dp(10), dp(21), dp(13));
        root.addView(header, new LinearLayout.LayoutParams(match, dp(88)));
        TextView back = CourtChatTheme.centeredText(this, "‹", 38,
                CourtChatTheme.WHITE, false);
        back.setId(R.id.btnBack);
        back.setClickable(true);
        back.setContentDescription("뒤로가기");
        header.addView(back, new LinearLayout.LayoutParams(dp(40), match));

        LinearLayout titleGroup = new LinearLayout(this);
        titleGroup.setOrientation(LinearLayout.VERTICAL);
        titleGroup.setPadding(dp(4), 0, 0, 0);
        header.addView(titleGroup, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView title = CourtChatTheme.text(this, "블랙홀 생성", 23,
                CourtChatTheme.WHITE, true);
        TextView subtitle = CourtChatTheme.text(this,
                "우리의 이야기를 별빛 너머로", 12.5f,
                CourtChatTheme.GOLD, false);
        titleGroup.addView(title);
        titleGroup.addView(subtitle);

        View divider = new View(this);
        divider.setBackground(CourtChatTheme.separator(this));
        root.addView(divider, new LinearLayout.LayoutParams(match, dp(1)));

        ScrollView scroll = new ScrollView(this);
        scroll.setId(R.id.writeScroll);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(match, 0, 1f));
        LinearLayout body = new LinearLayout(this);
        body.setId(R.id.writeContent);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(24), dp(27), dp(24), dp(38));
        scroll.addView(body, new ScrollView.LayoutParams(match, -2));

        TextView symbol = CourtChatTheme.centeredText(this, "✦", 37,
                CourtChatTheme.GOLD, false);
        symbol.setShadowLayer(dp(12), 0f, 0f, 0x668E78E9);
        body.addView(symbol, new LinearLayout.LayoutParams(match, dp(53)));
        TextView heroTitle = CourtChatTheme.centeredText(this,
                "우리의 이야기를 들려주세요", 21,
                CourtChatTheme.WHITE, true);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(match, -2);
        heroLp.topMargin = dp(10);
        body.addView(heroTitle, heroLp);
        TextView heroHint = CourtChatTheme.centeredText(this,
                "서로 다른 마음도 이곳에서는 존중받아요.\n갈등 상황과 두 사람의 입장을 적어주세요.",
                13.5f, CourtChatTheme.MUTED, false);
        heroHint.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(match, -2);
        hintLp.topMargin = dp(13);
        hintLp.bottomMargin = dp(32);
        body.addView(heroHint, hintLp);

        LinearLayout titleBlock = addInput(body, R.id.editTitle,
                "재판 제목", "갈등을 한 문장으로 적어주세요", 58, 0,
                CourtChatTheme.GOLD);
        LinearLayout situationBlock = addInput(body, R.id.editSituation,
                "갈등 상황", "어떤 일이 있었는지 자세히 알려주세요", 127, 19,
                CourtChatTheme.GOLD);
        LinearLayout myBlock = addInput(body, R.id.editMyPosition,
                "A  나의 입장", "내가 느낀 점과 생각을 적어주세요", 111, 19,
                CourtChatTheme.SKY);
        LinearLayout otherBlock = addInput(body, R.id.editOtherPosition,
                "B  상대방의 입장", "상대방의 입장을 적어주세요", 111, 19,
                CourtChatTheme.PINK);

        TextView guide = CourtChatTheme.centeredText(this,
                "두 입장은 다른 은하계의 판사들에게 익명으로 공개됩니다.",
                12, CourtChatTheme.MUTED, false);
        LinearLayout.LayoutParams guideLp = new LinearLayout.LayoutParams(match, -2);
        guideLp.topMargin = dp(4);
        body.addView(guide, guideLp);

        View footerDivider = new View(this);
        footerDivider.setBackground(CourtChatTheme.separator(this));
        root.addView(footerDivider, new LinearLayout.LayoutParams(match, dp(1)));
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setBackgroundColor(0xCC100C29);
        footer.setPadding(dp(23), dp(12), dp(23), dp(17));
        root.addView(footer, new LinearLayout.LayoutParams(match, -2));
        TextView send = CourtChatTheme.centeredText(this,
                "블랙홀 생성하기", 16, CourtChatTheme.WHITE, true);
        send.setId(R.id.btnSend);
        send.setClickable(true);
        send.setBackground(CourtChatTheme.primaryButton(this));
        footer.addView(send, new LinearLayout.LayoutParams(match, dp(57)));

        setContentView(screen);
        CourtChatTheme.enterSequential(root, back, title, subtitle, divider,
                symbol, heroTitle, heroHint, titleBlock, situationBlock,
                myBlock, otherBlock, guide, footer);
    }

    private LinearLayout addInput(LinearLayout parent, int id, String label,
                                  String hint, int heightDp, int topMarginDp, int labelColor) {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams groupLp = new LinearLayout.LayoutParams(-1, -2);
        groupLp.topMargin = dp(topMarginDp);
        parent.addView(group, groupLp);

        TextView caption = CourtChatTheme.text(this, label, 14,
                labelColor, true);
        LinearLayout.LayoutParams captionLp = new LinearLayout.LayoutParams(-1, -2);
        captionLp.bottomMargin = dp(10);
        group.addView(caption, captionLp);

        EditText edit = new EditText(this);
        edit.setId(id);
        CourtChatTheme.styleInput(edit, hint, heightDp > 60);
        group.addView(edit, new LinearLayout.LayoutParams(-1, dp(heightDp)));
        return group;
    }

    private int dp(float size) {
        return CourtChatTheme.dp(this, size);
    }

    private void send() {

        if (saving) {
            return;
        }

        String title = editTitle.getText()
                .toString().trim();

        String situation = editSituation.getText()
                .toString().trim();

        String myPosition = editMyPosition.getText()
                .toString().trim();

        String otherPosition = editOtherPosition.getText()
                .toString().trim();

        // 필수 입력 확인
        if (title.isEmpty()
                || situation.isEmpty()
                || myPosition.isEmpty()
                || otherPosition.isEmpty()) {

            Toast.makeText(
                    this,
                    R.string.court_fill_all,
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        // Firestore 규칙에 맞춘 길이 확인
        if (title.length() > MAX_TITLE) {
            showMessage("제목은 100자 이하로 입력해주세요.");
            return;
        }

        if (situation.length() > MAX_SITUATION) {
            showMessage("갈등 상황은 2000자 이하로 입력해주세요.");
            return;
        }

        if (myPosition.length() > MAX_POSITION
                || otherPosition.length() > MAX_POSITION) {

            showMessage("각 입장은 1000자 이하로 입력해주세요.");
            return;
        }

        // 진행 중인 블랙홀 확인
        // 실제 중복 생성의 최종 차단은 서버에서도 필요
        if (CourtRepository.hasOpenBlackhole()) {

            showMessage(
                    getString(R.string.court_already_open)
            );

            return;
        }

        // 기존 CourtPost 데이터 구조 사용
        CourtPost post = new CourtPost();

        post.title = title;
        post.situation = situation;
        post.positionA = myPosition;
        post.positionB = otherPosition;

        // Firebase에서 실제 작성자와 은하계 정보 확인
        // id, galaxyName, createdAt 등은 Repository가 설정

        setSaving(true);

        CourtRepository.add(post)
                .addOnSuccessListener(this, unused -> {

                    setSaving(false);

                    // Firebase 저장 성공
                    setResult(RESULT_OK);

                    if (getCallingActivity() == null) {
                        CourtNotice.setPending(
                                getString(R.string.court_created)
                        );
                    }

                    finish();
                })
                .addOnFailureListener(this, e -> {

                    setSaving(false);

                    String message = e.getMessage();

                    if (message == null
                            || message.trim().isEmpty()) {

                        message = "재판 저장에 실패했습니다.";
                    }

                    CourtNotice.show(this, message);
                });
    }

    private void setSaving(boolean value) {

        saving = value;

        btnSend.setEnabled(!value);

        editTitle.setEnabled(!value);
        editSituation.setEnabled(!value);
        editMyPosition.setEnabled(!value);
        editOtherPosition.setEnabled(!value);
    }

    private void showMessage(String message) {

        CourtNotice.show(this, message);
    }

    @Override
    public void onBackPressed() {

        if (!saving) {
            super.onBackPressed();
        }
    }
}
