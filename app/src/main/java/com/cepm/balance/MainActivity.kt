package com.cepm.balance

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var rootScroll: ScrollView
    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvInstalledVersion: TextView
    private lateinit var llUpdatesCard: LinearLayout
    private lateinit var tvUpdateStatus: TextView
    private lateinit var tvUpdateNotes: TextView
    private lateinit var pbUpdateProgress: ProgressBar
    private lateinit var tvUpdateProgress: TextView
    private lateinit var btnUpdateAction: Button
    private lateinit var btnCheckUpdates: Button
    private lateinit var cbIncludeBeta: CheckBox

    private lateinit var llConfigCard: LinearLayout
    private lateinit var etConfigMeter: EditText
    private lateinit var rbConfigBar: RadioButton
    private lateinit var rbConfigRadial: RadioButton
    private lateinit var tvConfigError: TextView
    private lateinit var btnSaveConfig: Button

    private lateinit var llWidgetsCard: LinearLayout
    private lateinit var btnRefreshAll: Button
    private lateinit var btnAddWidget: Button
    private lateinit var tvWidgetsEmpty: TextView
    private lateinit var llWidgetsContainer: LinearLayout

    private var latestRelease: AppUpdater.ReleaseInfo? = null
    private var downloadedApk: File? = null
    private var pendingInstallPermission = false
    private var isBusy = false
    private var isAppWidgetConfigureAction = false
    private var configWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        rootScroll = findViewById(R.id.root_scroll)
        SystemBarInsets.apply(rootScroll)

        tvHeaderTitle = findViewById(R.id.tv_header_title)
        tvInstalledVersion = findViewById(R.id.tv_installed_version)
        llUpdatesCard = findViewById(R.id.ll_updates_card)
        tvUpdateStatus = findViewById(R.id.tv_update_status)
        tvUpdateNotes = findViewById(R.id.tv_update_notes)
        pbUpdateProgress = findViewById(R.id.pb_update_progress)
        tvUpdateProgress = findViewById(R.id.tv_update_progress)
        btnUpdateAction = findViewById(R.id.btn_update_action)
        btnCheckUpdates = findViewById(R.id.btn_check_updates)
        cbIncludeBeta = findViewById(R.id.cb_include_beta)
        cbIncludeBeta.buttonTintList = ColorStateList.valueOf(getColor(R.color.cepm_sun_yellow))
        cbIncludeBeta.isChecked = WidgetPrefs.isIncludeBeta(this)

        llConfigCard = findViewById(R.id.ll_config_card)
        etConfigMeter = findViewById(R.id.et_meter)
        rbConfigBar = findViewById(R.id.rb_style_bar)
        rbConfigRadial = findViewById(R.id.rb_style_radial)
        tvConfigError = findViewById(R.id.tv_config_error)
        btnSaveConfig = findViewById(R.id.btn_save)

        llWidgetsCard = findViewById(R.id.ll_widgets_card)
        btnRefreshAll = findViewById(R.id.btn_refresh_all)
        btnAddWidget = findViewById(R.id.btn_add_widget)
        tvWidgetsEmpty = findViewById(R.id.tv_widgets_empty)
        llWidgetsContainer = findViewById(R.id.ll_widgets_container)

        val version = AppUpdater.getInstalledVersionName(this)
        tvInstalledVersion.text = "v$version"

        btnUpdateAction.setOnClickListener { onUpdateButtonClicked() }
        btnCheckUpdates.setOnClickListener { checkForUpdates() }
        btnRefreshAll.setOnClickListener { refreshAllWidgets() }
        btnAddWidget.setOnClickListener { requestAddWidget() }
        btnSaveConfig.setOnClickListener { saveConfiguredWidget() }
        cbIncludeBeta.setOnCheckedChangeListener { _, isChecked ->
            WidgetPrefs.setIncludeBeta(this, isChecked)
            if (!isBusy) checkForUpdates()
        }

        setupConfigureMode(intent)
        if (configWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            checkForUpdates()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val wasConfigureMode = configWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
        setupConfigureMode(intent)
        if (wasConfigureMode && configWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            checkForUpdates()
        }
    }

    private fun setupConfigureMode(intent: Intent?) {
        var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        var configureAction = false
        if (intent != null) {
            configureAction = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE == intent.action
            widgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
        }
        val existingMeter = if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) ""
        else WidgetPrefs.getMeterId(this, widgetId)

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID || existingMeter.isNotEmpty()) {
            if (configureAction && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val result = Intent()
                result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                setResult(RESULT_OK, result)
            }
            isAppWidgetConfigureAction = false
            showNormalMode()
            return
        }

        setResult(RESULT_CANCELED)
        isAppWidgetConfigureAction = configureAction
        configWidgetId = widgetId
        tvHeaderTitle.setText(R.string.config_title)
        llConfigCard.visibility = View.VISIBLE
        llUpdatesCard.visibility = View.GONE
        llWidgetsCard.visibility = View.GONE
        tvConfigError.visibility = View.GONE

        etConfigMeter.setText("")
        if (WidgetState.STYLE_RADIAL == WidgetPrefs.getStyle2x2(this, widgetId)) {
            rbConfigRadial.isChecked = true
        } else {
            rbConfigBar.isChecked = true
        }
        rootScroll.post { rootScroll.scrollTo(0, 0) }
    }

    private fun showNormalMode() {
        configWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        tvHeaderTitle.setText(R.string.app_name)
        llConfigCard.visibility = View.GONE
        llUpdatesCard.visibility = View.VISIBLE
        llWidgetsCard.visibility = View.VISIBLE
        tvConfigError.visibility = View.GONE
    }

    private fun saveConfiguredWidget() {
        if (configWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val meterId = etConfigMeter.text.toString().trim()
        if (meterId.isEmpty()) {
            tvConfigError.setText(R.string.config_meter_required)
            tvConfigError.visibility = View.VISIBLE
            return
        }
        tvConfigError.visibility = View.GONE
        val style = if (rbConfigRadial.isChecked) WidgetState.STYLE_RADIAL else WidgetState.STYLE_BAR

        val savedWidgetId = configWidgetId
        val finishAfterSave = isAppWidgetConfigureAction
        applyConfig(savedWidgetId, meterId, style)

        if (finishAfterSave) {
            val result = Intent()
            result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, savedWidgetId)
            setResult(RESULT_OK, result)
            finish()
        } else {
            isAppWidgetConfigureAction = false
            showNormalMode()
            checkForUpdates()
        }
    }

    private fun applyConfig(widgetId: Int, meterId: String, style: String) {
        WidgetPrefs.saveConfig(this, widgetId, meterId, style)

        // Render immediately with current state and trigger background fetch.
        val manager = AppWidgetManager.getInstance(this)
        BalanceWidgetProvider.renderWidget(this, manager, widgetId)
        BalanceWidgetProvider.refreshSingleAsync(this, widgetId)
        renderActiveWidgets()
    }

    private fun showEditDialog(widgetId: Int) {
        val state = WidgetPrefs.load(this, widgetId)
        val pad = dp(20)

        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        container.setPadding(pad, dp(8), pad, 0)

        val tvMeterLabel = TextView(this)
        tvMeterLabel.setText(R.string.config_meter_label)
        tvMeterLabel.setTextColor(getColor(R.color.cepm_sky_light))
        tvMeterLabel.textSize = 13f
        tvMeterLabel.setTypeface(null, Typeface.BOLD)
        container.addView(tvMeterLabel)

        val etMeter = EditText(this)
        etMeter.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        etMeter.isSingleLine = true
        etMeter.setHint(R.string.config_meter_hint)
        etMeter.setTextColor(getColor(R.color.widget_text))
        etMeter.setHintTextColor(getColor(R.color.widget_muted))
        etMeter.textSize = 16f
        etMeter.setBackgroundResource(R.drawable.input_bg)
        etMeter.setPadding(dp(14), 0, dp(14), 0)
        if (state.meterId.isNotEmpty()) {
            etMeter.setText(state.meterId)
            etMeter.setSelection(state.meterId.length)
        }
        val meterLp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52))
        meterLp.topMargin = dp(8)
        etMeter.layoutParams = meterLp
        container.addView(etMeter)

        val tvError = TextView(this)
        tvError.setTextColor(getColor(R.color.cepm_amber_glow))
        tvError.textSize = 13f
        tvError.visibility = View.GONE
        val errLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        errLp.topMargin = dp(6)
        tvError.layoutParams = errLp
        container.addView(tvError)

        val tvStyleLabel = TextView(this)
        tvStyleLabel.setText(R.string.config_style_label)
        tvStyleLabel.setTextColor(getColor(R.color.cepm_sky_light))
        tvStyleLabel.textSize = 13f
        tvStyleLabel.setTypeface(null, Typeface.BOLD)
        val styleLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        styleLp.topMargin = dp(20)
        tvStyleLabel.layoutParams = styleLp
        container.addView(tvStyleLabel)

        val tint = ColorStateList.valueOf(getColor(R.color.cepm_sun_yellow))

        val rgStyle = RadioGroup(this)
        rgStyle.orientation = RadioGroup.VERTICAL
        val rgLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        rgLp.topMargin = dp(8)
        rgStyle.layoutParams = rgLp

        val rbBar = RadioButton(this)
        rbBar.setText(R.string.config_style_bar)
        rbBar.setTextColor(getColor(R.color.widget_text))
        rbBar.textSize = 15f
        rbBar.buttonTintList = tint
        rbBar.setPadding(dp(6), dp(8), dp(6), dp(8))

        val rbRadial = RadioButton(this)
        rbRadial.setText(R.string.config_style_radial)
        rbRadial.setTextColor(getColor(R.color.widget_text))
        rbRadial.textSize = 15f
        rbRadial.buttonTintList = tint
        rbRadial.setPadding(dp(6), dp(8), dp(6), dp(8))

        rgStyle.addView(rbBar)
        rgStyle.addView(rbRadial)
        if (WidgetState.STYLE_RADIAL == state.style2x2) {
            rbRadial.isChecked = true
        } else {
            rbBar.isChecked = true
        }
        container.addView(rgStyle)

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.config_edit_title)
            .setView(container)
            .setPositiveButton(R.string.config_save, null)
            .setNegativeButton(R.string.config_cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val meterId = etMeter.text.toString().trim()
                if (meterId.isEmpty()) {
                    tvError.setText(R.string.config_meter_required)
                    tvError.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                val style = if (rbRadial.isChecked) WidgetState.STYLE_RADIAL else WidgetState.STYLE_BAR
                applyConfig(widgetId, meterId, style)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    override fun onResume() {
        super.onResume()
        renderActiveWidgets()

        val apk = downloadedApk
        if (pendingInstallPermission && apk != null && apk.exists()) {
            pendingInstallPermission = false
            if (packageManager.canRequestPackageInstalls()) {
                launchInstaller(apk)
            } else {
                tvUpdateStatus.setText(R.string.update_permission_needed)
                btnUpdateAction.setText(R.string.update_btn_install)
                btnUpdateAction.visibility = View.VISIBLE
                btnUpdateAction.isEnabled = true
            }
        }
    }

    private fun onUpdateButtonClicked() {
        if (isBusy) return

        val apk = downloadedApk
        val release = latestRelease
        if (apk != null && apk.exists()) {
            launchInstaller(apk)
        } else if (release != null && release.apkUrl.isNotEmpty()) {
            startDownload(release)
        } else {
            checkForUpdates()
        }
    }

    private fun checkForUpdates() {
        if (isBusy) return
        isBusy = true
        btnUpdateAction.isEnabled = false
        btnCheckUpdates.isEnabled = false
        btnCheckUpdates.setText(R.string.update_btn_checking)
        tvUpdateStatus.setText(R.string.update_status_checking)
        tvUpdateNotes.visibility = View.GONE
        pbUpdateProgress.visibility = View.GONE
        tvUpdateProgress.visibility = View.GONE

        AppUpdater.checkForUpdate(
            this,
            cbIncludeBeta.isChecked,
            object : AppUpdater.CheckCallback {
                override fun onResult(release: AppUpdater.ReleaseInfo, updateAvailable: Boolean) {
                    isBusy = false
                    btnCheckUpdates.isEnabled = true
                    btnCheckUpdates.setText(R.string.update_btn_check)
                    if (updateAvailable) {
                        latestRelease = release
                        downloadedApk = null
                        val label = if (release.tagName.isEmpty()) release.name else release.tagName
                        tvUpdateStatus.text = getString(R.string.update_status_available, label)
                        val notes = AppUpdater.formatReleaseNotes(release.body)
                        if (notes.isNotEmpty()) {
                            tvUpdateNotes.text = notes
                            tvUpdateNotes.visibility = View.VISIBLE
                        }
                        if (release.apkUrl.isEmpty()) {
                            tvUpdateStatus.text = getString(R.string.update_status_no_apk, label)
                            latestRelease = null
                            btnUpdateAction.visibility = View.GONE
                        } else {
                            btnUpdateAction.setText(R.string.update_btn_download)
                            btnUpdateAction.isEnabled = true
                            btnUpdateAction.visibility = View.VISIBLE
                        }
                    } else {
                        latestRelease = null
                        downloadedApk = null
                        val current = "v" + AppUpdater.getInstalledVersionName(this@MainActivity)
                        tvUpdateStatus.text = getString(R.string.update_status_up_to_date, current)
                        btnUpdateAction.visibility = View.GONE
                    }
                }

                override fun onError(message: String) {
                    isBusy = false
                    btnCheckUpdates.isEnabled = true
                    btnCheckUpdates.setText(R.string.update_btn_check)
                    btnUpdateAction.visibility = View.GONE
                    tvUpdateStatus.text = message
                }
            }
        )
    }

    private fun startDownload(release: AppUpdater.ReleaseInfo) {
        isBusy = true
        btnUpdateAction.isEnabled = false
        btnCheckUpdates.isEnabled = false
        btnUpdateAction.setText(R.string.update_btn_downloading)
        tvUpdateStatus.text = getString(R.string.update_status_downloading, release.tagName)
        pbUpdateProgress.visibility = View.VISIBLE
        pbUpdateProgress.isIndeterminate = true
        tvUpdateProgress.visibility = View.VISIBLE
        tvUpdateProgress.setText(R.string.update_progress_starting)

        AppUpdater.downloadApk(this, release, object : AppUpdater.DownloadCallback {
            override fun onProgress(percent: Int, downloadedBytes: Long, totalBytes: Long) {
                if (percent >= 0) {
                    pbUpdateProgress.isIndeterminate = false
                    pbUpdateProgress.progress = percent
                    tvUpdateProgress.text = String.format(
                        Locale.getDefault(),
                        "%d%% · %s / %s",
                        percent,
                        formatSize(downloadedBytes),
                        formatSize(totalBytes)
                    )
                } else {
                    pbUpdateProgress.isIndeterminate = true
                    tvUpdateProgress.text = formatSize(downloadedBytes)
                }
            }

            override fun onComplete(apkFile: File) {
                isBusy = false
                downloadedApk = apkFile
                btnCheckUpdates.isEnabled = true
                pbUpdateProgress.isIndeterminate = false
                pbUpdateProgress.progress = 100
                tvUpdateStatus.setText(R.string.update_status_ready)
                btnUpdateAction.setText(R.string.update_btn_install)
                btnUpdateAction.visibility = View.VISIBLE
                btnUpdateAction.isEnabled = true
                launchInstaller(apkFile)
            }

            override fun onError(message: String) {
                isBusy = false
                btnCheckUpdates.isEnabled = true
                pbUpdateProgress.visibility = View.GONE
                tvUpdateProgress.visibility = View.GONE
                tvUpdateStatus.text = message
                btnUpdateAction.setText(R.string.update_btn_download)
                btnUpdateAction.visibility = View.VISIBLE
                btnUpdateAction.isEnabled = true
            }
        })
    }

    private fun launchInstaller(apkFile: File) {
        val launched = AppUpdater.installApk(this, apkFile)
        if (!launched) {
            pendingInstallPermission = true
            tvUpdateStatus.setText(R.string.update_permission_needed)
        }
    }

    private fun requestAddWidget() {
        val manager = AppWidgetManager.getInstance(this)
        if (!manager.isRequestPinAppWidgetSupported) {
            Toast.makeText(this, R.string.main_add_widget_unsupported, Toast.LENGTH_LONG).show()
            return
        }
        val provider = ComponentName(this, BalanceWidgetProvider::class.java)
        val requested = manager.requestPinAppWidget(provider, null, null)
        if (!requested) {
            Toast.makeText(this, R.string.main_add_widget_unsupported, Toast.LENGTH_LONG).show()
        }
    }

    private fun refreshAllWidgets() {
        val manager = AppWidgetManager.getInstance(this)
        val ids = manager.getAppWidgetIds(ComponentName(this, BalanceWidgetProvider::class.java))
        for (id in ids) {
            BalanceWidgetProvider.refreshSingleAsync(this, id)
        }
        tvWidgetsEmpty.visibility = View.GONE
        renderActiveWidgets()
    }

    private fun renderActiveWidgets() {
        llWidgetsContainer.removeAllViews()
        val manager = AppWidgetManager.getInstance(this)
        val ids = manager.getAppWidgetIds(ComponentName(this, BalanceWidgetProvider::class.java))

        if (ids == null || ids.isEmpty()) {
            tvWidgetsEmpty.visibility = View.VISIBLE
            btnRefreshAll.visibility = View.GONE
            return
        }

        tvWidgetsEmpty.visibility = View.GONE
        btnRefreshAll.visibility = View.VISIBLE

        val pad = dp(12)
        for (i in ids.indices) {
            val widgetId = ids[i]
            val state = WidgetPrefs.load(this, widgetId)

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setBackgroundResource(R.drawable.input_bg)
            row.setPadding(pad, pad, pad, pad)

            val rowLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            if (i > 0) rowLp.topMargin = dp(10)
            row.layoutParams = rowLp

            val info = LinearLayout(this)
            info.orientation = LinearLayout.VERTICAL
            info.layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )

            val title = TextView(this)
            val meterLabel = if (state.meterId.isEmpty())
                getString(R.string.main_widget_unconfigured)
            else
                getString(R.string.main_widget_meter, state.meterId)
            title.text = meterLabel
            title.setTextColor(getColor(R.color.widget_text))
            title.textSize = 15f
            title.setTypeface(null, Typeface.BOLD)

            val subtitle = TextView(this)
            val balanceText = if (state.balance.isEmpty()) "—" else state.balance + " kWh"
            val styleText = if (WidgetState.STYLE_RADIAL == state.style2x2) "Radial" else "Barra"
            subtitle.text = "$balanceText · $styleText"
            subtitle.setTextColor(
                getColor(if (state.hasAlert()) R.color.cepm_amber_glow else R.color.widget_sub)
            )
            subtitle.textSize = 13f
            val subLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            subLp.topMargin = dp(2)
            subtitle.layoutParams = subLp

            info.addView(title)
            info.addView(subtitle)

            val btnConfig = Button(this)
            btnConfig.setText(R.string.main_widget_configure)
            btnConfig.isAllCaps = false
            btnConfig.setTextColor(getColor(R.color.cepm_sky_light))
            btnConfig.textSize = 12f
            btnConfig.setTypeface(null, Typeface.BOLD)
            btnConfig.setBackgroundResource(R.drawable.pill_mini_bg)
            btnConfig.setPadding(dp(12), dp(6), dp(12), dp(6))
            btnConfig.minHeight = 0
            btnConfig.minimumHeight = 0
            btnConfig.setOnClickListener { showEditDialog(widgetId) }

            row.addView(info)
            row.addView(btnConfig)
            llWidgetsContainer.addView(row)
        }
    }

    private fun dp(value: Int): Int =
        Math.round(value * resources.displayMetrics.density)

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.getDefault(), "%.0f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.getDefault(), "%.1f MB", mb)
    }
}
