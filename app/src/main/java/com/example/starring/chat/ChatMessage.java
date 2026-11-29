package com.example.starring.chat;

import android.net.Uri;

import androidx.annotation.Nullable;

import com.example.starring.data.FirestoreSchema;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.Date;

/** 화면에 그릴 채팅 메시지 한 개 (서버 메시지 또는 아직 못 보낸 내 메시지) */
final class ChatMessage {

    enum State { SENT, SENDING, FAILED }

    final String id;
    final String senderUid;
    final String text;
    /** 사진 메시지 주소 (서버). 없으면 null */
    @Nullable
    final String imageUrl;
    /** 업로드 전/실패한 내 사진 (기기 안 사진). 없으면 null */
    @Nullable
    final Uri localImage;
    /** 표시용 시각. 보낸 직후(serverTimestamp 미확정)에는 추정값 */
    @Nullable
    final Date time;
    /** 서버가 확정한 시각 (읽음 판단용). 미확정이면 null */
    @Nullable
    final Date confirmedTime;
    final State state;

    ChatMessage(String id, String senderUid, String text, @Nullable String imageUrl,
                @Nullable Uri localImage, @Nullable Date time, @Nullable Date confirmedTime, State state) {
        this.id = id;
        this.senderUid = senderUid;
        this.text = text;
        this.imageUrl = imageUrl;
        this.localImage = localImage;
        this.time = time;
        this.confirmedTime = confirmedTime;
        this.state = state;
    }

    boolean isImage() {
        return imageUrl != null || localImage != null;
    }

    static ChatMessage from(DocumentSnapshot doc) {
        // serverTimestamp는 쓰기 직후 로컬 스냅샷에서 null → 표시용으로만 추정값(ESTIMATE) 사용
        Timestamp confirmed = doc.getTimestamp(FirestoreSchema.MESSAGE_CREATED_AT);
        Timestamp estimate = doc.getTimestamp(FirestoreSchema.MESSAGE_CREATED_AT,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
        String text = doc.getString(FirestoreSchema.MESSAGE_TEXT);
        boolean pending = confirmed == null || doc.getMetadata().hasPendingWrites();
        return new ChatMessage(
                doc.getId(),
                doc.getString(FirestoreSchema.MESSAGE_SENDER_UID),
                text == null ? "" : text,
                doc.getString(FirestoreSchema.MESSAGE_IMAGE_URL),
                null,
                estimate == null ? null : estimate.toDate(),
                confirmed == null ? null : confirmed.toDate(),
                pending ? State.SENDING : State.SENT);
    }
}
