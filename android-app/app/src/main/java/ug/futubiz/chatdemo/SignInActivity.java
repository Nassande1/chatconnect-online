package ug.futubiz.chatdemo;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.concurrent.Executor;

public class SignInActivity extends Activity {
    private Button signInButton;
    private ProgressBar progress;
    private CredentialManager credentialManager;
    private FirebaseAuth firebaseAuth;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        firebaseAuth = FirebaseAuth.getInstance();
        credentialManager = CredentialManager.create(this);
        if (firebaseAuth.getCurrentUser() != null) {
            openNextScreen(); // Restore the session and resume unfinished onboarding.
            return;
        }
        buildScreen();
    }

    private void buildScreen() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);
        installInsetPadding(root);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout page = new FrameLayout(this);
        page.setBackgroundColor(Color.WHITE);
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(28), dp(24), dp(28), dp(24));
        page.addView(content, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        page.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int width = Math.min(right - left, dp(560));
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) content.getLayoutParams();
            if (lp.width != width) {
                lp.width = width;
                content.setLayoutParams(lp);
            }
        });

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER);
        ShapeMarkView mark = new ShapeMarkView(this, ShapeMarkView.SPEECH);
        brand.addView(mark, new LinearLayout.LayoutParams(dp(104), dp(104)));
        TextView title = text("ChatConnect", 30, 0xFF16231D, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-2, -2);
        titleLp.topMargin = dp(20);
        brand.addView(title, titleLp);
        TextView sub = text("A new way to connect", 16, 0xFF68736D, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-2, -2);
        subLp.topMargin = dp(9);
        brand.addView(sub, subLp);
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(-1, -2);
        brandLp.bottomMargin = dp(30);
        content.addView(brand, brandLp);

        signInButton = new Button(this);
        signInButton.setText("G     Continue with Google");
        signInButton.setAllCaps(false);
        signInButton.setTextSize(16);
        signInButton.setTextColor(0xFF25312A);
        signInButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFF5F7F5));
        signInButton.setMinHeight(dp(54));
        signInButton.setPadding(dp(12), dp(8), dp(12), dp(8));
        signInButton.setSingleLine(false);
        signInButton.setOnClickListener(v -> beginGoogleSignIn());
        content.addView(signInButton, new LinearLayout.LayoutParams(-1, -2));

        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(dp(32), dp(32));
        progressLp.gravity = Gravity.CENTER_HORIZONTAL;
        progressLp.topMargin = dp(15);
        content.addView(progress, progressLp);

        TextView note = text("Sign in only when you choose. Chat and payments are not connected in this preview.", 13, 0xFF77817B, false);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(-1, -2);
        noteLp.topMargin = dp(18);
        content.addView(note, noteLp);
        setContentView(root);
    }

    private void beginGoogleSignIn() {
        setBusy(true);
        try {
            // Button tap is the explicit user consent action. Auto-select is deliberately disabled.
            GetGoogleIdOption googleOption = new GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(getString(R.string.default_web_client_id))
                    .setAutoSelectEnabled(false)
                    .build();
            GetCredentialRequest request = new GetCredentialRequest.Builder()
                    .addCredentialOption(googleOption)
                    .build();
            Executor callbackExecutor = command -> runOnUiThread(command);
            credentialManager.getCredentialAsync(this, request, new CancellationSignal(), callbackExecutor,
                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override public void onResult(GetCredentialResponse result) {
                            handleCredential(result.getCredential());
                        }
                        @Override public void onError(@NonNull GetCredentialException e) {
                            setBusy(false);
                            Toast.makeText(SignInActivity.this, "Google sign-in was cancelled or unavailable. Please try again.", Toast.LENGTH_LONG).show();
                        }
                    });
        } catch (Exception e) {
            setBusy(false);
            Toast.makeText(this, "Google sign-in is not configured yet.", Toast.LENGTH_LONG).show();
        }
    }

    private void handleCredential(Credential credential) {
        if (!(credential instanceof CustomCredential)
                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            setBusy(false);
            Toast.makeText(this, "Google returned an unsupported sign-in credential.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            GoogleIdTokenCredential googleCredential = GoogleIdTokenCredential.createFrom(credential.getData());
            AuthCredential firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.getIdToken(), null);
            firebaseAuth.signInWithCredential(firebaseCredential).addOnCompleteListener(this, task -> {
                setBusy(false);
                if (task.isSuccessful() && firebaseAuth.getCurrentUser() != null) {
                    openNextScreen();
                } else {
                    Toast.makeText(this, "Firebase could not complete sign-in. Check project configuration and try again.", Toast.LENGTH_LONG).show();
                }
            });
        } catch (Exception e) {
            setBusy(false);
            Toast.makeText(this, "Google sign-in returned an unreadable credential. Please try again.", Toast.LENGTH_LONG).show();
        }
    }

    private void setBusy(boolean busy) {
        if (signInButton != null) signInButton.setEnabled(!busy);
        if (progress != null) progress.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    private void openNextScreen() {
        boolean complete = getSharedPreferences("onboarding", MODE_PRIVATE).getBoolean("complete", false);
        startActivity(new Intent(this, complete ? HomeActivity.class : OnboardingActivity.class));
        finish();
    }

    private void installInsetPadding(View view) {
        final int left = view.getPaddingLeft();
        final int top = view.getPaddingTop();
        final int right = view.getPaddingRight();
        final int bottom = view.getPaddingBottom();
        if (android.os.Build.VERSION.SDK_INT >= 20) {
            view.setOnApplyWindowInsetsListener((v, insets) -> {
                v.setPadding(left + insets.getSystemWindowInsetLeft(),
                        top + insets.getSystemWindowInsetTop(),
                        right + insets.getSystemWindowInsetRight(),
                        bottom + insets.getSystemWindowInsetBottom());
                return insets;
            });
        }
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
}
