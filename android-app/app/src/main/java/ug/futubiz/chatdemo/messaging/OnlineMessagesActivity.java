package ug.futubiz.chatdemo.messaging;

import android.app.Activity;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

/** Staging UI only: conversation creation and request acceptance are not implemented. */
public final class OnlineMessagesActivity extends Activity {
    private EditText conversation;
    private EditText composer;
    private LinearLayout feed;
    private Button load;
    private Button send;
    private ChatMessageRepository repo;
    private ListenerRegistration listener;
    private boolean sendInFlight;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() == null) {
            Toast.makeText(this, "Sign in to use messages", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        repo = new ChatMessageRepository(auth, FirebaseFirestore.getInstance());
        LinearLayout page = new LinearLayout(this);
        page.setPadding(20, 20, 20, 20);
        page.setOrientation(LinearLayout.VERTICAL);

        TextView notice = new TextView(this);
        notice.setText("Online messages — staging only. Enter an accepted conversation ID. Creating requests or conversations is not available here.");
        page.addView(notice);
        conversation = new EditText(this);
        conversation.setSingleLine(true);
        conversation.setHint("Accepted conversation ID");
        page.addView(conversation);
        load = new Button(this);
        load.setText("Load recent messages");
        load.setEnabled(false);
        page.addView(load);

        ScrollView scroll = new ScrollView(this);
        feed = new LinearLayout(this);
        feed.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(feed);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        composer = new EditText(this);
        composer.setHint("Message (max 2,000 characters)");
        page.addView(composer);
        send = new Button(this);
        send.setText("Send online");
        send.setEnabled(false);
        page.addView(send);
        conversation.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (listener != null) { listener.remove(); listener = null; }
                feed.removeAllViews();
                updateActions();
            }
            @Override public void afterTextChanged(Editable e) { }
        });
        composer.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { updateActions(); }
            @Override public void afterTextChanged(Editable e) { }
        });
        load.setOnClickListener(v -> listen());
        send.setOnClickListener(v -> sendMessage());
        setContentView(page);
    }

    private boolean hasConversationId() {
        String id = conversation.getText().toString().trim();
        return !id.isEmpty() && id.length() <= 128;
    }

    private void updateActions() {
        boolean hasId = hasConversationId();
        load.setEnabled(hasId);
        String body = composer.getText().toString().trim();
        send.setEnabled(hasId && !sendInFlight && !body.isEmpty() && body.length() <= ChatMessageRepository.MAX_MESSAGE_CHARS);
    }

    private void listen() {
        if (!hasConversationId()) { toast("Enter an accepted conversation ID first"); return; }
        if (listener != null) listener.remove();
        feed.removeAllViews();
        try {
            listener = repo.listenRecent(conversation.getText().toString(), (snapshot, error) -> {
                feed.removeAllViews();
                if (error != null) { addFeedText("Messages unavailable. Check access and the conversation ID."); return; }
                if (snapshot == null || snapshot.isEmpty()) { addFeedText("No messages in this conversation yet."); return; }
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    String text = doc.getString("text");
                    if (text != null) addFeedText(text);
                }
            });
        } catch (RuntimeException e) { toast(e.getMessage() == null ? "Invalid conversation ID" : e.getMessage()); }
    }

    private void sendMessage() {
        if (sendInFlight) return;
        if (!hasConversationId()) { toast("Enter an accepted conversation ID first"); return; }
        String body = composer.getText().toString().trim();
        if (body.isEmpty() || body.length() > ChatMessageRepository.MAX_MESSAGE_CHARS) {
            toast("Message must contain 1–2,000 characters"); return;
        }
        sendInFlight = true;
        updateActions();
        try {
            repo.send(conversation.getText().toString(), body).addOnCompleteListener(task -> {
                sendInFlight = false;
                if (task.isSuccessful()) { composer.setText(""); toast("Sent"); }
                else toast("Send failed; the online service or rules may be unavailable");
                updateActions();
            });
        } catch (RuntimeException e) {
            sendInFlight = false;
            updateActions();
            toast(e.getMessage() == null ? "Message could not be sent" : e.getMessage());
        }
    }

    private void addFeedText(String value) {
        TextView line = new TextView(this);
        line.setText(value);
        line.setPadding(0, 8, 0, 8);
        feed.addView(line);
    }

    private void toast(String value) { Toast.makeText(this, value, Toast.LENGTH_LONG).show(); }

    @Override protected void onDestroy() {
        if (listener != null) listener.remove();
        super.onDestroy();
    }
}
