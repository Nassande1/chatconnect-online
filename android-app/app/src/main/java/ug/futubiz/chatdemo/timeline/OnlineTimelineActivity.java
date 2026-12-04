package ug.futubiz.chatdemo.timeline;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.text.DateFormat;
import java.util.List;

/** Standalone staging screen. Caller must only launch after verified Firebase sign-in. */
public final class OnlineTimelineActivity extends Activity {
    private OnlineTimelineRepository repository;
    private LinearLayout feed;
    private EditText composer;
    private CheckBox consent;
    private Button publish;
    private boolean submitting;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this, "Sign in to view the online timeline", Toast.LENGTH_LONG).show();
            finish(); return;
        }
        repository = new OnlineTimelineRepository(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance());
        buildScreen();
        refresh();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setPadding(24, 24, 24, 24);
        scroll.addView(page);
        TextView title = new TextView(this); title.setText("Online timeline"); title.setTextSize(24); page.addView(title);
        TextView notice = new TextView(this); notice.setText("Posts are visible to signed-in users. The checkbox is required for each post; share only what you are comfortable making public and do not include private details."); notice.setPadding(0, 12, 0, 12); page.addView(notice);
        composer = new EditText(this); composer.setHint("Write a post (up to 500 characters)"); composer.setMinLines(3); composer.setGravity(Gravity.TOP); composer.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)}); page.addView(composer, new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));
        consent = new CheckBox(this); consent.setText("I understand this post will be visible to signed-in users."); page.addView(consent);
        publish = new Button(this); publish.setText("Publish online"); publish.setEnabled(false); page.addView(publish);
        consent.setOnCheckedChangeListener((v, checked) -> publish.setEnabled(checked && !submitting));
        publish.setOnClickListener(v -> submit());
        Button reload = new Button(this); reload.setText("Refresh feed"); reload.setOnClickListener(v -> refresh()); page.addView(reload);
        feed = new LinearLayout(this); feed.setOrientation(LinearLayout.VERTICAL); page.addView(feed);
        setContentView(scroll);
    }

    private void submit() {
        String text = composer.getText().toString().trim();
        if (submitting) return;
        if (!consent.isChecked()) { toast("Confirm visibility before publishing"); return; }
        if (text.isEmpty() || text.length() > 500) { toast("Post must contain 1–500 characters"); return; }
        submitting = true;
        publish.setEnabled(false);
        try {
            repository.createPost(text).addOnCompleteListener(task -> {
                submitting = false;
                publish.setEnabled(consent.isChecked());
                if (!task.isSuccessful()) { toast("Could not publish. Check your connection and try again."); return; }
                composer.setText(""); toast("Post published"); refresh();
            });
        } catch (RuntimeException e) {
            submitting = false;
            publish.setEnabled(consent.isChecked());
            toast("Could not publish. Please sign in again and retry.");
        }
    }

    private void refresh() {
        if (feed == null) return;
        feed.removeAllViews(); TextView loading = new TextView(this); loading.setText("Loading online posts…"); feed.addView(loading);
        repository.loadRecentPosts().addOnCompleteListener(task -> {
            feed.removeAllViews();
            if (!task.isSuccessful()) { TextView error = new TextView(this); error.setText("Online feed unavailable. Retry when connected; local samples are not shown here."); feed.addView(error); return; }
            List<OnlineTimelineRepository.TimelinePost> posts = task.getResult();
            if (posts.isEmpty()) { TextView empty = new TextView(this); empty.setText("No online posts yet."); feed.addView(empty); return; }
            for (OnlineTimelineRepository.TimelinePost post : posts) {
                TextView item = new TextView(this);
                item.setText(post.getBody() + "\n" + DateFormat.getDateTimeInstance().format(post.getCreatedAt().toDate()));
                item.setTextSize(16); item.setPadding(0, 18, 0, 18); feed.addView(item);
                repository.isOwnPost(post.getId()).addOnCompleteListener(owner -> {
                    if (owner.isSuccessful() && Boolean.TRUE.equals(owner.getResult())) {
                        Button delete = new Button(this); delete.setText("Delete my post");
                        delete.setOnClickListener(v -> repository.deleteOwnPost(post.getId()).addOnCompleteListener(done -> { if (done.isSuccessful()) refresh(); else toast("Could not delete this post"); }));
                        feed.addView(delete);
                    }
                });
            }
        });
    }
    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }
}
