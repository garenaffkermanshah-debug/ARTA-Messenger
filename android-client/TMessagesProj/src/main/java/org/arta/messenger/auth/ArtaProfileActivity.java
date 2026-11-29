package org.arta.messenger.auth;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** First-run profile setup and self-profile editor for ARTA accounts. */
public final class ArtaProfileActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private ArtaAuthManager auth;
    private ArtaProfileRepository profiles;
    private EditText username, displayName, bio, avatarUrl;
    private TextView status;
    private Button save;
    private boolean busy;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        auth = new ArtaAuthManager(getApplicationContext(),
                ArtaSupabaseConfig.PROJECT_URL, ArtaSupabaseConfig.PUBLISHABLE_KEY);
        profiles = new ArtaProfileRepository(
                ArtaSupabaseConfig.PROJECT_URL, ArtaSupabaseConfig.PUBLISHABLE_KEY);
        buildUi();
        loadProfile();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(12, 13, 17));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(36), dp(24), dp(28));
        scroll.addView(root);

        TextView brand = new TextView(this);
        brand.setText("ARTA");
        brand.setTextColor(Color.rgb(205, 166, 92));
        brand.setTextSize(30);
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand, params());

        TextView heading = new TextView(this);
        heading.setText("ساخت نمایه آرتا");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(23);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hp = params(); hp.topMargin = dp(18);
        root.addView(heading, hp);

        TextView hint = new TextView(this);
        hint.setText("نام کاربری و اطلاعاتی را که دیگران در آرتا می‌بینند وارد کن.");
        hint.setTextColor(Color.rgb(175, 177, 185));
        hint.setTextSize(14);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tip = params(); tip.topMargin = dp(8);
        root.addView(hint, tip);

        username = field(root, "نام کاربری (۳ تا ۳۲ حرف انگلیسی، عدد یا _)");
        displayName = field(root, "نام نمایشی");
        bio = field(root, "درباره من (حداکثر ۱۶۰ حرف)");
        bio.setMinLines(3); bio.setGravity(Gravity.TOP | Gravity.START);
        avatarUrl = field(root, "آدرس تصویر پروفایل (اختیاری)");

        save = new Button(this);
        save.setText("ذخیره نمایه");
        save.setAllCaps(false);
        save.setTextColor(Color.rgb(20, 20, 20));
        save.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(205, 166, 92)); bg.setCornerRadius(dp(12));
        save.setBackground(bg);
        LinearLayout.LayoutParams bp = params(); bp.topMargin = dp(22);
        root.addView(save, bp);
        save.setOnClickListener(v -> saveProfile());

        status = new TextView(this);
        status.setTextColor(Color.rgb(205, 166, 92));
        status.setTextSize(13); status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = params(); sp.topMargin = dp(16);
        root.addView(status, sp);
        setContentView(scroll);
    }

    private EditText field(LinearLayout root, String hint) {
        EditText e = new EditText(this);
        e.setSingleLine(false);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.rgb(130, 132, 140));
        e.setHint(hint); e.setTextSize(15);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(25, 27, 34)); bg.setCornerRadius(dp(11));
        bg.setStroke(dp(1), Color.rgb(65, 61, 52));
        e.setBackground(bg); e.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams p = params(); p.topMargin = dp(15);
        root.addView(e, p);
        return e;
    }

    private void loadProfile() {
        run("در حال دریافت اطلاعات حساب…", () -> {
            JSONObject session = auth.getValidSession();
            if (session == null) throw new IllegalStateException("نشست معتبر پیدا نشد؛ ابتدا وارد آرتا شو.");
            String token = session.optString("access_token");
            JSONObject user = session.optJSONObject("user");
            String id = user == null ? "" : user.optString("id", "");
            if (id.isEmpty()) throw new IllegalStateException("شناسه حساب در پاسخ ورود موجود نیست.");
            ArtaProfile p = profiles.getMyProfile(token, id);
            main.post(() -> {
                if (p != null) {
                    username.setText(p.getUsername());
                    displayName.setText(p.getDisplayName());
                    bio.setText(p.getBio());
                    avatarUrl.setText(p.getAvatarUrl());
                    status.setText("نمایه حساب بارگذاری شد.");
                } else {
                    status.setText("نمایه هنوز ساخته نشده؛ اطلاعات را وارد و ذخیره کن.");
                }
            });
        });
    }

    private void saveProfile() {
        final String u = username.getText().toString().trim();
        final String d = displayName.getText().toString().trim();
        final String b = bio.getText().toString().trim();
        final String a = avatarUrl.getText().toString().trim();
        run("در حال ذخیره نمایه…", () -> {
            JSONObject session = auth.getValidSession();
            if (session == null) throw new IllegalStateException("نشست معتبر نیست؛ دوباره وارد شو.");
            JSONObject user = session.optJSONObject("user");
            String id = user == null ? "" : user.optString("id", "");
            ArtaProfile saved = profiles.updateMyProfile(
                    session.optString("access_token"), id, u, d, a, b);
            main.post(() -> status.setText("نمایه آرتا ذخیره شد: @" + saved.getUsername()));
        });
    }

    private void run(String progress, Task task) {
        if (busy) return;
        busy = true; save.setEnabled(false); status.setText(progress);
        executor.execute(() -> {
            try { task.run(); }
            catch (Exception e) {
                String msg = e.getMessage() == null ? "خطای نامشخص" : e.getMessage();
                main.post(() -> status.setText("خطا: " + msg));
            } finally {
                main.post(() -> { busy = false; if (!isFinishing()) save.setEnabled(true); });
            }
        });
    }

    private LinearLayout.LayoutParams params() {
        return new LinearLayout.LayoutParams(-1, -2);
    }
    private int dp(float v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }
    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
    private interface Task { void run() throws Exception; }
}
