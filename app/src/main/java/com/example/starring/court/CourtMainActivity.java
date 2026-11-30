
package com.example.starring.court;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.view.ViewGroup;

import com.example.starring.common.InsetsHelper;
import android.widget.TextView;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.starring.R;

import java.util.List;
import java.util.ArrayList;

public class CourtMainActivity extends AppCompatActivity {

    private CourtPostAdapter adapter;

    private TextView tabOngoing;
    private TextView tabFinished;
    private TextView textEmpty;
    private View emptyState; // [sh] 빈 상태 묶음 (아이콘 + 안내)
    private TextView textNotice;

    private boolean showingOngoing = true;

    // Firestore 데이터가 변경되면 목록 다시 표시
    private final Runnable repositoryObserver =
            new Runnable() {
                @Override
                public void run() {
                    refresh();
                }
            };

    // 재판 작성 화면에서 돌아왔을 때 처리
    private final ActivityResultLauncher<Intent> writeLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    (ActivityResult result) -> {

                        if (result.getResultCode() == RESULT_OK) {

                            showNotice(
                                    getString(R.string.court_created)
                            );

                            refresh();
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CourtChatTheme.configureBars(this);
        createScreen();

        tabOngoing = findViewById(R.id.tabLatest);
        tabFinished = findViewById(R.id.tabDeadline);
        textEmpty = findViewById(R.id.textEmpty);
        emptyState = findViewById(R.id.emptyState);
        textNotice = findViewById(R.id.textNotice);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnMyBlackholes).setOnClickListener(v -> {
            Intent intent = new Intent(CourtMainActivity.this, CourtMyBlackholesActivity.class);
            startActivity(intent);
        });
        tabOngoing.setOnClickListener(v -> selectTab(true));
        tabFinished.setOnClickListener(v -> selectTab(false));

        // 기존 Firestore 재판 목록/투표 화면 이동 기능은 그대로 유지
        adapter = new CourtPostAdapter(new CourtPostAdapter.OnPostClickListener() {
            @Override
            public void onPostClick(CourtPost post) {
                Intent intent = new Intent(CourtMainActivity.this, CourtVoteActivity.class);
                intent.putExtra(CourtVoteActivity.EXTRA_POST_ID, post.id);
                startActivity(intent);
            }
        });
        RecyclerView list = findViewById(R.id.listPosts);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        findViewById(R.id.btnCreate).setOnClickListener(v -> {
            if (CourtRepository.hasOpenBlackhole()) {
                showNotice(getString(R.string.court_already_open));
                return;
            }
            Intent intent = new Intent(CourtMainActivity.this, CourtWriteActivity.class);
            writeLauncher.launch(intent);
        });
        selectTab(true);
    }

    /**
     * 채팅 화면과 통일된 별 배경/헤더/탭/카드 목록/생성 버튼.
     * 기존 activity_court_main.xml은 삭제할 필요가 없다.
     */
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
        header.setPadding(dp(19), dp(11), dp(19), dp(13));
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
        TextView title = CourtChatTheme.text(this, "우주 재판장", 23,
                CourtChatTheme.WHITE, true);
        TextView subtitle = CourtChatTheme.text(this, "별빛 아래, 서로의 이야기를", 12.5f,
                CourtChatTheme.GOLD, false);
        titleGroup.addView(title);
        titleGroup.addView(subtitle);

        TextView mine = CourtChatTheme.centeredText(this, "내 블랙홀", 12.5f,
                CourtChatTheme.WHITE, true);
        mine.setId(R.id.btnMyBlackholes);
        mine.setClickable(true);
        mine.setBackground(CourtChatTheme.tab(this, false));
        mine.setPadding(dp(12), 0, dp(12), 0);
        header.addView(mine, new LinearLayout.LayoutParams(-2, dp(39)));

        View divider = new View(this);
        divider.setBackground(CourtChatTheme.separator(this));
        root.addView(divider, new LinearLayout.LayoutParams(match, dp(1)));

        LinearLayout intro = new LinearLayout(this);
        intro.setOrientation(LinearLayout.VERTICAL);
        intro.setPadding(dp(24), dp(24), dp(24), dp(19));
        root.addView(intro, new LinearLayout.LayoutParams(match, -2));
        TextView introTitle = CourtChatTheme.text(this, "오늘의 우주 재판", 20,
                CourtChatTheme.WHITE, true);
        TextView introHint = CourtChatTheme.text(this,
                "서로 다른 마음에 귀 기울여 주세요.", 13.5f,
                CourtChatTheme.MUTED, false);
        introHint.setPadding(0, dp(7), 0, 0);
        intro.addView(introTitle);
        intro.addView(introHint);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        tabs.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabs.setBackground(CourtChatTheme.panel(this, false));
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(match, dp(51));
        tabsLp.setMargins(dp(22), 0, dp(22), 0);
        root.addView(tabs, tabsLp);
        TextView latest = CourtChatTheme.centeredText(this, "진행 중인 재판", 13.5f,
                CourtChatTheme.WHITE, true);
        latest.setId(R.id.tabLatest);
        latest.setClickable(true);
        TextView deadline = CourtChatTheme.centeredText(this, "종료된 재판", 13.5f,
                CourtChatTheme.MUTED, true);
        deadline.setId(R.id.tabDeadline);
        deadline.setClickable(true);
        tabs.addView(latest, new LinearLayout.LayoutParams(0, match, 1f));
        tabs.addView(deadline, new LinearLayout.LayoutParams(0, match, 1f));

        FrameLayout content = new FrameLayout(this);
        content.setPadding(dp(19), dp(13), dp(19), dp(3));
        root.addView(content, new LinearLayout.LayoutParams(match, 0, 1f));
        RecyclerView list = new RecyclerView(this);
        list.setId(R.id.listPosts);
        list.setClipToPadding(false);
        list.setPadding(0, dp(3), 0, dp(8));
        list.setVerticalScrollBarEnabled(false);
        content.addView(list, new FrameLayout.LayoutParams(match, match));

        LinearLayout empty = new LinearLayout(this);
        empty.setId(R.id.emptyState);
        empty.setOrientation(LinearLayout.VERTICAL);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(22), dp(27), dp(22), dp(27));
        empty.setBackground(CourtChatTheme.panel(this, false));
        TextView emptyIcon = CourtChatTheme.centeredText(this, "✦", 39,
                CourtChatTheme.GOLD, false);
        TextView emptyTitle = CourtChatTheme.centeredText(this,
                "아직 올라온 재판이 없어요", 16, CourtChatTheme.WHITE, true);
        emptyTitle.setId(R.id.textEmpty);
        TextView emptyHint = CourtChatTheme.centeredText(this,
                "새로운 이야기가 이곳에 모일 거예요.", 12.5f, CourtChatTheme.MUTED, false);
        emptyHint.setPadding(0, dp(10), 0, 0);
        empty.addView(emptyIcon);
        empty.addView(emptyTitle);
        empty.addView(emptyHint);
        empty.setVisibility(View.GONE);
        FrameLayout.LayoutParams emptyLp = new FrameLayout.LayoutParams(match, -2, Gravity.CENTER);
        emptyLp.setMargins(dp(8), 0, dp(8), 0);
        content.addView(empty, emptyLp);

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(dp(23), dp(12), dp(23), dp(17));
        footer.setBackgroundColor(0xCC100C29);
        View footerDivider = new View(this);
        footerDivider.setBackground(CourtChatTheme.separator(this));
        root.addView(footerDivider, new LinearLayout.LayoutParams(match, dp(1)));
        root.addView(footer, new LinearLayout.LayoutParams(match, -2));
        TextView create = CourtChatTheme.centeredText(this,
                "＋  블랙홀 생성하기", 16, CourtChatTheme.WHITE, true);
        create.setId(R.id.btnCreate);
        create.setClickable(true);
        create.setBackground(CourtChatTheme.primaryButton(this));
        footer.addView(create, new LinearLayout.LayoutParams(match, dp(57)));

        TextView notice = CourtChatTheme.centeredText(this, "", 13.5f,
                CourtChatTheme.WHITE, true);
        notice.setId(R.id.textNotice);
        notice.setBackground(CourtChatTheme.panel(this, false));
        notice.setPadding(dp(20), dp(11), dp(20), dp(11));
        notice.setVisibility(View.GONE);
        FrameLayout.LayoutParams noticeLp = new FrameLayout.LayoutParams(-2, -2,
                Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        noticeLp.setMargins(dp(25), 0, dp(25), dp(94));
        screen.addView(notice, noticeLp);

        setContentView(screen);
        InsetsHelper.applySystemBarsAndIme(root);
        CourtChatTheme.enterSequential(root, back, title, subtitle,
                mine, divider, introTitle, introHint, tabs, content, footer);
    }

    private int dp(float size) {
        return CourtChatTheme.dp(this, size);
    }

    private void selectTab(boolean ongoing) {
        showingOngoing = ongoing;
        tabOngoing.setBackground(CourtChatTheme.tab(this, ongoing));
        tabFinished.setBackground(CourtChatTheme.tab(this, !ongoing));
        tabOngoing.setTextColor(ongoing ? CourtChatTheme.WHITE : CourtChatTheme.MUTED);
        tabFinished.setTextColor(ongoing ? CourtChatTheme.MUTED : CourtChatTheme.WHITE);
        refresh();
    }

    // 화해 완료 여부로만 분류하며, 각 탭은 생성일 내림차순(최신순)이다.
    private void refresh() {
        if (adapter == null || textEmpty == null) return;

        List<CourtPost> sorted = CourtRepository.getPosts(true);
        List<CourtPost> filtered = new ArrayList<>();
        for (CourtPost post : sorted) {
            if (showingOngoing != post.isResolved()) filtered.add(post);
        }
        adapter.submit(filtered);
        textEmpty.setText(showingOngoing
                ? "진행 중인 재판이 없어요" : "종료된 재판이 없어요");
        emptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Firebase 데이터 변경 감지 시작
        CourtRepository.addObserver(repositoryObserver);

        refresh();

    }

    @Override
    protected void onPause() {

        // 화면이 보이지 않으면 UI 콜백 해제
        CourtRepository.removeObserver(repositoryObserver);

        super.onPause();
    }

    private void showNotice(String message) {

        if (textNotice == null) {
            return;
        }

        textNotice.animate().cancel();
        textNotice.animate().setStartDelay(0);

        textNotice.setText(message);
        textNotice.setVisibility(View.VISIBLE);
        textNotice.setAlpha(0f);

        textNotice.animate()
                .alpha(1f)
                .setDuration(250)
                .withEndAction(() -> {

                    textNotice.animate()
                            .alpha(0f)
                            .setStartDelay(1600)
                            .setDuration(400)
                            .withEndAction(() -> {

                                textNotice.setVisibility(View.GONE);
                                textNotice.animate().setStartDelay(0);
                            });
                });
    }
}
