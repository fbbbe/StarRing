package com.example.starring.court;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.starring.R;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

/** 재판장 메인의 갈등 목록 카드 어댑터 */
public class CourtPostAdapter extends RecyclerView.Adapter<CourtPostAdapter.Holder> {

    public interface OnPostClickListener {
        void onPostClick(CourtPost post);
    }

    private static final String PAYLOAD_TICK = "tick";
    private static final int COLOR_URGENT = 0xFFFF6B6B;
    private static final int COLOR_EXPIRED = 0xFF8E8AA8;
    /** [sh] 카드 퍼센트 숫자 크기 (sp) */
    private static final int PERCENT_SP = 20;

    private final List<CourtPost> items = new ArrayList<>();
    // [sh] 막대 애니메이션: 카드마다 처음 보일 때(또는 퍼센트가 바뀔 때)만 채움
    private final Map<String, Integer> shownPercent = new HashMap<>();
    private final OnPostClickListener listener;

    public CourtPostAdapter(OnPostClickListener listener) {
        this.listener = listener;
    }

    public void submit(List<CourtPost> posts) {
        items.clear();
        items.addAll(posts);
        notifyDataSetChanged();
    }

    /** 1초마다 호출: 남은 시간 글자만 다시 그림 (카드 전체를 다시 만들지 않음) */
    public void tick() {
        if (!items.isEmpty()) {
            notifyItemRangeChanged(0, items.size(), PAYLOAD_TICK);
        }
    }

    /**
     * 남은 시간 표시 공용 함수 (목록 / 투표 화면이 똑같이 사용)
     * - 평소: 기본 색
     * - 마감 1시간 미만: 붉은색 + 1초마다 깜빡
     * - 마감 후: 회색 "마감됨"
     */
    public static void bindRemaining(TextView view, CourtPost post, int normalColor) {
        view.setText(post.remainingText());
        if (post.isExpired()) {
            view.setTextColor(COLOR_EXPIRED);
            view.setAlpha(1f);
        } else if (post.isUrgent()) {
            view.setTextColor(COLOR_URGENT);
            long sec = System.currentTimeMillis() / 1000L;
            view.setAlpha(sec % 2 == 0 ? 1f : 0.45f);
        } else {
            view.setTextColor(normalColor);
            view.setAlpha(1f);
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_court_post, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position, @NonNull List<Object> payloads) {
        if (!payloads.isEmpty()) {
            // 시간만 갱신 (마감되는 순간 카드도 바로 어두워지도록 같이 처리)
            CourtPost current = items.get(position);
            bindRemaining(holder.remaining, current, holder.normalColor);
            CourtUi.bindStatus(holder.status, current); // [sh] 마감 임박/마감됨 배지도 같이 갱신
            applyDim(holder, current.isExpired());
            return;
        }
        super.onBindViewHolder(holder, position, payloads);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        final CourtPost post = items.get(position);

        holder.title.setText(post.title);
        // [sh] 퍼센트 크게 + A 하늘색 / B 분홍, 막대는 채워지는 애니메이션
        int percent = post.percentA();
        Integer before = shownPercent.put(post.id, percent);
        if (before == null || before != percent) {
            CourtUi.animateBar(holder.bar, before == null ? 0 : before, percent);
        } else {
            holder.bar.setProgress(percent);
        }
        holder.percentA.setText(CourtUi.percentText(holder.percentA, true, percent, PERCENT_SP));
        holder.percentB.setText(CourtUi.percentText(holder.percentB, false, post.percentB(), PERCENT_SP));
        bindRemaining(holder.remaining, post, holder.normalColor);
        CourtUi.bindStatus(holder.status, post);
        applyDim(holder, post.isExpired());

        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onPostClick(post);
                }
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    // 마감된 글(시간이 지났거나 화해 완료): 카드 위에 반투명 검정 (투표 후 A/B 카드와 같은 느낌)
    private void applyDim(Holder holder, boolean dim) {
        if (dim) {
            GradientDrawable shade = new GradientDrawable();
            // [sh] 새 카드 모양(둥근 20dp)에 맞추고, 상태 배지가 보이도록 조금 옅게
            shade.setColor(0x80000000);
            shade.setCornerRadius(20f * holder.itemView.getResources().getDisplayMetrics().density);
            holder.itemView.setForeground(shade);
        } else {
            holder.itemView.setForeground(holder.defaultForeground);
        }
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView title;
        final ProgressBar bar;
        final TextView percentA;
        final TextView percentB;
        final TextView remaining;
        final TextView status;
        final int normalColor;
        final Drawable defaultForeground;

        Holder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.textPostTitle);
            bar = itemView.findViewById(R.id.barVotes);
            percentA = itemView.findViewById(R.id.textPercentA);
            percentB = itemView.findViewById(R.id.textPercentB);
            remaining = itemView.findViewById(R.id.textRemaining);
            status = itemView.findViewById(R.id.textStatus);
            normalColor = remaining.getCurrentTextColor();
            defaultForeground = itemView.getForeground();
        }
    }
}
