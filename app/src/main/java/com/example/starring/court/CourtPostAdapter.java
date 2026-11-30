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

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_court_post, parent, false);
        return new Holder(view);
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
        // 기존 XML의 남은 시간 텍스트는 완전히 숨긴다.
        if (holder.remaining != null) holder.remaining.setVisibility(View.GONE);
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

    // 화해 완료된 재판만 어둡게 표시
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
        final Drawable defaultForeground;

        Holder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.textPostTitle);
            bar = itemView.findViewById(R.id.barVotes);
            percentA = itemView.findViewById(R.id.textPercentA);
            percentB = itemView.findViewById(R.id.textPercentB);
            remaining = itemView.findViewById(R.id.textRemaining);
            status = itemView.findViewById(R.id.textStatus);
            defaultForeground = itemView.getForeground();
        }
    }
}
