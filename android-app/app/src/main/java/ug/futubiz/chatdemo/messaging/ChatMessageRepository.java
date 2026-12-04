package ug.futubiz.chatdemo.messaging;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import java.util.HashMap;
import java.util.Map;

/** Staged online messaging client. Firestore rules are the authorization boundary. */
public final class ChatMessageRepository {
    public static final int MAX_MESSAGE_CHARS = 2000;
    public static final int RECENT_MESSAGE_LIMIT = 100;
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    public ChatMessageRepository(FirebaseAuth auth, FirebaseFirestore db) {
        if (auth == null || db == null) throw new IllegalArgumentException("Firebase services required");
        this.auth = auth;
        this.db = db;
    }

    /** Appends a message under a known conversation; the server checks membership and sender UID. */
    public Task<DocumentReference> send(String conversationId, String text) {
        String senderUid = currentUid();
        String conversation = required(conversationId, 128, "Conversation required");
        String body = required(text, MAX_MESSAGE_CHARS, "Message required");
        Map<String, Object> data = new HashMap<>();
        data.put("senderUid", senderUid);
        data.put("text", body);
        data.put("createdAt", FieldValue.serverTimestamp());
        return db.collection("conversations").document(conversation)
                .collection("messages").add(data);
    }

    /** Listens only to a bounded recent window; rules deny nonmembers and unscoped reads. */
    public ListenerRegistration listenRecent(String conversationId, Callback callback) {
        currentUid();
        String conversation = required(conversationId, 128, "Conversation required");
        if (callback == null) throw new IllegalArgumentException("Callback required");
        return db.collection("conversations").document(conversation)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(RECENT_MESSAGE_LIMIT)
                .addSnapshotListener((snapshot, error) -> callback.onUpdate(snapshot, error));
    }

    private String currentUid() {
        if (auth.getCurrentUser() == null) throw new IllegalStateException("Sign in to use messages");
        return auth.getCurrentUser().getUid();
    }

    private static String required(String value, int max, String message) {
        String result = value == null ? "" : value.trim();
        if (result.isEmpty() || result.length() > max) throw new IllegalArgumentException(message);
        return result;
    }

    public interface Callback {
        void onUpdate(QuerySnapshot snapshot,
                      com.google.firebase.firestore.FirebaseFirestoreException error);
    }
}
