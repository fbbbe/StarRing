package com.example.starring.chat;

import android.content.Context;
import android.content.res.Resources;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.starring.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 내 말풍선은 오른쪽(보라 그라데이션), 상대는 왼쪽(반투명 유리).
 * - 날짜가 바뀌는 첫 메시지 위에 날짜 구분선
 * - 같은 사람이 같은 분에 연달아 보낸 메시지는 묶어서 간격을 좁히고, 시간은 묶음 마지막에만
 * - 내 메시지 중 상대가 아직 안 읽은 것 옆에 "1"
 */
final class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.Holder> {

    interface Listener {
        void onImageClick(ChatMessage message);

        void onFailedClick(ChatMessage message);
    }

    private final String myUid;
    private final Listener listener;
    private final List<ChatMessage> items = new ArrayList<>();
    @Nullable
    private Date partnerLastReadAt;
    // 표시용 (기기 시간대). 계산 기준값이 아님
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("a h:mm", Locale.KOREAN);
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy년 M월 d일 E요일", Locale.KOREAN);

    ChatAdapter(String myUid, Listener listener) {
        this.myUid = myUid;
        this.listener = listener;
    }

    void submit(List<ChatMessage> messages) {
        items.clear();
        items.addAll(messages);
        notifyDataSetChanged();
    }

    void setPartnerLastReadAt(@Nullable Date readAt) {
        partnerLastReadAt = readAt;
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat_message, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Context context = h.itemView.getContext();
        ChatMessage m = items.get(position);
        ChatMessage prev = position > 0 ? items.get(position - 1) : null;
        ChatMessage next = position + 1 < items.size() ? items.get(position + 1) : null;
        boolean mine = myUid.equals(m.senderUid);

        // 날짜 구분: 첫 메시지이거나 앞 메시지와 날짜가 다를 때
        boolean showDate = m.time != null && (prev == null || prev.time == null || !sameDay(prev.time, m.time));
        h.date.setVisibility(showDate ? View.VISIBLE : View.GONE);
        if (showDate) {
            h.date.setText(dateFormat.format(m.time));
        }

        // 묶음: 앞과 같은 묶음이면 위 간격을 좁히고, 뒤와 같은 묶음이면 시간을 숨긴다
        boolean groupedWithPrev = !showDate && prev != null
                && ChatPolicy.sameGroup(prev.senderUid, prev.time, m.senderUid, m.time);
        boolean groupedWithNext = next != null
                && ChatPolicy.sameGroup(m.senderUid, m.time, next.senderUid, next.time)
                && sameDay(m.time, next.time);
        h.itemView.setPadding(h.itemView.getPaddingLeft(), dp(context, groupedWithPrev ? 1 : 7),
                h.itemView.getPaddingRight(), h.itemView.getPaddingBottom());
        boolean lastOfGroup = !groupedWithNext;

        // 말풍선 / 사진
        int bubbleBg = mine
                ? (lastOfGroup ? R.drawable.bg_chat_mine : R.drawable.bg_chat_mine_grouped)
                : (lastOfGroup ? R.drawable.bg_chat_partner : R.drawable.bg_chat_partner_grouped);
        if (m.isImage()) {
            h.bubble.setVisibility(View.GONE);
            h.imageBox.setVisibility(View.VISIBLE);
            h.image.setClipToOutline(true);
            Object source = m.imageUrl != null ? ChatPolicy.thumbnailUrl(m.imageUrl) : m.localImage;
            Glide.with(h.image)
                    .load(source)
                    .error(m.imageUrl != null ? Glide.with(h.image).load(m.imageUrl) : null)
                    .centerCrop()
                    .into(h.image);
            h.image.setOnClickListener(m.imageUrl != null && m.state != ChatMessage.State.FAILED
                    ? v -> listener.onImageClick(m) : null);
            h.imageProgress.setVisibility(m.state == ChatMessage.State.SENDING ? View.VISIBLE : View.GONE);
            h.image.setAlpha(m.state == ChatMessage.State.SENT ? 1f : 0.6f);
        } else {
            Glide.with(h.image).clear(h.image);
            h.imageBox.setVisibility(View.GONE);
            h.bubble.setVisibility(View.VISIBLE);
            h.bubble.setText(m.text);
            h.bubble.setBackgroundResource(bubbleBg);
            h.bubble.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
            h.bubble.setAlpha(m.state == ChatMessage.State.SENT ? 1f : 0.65f);
        }

        // 옆 정보: 내 메시지 [실패!][1 / 시간] 말풍선, 상대 말풍선 [시간]
        h.row.setGravity(Gravity.BOTTOM | (mine ? Gravity.END : Gravity.START));
        h.metaMine.setVisibility(mine ? View.VISIBLE : View.GONE);
        h.timePartner.setVisibility(mine ? View.GONE : View.VISIBLE);
        String time = m.time == null ? "" : timeFormat.format(m.time);
        if (mine) {
            h.failed.setVisibility(m.state == ChatMessage.State.FAILED ? View.VISIBLE : View.GONE);
            h.failed.setOnClickListener(m.state == ChatMessage.State.FAILED
                    ? v -> listener.onFailedClick(m) : null);
            h.bubble.setOnClickListener(m.state == ChatMessage.State.FAILED
                    ? v -> listener.onFailedClick(m) : null);
            if (m.state == ChatMessage.State.FAILED) {
                h.image.setOnClickListener(v -> listener.onFailedClick(m));
            }
            boolean unread = m.state == ChatMessage.State.SENT
                    && !ChatPolicy.isReadBy(m.confirmedTime, partnerLastReadAt);
            h.unread.setVisibility(unread ? View.VISIBLE : View.GONE);
            if (m.state == ChatMessage.State.SENDING) {
                h.timeMine.setVisibility(View.VISIBLE);
                h.timeMine.setText(R.string.chat_sending);
                h.timeMine.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            } else if (m.state == ChatMessage.State.FAILED) {
                h.timeMine.setVisibility(View.VISIBLE);
                h.timeMine.setText(R.string.chat_failed);
                h.timeMine.setTextColor(ContextCompat.getColor(context, R.color.error_soft));
            } else {
                h.timeMine.setVisibility(lastOfGroup ? View.VISIBLE : View.GONE);
                h.timeMine.setText(time);
                h.timeMine.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            }
        } else {
            h.bubble.setOnClickListener(null);
            h.timePartner.setVisibility(lastOfGroup ? View.VISIBLE : View.INVISIBLE);
            h.timePartner.setText(time);
        }
    }

    private static int dp(Context context, int value) {
        Resources r = context.getResources();
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, r.getDisplayMetrics()));
    }

    private static boolean sameDay(@Nullable Date a, @Nullable Date b) {
        if (a == null || b == null) {
            return false;
        }
        Calendar ca = Calendar.getInstance();
        Calendar cb = Calendar.getInstance();
        ca.setTime(a);
        cb.setTime(b);
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR)
                && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView date;
        final LinearLayout row;
        final LinearLayout metaMine;
        final TextView failed;
        final TextView unread;
        final TextView timeMine;
        final TextView bubble;
        final FrameLayout imageBox;
        final ImageView image;
        final ProgressBar imageProgress;
        final TextView timePartner;

        Holder(@NonNull View v) {
            super(v);
            date = v.findViewById(R.id.textDate);
            row = v.findViewById(R.id.row);
            metaMine = v.findViewById(R.id.metaMine);
            failed = v.findViewById(R.id.textFailed);
            unread = v.findViewById(R.id.textUnread);
            timeMine = v.findViewById(R.id.textTimeMine);
            bubble = v.findViewById(R.id.textBubble);
            imageBox = v.findViewById(R.id.imageBox);
            image = v.findViewById(R.id.imageBubble);
            imageProgress = v.findViewById(R.id.imageProgress);
            timePartner = v.findViewById(R.id.textTimePartner);
        }
    }
}
