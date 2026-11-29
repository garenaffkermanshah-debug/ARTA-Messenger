package org.arta.messenger.auth;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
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

/**
 * First ARTA email-OTP screen.
 *
 * This activity is intentionally not the launcher yet. It is an isolated
 * authentication screen while the legacy Telegram account/session model is
 * being replaced safely.
 */
public final class ArtaEmailLoginActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private EditText emailInput;
    private EditText codeInput;
    private Button primaryButton;
    private TextView statusView;
    private ArtaAuthManager authManager;
    private boolean waitingForCode;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = new ArtaAuthManager(
                getApplicationContext(),
                ArtaSupabaseConfig.PROJECT_URL,
                ArtaSupabaseConfig.PUBLISHABLE_KEY
        );
        buildScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(12, 13, 17));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(28), dp(44), dp(28), dp(32));
        scroll.addView(root);

        TextView emblem = new TextView(this);
        emblem.setText("ARTA");
        emblem.setTextColor(Color.rgb(205, 166, 92));
        emblem.setTextSize(34);
        emblem.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        emblem.setGravity(Gravity.CENTER);
        root.addView(emblem, matchWrap());

        TextView title = new TextView(this);
        title.setText("ورود به آرتا");
        title.setTextColor(Color.WHITE);
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = matchWrap();
        titleParams.topMargin = dp(18);
        root.addView(title, titleParams);

        TextView subtitle = new TextView(this);
        subtitle.setText("برای ورود، ایمیلت را وارد کن تا کد تأیید برایت ارسال شود.");
        subtitle.setTextColor(Color.rgb(175, 177, 185));
        subtitle.setTextSize(14);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(10);
        root.addView(subtitle, subtitleParams);

        emailInput = new EditText(this);
        emailInput.setSingleLine(true);
        emailInput.setTextColor(Color.WHITE);
        emailInput.setHintTextColor(Color.rgb(130, 132, 140));
        emailInput.setHint("آدرس ایمیل");
        emailInput.setTextSize(16);
        emailInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        styleField(emailInput);
        LinearLayout.LayoutParams fieldParams = matchWrap();
        fieldParams.topMargin = dp(34);
        root.addView(emailInput, fieldParams);

        codeInput = new EditText(this);
        codeInput.setSingleLine(true);
        codeInput.setTextColor(Color.WHITE);
        codeInput.setHintTextColor(Color.rgb(130, 132, 140));
        codeInput.setHint("کد ۶ رقمی ایمیل");
        codeInput.setTextSize(20);
        codeInput.setGravity(Gravity.CENTER);
        codeInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        codeInput.setLetterSpacing(0.25f);
        styleField(codeInput);
        LinearLayout.LayoutParams codeParams = matchWrap();
        codeParams.topMargin = dp(14);
        root.addView(codeInput, codeParams);
        codeInput.setVisibility(View.GONE);

        primaryButton = new Button(this);
        primaryButton.setText("ارسال کد تأیید");
        primaryButton.setTextColor(Color.rgb(20, 20, 20));
        primaryButton.setTextSize(15);
        primaryButton.setAllCaps(false);
        primaryButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        GradientDrawable buttonBg = new GradientDrawable();
        buttonBg.setColor(Color.rgb(205, 166, 92));
        buttonBg.setCornerRadius(dp(12));
        primaryButton.setBackground(buttonBg);
        LinearLayout.LayoutParams buttonParams = matchWrap();
        buttonParams.topMargin = dp(22);
        root.addView(primaryButton, buttonParams);
        primaryButton.setOnClickListener(v -> {
            if (waitingForCode) verifyCode();
            else requestCode();
        });

        statusView = new TextView(this);
        statusView.setTextColor(Color.rgb(205, 166, 92));
        statusView.setTextSize(13);
        statusView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = dp(18);
        root.addView(statusView, statusParams);

        TextView footer = new TextView(this);
        footer.setText("ارتباط امن با زیرساخت ARTA");
        footer.setTextColor(Color.rgb(105, 107, 115));
        footer.setTextSize(12);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = matchWrap();
        footerParams.topMargin = dp(42);
        root.addView(footer, footerParams);

        setContentView(scroll);
    }

    private void requestCode() {
        final String email = emailInput.getText().toString().trim();
        if (email.isEmpty()) {
            statusView.setText("ابتدا آدرس ایمیل را وارد کن.");
            return;
        }
        runNetwork("در حال ارسال کد…", () -> {
            authManager.requestEmailCode(email);
            mainHandler.post(() -> {
                waitingForCode = true;
                codeInput.setVisibility(View.VISIBLE);
                primaryButton.setText("تأیید کد و ورود");
                statusView.setText("اگر ایمیل معتبر باشد، کد تأیید برایت ارسال می‌شود.");
            });
        });
    }

    private void verifyCode() {
        final String email = emailInput.getText().toString().trim();
        final String code = codeInput.getText().toString().trim();
        if (!code.matches("[0-9]{6}")) {
            statusView.setText("کد باید دقیقاً ۶ رقم باشد.");
            return;
        }
        runNetwork("در حال بررسی کد…", () -> {
            JSONObject session = authManager.verifyEmailCode(email, code);
            if (session.optString("access_token").isEmpty()) {
                throw new IllegalStateException("پاسخ ورود کامل نیست.");
            }
            mainHandler.post(() -> {
                statusView.setText("ورود موفق بود؛ در حال باز کردن نمایه…");
                startActivity(new Intent(this, ArtaProfileActivity.class));
                finish();
            });
        });
    }

    private void runNetwork(String progress, CheckedTask task) {
        if (busy) return;
        busy = true;
        primaryButton.setEnabled(false);
        statusView.setText(progress);
        executor.execute(() -> {
            try {
                task.run();
            } catch (Exception e) {
                String message = e.getMessage();
                if (message == null || message.trim().isEmpty()) {
                    message = "خطای نامشخص در ارتباط با سرویس ورود.";
                }
                final String error = message;
                mainHandler.post(() -> statusView.setText("خطا: " + error));
            } finally {
                mainHandler.post(() -> {
                    busy = false;
                    if (!isFinishing()) primaryButton.setEnabled(true);
                });
            }
        });
    }

    private void styleField(EditText field) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(25, 27, 34));
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), Color.rgb(65, 61, 52));
        field.setBackground(background);
        field.setPadding(dp(16), dp(13), dp(16), dp(13));
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private interface CheckedTask {
        void run() throws Exception;
    }
}
