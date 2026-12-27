package com.cepm.balance;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Locale;

public class MainActivity extends Activity {

    private TextView tvInstalledVersion;
    private TextView tvUpdateStatus;
    private TextView tvUpdateNotes;
    private ProgressBar pbUpdateProgress;
    private TextView tvUpdateProgress;
    private Button btnUpdateAction;
    private Button btnCheckUpdates;

    private Button btnRefreshAll;
    private Button btnAddWidget;
    private TextView tvWidgetsEmpty;
    private LinearLayout llWidgetsContainer;

    private AppUpdater.ReleaseInfo latestRelease;
    private File downloadedApk;
    private boolean pendingInstallPermission;
    private boolean isBusy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBarInsets.apply(findViewById(R.id.root_scroll));

        tvInstalledVersion = findViewById(R.id.tv_installed_version);
        tvUpdateStatus = findViewById(R.id.tv_update_status);
        tvUpdateNotes = findViewById(R.id.tv_update_notes);
        pbUpdateProgress = findViewById(R.id.pb_update_progress);
        tvUpdateProgress = findViewById(R.id.tv_update_progress);
        btnUpdateAction = findViewById(R.id.btn_update_action);
        btnCheckUpdates = findViewById(R.id.btn_check_updates);

        btnRefreshAll = findViewById(R.id.btn_refresh_all);
        btnAddWidget = findViewById(R.id.btn_add_widget);
        tvWidgetsEmpty = findViewById(R.id.tv_widgets_empty);
        llWidgetsContainer = findViewById(R.id.ll_widgets_container);

        String version = AppUpdater.getInstalledVersionName(this);
        tvInstalledVersion.setText("v" + version);

        btnUpdateAction.setOnClickListener(v -> onUpdateButtonClicked());
        btnCheckUpdates.setOnClickListener(v -> checkForUpdates());
        btnRefreshAll.setOnClickListener(v -> refreshAllWidgets());
        btnAddWidget.setOnClickListener(v -> requestAddWidget());

        checkForUpdates();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderActiveWidgets();

        if (pendingInstallPermission && downloadedApk != null && downloadedApk.exists()) {
            pendingInstallPermission = false;
            if (getPackageManager().canRequestPackageInstalls()) {
                launchInstaller(downloadedApk);
            } else {
                tvUpdateStatus.setText(R.string.update_permission_needed);
                btnUpdateAction.setText(R.string.update_btn_install);
                btnUpdateAction.setVisibility(View.VISIBLE);
                btnUpdateAction.setEnabled(true);
            }
        }
    }

    private void onUpdateButtonClicked() {
        if (isBusy) return;

        if (downloadedApk != null && downloadedApk.exists()) {
            launchInstaller(downloadedApk);
        } else if (latestRelease != null && latestRelease.apkUrl != null && !latestRelease.apkUrl.isEmpty()) {
            startDownload(latestRelease);
        } else {
            checkForUpdates();
        }
    }

    private void checkForUpdates() {
        if (isBusy) return;
        isBusy = true;
        btnUpdateAction.setEnabled(false);
        btnCheckUpdates.setEnabled(false);
        btnCheckUpdates.setText(R.string.update_btn_checking);
        tvUpdateStatus.setText(R.string.update_status_checking);
        tvUpdateNotes.setVisibility(View.GONE);
        pbUpdateProgress.setVisibility(View.GONE);
        tvUpdateProgress.setVisibility(View.GONE);

        AppUpdater.checkForUpdate(this, new AppUpdater.CheckCallback() {
            @Override
            public void onResult(AppUpdater.ReleaseInfo release, boolean updateAvailable) {
                isBusy = false;
                btnCheckUpdates.setEnabled(true);
                btnCheckUpdates.setText(R.string.update_btn_check);
                if (updateAvailable) {
                    latestRelease = release;
                    downloadedApk = null;
                    String label = release.tagName.isEmpty() ? release.name : release.tagName;
                    tvUpdateStatus.setText(getString(R.string.update_status_available, label));
                    if (!release.body.isEmpty()) {
                        tvUpdateNotes.setText(release.body);
                        tvUpdateNotes.setVisibility(View.VISIBLE);
                    }
                    if (release.apkUrl.isEmpty()) {
                        tvUpdateStatus.setText(getString(R.string.update_status_no_apk, label));
                        latestRelease = null;
                        btnUpdateAction.setVisibility(View.GONE);
                    } else {
                        btnUpdateAction.setText(R.string.update_btn_download);
                        btnUpdateAction.setEnabled(true);
                        btnUpdateAction.setVisibility(View.VISIBLE);
                    }
                } else {
                    latestRelease = null;
                    downloadedApk = null;
                    String current = "v" + AppUpdater.getInstalledVersionName(MainActivity.this);
                    tvUpdateStatus.setText(getString(R.string.update_status_up_to_date, current));
                    btnUpdateAction.setVisibility(View.GONE);
                }
            }

            @Override
            public void onError(String message) {
                isBusy = false;
                btnCheckUpdates.setEnabled(true);
                btnCheckUpdates.setText(R.string.update_btn_check);
                btnUpdateAction.setVisibility(View.GONE);
                tvUpdateStatus.setText(message);
            }
        });
    }

    private void startDownload(AppUpdater.ReleaseInfo release) {
        isBusy = true;
        btnUpdateAction.setEnabled(false);
        btnCheckUpdates.setEnabled(false);
        btnUpdateAction.setText(R.string.update_btn_downloading);
        tvUpdateStatus.setText(getString(R.string.update_status_downloading, release.tagName));
        pbUpdateProgress.setVisibility(View.VISIBLE);
        pbUpdateProgress.setIndeterminate(true);
        tvUpdateProgress.setVisibility(View.VISIBLE);
        tvUpdateProgress.setText(R.string.update_progress_starting);

        AppUpdater.downloadApk(this, release, new AppUpdater.DownloadCallback() {
            @Override
            public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                if (percent >= 0) {
                    pbUpdateProgress.setIndeterminate(false);
                    pbUpdateProgress.setProgress(percent);
                    tvUpdateProgress.setText(String.format(
                            Locale.getDefault(),
                            "%d%% · %s / %s",
                            percent,
                            formatSize(downloadedBytes),
                            formatSize(totalBytes)));
                } else {
                    pbUpdateProgress.setIndeterminate(true);
                    tvUpdateProgress.setText(formatSize(downloadedBytes));
                }
            }

            @Override
            public void onComplete(File apkFile) {
                isBusy = false;
                downloadedApk = apkFile;
                btnCheckUpdates.setEnabled(true);
                pbUpdateProgress.setIndeterminate(false);
                pbUpdateProgress.setProgress(100);
                tvUpdateStatus.setText(R.string.update_status_ready);
                btnUpdateAction.setText(R.string.update_btn_install);
                btnUpdateAction.setVisibility(View.VISIBLE);
                btnUpdateAction.setEnabled(true);
                launchInstaller(apkFile);
            }

            @Override
            public void onError(String message) {
                isBusy = false;
                btnCheckUpdates.setEnabled(true);
                pbUpdateProgress.setVisibility(View.GONE);
                tvUpdateProgress.setVisibility(View.GONE);
                tvUpdateStatus.setText(message);
                btnUpdateAction.setText(R.string.update_btn_download);
                btnUpdateAction.setVisibility(View.VISIBLE);
                btnUpdateAction.setEnabled(true);
            }
        });
    }

    private void launchInstaller(File apkFile) {
        boolean launched = AppUpdater.installApk(this, apkFile);
        if (!launched) {
            pendingInstallPermission = true;
            tvUpdateStatus.setText(R.string.update_permission_needed);
        }
    }

    private void requestAddWidget() {
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        if (!manager.isRequestPinAppWidgetSupported()) {
            Toast.makeText(this, R.string.main_add_widget_unsupported, Toast.LENGTH_LONG).show();
            return;
        }
        ComponentName provider = new ComponentName(this, BalanceWidgetProvider.class);
        boolean requested = manager.requestPinAppWidget(provider, null, null);
        if (!requested) {
            Toast.makeText(this, R.string.main_add_widget_unsupported, Toast.LENGTH_LONG).show();
        }
    }

    private void refreshAllWidgets() {
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        int[] ids = manager.getAppWidgetIds(new ComponentName(this, BalanceWidgetProvider.class));
        for (int id : ids) {
            BalanceWidgetProvider.refreshSingleAsync(this, id);
        }
        tvWidgetsEmpty.setVisibility(View.GONE);
        renderActiveWidgets();
    }

    private void renderActiveWidgets() {
        llWidgetsContainer.removeAllViews();
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        int[] ids = manager.getAppWidgetIds(new ComponentName(this, BalanceWidgetProvider.class));

        if (ids == null || ids.length == 0) {
            tvWidgetsEmpty.setVisibility(View.VISIBLE);
            btnRefreshAll.setVisibility(View.GONE);
            return;
        }

        tvWidgetsEmpty.setVisibility(View.GONE);
        btnRefreshAll.setVisibility(View.VISIBLE);

        int pad = dp(12);
        for (int i = 0; i < ids.length; i++) {
            int widgetId = ids[i];
            WidgetState state = WidgetPrefs.load(this, widgetId);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.input_bg);
            row.setPadding(pad, pad, pad, pad);

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) rowLp.topMargin = dp(10);
            row.setLayoutParams(rowLp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView title = new TextView(this);
            String meterLabel = state.meterId.isEmpty()
                    ? getString(R.string.main_widget_unconfigured)
                    : getString(R.string.main_widget_meter, state.meterId);
            title.setText(meterLabel);
            title.setTextColor(getColor(R.color.widget_text));
            title.setTextSize(15f);
            title.setTypeface(null, Typeface.BOLD);

            TextView subtitle = new TextView(this);
            String balanceText = state.balance.isEmpty() ? "—" : state.balance + " kWh";
            String styleText = WidgetState.STYLE_RADIAL.equals(state.style2x2) ? "Radial" : "Barra";
            subtitle.setText(balanceText + " · " + styleText);
            subtitle.setTextColor(getColor(
                    state.hasAlert() ? R.color.cepm_amber_glow : R.color.widget_sub));
            subtitle.setTextSize(13f);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2);
            subtitle.setLayoutParams(subLp);

            info.addView(title);
            info.addView(subtitle);

            Button btnConfig = new Button(this);
            btnConfig.setText(R.string.main_widget_configure);
            btnConfig.setAllCaps(false);
            btnConfig.setTextColor(getColor(R.color.cepm_sky_light));
            btnConfig.setTextSize(12f);
            btnConfig.setTypeface(null, Typeface.BOLD);
            btnConfig.setBackgroundResource(R.drawable.pill_mini_bg);
            btnConfig.setPadding(dp(12), dp(6), dp(12), dp(6));
            btnConfig.setMinHeight(0);
            btnConfig.setMinimumHeight(0);
            btnConfig.setOnClickListener(v -> {
                Intent intent = new Intent(this, WidgetConfigActivity.class);
                intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                startActivity(intent);
            });

            row.addView(info);
            row.addView(btnConfig);
            llWidgetsContainer.addView(row);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.getDefault(), "%.0f KB", kb);
        double mb = kb / 1024.0;
        return String.format(Locale.getDefault(), "%.1f MB", mb);
    }
}
