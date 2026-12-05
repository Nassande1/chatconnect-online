package ug.futubiz.chatdemo.discovery;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.util.Base64;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.Timestamp;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Isolated online discovery client. Firestore rules, not this client, enforce authorization. */
public final class DiscoveryRepository {
    public static final int PAGE_SIZE = 25;
    public static final List<String> CATEGORIES = Arrays.asList(
            "Technology", "Education", "Business", "Lifestyle");
    private static final int MAX_NAME = 40;
    private static final int SCHEMA_VERSION = 3;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern OPAQUE_ID = Pattern.compile("^[A-Za-z0-9_-]{32,64}$");

    private final Context appContext;
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    public DiscoveryRepository(Context context, FirebaseAuth auth, FirebaseFirestore db) {
        if (context == null || auth == null || db == null) {
            throw new IllegalArgumentException("Android context and Firebase services are required");
        }
        this.appContext = context.getApplicationContext();
        this.auth = auth;
        this.db = db;
    }

    /** Explicit opt-in. Creates the private UID mapping and public projection atomically. */
    public Task<Void> publishOwnProfile(String displayName, String category) {
        requireOnlineAndSignedIn();
        String name = required(displayName, MAX_NAME, "Enter a display name");
        if (name.indexOf('@') >= 0 || name.matches(".*[0-9].*")) {
            throw new IllegalArgumentException("Display names cannot contain email or phone details");
        }
        if (!CATEGORIES.contains(category)) {
            throw new IllegalArgumentException("Choose a listed category");
        }

        final String uid = currentUid();
        // Generate a cryptographically random opaque key; never derive it from the UID.
        final String proposedId = newProfileId();
        final DocumentReference owner = ownerReference(uid);
        final DocumentReference proposedProfile = publicReference(proposedId);

        return db.runTransaction(transaction -> {
            DocumentSnapshot mapping = transaction.get(owner);
            String profileId = mapping.exists() ? mappedId(mapping, uid) : proposedId;
            DocumentReference profileRef = mapping.exists() ? publicReference(profileId) : proposedProfile;
            DocumentSnapshot existing = transaction.get(profileRef);

            if (mapping.exists() && !existing.exists()) {
                // Do not silently migrate or recreate inconsistent/legacy records.
                throw new IllegalStateException("Discovery mapping is incomplete; contact support");
            }
            if (!mapping.exists() && existing.exists()) {
                // Treat even a random-key collision as a safe failure, never claim another record.
                throw new IllegalStateException("Could not create a fresh discovery profile; retry");
            }

            Map<String, Object> fields = new HashMap<>();
            fields.put("schemaVersion", SCHEMA_VERSION);
            fields.put("displayName", name);
            fields.put("category", category);
            fields.put("discoverable", true);
            if (existing.exists()) {
                Object createdAt = existing.get("createdAt");
                if (!(createdAt instanceof Timestamp)) {
                    throw new IllegalStateException("Discovery profile is inconsistent; contact support");
                }
                fields.put("createdAt", createdAt);
            } else {
                fields.put("createdAt", FieldValue.serverTimestamp());
            }
            fields.put("updatedAt", FieldValue.serverTimestamp());

            if (!mapping.exists()) {
                Map<String, Object> privateMap = new HashMap<>();
                privateMap.put("profileId", profileId);
                transaction.set(owner, privateMap);
            }
            // Full replacement keeps only the approved public projection fields.
            transaction.set(profileRef, fields);
            return null;
        });
    }

    /** Opt-out atomically removes both the discoverable projection and private mapping. */
    public Task<Void> optOutAndDeleteProfile() {
        requireOnlineAndSignedIn();
        final String uid = currentUid();
        final DocumentReference owner = ownerReference(uid);
        return db.runTransaction(transaction -> {
            DocumentSnapshot mapping = transaction.get(owner);
            if (!mapping.exists()) return null;
            String profileId = mappedId(mapping, uid);
            DocumentReference profileRef = publicReference(profileId);
            DocumentSnapshot profile = transaction.get(profileRef);
            if (profile.exists()) transaction.delete(profileRef);
            transaction.delete(owner);
            return null;
        });
    }

    /** Category may be null/empty for all categories. Prefix search is case-sensitive. */
    public Task<QuerySnapshot> search(String categoryOrAll, String namePrefix) {
        requireOnlineAndSignedIn();
        if (categoryOrAll != null && !categoryOrAll.isEmpty()
                && !CATEGORIES.contains(categoryOrAll)) {
            throw new IllegalArgumentException("Choose a listed category");
        }
        String prefix = namePrefix == null ? "" : namePrefix.trim();
        if (prefix.length() > MAX_NAME) throw new IllegalArgumentException("Search text is too long");

        Query query = db.collection("discoveryPublicV3")
                .whereEqualTo("schemaVersion", SCHEMA_VERSION)
                .whereEqualTo("discoverable", true);
        if (categoryOrAll != null && !categoryOrAll.isEmpty()) {
            query = query.whereEqualTo("category", categoryOrAll);
        }
        query = query.orderBy("displayName", Query.Direction.ASCENDING).limit(PAGE_SIZE);
        if (!prefix.isEmpty()) query = query.startAt(prefix).endAt(prefix + "\uf8ff");
        // The UI reads only displayName and category. Firestore rules cannot filter
        // arbitrary fields injected by privileged writers; review all backend writers.
        return query.get();
    }

    /** Reads only the signed-in user's mapping and then the mapped public document. */
    public Task<DocumentSnapshot> getOwnProfile() {
        requireOnlineAndSignedIn();
        String uid = currentUid();
        DocumentReference owner = ownerReference(uid);
        return owner.get().continueWithTask(task -> {
            if (!task.isSuccessful()) throw task.getException();
            DocumentSnapshot mapping = task.getResult();
            if (mapping == null || !mapping.exists()) return Tasks.forResult(mapping);
            String profileId = mappedId(mapping, uid);
            return publicReference(profileId).get();
        });
    }

    private String currentUid() {
        if (auth.getCurrentUser() == null) throw new IllegalStateException("Sign in to use discovery");
        return auth.getCurrentUser().getUid();
    }

    private DocumentReference ownerReference(String uid) {
        return db.collection("users").document(uid).collection("private").document("discoveryV3");
    }

    private DocumentReference publicReference(String profileId) {
        return db.collection("discoveryPublicV3").document(profileId);
    }

    private String mappedId(DocumentSnapshot mapping, String uid) {
        String profileId = mapping.getString("profileId");
        if (profileId == null || !OPAQUE_ID.matcher(profileId).matches() || profileId.equals(uid)) {
            throw new IllegalStateException("Discovery mapping is invalid; contact support");
        }
        return profileId;
    }

    private static String newProfileId() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    private void requireOnlineAndSignedIn() {
        currentUid();
        ConnectivityManager manager = (ConnectivityManager)
                appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null || !hasValidatedInternet(manager)) {
            throw new IllegalStateException("No internet connection. Connect and try again.");
        }
    }

    private static boolean hasValidatedInternet(ConnectivityManager manager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Network network = manager.getActiveNetwork();
            if (network == null) return false;
            NetworkCapabilities caps = manager.getNetworkCapabilities(network);
            return caps != null
                    && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        }
        @SuppressWarnings("deprecation")
        android.net.NetworkInfo info = manager.getActiveNetworkInfo();
        return info != null && info.isConnected();
    }

    private static String required(String value, int max, String message) {
        String result = value == null ? "" : value.trim();
        if (result.isEmpty() || result.length() > max) throw new IllegalArgumentException(message);
        return result;
    }
}
