package ug.futubiz.chatdemo.timeline;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.Timestamp;
import com.google.firebase.firestore.WriteBatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Isolated additive Firestore timeline component; caller must provide a verified Firebase session. */
public final class OnlineTimelineRepository {
    public static final int MAX_POST_CHARS = 500;
    public static final int PAGE_SIZE = 50;
    private static final String POSTS = "timelinePosts";
    private static final String OWNERS = "timelinePostOwners";

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    public OnlineTimelineRepository(FirebaseAuth auth, FirebaseFirestore db) {
        if (auth == null || db == null) throw new IllegalArgumentException("Firebase Auth and Firestore are required");
        this.auth = auth;
        this.db = db;
    }

    /** Reads the latest bounded page from the server only; task fails if signed out or offline/unavailable. */
    public Task<List<TimelinePost>> loadRecentPosts() {
        requireUid();
        return db.collection(POSTS).orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(PAGE_SIZE).get(Source.SERVER).continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    List<TimelinePost> posts = new ArrayList<>();
                    for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                        String body = doc.getString("body");
                        Timestamp createdAt = doc.getTimestamp("createdAt");
                        if (body != null && createdAt != null) posts.add(new TimelinePost(doc.getId(), body, createdAt));
                    }
                    return Collections.unmodifiableList(posts);
                });
    }

    /** Writes public content and private ownership metadata atomically; no UID/email/token is in public post data. */
    public Task<Void> createPost(String body) {
        final String uid = requireUid();
        final String safeBody = validateBody(body);
        DocumentReference post = db.collection(POSTS).document();
        DocumentReference owner = db.collection(OWNERS).document(post.getId());
        Map<String, Object> publicData = new HashMap<>();
        publicData.put("body", safeBody);
        publicData.put("createdAt", FieldValue.serverTimestamp());
        Map<String, Object> privateOwnerData = new HashMap<>();
        privateOwnerData.put("ownerUid", uid);
        privateOwnerData.put("createdAt", FieldValue.serverTimestamp());
        // A server read preflight makes an unavailable backend an explicit failure rather than cached content.
        return db.collection(POSTS).limit(1).get(Source.SERVER).continueWithTask(task -> {
            if (!task.isSuccessful()) throw task.getException();
            WriteBatch batch = db.batch();
            batch.set(post, publicData);
            batch.set(owner, privateOwnerData);
            return batch.commit();
        });
    }

    /** Server-only owner check so the UI can show deletion only on the caller's own posts. */
    public Task<Boolean> isOwnPost(String postId) {
        final String uid = requireUid();
        if (postId == null || postId.trim().isEmpty() || postId.length() > 150)
            throw new IllegalArgumentException("Invalid post ID");
        return db.collection(OWNERS).document(postId).get(Source.SERVER).continueWith(task -> {
            if (!task.isSuccessful()) throw task.getException();
            DocumentSnapshot ownerDoc = task.getResult();
            return ownerDoc != null && ownerDoc.exists() && uid.equals(ownerDoc.getString("ownerUid"));
        });
    }

    /** Deletes the post and its private owner record atomically; security rules independently verify ownership. */
    public Task<Void> deleteOwnPost(String postId) {
        final String uid = requireUid();
        if (postId == null || postId.trim().isEmpty() || postId.length() > 150)
            throw new IllegalArgumentException("Invalid post ID");
        DocumentReference post = db.collection(POSTS).document(postId);
        DocumentReference owner = db.collection(OWNERS).document(postId);
        return owner.get(Source.SERVER).continueWithTask(task -> {
            if (!task.isSuccessful()) throw task.getException();
            DocumentSnapshot ownerDoc = task.getResult();
            if (ownerDoc == null || !ownerDoc.exists()) throw new IllegalStateException("Post ownership was not found on server");
            if (!uid.equals(ownerDoc.getString("ownerUid"))) throw new SecurityException("You can delete only your own post");
            WriteBatch batch = db.batch();
            batch.delete(post);
            batch.delete(owner);
            return batch.commit();
        });
    }

    private String requireUid() {
        if (auth.getCurrentUser() == null || auth.getCurrentUser().getUid() == null
                || auth.getCurrentUser().getUid().trim().isEmpty())
            throw new IllegalStateException("Sign in with a verified Firebase account before using the online timeline");
        return auth.getCurrentUser().getUid();
    }

    private static String validateBody(String body) {
        String value = body == null ? "" : body.trim();
        if (value.isEmpty() || value.length() > MAX_POST_CHARS)
            throw new IllegalArgumentException("Post must contain 1–500 characters");
        return value;
    }

    /** Public post fields only. Ownership UID is deliberately not exposed to timeline UI code. */
    public static final class TimelinePost {
        private final String id;
        private final String body;
        private final Timestamp createdAt;
        TimelinePost(String id, String body, Timestamp createdAt) {
            this.id = id;
            this.body = body;
            this.createdAt = createdAt;
        }
        public String getId() { return id; }
        public String getBody() { return body; }
        public Timestamp getCreatedAt() { return createdAt; }
    }
}
