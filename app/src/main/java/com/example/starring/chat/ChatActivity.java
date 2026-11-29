package com.example.starring.chat;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.starring.R;
import com.example.starring.common.InsetsHelper;
import com.example.starring.data.FirestoreSchema;
import com.example.starring.data.GalaxyRepository;
import com.example.starring.data.UserRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 커플 채팅 (galaxies/{galaxyId}/messages).
 *
 * - 실시간: createdAt 오름차순 마지막 50개(limitToLast)를 listener로 받는다.
 * - 위로 스크롤하면 가장 오래된 메시지 이전 50개를 한 번 읽어(get) 앞에 붙인다.
 * - 새 메시지가 오면 listener 창(50개)이 밀려 맨 앞 메시지가 REMOVED로 빠지는데,
 *   메시지는 rules상 삭제가 불가능하므로 REMOVED = 창 밀림 → 버리지 않고 이전 목록(older)으로 옮긴다.
 * - 보낸 직후 createdAt(serverTimestamp)은 null → "전송 중"으로 표시, 정렬은 SDK 추정값 사용.
 * - 읽음: 이 화면이 앞에 있는 동안 내 chatReads/{uid}.lastReadAt을 서버 시각으로 갱신,
 *   상대의 lastReadAt보다 늦은 내 메시지 옆에 "1".
 * - 보내기 전 인터넷이 없거나 업로드/서버 저장이 실패하면 "전송 실패" → 눌러서 다시 보내기/삭제.
 *   (못 보낸 메시지는 이 화면에만 보관. 화면을 닫으면 사라짐)
 * - 블랙홀 잠금 대상 아님 (화해를 위한 대화는 허용).
 */
public class ChatActivity extends AppCompatActivity {

    private static final String TAG = "ChatActivity";
    private static final int PAGE_SIZE = 50;
    /** 메시지를 연달아 받을 때 읽음 기록을 너무 자주 쓰지 않도록 */
    private static final long MARK_READ_DELAY_MS = 1000;

    private final UserRepository userRepository = new UserRepository();
    private final GalaxyRepository galaxyRepository = new GalaxyRepository();
    private final ChatRepository chatRepository = new ChatRepository();
    private final ExecutorService uploadExecutor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private String myUid;
    private String galaxyId;
    private CollectionReference messagesRef;
    private ListenerRegistration liveListener;
    private ListenerRegistration partnerReadListener;

    /** 실시간 창보다 오래된 메시지 (오래된 순) */
    private final List<DocumentSnapshot> older = new ArrayList<>();
    /** 실시간 창 (오래된 순, 최대 50개) */
    private List<DocumentSnapshot> live = new ArrayList<>();
    /** 아직 서버에 넘기지 못했거나 실패한 내 메시지 (id = 미리 만든 문서 id) */
    private final Map<String, Outgoing> outbox = new LinkedHashMap<>();
    private boolean loadingOlder = false;
    private boolean noMoreOlder = false;
    private boolean firstSnapshot = true;
    private boolean resumed = false;
    private final Runnable markReadTask = this::markReadNow;

    private RecyclerView list;
    private LinearLayoutManager layoutManager;
    private ChatAdapter adapter;
    private EditText editMessage;
    private ImageButton btnSend;
    private ImageButton btnPhoto;
    private TextView textCount;
    private TextView textEmpty;
    private TextView textTitle;
    private TextView textSubtitle;
    private ProgressBar progress;
    private ProgressBar progressOlder;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    sendImage(uri);
                }
            });

    /** 못 보낸(또는 보내는 중인) 내 메시지 */
    private static final class Outgoing {
        final String id;
        final String text;
        final Uri localImage;
        final Date localTime = new Date();
        String uploadedUrl;
        ChatMessage.State state = ChatMessage.State.SENDING;

        Outgoing(String id, String text, Uri localImage) {
            this.id = id;
            this.text = text;
            this.localImage = localImage;
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_chat);
        InsetsHelper.applySystemBarsAndIme(findViewById(R.id.content));

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        myUid = user.getUid();

        list = findViewById(R.id.listMessages);
        editMessage = findViewById(R.id.editMessage);
        btnSend = findViewById(R.id.btnSend);
        btnPhoto = findViewById(R.id.btnPhoto);
        textCount = findViewById(R.id.textCount);
        textEmpty = findViewById(R.id.textEmpty);
        textTitle = findViewById(R.id.textTitle);
        textSubtitle = findViewById(R.id.textSubtitle);
        progress = findViewById(R.id.progress);
        progressOlder = findViewById(R.id.progressOlder);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        adapter = new ChatAdapter(myUid, new ChatAdapter.Listener() {
            @Override
            public void onImageClick(ChatMessage message) {
                showPhoto(message.imageUrl);
            }

            @Override
            public void onFailedClick(ChatMessage message) {
                showFailedOptions(message.id);
            }
        });
        layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        list.setLayoutManager(layoutManager);
        list.setAdapter(adapter);
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView rv, int dx, int dy) {
                // 맨 위 근처까지 올리면 이전 메시지 불러오기
                if (dy < 0 && layoutManager.findFirstVisibleItemPosition() <= 2) {
                    loadOlder();
                }
            }
        });

        editMessage.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateInputState();
            }
        });
        btnSend.setOnClickListener(v -> send());
        btnPhoto.setOnClickListener(v -> photoPicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));

        loadGalaxy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        scheduleMarkRead(0);
    }

    @Override
    protected void onPause() {
        resumed = false;
        handler.removeCallbacks(markReadTask);
        super.onPause();
    }

    // ------------------------------------
    // 내 은하계 찾기 → 제목 + 실시간 구독
    // ------------------------------------

    private void loadGalaxy() {
        userRepository.getUser(myUid)
                .addOnSuccessListener(this, userDoc -> {
                    String id = userDoc.getString(FirestoreSchema.USER_GALAXY_ID);
                    if (id == null) {
                        fail(R.string.chat_no_galaxy);
                        return;
                    }
                    galaxyId = id;
                    messagesRef = chatRepository.messages(galaxyId);
                    updateInputState();
                    loadTitle();
                    startLive();
                    scheduleMarkRead(0);
                })
                .addOnFailureListener(this, e -> fail(R.string.chat_load_failed));
    }

    /** 제목 = 상대 닉네임, 부제 = 은하계 이름. 상대 읽음 기록 구독도 여기서 시작 */
    private void loadTitle() {
        galaxyRepository.getGalaxy(galaxyId).addOnSuccessListener(this, galaxy -> {
            String name = galaxy.getString(FirestoreSchema.GALAXY_NAME);
            if (name != null && !name.trim().isEmpty()) {
                textSubtitle.setText(getString(R.string.galaxy_name_format, name.trim()));
                textSubtitle.setVisibility(View.VISIBLE);
            }
            Object members = galaxy.get(FirestoreSchema.GALAXY_MEMBER_UIDS);
            if (!(members instanceof List)) {
                return;
            }
            for (Object uid : (List<?>) members) {
                if (uid instanceof String && !myUid.equals(uid)) {
                    String partnerUid = (String) uid;
                    listenPartnerRead(partnerUid);
                    userRepository.getUser(partnerUid).addOnSuccessListener(this, partner -> {
                        String nickname = partner.getString(FirestoreSchema.USER_NICKNAME);
                        if (nickname != null && !nickname.trim().isEmpty()) {
                            textTitle.setText(nickname.trim());
                        }
                    });
                }
            }
        });
    }

    private void listenPartnerRead(String partnerUid) {
        if (partnerReadListener != null) {
            partnerReadListener.remove();
        }
        partnerReadListener = chatRepository.readDoc(galaxyId, partnerUid)
                .addSnapshotListener((doc, e) -> {
                    if (e != null || doc == null) {
                        return;
                    }
                    Timestamp readAt = doc.getTimestamp(FirestoreSchema.CHAT_READ_LAST_READ_AT);
                    adapter.setPartnerLastReadAt(readAt == null ? null : readAt.toDate());
                });
    }

    private void startLive() {
        Query query = messagesRef
                .orderBy(FirestoreSchema.MESSAGE_CREATED_AT, Query.Direction.ASCENDING)
                .limitToLast(PAGE_SIZE);
        // MetadataChanges.INCLUDE: "전송 중" → 서버 저장 완료로 바뀌는 순간도 받기 위해
        // Activity 범위 listener는 onStop에서 끊기고 다시 안 붙으므로 직접 붙이고 onDestroy에서 뗀다
        liveListener = query.addSnapshotListener(MetadataChanges.INCLUDE, (snap, e) -> {
            if (e != null) {
                // 연동이 해제된 은하계 등 → rules에서 거부
                fail(R.string.chat_load_failed);
                return;
            }
            if (snap == null) {
                return;
            }

            // 창이 밀려 빠진 메시지 → older 끝(가장 최근 쪽)에 보관
            List<DocumentChange> removed = new ArrayList<>();
            boolean myNew = false;
            boolean partnerNew = false;
            for (DocumentChange change : snap.getDocumentChanges()) {
                // 서버가 거부한 내 전송(아직 pending)은 보관하지 않음
                if (change.getType() == DocumentChange.Type.REMOVED
                        && !change.getDocument().getMetadata().hasPendingWrites()) {
                    removed.add(change);
                }
                if (change.getType() == DocumentChange.Type.ADDED) {
                    if (myUid.equals(change.getDocument().getString(FirestoreSchema.MESSAGE_SENDER_UID))) {
                        myNew = true;
                    } else {
                        partnerNew = true;
                    }
                }
            }
            removed.sort((a, b) -> Integer.compare(a.getOldIndex(), b.getOldIndex()));
            for (DocumentChange change : removed) {
                older.add(change.getDocument());
            }

            boolean atBottom = !list.canScrollVertically(1);
            int before = adapter.getItemCount();
            live = new ArrayList<>(snap.getDocuments());
            if (firstSnapshot) {
                firstSnapshot = false;
                // 처음부터 50개가 안 되면 더 불러올 것도 없음
                noMoreOlder = live.size() < PAGE_SIZE;
            }
            render();
            progress.setVisibility(View.GONE);

            // 화면을 보고 있는 중에 상대 메시지가 오면 읽음 기록
            if (partnerNew) {
                scheduleMarkRead(MARK_READ_DELAY_MS);
            }
            // 맨 아래를 보고 있었거나 내가 보낸 메시지면 아래로
            if ((atBottom || myNew || before == 0) && adapter.getItemCount() > 0) {
                list.scrollToPosition(adapter.getItemCount() - 1);
            }
        });
    }

    // ------------------------------------
    // 읽음 기록
    // ------------------------------------

    private void scheduleMarkRead(long delayMs) {
        if (!resumed || galaxyId == null) {
            return;
        }
        handler.removeCallbacks(markReadTask);
        handler.postDelayed(markReadTask, delayMs);
    }

    private void markReadNow() {
        if (!resumed || galaxyId == null) {
            return;
        }
        chatRepository.markRead(galaxyId, myUid)
                .addOnFailureListener(e -> Log.w(TAG, "markRead failed", e));
    }

    // ------------------------------------
    // 이전 메시지 더 불러오기
    // ------------------------------------

    private void loadOlder() {
        if (loadingOlder || noMoreOlder || messagesRef == null) {
            return;
        }
        DocumentSnapshot oldest = !older.isEmpty() ? older.get(0) : (live.isEmpty() ? null : live.get(0));
        if (oldest == null || oldest.getTimestamp(FirestoreSchema.MESSAGE_CREATED_AT) == null) {
            return;
        }
        loadingOlder = true;
        progressOlder.setVisibility(View.VISIBLE);
        messagesRef.orderBy(FirestoreSchema.MESSAGE_CREATED_AT, Query.Direction.ASCENDING)
                .endBefore(oldest)
                .limitToLast(PAGE_SIZE)
                .get()
                .addOnSuccessListener(this, snap -> {
                    loadingOlder = false;
                    progressOlder.setVisibility(View.GONE);
                    List<DocumentSnapshot> page = snap.getDocuments();
                    if (page.size() < PAGE_SIZE) {
                        noMoreOlder = true;
                    }
                    if (page.isEmpty()) {
                        return;
                    }
                    // 보고 있던 메시지가 제자리에 남도록 위치 보정
                    int first = layoutManager.findFirstVisibleItemPosition();
                    View firstView = layoutManager.findViewByPosition(first);
                    int offset = firstView == null ? 0 : firstView.getTop() - list.getPaddingTop();
                    int beforeCount = adapter.getItemCount();
                    older.addAll(0, page);
                    render();
                    int added = adapter.getItemCount() - beforeCount;
                    layoutManager.scrollToPositionWithOffset(Math.max(0, first) + added, offset);
                })
                .addOnFailureListener(this, e -> {
                    loadingOlder = false;
                    progressOlder.setVisibility(View.GONE);
                });
    }

    private void render() {
        // older + live, 같은 id는 한 번만 (창 밀림 직후 겹칠 수 있음)
        Map<String, ChatMessage> merged = new LinkedHashMap<>();
        for (DocumentSnapshot doc : older) {
            merged.put(doc.getId(), ChatMessage.from(doc));
        }
        for (DocumentSnapshot doc : live) {
            merged.remove(doc.getId());
            merged.put(doc.getId(), ChatMessage.from(doc));
        }
        // 서버(또는 SDK 대기열)에 아직 없는 내 메시지는 맨 아래에
        for (Outgoing o : outbox.values()) {
            if (!merged.containsKey(o.id)) {
                merged.put(o.id, new ChatMessage(o.id, myUid, o.text == null ? "" : o.text,
                        o.uploadedUrl, o.uploadedUrl == null ? o.localImage : null,
                        o.localTime, null, o.state));
            }
        }
        adapter.submit(new ArrayList<>(merged.values()));
        textEmpty.setVisibility(merged.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------
    // 보내기
    // ------------------------------------

    private void updateInputState() {
        int length = ChatPolicy.length(editMessage.getText().toString());
        btnSend.setEnabled(messagesRef != null && length >= 1 && length <= ChatPolicy.MAX_LENGTH);
        btnPhoto.setEnabled(messagesRef != null);
        // 450자를 넘기면 글자 수 표시
        boolean showCount = length > ChatPolicy.MAX_LENGTH - 50;
        textCount.setVisibility(showCount ? View.VISIBLE : View.GONE);
        if (showCount) {
            textCount.setText(getString(R.string.chat_count_format, length, ChatPolicy.MAX_LENGTH));
            textCount.setTextColor(getColor(length > ChatPolicy.MAX_LENGTH
                    ? R.color.error_soft : R.color.text_secondary));
        }
    }

    private void send() {
        if (messagesRef == null) {
            return;
        }
        String raw = editMessage.getText().toString();
        String text = ChatPolicy.normalize(raw);
        if (text == null) {
            if (ChatPolicy.length(raw) > ChatPolicy.MAX_LENGTH) {
                Toast.makeText(this, getString(R.string.chat_too_long, ChatPolicy.MAX_LENGTH),
                        Toast.LENGTH_SHORT).show();
            }
            return;
        }
        editMessage.setText("");
        Outgoing o = new Outgoing(messagesRef.document().getId(), text, null);
        outbox.put(o.id, o);
        deliver(o);
        scrollToBottom();
    }

    private void sendImage(Uri uri) {
        if (messagesRef == null) {
            return;
        }
        Outgoing o = new Outgoing(messagesRef.document().getId(), null, uri);
        outbox.put(o.id, o);
        deliver(o);
        scrollToBottom();
    }

    /** 사진이면 업로드 후, 서버에 저장. 인터넷이 없으면 바로 실패로 표시 */
    private void deliver(Outgoing o) {
        if (!isOnline()) {
            o.state = ChatMessage.State.FAILED;
            render();
            Toast.makeText(this, R.string.chat_offline, Toast.LENGTH_SHORT).show();
            return;
        }
        o.state = ChatMessage.State.SENDING;
        render();
        if (o.localImage != null && o.uploadedUrl == null) {
            uploadExecutor.execute(() -> {
                String url = null;
                try {
                    url = ChatImageUploader.upload(getApplicationContext(), o.localImage);
                } catch (Exception e) {
                    Log.w(TAG, "image upload failed", e);
                }
                String result = url;
                runOnUiThread(() -> {
                    if (isDestroyed() || !outbox.containsKey(o.id)) {
                        return;
                    }
                    if (result == null) {
                        markFailed(o);
                    } else {
                        o.uploadedUrl = result;
                        write(o);
                    }
                });
            });
        } else {
            write(o);
        }
    }

    private void write(Outgoing o) {
        Map<String, Object> message = new HashMap<>();
        message.put(FirestoreSchema.MESSAGE_SENDER_UID, myUid);
        if (o.uploadedUrl != null) {
            message.put(FirestoreSchema.MESSAGE_IMAGE_URL, o.uploadedUrl);
        } else {
            message.put(FirestoreSchema.MESSAGE_TEXT, o.text);
        }
        message.put(FirestoreSchema.MESSAGE_CREATED_AT, FieldValue.serverTimestamp());
        // 미리 정한 id로 저장 → SDK 대기열에 들어가면 실시간 목록이 "전송 중"으로 보여 주고,
        // 서버가 받으면 outbox에서 뺀다. 서버가 거부하면 실패로 표시
        messagesRef.document(o.id).set(message)
                .addOnSuccessListener(this, unused -> {
                    outbox.remove(o.id);
                    render();
                })
                .addOnFailureListener(this, e -> {
                    Log.w(TAG, "send failed", e);
                    markFailed(o);
                });
    }

    private void markFailed(Outgoing o) {
        o.state = ChatMessage.State.FAILED;
        render();
        Toast.makeText(this, R.string.chat_send_failed, Toast.LENGTH_SHORT).show();
    }

    private void showFailedOptions(String id) {
        Outgoing o = outbox.get(id);
        if (o == null || o.state != ChatMessage.State.FAILED) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.chat_failed_title)
                .setItems(new CharSequence[]{
                        getString(R.string.chat_failed_retry),
                        getString(R.string.chat_failed_delete)}, (d, which) -> {
                    if (which == 0) {
                        deliver(o);
                    } else {
                        outbox.remove(o.id);
                        render();
                    }
                })
                .show();
    }

    private boolean isOnline() {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        if (cm == null) {
            return true;
        }
        Network network = cm.getActiveNetwork();
        NetworkCapabilities caps = network == null ? null : cm.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void scrollToBottom() {
        if (adapter.getItemCount() > 0) {
            list.scrollToPosition(adapter.getItemCount() - 1);
        }
    }

    // ------------------------------------
    // 사진 크게 보기
    // ------------------------------------

    private void showPhoto(@Nullable String url) {
        if (url == null) {
            return;
        }
        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView image = new ImageView(this);
        image.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setBackgroundColor(Color.BLACK);
        image.setContentDescription(getString(R.string.chat_photo_close));
        image.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(image);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        }
        Glide.with(this)
                .load(url)
                .thumbnail(Glide.with(this).load(ChatPolicy.thumbnailUrl(url)))
                .into(image);
        dialog.show();
    }

    private void fail(int messageRes) {
        if (isFinishing()) {
            return;
        }
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(markReadTask);
        if (liveListener != null) {
            liveListener.remove();
            liveListener = null;
        }
        if (partnerReadListener != null) {
            partnerReadListener.remove();
            partnerReadListener = null;
        }
        uploadExecutor.shutdownNow();
        super.onDestroy();
    }
}
