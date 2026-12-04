package ug.futubiz.chatdemo;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class HomeActivity extends Activity {
    private static final int INK = 0xFF19231E;
    private static final int MUTED = 0xFF727B76;
    private static final int GREEN = 0xFF168A58;
    private static final int PALE = 0xFFF2F6F3;
    private LinearLayout chips;
    private String selectedCategory = "For you";

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) { openSignIn(); return; }

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.WHITE);
        installInsetPadding(page);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(18), dp(22), dp(24));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));

        TextView brand = text("ChatConnect", 14, GREEN, true);
        content.addView(brand);
        TextView heading = text("Discover", 30, INK, true);
        LinearLayout.LayoutParams h = new LinearLayout.LayoutParams(-1, -2); h.topMargin = dp(8); content.addView(heading, h);
        TextView subtitle = text("Find people and communities that interest you.", 15, MUTED, false);
        LinearLayout.LayoutParams sub = new LinearLayout.LayoutParams(-1, -2); sub.topMargin = dp(5); content.addView(subtitle, sub);

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setTextColor(INK);
        search.setHintTextColor(0xFF8A938E);
        search.setHint("Search people or topics");
        search.setCompoundDrawablePadding(dp(10));
        search.setPadding(dp(16), 0, dp(14), 0);
        search.setBackground(round(PALE, 0x00000000, 0));
        search.setMinHeight(dp(52));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(-1, dp(54)); searchLp.topMargin = dp(22); content.addView(search, searchLp);
        TextView searchNote = text("Online search is not connected yet.", 12, MUTED, false);
        LinearLayout.LayoutParams sn = new LinearLayout.LayoutParams(-1, -2); sn.topMargin = dp(6); content.addView(searchNote, sn);

        Button discoveryTest = new Button(this);
        discoveryTest.setText("Open opt-in discovery test");
        discoveryTest.setAllCaps(false);
        LinearLayout.LayoutParams discoveryLp = new LinearLayout.LayoutParams(-1, -2);
        discoveryLp.topMargin = dp(8);
        content.addView(discoveryTest, discoveryLp);
        discoveryTest.setOnClickListener(v -> startActivity(new Intent(this, ug.futubiz.chatdemo.discovery.DiscoveryActivity.class)));
        TextView discoveryWarning = text("Test screen only; public access depends on separately reviewed and deployed Firestore rules.", 12, MUTED, false);
        LinearLayout.LayoutParams warningLp = new LinearLayout.LayoutParams(-1, -2);
        warningLp.topMargin = dp(4);
        content.addView(discoveryWarning, warningLp);

        Button timelineTest = new Button(this); timelineTest.setText("Open online timeline (staging)"); content.addView(timelineTest); timelineTest.setOnClickListener(v -> startActivity(new Intent(this, ug.futubiz.chatdemo.timeline.OnlineTimelineActivity.class)));
        Button messagesTest = new Button(this); messagesTest.setText("Open online messages (staging)"); content.addView(messagesTest); messagesTest.setOnClickListener(v -> startActivity(new Intent(this, ug.futubiz.chatdemo.messaging.OnlineMessagesActivity.class)));

        HorizontalScrollView categoryScroll = new HorizontalScrollView(this);
        categoryScroll.setHorizontalScrollBarEnabled(false);
        chips = new LinearLayout(this); chips.setOrientation(LinearLayout.HORIZONTAL);
        categoryScroll.addView(chips, new HorizontalScrollView.LayoutParams(-2, -2));
        String[] categories = {"For you", "Technology", "Education", "Business", "Lifestyle"};
        for (String category : categories) addCategory(category);
        LinearLayout.LayoutParams categoriesLp = new LinearLayout.LayoutParams(-1, -2); categoriesLp.topMargin = dp(22); content.addView(categoryScroll, categoriesLp);

        FrameLayout emptyCard = new FrameLayout(this);
        emptyCard.setBackground(round(0xFFFAFBFA, 0xFFE7ECE8, dp(1)));
        LinearLayout empty = new LinearLayout(this);
        empty.setOrientation(LinearLayout.VERTICAL);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(22), dp(32), dp(22), dp(32));
        FrameLayout.LayoutParams inner = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        emptyCard.addView(empty, inner);
        TextView icon = text("⌕", 42, GREEN, false); icon.setGravity(Gravity.CENTER);
        empty.addView(icon, new LinearLayout.LayoutParams(-1, dp(54)));
        TextView emptyTitle = text("Your discovery starts here", 19, INK, true); emptyTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams et = new LinearLayout.LayoutParams(-1, -2); et.topMargin = dp(12); empty.addView(emptyTitle, et);
        TextView emptyBody = text("Online profiles aren’t connected yet, so there’s nobody to show or follow. Search and category filters are a preview only.", 14, MUTED, false);
        emptyBody.setGravity(Gravity.CENTER); emptyBody.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams eb = new LinearLayout.LayoutParams(-1, -2); eb.topMargin = dp(9); empty.addView(emptyBody, eb);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2); cardLp.topMargin = dp(22); content.addView(emptyCard, cardLp);

        TextView signed = text(user.getEmail() == null ? "Signed in" : "Signed in as " + user.getEmail(), 12, MUTED, false);
        signed.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams signedLp = new LinearLayout.LayoutParams(-1, -2); signedLp.topMargin = dp(22); content.addView(signed, signedLp);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(dp(5), dp(8), dp(5), dp(6));
        nav.setBackgroundColor(Color.WHITE);
        String[] tabs = {"Discover", "Messages", "Requests", "Wallet", "Account"};
        for (String tab : tabs) {
            TextView item = text(tab, 10, tab.equals("Discover") ? GREEN : 0xFF9AA29D, tab.equals("Discover"));
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(2), dp(8), dp(2), dp(8));
            item.setContentDescription(tab + (tab.equals("Discover") ? ", selected" : ", unavailable in this preview"));
            nav.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
        }
        page.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        setContentView(page);
    }

    private void addCategory(String value) {
        TextView chip = text(value, 13, value.equals(selectedCategory) ? Color.WHITE : 0xFF48534C, value.equals(selectedCategory));
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(15), dp(9), dp(15), dp(9));
        chip.setBackground(round(value.equals(selectedCategory) ? GREEN : PALE, 0x00000000, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = dp(8); chips.addView(chip, lp);
        chip.setOnClickListener(v -> {
            selectedCategory = value;
            for (int i = 0; i < chips.getChildCount(); i++) {
                TextView c = (TextView) chips.getChildAt(i);
                boolean active = c.getText().toString().equals(selectedCategory);
                c.setTextColor(active ? Color.WHITE : 0xFF48534C);
                c.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
                c.setBackground(round(active ? GREEN : PALE, 0x00000000, 0));
            }
        });
    }

    private GradientDrawable round(int color, int stroke, int strokeWidth) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(16));
        if (strokeWidth > 0) d.setStroke(strokeWidth, stroke);
        return d;
    }
    private void openSignIn() {
        Intent intent = new Intent(this, SignInActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent); finish();
    }
    private void installInsetPadding(View view) {
        final int left = view.getPaddingLeft(), top = view.getPaddingTop(), right = view.getPaddingRight(), bottom = view.getPaddingBottom();
        if (android.os.Build.VERSION.SDK_INT >= 20) view.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(left + insets.getSystemWindowInsetLeft(), top + insets.getSystemWindowInsetTop(), right + insets.getSystemWindowInsetRight(), bottom + insets.getSystemWindowInsetBottom());
            return insets;
        });
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }
    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
}
