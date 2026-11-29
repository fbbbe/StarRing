package com.example.starring.chat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.starring.data.FirestoreSchema;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * 채팅 경로와 읽음 처리.
 * - 메시지: galaxies/{galaxyId}/messages/{messageId}
 * - 읽음: galaxies/{galaxyId}/chatReads/{uid} { lastReadAt: serverTimestamp }
 * 안 읽은 수 = 내 lastReadAt 이후에 상대가 보낸 메시지 수 (최대 UNREAD_LIMIT까지만 셈).
 */
public final class ChatRepository {

    /** 이 이상은 "99+"처럼 표시하면 되므로 더 세지 않음 (읽기 비용 제한) */
    public static final int UNREAD_LIMIT = 100;

    private final FirebaseFirestore db;

    public ChatRepository() {
        this(FirebaseFirestore.getInstance());
    }

    public ChatRepository(FirebaseFirestore db) {
        this.db = db;
    }

    public CollectionReference messages(String galaxyId) {
        return db.collection(FirestoreSchema.GALAXIES).document(galaxyId)
                .collection(FirestoreSchema.MESSAGES);
    }

    public DocumentReference readDoc(String galaxyId, String uid) {
        return db.collection(FirestoreSchema.GALAXIES).document(galaxyId)
                .collection(FirestoreSchema.CHAT_READS).document(uid);
    }

    /** 지금까지 온 메시지를 읽음으로 기록 (서버 시각) */
    public Task<Void> markRead(String galaxyId, String myUid) {
        return readDoc(galaxyId, myUid).set(Collections.singletonMap(
                FirestoreSchema.CHAT_READ_LAST_READ_AT, FieldValue.serverTimestamp()));
    }

    /** 안 읽은 메시지 수 (한 번 읽기) */
    public Task<Integer> getUnreadCount(String galaxyId, String myUid) {
        return readDoc(galaxyId, myUid).get().continueWithTask(readTask -> {
            Timestamp lastReadAt = readTask.getResult()
                    .getTimestamp(FirestoreSchema.CHAT_READ_LAST_READ_AT);
            return unreadQuery(galaxyId, lastReadAt).get()
                    .continueWith(t -> countUnread(t.getResult(), myUid));
        });
    }

    /**
     * 안 읽은 메시지 수 실시간 구독 (메뉴 배지용).
     * 내 읽음 문서가 바뀌면 메시지 구독을 새 기준 시각으로 다시 붙인다.
     * 돌려받은 ListenerRegistration.remove()로 둘 다 해제.
     */
    public ListenerRegistration listenUnreadCount(String galaxyId, String myUid,
                                                  Consumer<Integer> onCount) {
        final ListenerRegistration[] messagesListener = new ListenerRegistration[1];
        ListenerRegistration readListener = readDoc(galaxyId, myUid).addSnapshotListener((doc, e) -> {
            if (e != null) {
                return;
            }
            Timestamp lastReadAt = doc == null ? null
                    : doc.getTimestamp(FirestoreSchema.CHAT_READ_LAST_READ_AT);
            // 방금 쓴 serverTimestamp는 로컬에서 null → 확정될 때까지 기존 구독 유지
            if (doc != null && doc.exists() && lastReadAt == null) {
                return;
            }
            if (messagesListener[0] != null) {
                messagesListener[0].remove();
            }
            messagesListener[0] = unreadQuery(galaxyId, lastReadAt).addSnapshotListener((snap, err) -> {
                if (err == null && snap != null) {
                    onCount.accept(countUnread(snap, myUid));
                }
            });
        });
        return () -> {
            readListener.remove();
            if (messagesListener[0] != null) {
                messagesListener[0].remove();
            }
        };
    }

    private Query unreadQuery(String galaxyId, @Nullable Timestamp lastReadAt) {
        Query q = messages(galaxyId);
        if (lastReadAt != null) {
            q = q.whereGreaterThan(FirestoreSchema.MESSAGE_CREATED_AT, lastReadAt);
        }
        return q.orderBy(FirestoreSchema.MESSAGE_CREATED_AT, Query.Direction.DESCENDING)
                .limit(UNREAD_LIMIT);
    }

    private static int countUnread(@NonNull QuerySnapshot snap, String myUid) {
        List<DocumentSnapshot> docs = snap.getDocuments();
        int count = 0;
        for (DocumentSnapshot d : docs) {
            if (!myUid.equals(d.getString(FirestoreSchema.MESSAGE_SENDER_UID))) {
                count++;
            }
        }
        return count;
    }
}
