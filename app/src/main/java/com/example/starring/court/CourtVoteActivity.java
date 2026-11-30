
package com.example.starring.court;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import com.example.starring.common.InsetsHelper;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.starring.R;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

public class CourtVoteActivity extends AppCompatActivity {

    public static final String EXTRA_POST_ID = "post_id";

    private final FirebaseFirestore db =
            FirebaseFirestore.getInstance();

    private String postId;
    private String uid;

    private CourtPost currentPost;

    private ListenerRegistration postListener;
    private ListenerRegistration voteListener;

    private boolean voteLoaded = false;
    private boolean voting = false;

    private int savedVote = CourtPost.VOTE_NONE;

    private TextView textTitle;
    private TextView introView;
    private TextView introHintView;
    private TextView textSituation;
    private TextView textPositionA;
    private TextView textPositionB;

    // 입장이 길면 접어 두고 "자세히보기"로 펼침
    private static final int COLLAPSED_LINES = 2;            // 입장 글
    private static final int SITUATION_COLLAPSED_LINES = 2;   // 갈등 상황 글
    private TextView toggleSituation;
    private TextView toggleA;
    private TextView toggleB;
    // [sh] UI 개선: 상태 배지, 결과 애니메이션, 화면 진입 페이드인
    private TextView textStatus;
    private int shownPercentA = -1;
    private static final int RESULT_PERCENT_SP = 28;
    private TextView textPercentA;
    private TextView textPercentB;
    private TextView textMyVote;
    private TextView textVoteToast;

    private View layoutVoteButtons;
    private View layoutResult;
    private View btnVoteA;
    private View btnVoteB;
    private View btnReconcileGo;

    private View cardA;
    private View cardB;

    private ProgressBar barResult;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        CourtChatTheme.configureBars(this);
        createScreen();

        postId = getIntent().getStringExtra(EXTRA_POST_ID);

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (postId == null || user == null) {
            finish();
            return;
        }

        uid = user.getUid();

        textTitle = findViewById(R.id.textTitle);
        textSituation = findViewById(R.id.textSituation);
        textPositionA = findViewById(R.id.textPositionA);
        textPositionB = findViewById(R.id.textPositionB);
        textStatus = findViewById(R.id.textStatus); // [sh]

        textPercentA = findViewById(R.id.textPercentA);
        textPercentB = findViewById(R.id.textPercentB);
        textMyVote = findViewById(R.id.textMyVote);
        textVoteToast = findViewById(R.id.textVoteToast);

        layoutVoteButtons = findViewById(R.id.layoutVoteButtons);
        layoutResult = findViewById(R.id.layoutResult);

        barResult = findViewById(R.id.barResult);

        btnVoteA = findViewById(R.id.btnVoteA);
        btnVoteB = findViewById(R.id.btnVoteB);
        btnReconcileGo = findViewById(R.id.btnReconcileGo);

        toggleSituation = findViewById(R.id.toggleSituation);
        toggleA = findViewById(R.id.toggleA);
        toggleB = findViewById(R.id.toggleB);
        cardA = findViewById(R.id.cardA);
        cardB = findViewById(R.id.cardB);

        // 재판 데이터를 읽기 전에는 투표 버튼 비활성화
        layoutVoteButtons.setVisibility(View.GONE);
        layoutResult.setVisibility(View.GONE);
        btnReconcileGo.setVisibility(View.GONE);

        findViewById(R.id.btnBack)
                .setOnClickListener(v -> finish());

        btnVoteA.setOnClickListener(
                v -> vote(CourtPost.VOTE_A)
        );

        btnVoteB.setOnClickListener(
                v -> vote(CourtPost.VOTE_B)
        );

        btnReconcileGo.setOnClickListener(v -> {

            Intent intent = new Intent(
                    this,
                    CourtReconcileActivity.class
            );

            intent.putExtra(
                    CourtReconcileActivity.EXTRA_POST_ID,
                    postId
            );

            startActivity(intent);
        });
    }


    /** Java에서 구성한 채팅 스타일 재판 투표 화면. 기존 XML과 모든 Firestore 동작은 유지. */
    private void createScreen() {
        final int match = ViewGroup.LayoutParams.MATCH_PARENT;
        FrameLayout screen = new FrameLayout(this);
        screen.addView(new CourtChatTheme.Starfield(this),
                new FrameLayout.LayoutParams(match, match));

        LinearLayout root = new LinearLayout(this);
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
        TextView title = CourtChatTheme.text(this, "우주 재판", 23,
                CourtChatTheme.WHITE, true);
        TextView subtitle = CourtChatTheme.text(this,
                "별빛 아래, 서로의 이야기를", 12.5f, CourtChatTheme.GOLD, false);
        titleGroup.addView(title);
        titleGroup.addView(subtitle);

        View divider = new View(this);
        divider.setBackground(CourtChatTheme.separator(this));
        root.addView(divider, new LinearLayout.LayoutParams(match, dp(1)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(match, 0, 1f));
        LinearLayout body = new LinearLayout(this);
        body.setId(R.id.voteContent);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(23), dp(26), dp(23), dp(46));
        scroll.addView(body, new ScrollView.LayoutParams(match, -2));

        TextView symbol = CourtChatTheme.centeredText(this, "✦", 35,
                CourtChatTheme.GOLD, false);
        symbol.setShadowLayer(dp(12), 0, 0, 0x668E78E9);
        body.addView(symbol, new LinearLayout.LayoutParams(match, dp(51)));
        TextView intro = CourtChatTheme.centeredText(this,
                "서로 다른 마음을 들어주세요", 21, CourtChatTheme.WHITE, true);
        body.addView(intro, withTop(0));
        TextView hint = CourtChatTheme.centeredText(this,
                "두 사람의 이야기를 읽고, 공감하는 입장을 선택해 주세요.",
                13, CourtChatTheme.MUTED, false);
        hint.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams hintLp = withTop(10);
        hintLp.bottomMargin = dp(27);
        body.addView(hint, hintLp);
        introView = intro;
        introHintView = hint;

        LinearLayout overview = verticalCard();
        body.addView(overview, withTop(0));
        textStatus = CourtChatTheme.centeredText(this, "진행 중", 12,
                CourtChatTheme.WHITE, true);
        textStatus.setId(R.id.textStatus);
        textStatus.setPadding(dp(16), dp(7), dp(16), dp(7));
        textStatus.setBackground(CourtChatTheme.tab(this, true));
        overview.addView(textStatus, new LinearLayout.LayoutParams(-2, -2));
        textTitle = CourtChatTheme.text(this, "재판을 불러오는 중...", 20,
                CourtChatTheme.WHITE, true);
        textTitle.setId(R.id.textTitle);
        textTitle.setLineSpacing(dp(4), 1f);
        overview.addView(textTitle, withTop(14));

        LinearLayout situation = addContentCard(body, "갈등 상황",
                CourtChatTheme.GOLD, 17);
        textSituation = bodyText(situation, R.id.textSituation);
        toggleSituation = moreLink(situation, R.id.toggleSituation);

        LinearLayout sideA = addContentCard(body, "A  입장 A",
                CourtChatTheme.SKY, 17);
        sideA.setId(R.id.cardA);
        textPositionA = bodyText(sideA, R.id.textPositionA);
        toggleA = moreLink(sideA, R.id.toggleA);
        cardA = sideA;

        LinearLayout sideB = addContentCard(body, "B  입장 B",
                CourtChatTheme.PINK, 17);
        sideB.setId(R.id.cardB);
        textPositionB = bodyText(sideB, R.id.textPositionB);
        toggleB = moreLink(sideB, R.id.toggleB);
        cardB = sideB;

        LinearLayout voteButtons = new LinearLayout(this);
        voteButtons.setId(R.id.layoutVoteButtons);
        voteButtons.setOrientation(LinearLayout.VERTICAL);
        voteButtons.setPadding(0, dp(10), 0, 0);
        body.addView(voteButtons, withTop(8));
        TextView voteLabel = CourtChatTheme.text(this, "어느 입장에 공감하나요?", 15,
                CourtChatTheme.WHITE, true);
        voteLabel.setGravity(Gravity.CENTER);
        voteButtons.addView(voteLabel);
        LinearLayout voteRow = new LinearLayout(this);
        LinearLayout.LayoutParams rowLp = withTop(14);
        voteButtons.addView(voteRow, rowLp);
        TextView chooseA = actionButton("A 선택", CourtChatTheme.SKY, 0xFF333F68);
        chooseA.setId(R.id.btnVoteA);
        TextView chooseB = actionButton("B 선택", CourtChatTheme.PINK, 0xFF553853);
        chooseB.setId(R.id.btnVoteB);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(0, dp(56), 1f);
        aLp.rightMargin = dp(7);
        voteRow.addView(chooseA, aLp);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(56), 1f);
        bLp.leftMargin = dp(7);
        voteRow.addView(chooseB, bLp);

        LinearLayout result = verticalCard();
        result.setId(R.id.layoutResult);
        body.addView(result, withTop(19));
        result.addView(CourtChatTheme.text(this, "재판 투표 결과", 17,
                CourtChatTheme.GOLD, true));
        LinearLayout percentages = new LinearLayout(this);
        percentages.setGravity(Gravity.CENTER_VERTICAL);
        result.addView(percentages, withTop(16));
        textPercentA = CourtChatTheme.text(this, "A  50%", 18,
                CourtChatTheme.SKY, true);
        textPercentA.setId(R.id.textPercentA);
        textPercentB = CourtChatTheme.text(this, "B  50%", 18,
                CourtChatTheme.PINK, true);
        textPercentB.setId(R.id.textPercentB);
        textPercentB.setGravity(Gravity.END);
        percentages.addView(textPercentA, new LinearLayout.LayoutParams(0, -2, 1f));
        percentages.addView(textPercentB, new LinearLayout.LayoutParams(0, -2, 1f));
        ProgressBar bar = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setId(R.id.barResult);
        bar.setMax(100);
        bar.setProgress(50);
        bar.setProgressTintList(ColorStateList.valueOf(CourtChatTheme.SKY));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF6C476F));
        LinearLayout.LayoutParams barLp = withTop(9);
        barLp.height = dp(10);
        result.addView(bar, barLp);
        textMyVote = CourtChatTheme.centeredText(this, "투표 결과를 확인해 주세요", 13,
                CourtChatTheme.MUTED, false);
        textMyVote.setId(R.id.textMyVote);
        result.addView(textMyVote, withTop(17));

        TextView reconcileGo = CourtChatTheme.centeredText(this,
                "✦  화해하러 가기", 16, CourtChatTheme.WHITE, true);
        reconcileGo.setId(R.id.btnReconcileGo);
        reconcileGo.setClickable(true);
        reconcileGo.setBackground(CourtChatTheme.primaryButton(this));
        LinearLayout.LayoutParams goLp = withTop(18);
        goLp.height = dp(57);
        body.addView(reconcileGo, goLp);

        TextView toast = CourtChatTheme.centeredText(this,
                "투표가 반영되었어요", 14, CourtChatTheme.WHITE, true);
        toast.setId(R.id.textVoteToast);
        toast.setPadding(dp(22), dp(13), dp(22), dp(13));
        toast.setBackground(CourtChatTheme.panel(this, false));
        toast.setVisibility(View.GONE);
        FrameLayout.LayoutParams toastLp = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        toastLp.bottomMargin = dp(110);
        screen.addView(toast, toastLp);

        setContentView(screen);
        InsetsHelper.applySystemBarsAndIme(root);
        CourtChatTheme.enterSequential(root, back, title, subtitle, divider,
                symbol, intro, hint, overview, situation, sideA, sideB);
    }

    private LinearLayout verticalCard() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(19), dp(20), dp(20));
        panel.setBackground(CourtChatTheme.panel(this, false));
        return panel;
    }

    private LinearLayout addContentCard(LinearLayout parent, String label,
                                        int accentColor, int topMargin) {
        LinearLayout card = verticalCard();
        parent.addView(card, withTop(topMargin));
        card.addView(CourtChatTheme.text(this, label, 15, accentColor, true));
        return card;
    }

    private TextView bodyText(LinearLayout card, int id) {
        TextView value = CourtChatTheme.text(this, "", 15, CourtChatTheme.WHITE, false);
        value.setId(id);
        value.setLineSpacing(dp(5), 1f);
        card.addView(value, withTop(13));
        return value;
    }

    private TextView moreLink(LinearLayout card, int id) {
        TextView more = CourtChatTheme.text(this, "자세히 보기", 13,
                CourtChatTheme.GOLD, true);
        more.setId(id);
        more.setClickable(true);
        more.setGravity(Gravity.END);
        more.setVisibility(View.GONE);
        card.addView(more, withTop(10));
        return more;
    }

    private TextView actionButton(String text, int textColor, int background) {
        TextView button = CourtChatTheme.centeredText(this, text, 15, textColor, true);
        button.setClickable(true);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(background);
        shape.setStroke(dp(1), textColor);
        shape.setCornerRadius(dp(20));
        button.setBackground(shape);
        return button;
    }

    private LinearLayout.LayoutParams withTop(int dpTop) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(dpTop);
        return lp;
    }

    private int dp(float value) {
        return CourtChatTheme.dp(this, value);
    }

    // ==========================================
    // Firebase 실시간 감시
    // ==========================================

    @Override
    protected void onStart() {
        super.onStart();

        if (postId == null || uid == null) {
            return;
        }

        startWatching();
    }

    private void startWatching() {

        stopWatching();

        DocumentReference postRef =
                db.collection("courtPosts").document(postId);

        DocumentReference voteRef =
                postRef.collection("votes").document(uid);

        // 1. 재판 내용과 투표 집계 감시
        postListener = postRef.addSnapshotListener(
                (snapshot, error) -> {

                    if (error != null) {
                        CourtNotice.show(
                                this,
                                "재판 조회 실패: " + error.getMessage()
                        );
                        return;
                    }

                    if (snapshot == null) {
                        return;
                    }

                    if (!snapshot.exists()) {
                        CourtNotice.show(
                                this,
                                "삭제되었거나 존재하지 않는 재판입니다."
                        );
                        finish();
                        return;
                    }

                    currentPost = readPost(snapshot);
                    render();
                }
        );

        // 2. 현재 계정의 투표 기록 감시
        voteListener = voteRef.addSnapshotListener(
                (snapshot, error) -> {

                    if (error != null) {
                        voteLoaded = false;

                        CourtNotice.show(
                                this,
                                "투표 기록 확인 실패: "
                                        + error.getMessage()
                        );

                        render();
                        return;
                    }

                    if (snapshot == null) {
                        return;
                    }

                    savedVote = CourtPost.VOTE_NONE;

                    if (snapshot.exists()) {

                        Long choice = snapshot.getLong("choice");

                        if (choice != null) {
                            savedVote = choice.intValue();
                        }
                    }

                    voteLoaded = true;
                    render();
                }
        );
    }

    private void stopWatching() {

        if (postListener != null) {
            postListener.remove();
            postListener = null;
        }

        if (voteListener != null) {
            voteListener.remove();
            voteListener = null;
        }
    }

    // ==========================================
    // Firestore 문서 -> CourtPost
    // ==========================================

    private CourtPost readPost(DocumentSnapshot doc) {

        CourtPost post = new CourtPost();

        post.id = doc.getId();
        post.title = doc.getString("title");
        post.situation = doc.getString("situation");
        post.positionA = doc.getString("positionA");
        post.positionB = doc.getString("positionB");
        post.galaxyName = doc.getString("galaxyName");

        Long a = doc.getLong("votesA");
        Long b = doc.getLong("votesB");

        post.votesA = a == null ? 0 : a.intValue();
        post.votesB = b == null ? 0 : b.intValue();

        post.createdAt = timeOf(doc, "createdAt");
        post.resolvedAt = timeOf(doc, "resolvedAt");

        // 재판을 만든 커플의 두 계정은 투표 불가
        Object members = doc.get("memberUids");

        post.mine = members instanceof List
                && ((List<?>) members).contains(uid);

        post.myVote = savedVote;

        return post;
    }

    private long timeOf(
            DocumentSnapshot doc,
            String field) {

        Timestamp timestamp = doc.getTimestamp(field);

        return timestamp == null
                ? 0L
                : timestamp.toDate().getTime();
    }

    // ==========================================
    // 투표
    // ==========================================

    private void vote(int choice) {

        if (currentPost == null
                || !voteLoaded
                || voting) {
            return;
        }

        if (currentPost.mine) {
            CourtNotice.show(
                    this,
                    "내 커플의 재판에는 투표할 수 없습니다."
            );
            return;
        }

        if (currentPost.isExpired()) {
            CourtNotice.show(
                    this,
                    "화해가 완료되어 투표가 종료되었습니다."
            );
            return;
        }

        if (savedVote != CourtPost.VOTE_NONE) {
            CourtNotice.show(
                    this,
                    "이미 투표한 재판입니다."
            );
            return;
        }

        voting = true;
        render();

        CourtRepository.vote(postId, choice)
                .addOnSuccessListener(this, unused -> {

                    voting = false;

                    // 서버 저장 성공 후 화면 반영
                    savedVote = choice;
                    currentPost.myVote = choice;

                    render();

                    shakeScreen();
                    showVoteToast();
                })
                .addOnFailureListener(this, error -> {

                    voting = false;

                    CourtNotice.show(
                            this,
                            "투표 실패: " + error.getMessage()
                    );

                    render();
                });
    }

    // ==========================================
    // 화면 갱신
    // ==========================================

    private void render() {

        if (currentPost == null || textTitle == null) {
            return;
        }

        CourtPost post = currentPost;
        post.myVote = savedVote;

        // 내가 속한 커플이 생성한 블랙홀은 투표 요청 대신 은하계 안내 표시.
        // 다른 사람의 재판은 기존 문구를 그대로 유지.
        if (post.mine) {
            introView.setText("두 분의 은하계가 삼켜지고 있어요");
            introHintView.setVisibility(View.GONE);
            introView.setPadding(0, 0, 0, dp(27));
        } else {
            introView.setText("서로 다른 마음을 들어주세요");
            introHintView.setVisibility(View.VISIBLE);
            introView.setPadding(0, 0, 0, 0);
        }

        textTitle.setText(post.title);
        bindCollapsible(textSituation, toggleSituation, post.situation, SITUATION_COLLAPSED_LINES);
        bindCollapsible(textPositionA, toggleA, post.positionA, COLLAPSED_LINES);
        bindCollapsible(textPositionB, toggleB, post.positionB, COLLAPSED_LINES);

        // 화해 여부만 상태로 표시 (시간 제한과 마감 임박 상태 없음)
        textStatus.setText(post.isResolved() ? "화해 완료" : "진행 중");
        textStatus.setTextColor(post.isResolved()
                ? CourtChatTheme.GOLD : CourtChatTheme.WHITE);
        textStatus.setBackground(CourtChatTheme.tab(this, post.isResolved()));

        boolean voted =
                savedVote != CourtPost.VOTE_NONE;

        boolean expired = post.isExpired();
        boolean mine = post.mine;

        boolean showResult = voted || expired || mine;

        boolean buttonsWereVisible = layoutVoteButtons.getVisibility() == View.VISIBLE;
        boolean resultWasVisible = layoutResult.getVisibility() == View.VISIBLE;
        layoutVoteButtons.setVisibility(showResult ? View.GONE : View.VISIBLE);
        layoutResult.setVisibility(showResult ? View.VISIBLE : View.GONE);
        if (!showResult && !buttonsWereVisible) reveal(layoutVoteButtons);
        if (showResult && !resultWasVisible) reveal(layoutResult);

        boolean canVote =
                voteLoaded
                        && !voting
                        && !showResult;

        btnVoteA.setEnabled(canVote);
        btnVoteB.setEnabled(canVote);

        setDim(cardA, voted || expired);
        setDim(cardB, voted || expired);

        boolean reconcileWasVisible = btnReconcileGo.getVisibility() == View.VISIBLE;
        boolean canReconcile = mine && !post.isResolved();
        btnReconcileGo.setVisibility(canReconcile ? View.VISIBLE : View.GONE);
        if (canReconcile && !reconcileWasVisible) reveal(btnReconcileGo);

        if (showResult) {

            // [sh] 결과 막대가 채워지며 퍼센트가 함께 올라감 (값이 바뀔 때만)
            int percentA = post.percentA();
            if (percentA != shownPercentA) {
                CourtUi.animateResult(barResult, textPercentA, textPercentB,
                        Math.max(0, shownPercentA), percentA, RESULT_PERCENT_SP);
                shownPercentA = percentA;
            }

            if (voted) {

                textMyVote.setText(
                        savedVote == CourtPost.VOTE_A
                                ? R.string.court_voted_a
                                : R.string.court_voted_b
                );

            } else if (expired) {

                textMyVote.setText("화해가 완료되어 투표가 종료되었어요");

            } else {

                textMyVote.setText(
                        "내가 올린 블랙홀이에요. "
                                + "투표 결과를 확인해 보세요"
                );
            }
        }

    }

    // ==========================================
    // 화면 생명주기
    // ==========================================

    @Override
    protected void onStop() {

        stopWatching();

        super.onStop();
    }

    // ==========================================
    // 기존 흔들림 애니메이션 유지
    // ==========================================

    /**
     * 입장 글이 COLLAPSED_LINES 줄을 넘으면 그 줄까지만 보여 주고
     * "자세히보기"를 눌러 펼치게 함. 화면 갱신 때마다 불리므로
     * 내용이 같으면 펼침/접힘 상태를 그대로 둠.
     */
    private void bindCollapsible(
            TextView body,
            TextView toggle,
            String content,
            final int limit) {

        if (content != null && content.equals(body.getTag())) {
            return;
        }
        body.setTag(content);

        body.setText(content);
        body.setMaxLines(Integer.MAX_VALUE);
        body.setEllipsize(null);
        toggle.setVisibility(View.GONE);

        // 글이 화면에 배치된 뒤에야 줄 수를 알 수 있음
        body.post(() -> {

            if (body.getLineCount() <= limit) {
                return;
            }

            body.setMaxLines(limit);
            body.setEllipsize(TextUtils.TruncateAt.END);
            toggle.setText(R.string.court_see_more);
            toggle.setVisibility(View.VISIBLE);

            toggle.setOnClickListener(v -> {

                boolean collapsed =
                        body.getMaxLines() == limit;

                body.setMaxLines(
                        collapsed ? Integer.MAX_VALUE : limit
                );
                body.setEllipsize(
                        collapsed ? null : TextUtils.TruncateAt.END
                );
                toggle.setText(
                        collapsed
                                ? R.string.court_see_less
                                : R.string.court_see_more
                );
            });
        });
    }

    private void reveal(View view) {
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(dp(13));
        view.animate().alpha(1f).translationY(0f)
                .setDuration(340L)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f))
                .start();
    }

    private void shakeScreen() {

        View content =
                findViewById(android.R.id.content);

        if (content == null) {
            return;
        }

        float d =
                getResources().getDisplayMetrics().density;

        ObjectAnimator animator =
                ObjectAnimator.ofPropertyValuesHolder(
                        content,
                        PropertyValuesHolder.ofFloat(
                                View.TRANSLATION_X,
                                0f,
                                -6f * d,
                                6f * d,
                                -5f * d,
                                5f * d,
                                -3f * d,
                                3f * d,
                                0f
                        ),
                        PropertyValuesHolder.ofFloat(
                                View.TRANSLATION_Y,
                                0f,
                                4f * d,
                                -4f * d,
                                3f * d,
                                -3f * d,
                                2f * d,
                                -2f * d,
                                0f
                        )
                );

        animator.setDuration(450);
        animator.start();

        content.performHapticFeedback(
                android.view.HapticFeedbackConstants.LONG_PRESS
        );
    }

    private void setDim(View card, boolean dim) {

        if (card == null) {
            return;
        }

        if (dim) {

            GradientDrawable shade =
                    new GradientDrawable();

            shade.setColor(0x99000000);

            // [sh] 새 카드 모양(둥근 20dp)에 맞춤
            shade.setCornerRadius(
                    20f * getResources()
                            .getDisplayMetrics().density
            );

            card.setForeground(shade);

        } else {
            card.setForeground(null);
        }
    }

    private void showVoteToast() {

        textVoteToast.animate().cancel();
        textVoteToast.animate().setStartDelay(0);

        textVoteToast.setVisibility(View.VISIBLE);
        textVoteToast.setAlpha(0f);

        textVoteToast.animate()
                .alpha(1f)
                .setDuration(250)
                .withEndAction(() -> {

                    textVoteToast.animate()
                            .alpha(0f)
                            .setStartDelay(1600)
                            .setDuration(400)
                            .withEndAction(() -> {

                                textVoteToast.setVisibility(View.GONE);
                                textVoteToast.animate().setStartDelay(0);
                            });
                });
    }
}
