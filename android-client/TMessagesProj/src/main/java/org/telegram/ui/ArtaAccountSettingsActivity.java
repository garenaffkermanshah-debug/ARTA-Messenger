package org.telegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import org.arta.messenger.auth.ArtaAuthManager;
import org.arta.messenger.auth.ArtaSettingsRepository;
import org.arta.messenger.auth.ArtaSupabaseConfig;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Switch;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ARTA account privacy and notification preferences.
 * Uses Telegram-native list cells while persisting values in ARTA's Supabase.
 */
public class ArtaAccountSettingsActivity extends BaseFragment {
    private static final int NOTIFICATIONS = 0;
    private static final int READ_RECEIPTS = 1;
    private static final int ONLINE_STATUS = 2;
    private static final int MESSAGE_REQUESTS = 3;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final boolean[] values = new boolean[] { true, true, true, true };
    private final TextCheckCell[] cells = new TextCheckCell[4];
    private boolean loading = true;
    private boolean destroyed;

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        actionBar.setBackButtonImage(org.telegram.messenger.R.drawable.ic_ab_back);
        actionBar.setTitle("حریم خصوصی و اعلان‌ها");
        actionBar.setActionBarMenuOnItemClick(new org.telegram.ui.ActionBar.ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) finishFragment();
            }
        });

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        HeaderCell privacyHeader = new HeaderCell(context);
        privacyHeader.setText("حریم خصوصی", false);
        content.addView(privacyHeader, LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        addSettingRow(context, content, READ_RECEIPTS, "رسید خوانده‌شدن پیام‌ها");
        addSettingRow(context, content, ONLINE_STATUS, "نمایش وضعیت آنلاین");
        addSettingRow(context, content, MESSAGE_REQUESTS, "دریافت درخواست پیام");
        content.addView(new ShadowSectionCell(context), LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT, 12));

        HeaderCell notificationHeader = new HeaderCell(context);
        notificationHeader.setText("اعلان‌ها", false);
        content.addView(notificationHeader, LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        addSettingRow(context, content, NOTIFICATIONS, "فعال‌بودن اعلان‌ها");
        content.addView(new ShadowSectionCell(context), LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT, 12));

        fragmentView = scroll;
        loadSettings();
        return fragmentView;
    }

    private void addSettingRow(Context context, LinearLayout parent, int key, String title) {
        TextCheckCell cell = new TextCheckCell(context);
        cell.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        cell.setTextAndCheck(title, values[key], key != MESSAGE_REQUESTS);
        cell.getCheckBox().setOnCheckedChangeListener((button, checked) -> {
            if (loading || destroyed) return;
            values[key] = checked;
            saveSettings();
        });
        cell.setOnClickListener(v -> cell.getCheckBox().setChecked(
                !cell.getCheckBox().isChecked(), true));
        cells[key] = cell;
        parent.addView(cell, LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT, 64));
    }

    private void loadSettings() {
        executor.execute(() -> {
            try {
                ArtaAuthManager auth = new ArtaAuthManager(
                        ApplicationLoader.applicationContext, ArtaSupabaseConfig.PROJECT_URL,
                        ArtaSupabaseConfig.PUBLISHABLE_KEY);
                JSONObject session = auth.getValidSession();
                if (session == null) throw new IllegalStateException("ابتدا باید وارد حساب ARTA شوید.");
                JSONObject user = session.optJSONObject("user");
                String userId = user == null ? "" : user.optString("id", "");
                ArtaSettingsRepository repository = new ArtaSettingsRepository(
                        ArtaSupabaseConfig.PROJECT_URL, ArtaSupabaseConfig.PUBLISHABLE_KEY);
                JSONObject settings = repository.getMySettings(
                        session.optString("access_token"), userId);
                boolean[] loaded = new boolean[] {
                        settings.optBoolean("notifications_enabled", true),
                        settings.optBoolean("read_receipts_enabled", true),
                        settings.optBoolean("show_online_status", true),
                        settings.optBoolean("allow_message_requests", true)
                };
                AndroidUtilities.runOnUIThread(() -> {
                    if (destroyed) return;
                    for (int i = 0; i < values.length; i++) {
                        values[i] = loaded[i];
                        Switch toggle = cells[i].getCheckBox();
                        toggle.setOnCheckedChangeListener(null);
                        toggle.setChecked(loaded[i], false);
                        final int index = i;
                        toggle.setOnCheckedChangeListener((button, checked) -> {
                            if (loading || destroyed) return;
                            values[index] = checked;
                            saveSettings();
                        });
                    }
                    loading = false;
                });
            } catch (Exception e) {
                FileLog.e(e);
                AndroidUtilities.runOnUIThread(() -> {
                    if (!destroyed) {
                        loading = false;
                        Toast.makeText(getParentActivity(),
                                "بارگذاری تنظیمات ARTA ناموفق بود. ورود و اتصال اینترنت را بررسی کنید.",
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void saveSettings() {
        final boolean notifications = values[NOTIFICATIONS];
        final boolean receipts = values[READ_RECEIPTS];
        final boolean online = values[ONLINE_STATUS];
        final boolean requests = values[MESSAGE_REQUESTS];
        executor.execute(() -> {
            try {
                ArtaAuthManager auth = new ArtaAuthManager(
                        ApplicationLoader.applicationContext, ArtaSupabaseConfig.PROJECT_URL,
                        ArtaSupabaseConfig.PUBLISHABLE_KEY);
                JSONObject session = auth.getValidSession();
                if (session == null) throw new IllegalStateException("No ARTA session");
                JSONObject user = session.optJSONObject("user");
                String userId = user == null ? "" : user.optString("id", "");
                ArtaSettingsRepository repository = new ArtaSettingsRepository(
                        ArtaSupabaseConfig.PROJECT_URL, ArtaSupabaseConfig.PUBLISHABLE_KEY);
                repository.saveMySettings(session.optString("access_token"), userId,
                        notifications, receipts, online, requests);
            } catch (Exception e) {
                FileLog.e(e);
                AndroidUtilities.runOnUIThread(() -> {
                    if (!destroyed && getParentActivity() != null) {
                        Toast.makeText(getParentActivity(),
                                "ذخیره تنظیمات انجام نشد؛ اتصال اینترنت را بررسی کنید.",
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    @Override
    public void onFragmentDestroy() {
        destroyed = true;
        executor.shutdownNow();
        super.onFragmentDestroy();
    }
}
