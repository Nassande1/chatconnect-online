package ug.futubiz.chatdemo.discovery;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Isolated online discovery client. Firestore rules, not this client, enforce authorization. */
public final class DiscoveryRepository {
    public static final int PAGE_SIZE = 25;
    public static final List<String> CATEGORIES = Arrays.asList(
            "Technology", "Education", "Business", "Lifestyle");
    private static final int MAX_NAME = 40;
    private final Context appContext;
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    public DiscoveryRepository(Context context, FirebaseAuth auth, FirebaseFirestore db) {
        if (context == null || auth == null || db == null)
            throw new IllegalArgumentException("Android context and Firebase services are required");
        this.appContext = context.getApplicationContext();
        this.auth = auth;
        this.db = db;
    }

    /** Creates or updates only the minimal, explicitly opt-in public projection. */
    public Task<Void> publishOwnProfile(String displayName, String category) {
        requireOnlineAndSignedIn();
        String name = required(displayName, MAX_NAME, "Enter a display name");
        if (name.indexOf('@') >= 0 || name.matches(".*[0-9].*"))
            throw new IllegalArgumentException("Display names cannot contain email or phone details");
        if (!CATEGORIES.contains(category)) throw new IllegalArgumentException("Choose a listed category");

        DocumentReference ref = db.collection("discoveryProfiles").document(currentUid());
        Map<String, Object> fields = new HashMap<>();
        fields.put("displayName", name);
        fields.put("category", category);
        fields.put("discoverable", true);
        fields.put("updatedAt", FieldValue.serverTimestamp());
        return db.runTransaction(transaction -> {
            DocumentSnapshot old = transaction.get(ref);
            fields.put("createdAt", old.exists() ? old.get("createdAt") : FieldValue.serverTimestamp());
            transaction.set(ref, fields);
            return null;
        });
    }

    /** Opt-out deletes the public projection rather than leaving a hidden profile behind. */
    public Task<Void> optOutAndDeleteProfile() {
        requireOnlineAndSignedIn();
        return db.collection("discoveryProfiles").document(currentUid()).delete();
    }

    /** Category may be null/empty for For you. Name prefix is optional and case-sensitive. */
    public Task<QuerySnapshot> search(String categoryOrAll, String namePrefix) {
        requireOnlineAndSignedIn();
        if (categoryOrAll != null && !categoryOrAll.isEmpty() && !CATEGORIES.contains(categoryOrAll))
            throw new IllegalArgumentException("Choose a listed category");
        String prefix = namePrefix == null ? "" : namePrefix.trim();
        if (prefix.length() > MAX_NAME) throw new IllegalArgumentException("Search text is too long");

        Query query = db.collection("discoveryProfiles").whereEqualTo("discoverable", true);
        if (categoryOrAll != null && !categoryOrAll.isEmpty())
            query = query.whereEqualTo("category", categoryOrAll);
        query = query.orderBy("displayName", Query.Direction.ASCENDING).limit(PAGE_SIZE);
        if (!prefix.isEmpty()) query = query.startAt(prefix).endAt(prefix + "\uf8ff");
        return query.get();
    }

    /** Reads only this signed-in user's own opt-in status/profile. */
    public Task<DocumentSnapshot> getOwnProfile() {
        requireOnlineAndSignedIn();
        return db.collection("discoveryProfiles").document(currentUid()).get();
    }

    private String currentUid() {
        if (auth.getCurrentUser() == null) throw new IllegalStateException("Sign in to use discovery");
        return auth.getCurrentUser().getUid();
    }

    private void requireOnlineAndSignedIn() {
        currentUid();
        ConnectivityManager manager = (ConnectivityManager)
                appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null || !hasValidatedInternet(manager))
            throw new IllegalStateException("No internet connection. Connect and try again.");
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
