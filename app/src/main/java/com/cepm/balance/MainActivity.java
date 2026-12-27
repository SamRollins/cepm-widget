package com.cepm.balance;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Locale;

public class MainActivity extends Activity {

    private ScrollView rootScroll;
    private TextView tvHeaderTitle;
    private TextView tvInstalledVersion;
    private LinearLayout llUpdatesCard;
    private TextView tvUpdateStatus;
    private TextView tvUpdateNotes;
    private ProgressBar pbUpdateProgress;
    private TextView tvUpdateProgress;
    private Button btnUpdateAction;
    private Button btnCheckUpdates;
    private CheckBox cbIncludeBeta;

    private LinearLayout llConfigCard;
    private EditText etConfigMeter;
    private RadioButton rbConfigBar;
    private RadioButton rbConfigRadial;
    private TextView tvConfigError;
    private Button btnSaveConfig;

    private LinearLayout llWidgetsCard;
    private Button btnRefreshAll;
    private Button btnAddWidget;
    private TextView tvWidgetsEmpty;
    private LinearLayout llWidgetsContainer;

    private AppUpdater.ReleaseInfo latestRelease;
    private File downloadedApk;
    private boolean pendingInstallPermission;
    private boolean isBusy;
    private boolean isAppWidgetConfigureAction;
    private int configWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        rootScroll = findViewById(R.id.root_scroll);
        SystemBarInsets.apply(rootScroll);

        tvHeaderTitle = findViewById(R.id.tv_header_title);
        tvInstalledVersion = findViewById(R.id.tv_installed_version);
        llUpdatesCard = findViewById(R.id.ll_updates_card);
        tvUpdateStatus = findViewById(R.id.tv_update_status);
        tvUpdateNotes = findViewById(R.id.tv_update_notes);
        pbUpdateProgress = findViewById(R.id.pb_update_progress);
        tvUpdateProgress = findViewById(R.id.tv_update_progress);
        btnUpdateAction = findViewById(R.id.btn_update_action);
        btnCheckUpdates = findViewById(R.id.btn_check_updates);
        cbIncludeBeta = findViewById(R.id.cb_include_beta);
        cbIncludeBeta.setButtonTintList(ColorStateList.valueOf(getColor(R.color.cepm_sun_yellow)));
        cbIncludeBeta.setChecked(WidgetPrefs.isIncludeBeta(this));

        llConfigCard = findViewById(R.id.ll_config_card);
        etConfigMeter = findViewById(R.id.et_meter);
        rbConfigBar = findViewById(R.id.rb_style_bar);
        rbConfigRadial = findViewById(R.id.rb_style_radial);
        tvConfigError = findViewById(R.id.tv_config_error);
        btnSaveConfig = findViewById(R.id.btn_save);

        llWidgetsCard = findViewById(R.id.ll_widgets_card);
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
        btnSaveConfig.setOnClickListener(v -> saveConfiguredWidget());
        cbIncludeBeta.setOnCheckedChangeListener((buttonView, isChecked) -> {
            WidgetPrefs.setIncludeBeta(this, isChecked);
            if (!isBusy) checkForUpdates();
        });

        setupConfigureMode(getIntent());
        if (configWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            checkForUpdates();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        boolean wasConfigureMode = configWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID;
        setupConfigureMode(intent);
        if (wasConfigureMode && configWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            checkForUpdates();
        }
    }

    private void setupConfigureMode(Intent intent) {
        int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
        boolean configureAction = false;
        if (intent != null) {
            configureAction = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE.equals(intent.getAction());
            widgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
        }
        String existingMeter = widgetId == AppWidgetManager.INVALID_APPWIDGET_ID
                ? ""
                : WidgetPrefs.getMeterId(this, widgetId);

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID || !existingMeter.isEmpty()) {
            if (configureAction && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                Intent result = new Intent();
                result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                setResult(RESULT_OK, result);
            }
            isAppWidgetConfigureAction = false;
            showNormalMode();
            return;
        }

        setResult(RESULT_CANCELED);
        isAppWidgetConfigureAction = configureAction;
        configWidgetId = widgetId;
        tvHeaderTitle.setText(R.string.config_title);
        llConfigCard.setVisibility(View.VISIBLE);
        llUpdatesCard.setVisibility(View.GONE);
        llWidgetsCard.setVisibility(View.GONE);
        tvConfigError.setVisibility(View.GONE);

        etConfigMeter.setText("");
        if (WidgetState.STYLE_RADIAL.equals(WidgetPrefs.getStyle2x2(this, widgetId))) {
            rbConfigRadial.setChecked(true);
        } else {
            rbConfigBar.setChecked(true);
        }
        rootScroll.post(() -> rootScroll.scrollTo(0, 0));
    }

    private void showNormalMode() {
        configWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
        tvHeaderTitle.setText(R.string.app_name);
        llConfigCard.setVisibility(View.GONE);
        llUpdatesCard.setVisibility(View.VISIBLE);
        llWidgetsCard.setVisibility(View.VISIBLE);
        tvConfigError.setVisibility(View.GONE);
    }

    private void saveConfiguredWidget() {
        if (configWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return;
        String meterId = etConfigMeter.getText().toString().trim();
        if (meterId.isEmpty()) {
            tvConfigError.setText(R.string.config_meter_required);
            tvConfigError.setVisibility(View.VISIBLE);
            return;
        }
        tvConfigError.setVisibility(View.GONE);
        String style = rbConfigRadial.isChecked()
                ? WidgetState.STYLE_RADIAL
                : WidgetState.STYLE_BAR;

        int savedWidgetId = configWidgetId;
        boolean finishAfterSave = isAppWidgetConfigureAction;
        applyConfig(savedWidgetId, meterId, style);

        if (finishAfterSave) {
            Intent result = new Intent();
            result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, savedWidgetId);
            setResult(RESULT_OK, result);
            finish();
        } else {
            isAppWidgetConfigureAction = false;
            showNormalMode();
            checkForUpdates();
        }
    }

    private void applyConfig(int widgetId, String meterId, String style) {
        WidgetPrefs.saveConfig(this, widgetId, meterId, style);

        // Render immediately with current state and trigger background fetch.
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        BalanceWidgetProvider.renderWidget(this, manager, widgetId);
        BalanceWidgetProvider.refreshSingleAsync(this, widgetId);
        renderActiveWidgets();
    }

    private void showEditDialog(int widgetId) {
        WidgetState state = WidgetPrefs.load(this, widgetId);
        int pad = dp(20);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, dp(8), pad, 0);

        TextView tvMeterLabel = new TextView(this);
        tvMeterLabel.setText(R.string.config_meter_label);
        tvMeterLabel.setTextColor(getColor(R.color.cepm_sky_light));
        tvMeterLabel.setTextSize(13f);
        tvMeterLabel.setTypeface(null, Typeface.BOLD);
        container.addView(tvMeterLabel);

        EditText etMeter = new EditText(this);
        etMeter.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        etMeter.setSingleLine(true);
        etMeter.setHint(R.string.config_meter_hint);
        etMeter.setTextColor(getColor(R.color.widget_text));
        etMeter.setHintTextColor(getColor(R.color.widget_muted));
        etMeter.setTextSize(16f);
        etMeter.setBackgroundResource(R.drawable.input_bg);
        etMeter.setPadding(dp(14), 0, dp(14), 0);
        if (!state.meterId.isEmpty()) {
            etMeter.setText(state.meterId);
            etMeter.setSelection(state.meterId.length());
        }
        LinearLayout.LayoutParams meterLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        meterLp.topMargin = dp(8);
        etMeter.setLayoutParams(meterLp);
        container.addView(etMeter);

        TextView tvError = new TextView(this);
        tvError.setTextColor(getColor(R.color.cepm_amber_glow));
        tvError.setTextSize(13f);
        tvError.setVisibility(View.GONE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = dp(6);
        tvError.setLayoutParams(errLp);
        container.addView(tvError);

        TextView tvStyleLabel = new TextView(this);
        tvStyleLabel.setText(R.string.config_style_label);
        tvStyleLabel.setTextColor(getColor(R.color.cepm_sky_light));
        tvStyleLabel.setTextSize(13f);
        tvStyleLabel.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams styleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        styleLp.topMargin = dp(20);
        tvStyleLabel.setLayoutParams(styleLp);
        container.addView(tvStyleLabel);

        ColorStateList tint = ColorStateList.valueOf(getColor(R.color.cepm_sun_yellow));

        RadioGroup rgStyle = new RadioGroup(this);
        rgStyle.setOrientation(RadioGroup.VERTICAL);
        LinearLayout.LayoutParams rgLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rgLp.topMargin = dp(8);
        rgStyle.setLayoutParams(rgLp);

        RadioButton rbBar = new RadioButton(this);
        rbBar.setText(R.string.config_style_bar);
        rbBar.setTextColor(getColor(R.color.widget_text));
        rbBar.setTextSize(15f);
        rbBar.setButtonTintList(tint);
        rbBar.setPadding(dp(6), dp(8), dp(6), dp(8));

        RadioButton rbRadial = new RadioButton(this);
        rbRadial.setText(R.string.config_style_radial);
        rbRadial.setTextColor(getColor(R.color.widget_text));
        rbRadial.setTextSize(15f);
        rbRadial.setButtonTintList(tint);
        rbRadial.setPadding(dp(6), dp(8), dp(6), dp(8));

        rgStyle.addView(rbBar);
        rgStyle.addView(rbRadial);
        if (WidgetState.STYLE_RADIAL.equals(state.style2x2)) {
            rbRadial.setChecked(true);
        } else {
            rbBar.setChecked(true);
        }
        container.addView(rgStyle);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.config_edit_title)
                .setView(container)
                .setPositiveButton(R.string.config_save, null)
                .setNegativeButton(R.string.config_cancel, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String meterId = etMeter.getText().toString().trim();
                    if (meterId.isEmpty()) {
                        tvError.setText(R.string.config_meter_required);
                        tvError.setVisibility(View.VISIBLE);
                        return;
                    }
                    String style = rbRadial.isChecked()
                            ? WidgetState.STYLE_RADIAL
                            : WidgetState.STYLE_BAR;
                    applyConfig(widgetId, meterId, style);
                    dialog.dismiss();
                }));
        dialog.show();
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

        AppUpdater.checkForUpdate(this, cbIncludeBeta.isChecked(), new AppUpdater.CheckCallback() {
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
                    String notes = AppUpdater.formatReleaseNotes(release.body);
                    if (!notes.isEmpty()) {
                        tvUpdateNotes.setText(notes);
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
            btnConfig.setOnClickListener(v -> showEditDialog(widgetId));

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
