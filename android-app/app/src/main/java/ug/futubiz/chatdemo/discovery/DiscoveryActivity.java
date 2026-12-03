package ug.futubiz.chatdemo.discovery;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import ug.futubiz.chatdemo.SignInActivity;

/** Minimal opt-in profile and bounded public-profile search screen; not wired into HomeActivity. */
public final class DiscoveryActivity extends Activity {
    private DiscoveryRepository repository;
    private EditText displayName;
    private Spinner profileCategory;
    private Spinner searchCategory;
    private EditText searchText;
    private CheckBox consent;
    private Button publish;
    private Button optOut;
    private TextView status;
    private LinearLayout results;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent signIn = new Intent(this, SignInActivity.class);
            signIn.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(signIn);
            finish();
            return;
        }
        repository = new DiscoveryRepository(this, FirebaseAuth.getInstance(), FirebaseFirestore.getInstance());
        buildScreen();
        loadOwnProfile();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(18), dp(20), dp(28));
        page.setBackgroundColor(Color.WHITE);
        scroll.addView(page);

        addText(page, "Opt-in discovery test", 28, 0xFF19231E, true, 0);
        addText(page, "Test copy only; discovery remains unavailable until the server rules are reviewed and verified.", 14, 0xFF727B76, false, 4);
        addText(page, "PROFILE — OPTIONAL", 13, 0xFF168A58, true, 22);
        addText(page, "If you opt in, this display name and selected category are intended to appear in discovery for signed-in users. Names containing an @ sign or digits are rejected.", 14, 0xFF536058, false, 6);

        displayName = input("Display name (up to 40 characters)");
        page.addView(displayName, fieldParams(14));
        profileCategory = spinner(withAllCategories(false));
        page.addView(profileCategory, fieldParams(8));
        consent = new CheckBox(this);
        consent.setText("I choose to make this profile discoverable to signed-in users.");
        consent.setTextColor(0xFF19231E);
        page.addView(consent, fieldParams(8));
        publish = button("Publish profile");
        page.addView(publish, fieldParams(10));
        optOut = button("Opt out and delete my discovery profile");
        page.addView(optOut, fieldParams(8));
        optOut.setEnabled(false);
        optOut.setOnClickListener(v -> optOut());
        publish.setOnClickListener(v -> publish());

        addText(page, "SEARCH PUBLIC PROFILES", 13, 0xFF168A58, true, 26);
        searchCategory = spinner(withAllCategories(true));
        page.addView(searchCategory, fieldParams(6));
        searchText = input("Optional display-name prefix");
        page.addView(searchText, fieldParams(8));
        Button search = button("Search online");
        page.addView(search, fieldParams(8));
        search.setOnClickListener(v -> search());
        status = addText(page, "Test only: Firestore access depends on approved server rules.", 13, 0xFF727B76, false, 12);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        page.addView(results, fieldParams(10));
        setContentView(scroll);
    }

    private void loadOwnProfile() {
        try {
            repository.getOwnProfile().addOnSuccessListener(this, doc -> {
                if (!doc.exists()) return;
                displayName.setText(doc.getString("displayName"));
                selectCategory(profileCategory, doc.getString("category"));
                consent.setChecked(Boolean.TRUE.equals(doc.getBoolean("discoverable")));
                optOut.setEnabled(true);
                status.setText(consent.isChecked() ? "Your discovery profile is opted in." : "Your profile is not discoverable.");
            }).addOnFailureListener(this, error -> showFailure(error));
        } catch (RuntimeException error) { showFailure(error); }
    }

    private void publish() {
        if (!consent.isChecked()) {
            status.setText("To publish, first choose the opt-in checkbox.");
            return;
        }
        try {
            String category = (String) profileCategory.getSelectedItem();
            repository.publishOwnProfile(displayName.getText().toString(), category)
                    .addOnSuccessListener(this, unused -> {
                        optOut.setEnabled(true);
                        status.setText("Profile saved. You can opt out and delete it here at any time.");
                    }).addOnFailureListener(this, error -> showFailure(error));
        } catch (RuntimeException error) { showFailure(error); }
    }

    private void optOut() {
        try {
            repository.optOutAndDeleteProfile().addOnSuccessListener(this, unused -> {
                consent.setChecked(false);
                optOut.setEnabled(false);
                status.setText("Discovery profile deleted.");
            }).addOnFailureListener(this, error -> showFailure(error));
        } catch (RuntimeException error) { showFailure(error); }
    }

    private void search() {
        results.removeAllViews();
        status.setText("Searching…");
        try {
            String category = (String) searchCategory.getSelectedItem();
            if ("For you".equals(category)) category = null;
            repository.search(category, searchText.getText().toString())
                    .addOnSuccessListener(this, this::showResults)
                    .addOnFailureListener(this, error -> showFailure(error));
        } catch (RuntimeException error) { showFailure(error); }
    }

    private void showResults(QuerySnapshot snapshot) {
        results.removeAllViews();
        if (snapshot.isEmpty()) {
            status.setText("No public profiles matched this search.");
            return;
        }
        status.setText("Showing up to " + DiscoveryRepository.PAGE_SIZE + " matching profiles.");
        for (QueryDocumentSnapshot doc : snapshot) {
            String name = safe(doc.getString("displayName"));
            String category = safe(doc.getString("category"));
            TextView card = addText(results, name + "  ·  " + category,
                    15, 0xFF19231E, false, 8);
            card.setPadding(dp(12), dp(12), dp(12), dp(12));
            card.setBackgroundColor(0xFFF2F6F3);
        }
    }

    private void showFailure(Exception error) {
        String message = error.getMessage() == null ? "" : error.getMessage();
        if (message.toLowerCase().contains("network") || message.toLowerCase().contains("unavailable"))
            status.setText("Could not reach the service. Check your internet connection and try again.");
        else if (message.toLowerCase().contains("permission") || message.toLowerCase().contains("denied"))
            status.setText("The server refused this request. Check sign-in and the deployed discovery rules.");
        else status.setText("Discovery action failed: " + (message.isEmpty() ? "please try again." : message));
    }

    private String[] withAllCategories(boolean includeAll) {
        if (!includeAll) return DiscoveryRepository.CATEGORIES.toArray(new String[0]);
        String[] values = new String[DiscoveryRepository.CATEGORIES.size() + 1];
        values[0] = "For you";
        for (int i = 0; i < DiscoveryRepository.CATEGORIES.size(); i++)
            values[i + 1] = DiscoveryRepository.CATEGORIES.get(i);
        return values;
    }

    private Spinner spinner(String[] choices) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        return spinner;
    }

    private EditText input(String hint) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setTextColor(0xFF19231E);
        field.setHintTextColor(0xFF727B76);
        field.setPadding(dp(12), dp(8), dp(12), dp(8));
        return field;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        return button;
    }

    private TextView addText(LinearLayout parent, String value, int size, int color, boolean bold, int topDp) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(topDp);
        parent.addView(text, lp);
        return text;
    }

    private LinearLayout.LayoutParams fieldParams(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(topDp);
        return lp;
    }

    private void selectCategory(Spinner spinner, String category) {
        if (category == null) return;
        for (int i = 0; i < spinner.getCount(); i++) {
            if (category.equals(spinner.getItemAtPosition(i))) { spinner.setSelection(i); return; }
        }
    }

    private String safe(String value) { return value == null ? "" : value; }
    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
}
