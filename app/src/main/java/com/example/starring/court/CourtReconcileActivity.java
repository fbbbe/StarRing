
package com.example.starring.court;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.EditText;
import android.widget.TextView;
import com.example.starring.common.GalaxyDates;

import java.time.LocalDate;

import androidx.appcompat.app.AppCompatActivity;

import com.example.starring.R;
import com.example.starring.common.InsetsHelper;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CourtReconcileActivity extends AppCompatActivity {

    public static final String EXTRA_POST_ID = "post_id";

    // 임시값: 추후 실제 은하계 애기별 수로 교체
    private int availableStars = 0;
    private String starsGalaxyId;

    private final FirebaseFirestore db =
            FirebaseFirestore.getInstance();

    private final Handler handler =
            new Handler(Looper.getMainLooper());

    private String postId;
    private String uid;
    private String partnerUid;

    private CourtPost currentPost;

    private DocumentReference postRef;

    private ListenerRegistration postListener;
    private ListenerRegistration lessonsListener;

    private final Map<String, String> lessonMap =
            new HashMap<>();

    private boolean receivedFirstPost = false;
    private boolean wasResolved = false;
    private boolean saving = false;
    private boolean submittedLocally = false;
    private boolean resolving = false;

    private TextView textTitle;
    private TextView textSwallowedLabel;
    private TextView textSwallowed;
    private TextView textNext;
    private TextView textGuide;

    private TextView textWaitingMine;
    private TextView textDoneMine;
    private TextView textDonePartner;

    private View layoutInput;
    private View layoutWaiting;
    private View layoutDone;

    private View btnSubmit;
    private View btnPartnerTest;

    private EditText editLesson;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {

            render();

            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        CourtChatTheme.configureBars(this);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        createScreen();

        // [sh] 키보드 가림 수정: 시스템바+키보드 여백, 느낀 점 입력칸~제출 버튼이 보이게 스크롤
        InsetsHelper.applyAndRevealFocused(
                findViewById(R.id.reconcileRoot),
                findViewById(R.id.reconcileScroll),
                findViewById(R.id.btnSubmit),
                findViewById(R.id.editLesson));

        postId = getIntent().getStringExtra(EXTRA_POST_ID);

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (postId == null || user == null) {
            finish();
            return;
        }

        uid = user.getUid();

        postRef = db.collection("courtPosts")
                .document(postId);

        textTitle = findViewById(R.id.textTitle);

        textSwallowedLabel =
                findViewById(R.id.textSwallowedLabel);

        textSwallowed =
                findViewById(R.id.textSwallowed);

        textNext = findViewById(R.id.textNext);
        textGuide = findViewById(R.id.textGuide);

        layoutInput = findViewById(R.id.layoutInput);
        layoutWaiting = findViewById(R.id.layoutWaiting);
        layoutDone = findViewById(R.id.layoutDone);

        editLesson = findViewById(R.id.editLesson);

        textWaitingMine =
                findViewById(R.id.textWaitingMine);

        textDoneMine = findViewById(R.id.textDoneMine);

        textDonePartner =
                findViewById(R.id.textDonePartner);

        btnSubmit = findViewById(R.id.btnSubmit);
        btnPartnerTest = findViewById(R.id.btnPartnerTest);

        findViewById(R.id.btnBack)
                .setOnClickListener(v -> finish());

        btnSubmit.setOnClickListener(v -> submit());

        // 기존 상대방 대신 작성하는 테스트 기능 제거
        if (btnPartnerTest != null) {
            btnPartnerTest.setVisibility(View.GONE);
        }
    }


    /** 채팅 화면과 통일된 화해 UI. 작성 대기·화해 완료 상태는 기존 로직이 전환한다. */
    private void createScreen() {
        final int match = ViewGroup.LayoutParams.MATCH_PARENT;
        FrameLayout screen = new FrameLayout(this);
        screen.addView(new CourtChatTheme.Starfield(this),
                new FrameLayout.LayoutParams(match, match));

        LinearLayout root = new LinearLayout(this);
        root.setId(R.id.reconcileRoot);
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
        TextView title = CourtChatTheme.text(this, "화해의 시간", 23,
                CourtChatTheme.WHITE, true);
        TextView subtitle = CourtChatTheme.text(this,
                "서로의 마음을 다시 이어갈 시간", 12.5f, CourtChatTheme.GOLD, false);
        titleGroup.addView(title);
        titleGroup.addView(subtitle);

        View divider = new View(this);
        divider.setBackground(CourtChatTheme.separator(this));
        root.addView(divider, new LinearLayout.LayoutParams(match, dp(1)));

        ScrollView scroll = new ScrollView(this);
        scroll.setId(R.id.reconcileScroll);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(match, 0, 1f));
        LinearLayout body = new LinearLayout(this);
        body.setId(R.id.reconcileContent);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(23), dp(27), dp(23), dp(52));
        scroll.addView(body, new ScrollView.LayoutParams(match, -2));

        TextView symbol = CourtChatTheme.centeredText(this, "✦", 36,
                CourtChatTheme.GOLD, false);
        symbol.setShadowLayer(dp(12), 0, 0, 0x668E78E9);
        body.addView(symbol, new LinearLayout.LayoutParams(match, dp(52)));
        TextView intro = CourtChatTheme.centeredText(this,
                "함께 다시 빛나는 우리의 은하", 20,
                CourtChatTheme.WHITE, true);
        body.addView(intro, withTop(6));
        TextView hint = CourtChatTheme.centeredText(this,
                "서로 배운 점을 나누고, 마음의 거리를 좁혀보세요.",
                13, CourtChatTheme.MUTED, false);
        hint.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams hintLp = withTop(11);
        hintLp.bottomMargin = dp(27);
        body.addView(hint, hintLp);

        LinearLayout caseCard = verticalCard();
        body.addView(caseCard, withTop(0));
        caseCard.addView(CourtChatTheme.text(this, "우리의 이야기", 13,
                CourtChatTheme.GOLD, true));
        textTitle = CourtChatTheme.text(this, "재판을 불러오는 중...", 20,
                CourtChatTheme.WHITE, true);
        textTitle.setId(R.id.textTitle);
        textTitle.setLineSpacing(dp(5), 1f);
        caseCard.addView(textTitle, withTop(12));

        LinearLayout starCard = verticalCard();
        body.addView(starCard, withTop(17));
        textSwallowedLabel = CourtChatTheme.text(this, "블랙홀이 삼킨 별", 14,
                CourtChatTheme.GOLD, true);
        textSwallowedLabel.setId(R.id.textSwallowedLabel);
        starCard.addView(textSwallowedLabel);
        textSwallowed = CourtChatTheme.text(this, "0개", 28,
                CourtChatTheme.WHITE, true);
        textSwallowed.setId(R.id.textSwallowed);
        starCard.addView(textSwallowed, withTop(9));
        textNext = CourtChatTheme.text(this,
                "화해하면 별들이 다시 돌아와요", 13,
                CourtChatTheme.MUTED, false);
        textNext.setId(R.id.textNext);
        textNext.setLineSpacing(dp(4), 1f);
        starCard.addView(textNext, withTop(10));

        textGuide = CourtChatTheme.centeredText(this,
                "우리 서로의 마음을 이야기해 보아요.", 13.5f,
                CourtChatTheme.MUTED, false);
        textGuide.setId(R.id.textGuide);
        textGuide.setLineSpacing(dp(4), 1f);
        body.addView(textGuide, withTop(24));

        LinearLayout inputPanel = verticalCard();
        inputPanel.setId(R.id.layoutInput);
        body.addView(inputPanel, withTop(18));
        inputPanel.addView(CourtChatTheme.text(this, "내가 배운 점", 16,
                CourtChatTheme.GOLD, true));
        TextView inputHint = CourtChatTheme.text(this,
                "상대방의 마음을 이해하며 느낀 점을 적어주세요.", 13,
                CourtChatTheme.MUTED, false);
        inputPanel.addView(inputHint, withTop(8));
        EditText lesson = new EditText(this);
        lesson.setId(R.id.editLesson);
        CourtChatTheme.styleInput(lesson,
                "우리의 관계를 위해 전하고 싶은 말을 적어주세요", true);
        lesson.setMinLines(5);
        LinearLayout.LayoutParams editLp = withTop(15);
        editLp.height = dp(160);
        inputPanel.addView(lesson, editLp);
        TextView submit = CourtChatTheme.centeredText(this,
                "✦  배운 점 제출하기", 16, CourtChatTheme.WHITE, true);
        submit.setId(R.id.btnSubmit);
        submit.setClickable(true);
        submit.setBackground(CourtChatTheme.primaryButton(this));
        LinearLayout.LayoutParams submitLp = withTop(17);
        submitLp.height = dp(55);
        inputPanel.addView(submit, submitLp);

        LinearLayout waiting = verticalCard();
        waiting.setId(R.id.layoutWaiting);
        body.addView(waiting, withTop(18));
        waiting.addView(CourtChatTheme.text(this,
                "상대방의 답변을 기다리고 있어요", 16,
                CourtChatTheme.GOLD, true));
        TextView waitHint = CourtChatTheme.text(this,
                "내가 남긴 글은 저장되었어요. 두 사람이 모두 작성하면 화해가 완료돼요.",
                13, CourtChatTheme.MUTED, false);
        waitHint.setLineSpacing(dp(4), 1f);
        waiting.addView(waitHint, withTop(10));
        textWaitingMine = CourtChatTheme.text(this, "", 15,
                CourtChatTheme.WHITE, false);
        textWaitingMine.setId(R.id.textWaitingMine);
        textWaitingMine.setLineSpacing(dp(5), 1f);
        waiting.addView(textWaitingMine, withTop(17));

        LinearLayout done = verticalCard();
        done.setId(R.id.layoutDone);
        body.addView(done, withTop(18));
        TextView doneTitle = CourtChatTheme.centeredText(this,
                "✦  화해가 완료되었어요", 17,
                CourtChatTheme.GOLD, true);
        done.addView(doneTitle);
        done.addView(CourtChatTheme.text(this,
                "내가 배운 점", 14, CourtChatTheme.SKY, true), withTop(22));
        textDoneMine = CourtChatTheme.text(this, "", 15,
                CourtChatTheme.WHITE, false);
        textDoneMine.setId(R.id.textDoneMine);
        textDoneMine.setLineSpacing(dp(5), 1f);
        done.addView(textDoneMine, withTop(10));
        View line = new View(this);
        line.setBackground(CourtChatTheme.separator(this));
        LinearLayout.LayoutParams lineLp = withTop(20);
        lineLp.height = dp(1);
        done.addView(line, lineLp);
        done.addView(CourtChatTheme.text(this,
                "상대방이 배운 점", 14, CourtChatTheme.PINK, true), withTop(20));
        textDonePartner = CourtChatTheme.text(this, "", 15,
                CourtChatTheme.WHITE, false);
        textDonePartner.setId(R.id.textDonePartner);
        textDonePartner.setLineSpacing(dp(5), 1f);
        done.addView(textDonePartner, withTop(10));

        // 실시간 데이터가 반영된 뒤 현재 상태에 맞는 영역만 보여준다.
        inputPanel.setVisibility(View.GONE);
        waiting.setVisibility(View.GONE);
        done.setVisibility(View.GONE);

        setContentView(screen);
        // 데이터를 기다리는 동안에도 머리글부터 순서대로 부드럽게 표시.
        CourtChatTheme.enterSequential(root, back, title, subtitle, divider,
                symbol, intro, hint, caseCard, starCard, textGuide);
    }

    private LinearLayout verticalCard() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(19), dp(20), dp(20));
        panel.setBackground(CourtChatTheme.panel(this, false));
        return panel;
    }

    private LinearLayout.LayoutParams withTop(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(topDp);
        return lp;
    }

    private int dp(float value) {
        return CourtChatTheme.dp(this, value);
    }

    // ==========================================
    // Firebase 실시간 조회
    // ==========================================

    @Override
    protected void onStart() {
        super.onStart();

        if (postRef == null || uid == null) {
            return;
        }

        startWatching();
    }

    private void startWatching() {

        stopWatching();

        // 1. 재판 상태 감시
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
                                "재판을 찾을 수 없습니다."
                        );
                        finish();
                        return;
                    }

                    currentPost = readPost(snapshot);
                    loadAvailableStars(snapshot.getString("galaxyId"));

                    if (!receivedFirstPost) {
                        wasResolved = currentPost.isResolved();
                        receivedFirstPost = true;
                    }

                    render();
                }
        );

        // 2. 커플 두 사람의 배운 점 실시간 감시
        lessonsListener = postRef.collection("lessons")
                .addSnapshotListener((snapshot, error) -> {

                    if (error != null) {
                        CourtNotice.show(
                                this,
                                "화해 내용 조회 실패: "
                                        + error.getMessage()
                        );
                        return;
                    }

                    if (snapshot == null) {
                        return;
                    }

                    lessonMap.clear();

                    for (DocumentSnapshot doc :
                            snapshot.getDocuments()) {

                        String lesson =
                                doc.getString("lesson");

                        if (lesson != null) {
                            lessonMap.put(doc.getId(), lesson);
                        }
                    }

                    if (lessonMap.containsKey(uid)) {
                        submittedLocally = false;
                    }

                    render();
                    tryResolveIfBothWrote();
                });
    }

    private void stopWatching() {

        if (postListener != null) {
            postListener.remove();
            postListener = null;
        }

        if (lessonsListener != null) {
            lessonsListener.remove();
            lessonsListener = null;
        }
    }

    // ==========================================
    // Firestore 문서 변환
    // ==========================================

    private CourtPost readPost(DocumentSnapshot doc) {

        CourtPost post = new CourtPost();

        post.id = doc.getId();
        post.title = doc.getString("title");
        post.situation = doc.getString("situation");

        post.createdAt = timeOf(doc, "createdAt");
        post.resolvedAt = timeOf(doc, "resolvedAt");

        partnerUid = null;

        Object memberData = doc.get("memberUids");

        if (memberData instanceof List) {

            List<?> members = (List<?>) memberData;

            if (!members.contains(uid)) {
                CourtNotice.show(
                        this,
                        "해당 재판의 구성원이 아닙니다."
                );
                finish();
                return post;
            }

            for (Object member : members) {

                if (member instanceof String
                        && !uid.equals(member)) {

                    partnerUid = (String) member;
                    break;
                }
            }
        }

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
    // 배운 점 제출
    // ==========================================

    private void submit() {

        if (saving
                || submittedLocally
                || currentPost == null
                || currentPost.isResolved()) {
            return;
        }

        if (lessonMap.containsKey(uid)) {
            return;
        }

        String lesson =
                editLesson.getText().toString().trim();

        if (lesson.isEmpty()) {

            CourtNotice.show(
                    this,
                    getString(
                            R.string.court_reconcile_lesson_empty
                    )
            );

            return;
        }

        if (lesson.length() > 2000) {

            CourtNotice.show(
                    this,
                    "배운 점은 2000자 이하로 입력해주세요."
            );

            return;
        }

        setSaving(true);

        // CourtRepository가 Firestore에 실제 저장
        CourtRepository.submitMyLesson(postId, lesson)
                .addOnSuccessListener(this, unused -> {

                    setSaving(false);
                    submittedLocally = true;

                    render();
                })

                .addOnFailureListener(this, error -> {

                    setSaving(false);

                    CourtNotice.show(
                            this,
                            "저장 실패: " + error.getMessage()
                    );

                    render();
                });
    }

    private void setSaving(boolean value) {

        saving = value;

        if (btnSubmit != null) {
            btnSubmit.setEnabled(!value);
        }

        if (editLesson != null) {
            editLesson.setEnabled(!value);
        }
    }

    // ==========================================
    // 두 사람 모두 제출했는지 확인
    // ==========================================

    private void tryResolveIfBothWrote() {

        if (resolving
                || postRef == null
                || currentPost == null
                || currentPost.isResolved()
                || partnerUid == null) {
            return;
        }

        // 두 사람의 배운 점이 모두 있어야 함
        if (!lessonMap.containsKey(uid)
                || !lessonMap.containsKey(partnerUid)) {
            return;
        }

        resolving = true;

        // Firestore 트랜잭션으로 최종 확인
        db.runTransaction(transaction -> {

            DocumentSnapshot post =
                    transaction.get(postRef);

            if (!post.exists()
                    || post.getTimestamp("resolvedAt") != null) {
                return null;
            }

            Object memberData = post.get("memberUids");

            if (!(memberData instanceof List)) {
                return null;
            }

            List<?> members = (List<?>) memberData;

            if (members.size() != 2
                    || !members.contains(uid)) {
                return null;
            }

            Object first = members.get(0);
            Object second = members.get(1);

            if (!(first instanceof String)
                    || !(second instanceof String)) {
                return null;
            }

            DocumentReference lessonA =
                    postRef.collection("lessons")
                            .document((String) first);

            DocumentReference lessonB =
                    postRef.collection("lessons")
                            .document((String) second);

            // 모든 읽기 완료 후 쓰기
            DocumentSnapshot docA =
                    transaction.get(lessonA);

            DocumentSnapshot docB =
                    transaction.get(lessonB);

            if (docA.exists() && docB.exists()) {

                transaction.update(
                        postRef,
                        "resolvedAt",
                        FieldValue.serverTimestamp()
                );
            }

            return null;


        }).addOnCompleteListener(this, task -> {

            resolving = false;

            if (!task.isSuccessful()) {

                // 다른 기기에서 이미 화해 완료했을 수도 있으므로
                // 서버의 최종 상태를 확인한 뒤 오류 표시
                postRef.get(
                        com.google.firebase.firestore.Source.SERVER
                ).addOnSuccessListener(this, latest -> {

                    if (latest.exists()
                            && latest.getTimestamp("resolvedAt") == null) {

                        CourtNotice.show(
                                this,
                                "화해 완료 상태를 저장하지 못했습니다."
                        );
                    }
                }).addOnFailureListener(this, error -> {

                    android.util.Log.w(
                            "CourtReconcile",
                            "화해 상태 확인 실패",
                            error
                    );
                });
            }
        });

    }

    // ==========================================
    // 화해 화면 갱신
    // ==========================================

    private void render() {

        if (currentPost == null || textTitle == null) {
            return;
        }

        CourtPost post = currentPost;

        String myLesson = lessonMap.get(uid);

        String partnerLesson =
                partnerUid == null
                        ? null
                        : lessonMap.get(partnerUid);

        post.myLesson = myLesson;
        post.partnerLesson = partnerLesson;

        boolean resolved = post.isResolved();
        boolean iWrote =
                myLesson != null || submittedLocally;

        textTitle.setText("[" + post.title + "]");

        // 화면을 보는 중 화해가 완료되면 표시
        if (resolved && !wasResolved) {

            wasResolved = true;

            CourtNotice.show(
                    this,
                    "삼켜졌던 별 "
                            + post.returnedStars(availableStars)
                            + "개가 돌아왔어요 ✨"
            );
        }

        if (resolved) {

            // 화해 완료 상태
            textSwallowedLabel.setText(
                    R.string.court_reconcile_returned
            );

            textSwallowed.setText(
                    post.returnedStars(availableStars)
                            + "개"
            );

            textNext.setText(
                    R.string.court_reconcile_done_next
            );

            textGuide.setText(
                    R.string.court_reconcile_guide_done
            );

            textDoneMine.setText(
                    myLesson == null
                            ? "불러오는 중..."
                            : myLesson
            );

            textDonePartner.setText(
                    partnerLesson == null
                            ? "불러오는 중..."
                            : partnerLesson
            );

        } else {

            // 화해 전: 블랙홀이 별을 삼키는 중
            textSwallowedLabel.setText(
                    R.string.court_reconcile_swallowed
            );

            int swallowed =
                    post.swallowedStars(availableStars);

            textSwallowed.setText(swallowed + "개");

            if (availableStars > 0 && swallowed >= availableStars) {
                textNext.setText("현재 삼킬 수 있는 별이 없어요");
            } else {
                // 30분 단위 별 소모는 유지하되 다음 시각은 표시하지 않음.
                textNext.setText("블랙홀이 계속 별을 삼키고 있어요");
            }

            textGuide.setText(
                    iWrote
                            ? R.string.court_reconcile_guide_wait
                            : R.string.court_reconcile_guide_input
            );

            if (iWrote) {

                textWaitingMine.setText(
                        myLesson == null
                                ? "저장된 내용을 불러오는 중..."
                                : myLesson
                );
            }
        }

        boolean wasInputVisible = layoutInput.getVisibility() == View.VISIBLE;
        boolean wasWaitingVisible = layoutWaiting.getVisibility() == View.VISIBLE;
        boolean wasDoneVisible = layoutDone.getVisibility() == View.VISIBLE;
        boolean showInput = !resolved && !iWrote;
        boolean showWaiting = !resolved && iWrote;
        layoutInput.setVisibility(showInput ? View.VISIBLE : View.GONE);
        layoutWaiting.setVisibility(showWaiting ? View.VISIBLE : View.GONE);
        layoutDone.setVisibility(resolved ? View.VISIBLE : View.GONE);
        if (showInput && !wasInputVisible) reveal(layoutInput);
        if (showWaiting && !wasWaitingVisible) reveal(layoutWaiting);
        if (resolved && !wasDoneVisible) reveal(layoutDone);

        btnSubmit.setEnabled(!saving && !iWrote);

        if (btnPartnerTest != null) {
            btnPartnerTest.setVisibility(View.GONE);
        }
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

    // ==========================================
    // 생명주기
    // ==========================================

    @Override
    protected void onResume() {
        super.onResume();

        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {

        handler.removeCallbacks(ticker);

        super.onPause();
    }

    @Override
    protected void onStop() {

        stopWatching();

        super.onStop();
    }


    private void loadAvailableStars(String galaxyId) {

        if (galaxyId == null
                || galaxyId.equals(starsGalaxyId)) {
            return;
        }

        starsGalaxyId = galaxyId;

        db.collection("galaxies")
                .document(galaxyId)
                .get()
                .addOnSuccessListener(this, galaxy -> {

                    if (!galaxy.exists()) {
                        return;
                    }

                    String datingStartDate =
                            galaxy.getString("datingStartDate");

                    if (datingStartDate == null) {
                        return;
                    }

                    try {

                        // 날짜 계산은 common/GalaxyDates (GalaxyActivity와 같은 계산)
                        LocalDate start =
                                GalaxyDates.parseDate(datingStartDate);

                        if (start == null) {
                            // 형식이 틀리거나 없는 날짜 → 아래 catch에서 기존과 같은 안내 문구
                            throw new IllegalArgumentException(datingStartDate);
                        }

                        availableStars = GalaxyDates.elapsedDays(
                                start, GalaxyDates.today());

                        render();

                    } catch (Exception e) {

                        CourtNotice.show(
                                this,
                                "연애 시작일을 확인할 수 없습니다."
                        );
                    }
                })
                .addOnFailureListener(this, e -> {

                    CourtNotice.show(
                            this,
                            "은하계 정보 조회 실패: "
                                    + e.getMessage()
                    );
                });
    }

}
