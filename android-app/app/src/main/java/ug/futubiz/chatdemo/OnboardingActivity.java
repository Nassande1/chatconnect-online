package ug.futubiz.chatdemo;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class OnboardingActivity extends Activity {
    private int page = 0;
    private LinearLayout root, dots;
    private ShapeMarkView illustration;
    private TextView heading, description, next;
    private Button skip;
    private final int[] marks = {ShapeMarkView.SPEECH, ShapeMarkView.LIGHTNING, ShapeMarkView.DOLLAR, ShapeMarkView.PROFILE};
    private final String[] titles = {
            "Make messaging meaningful",
            "Make room for productivity",
            "Grow your audience",
            "Plan your future profile"
    };
    private final String[] descriptions = {
            "Explore an idea for paid messaging that can help people value their time and expertise.",
            "Picture a focused space for useful conversations, learning and getting things done.",
            "Build a profile concept that helps an audience discover what you have to offer.",
            "Profiles and pricing are planned for a future version; they are not connected yet."
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        page = getSharedPreferences("onboarding", MODE_PRIVATE).getInt("page", 0);
        page = Math.max(0, Math.min(page, 3));
        buildScreen();
        renderPage();
    }

    private void buildScreen() {
        FrameLayout window = new FrameLayout(this);
        window.setBackgroundColor(Color.WHITE);
        installInsetPadding(window);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        window.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout pageFrame = new FrameLayout(this);
        pageFrame.setBackgroundColor(Color.WHITE);
        scroll.addView(pageFrame, new ScrollView.LayoutParams(-1, -2));

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(16), dp(24), dp(20));
        root.setBackgroundColor(Color.WHITE);
        pageFrame.addView(root, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        pageFrame.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int width = Math.min(right - left, dp(560));
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) root.getLayoutParams();
            if (lp.width != width) {
                lp.width = width;
                root.setLayoutParams(lp);
            }
        });

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView brand = text("ChatConnect", 18, 0xFF17251D, true);
        brand.setMinHeight(dp(48));
        top.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        skip = new Button(this);
        skip.setText("Skip"); skip.setAllCaps(false); skip.setTextColor(0xFF64716A);
        skip.setBackgroundColor(Color.TRANSPARENT);
        skip.setMinHeight(dp(48));
        skip.setPadding(dp(12), dp(6), dp(12), dp(6));
        skip.setOnClickListener(v -> finishOnboarding());
        top.addView(skip, new LinearLayout.LayoutParams(-2, -2));
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        illustration = new ShapeMarkView(this, marks[0]);
        center.addView(illustration, new LinearLayout.LayoutParams(dp(190), dp(190)));
        heading = text("", 27, 0xFF17251D, true);
        heading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams headingLp = new LinearLayout.LayoutParams(-1, -2);
        headingLp.topMargin = dp(24);
        center.addView(heading, headingLp);
        description = text("", 16, 0xFF64716A, false);
        description.setGravity(Gravity.CENTER);
        description.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(-1, -2);
        descLp.topMargin = dp(14);
        descLp.leftMargin = dp(6); descLp.rightMargin = dp(6);
        center.addView(description, descLp);
        LinearLayout.LayoutParams centerLp = new LinearLayout.LayoutParams(-1, -2);
        centerLp.topMargin = dp(12);
        centerLp.bottomMargin = dp(16);
        root.addView(center, centerLp);

        TextView disclaimer = text("Preview only — chat, profiles and payments are not connected.", 12, 0xFF89938D, false);
        disclaimer.setGravity(Gravity.CENTER);
        root.addView(disclaimer, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setMinimumHeight(dp(68));
        dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        bottom.addView(dots, new LinearLayout.LayoutParams(0, dp(56), 1));
        next = text("→", 30, 0xFFFFFFFF, true);
        next.setGravity(Gravity.CENTER);
        next.setMinWidth(dp(56));
        next.setMinHeight(dp(56));
        next.setPadding(dp(8), dp(4), dp(8), dp(4));
        android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(0xFF16A765);
        next.setBackground(circle);
        next.setOnClickListener(v -> {
            if (page < 3) { page++; getSharedPreferences("onboarding", MODE_PRIVATE).edit().putInt("page", page).apply(); renderPage(); } else finishOnboarding();
        });
        bottom.addView(next, new LinearLayout.LayoutParams(-2, -2));
        root.addView(bottom, new LinearLayout.LayoutParams(-1, -2));
        setContentView(window);
    }

    private void renderPage() {
        illustration.setKind(marks[page]);
        heading.setText(titles[page]);
        description.setText(descriptions[page]);
        skip.setVisibility(page == 3 ? View.INVISIBLE : View.VISIBLE);
        next.setText(page == 3 ? "✓" : "→");
        dots.removeAllViews();
        for (int i = 0; i < 4; i++) {
            View dot = new View(this);
            android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
            shape.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            shape.setColor(i == page ? 0xFF16A765 : 0xFFDCE4DE);
            dot.setBackground(shape);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(i == page ? 10 : 8), dp(i == page ? 10 : 8));
            lp.rightMargin = dp(9);
            dots.addView(dot, lp);
        }
    }

    private void finishOnboarding() {
        getSharedPreferences("onboarding", MODE_PRIVATE).edit().putBoolean("complete", true).remove("page").apply();
        startActivity(new Intent(this, HomeActivity.class));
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
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }
    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
}
