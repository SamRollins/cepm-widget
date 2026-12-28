package com.cepm.balance

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var tvInstalledVersion: TextView
    private lateinit var tvUpdateStatus: TextView
    private lateinit var tvUpdateNotes: TextView
    private lateinit var pbUpdateProgress: ProgressBar
    private lateinit var tvUpdateProgress: TextView
    private lateinit var btnUpdateAction: Button
    private lateinit var btnCheckUpdates: Button

    private lateinit var btnRefreshAll: Button
    private lateinit var btnAddWidget: Button
    private lateinit var tvWidgetsEmpty: TextView
    private lateinit var llWidgetsContainer: LinearLayout

    private var latestRelease: AppUpdater.ReleaseInfo? = null
    private var downloadedApk: File? = null
    private var pendingInstallPermission = false
    private var isBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvInstalledVersion = findViewById(R.id.tv_installed_version)
        tvUpdateStatus = findViewById(R.id.tv_update_status)
        tvUpdateNotes = findViewById(R.id.tv_update_notes)
        pbUpdateProgress = findViewById(R.id.pb_update_progress)
        tvUpdateProgress = findViewById(R.id.tv_update_progress)
        btnUpdateAction = findViewById(R.id.btn_update_action)
        btnCheckUpdates = findViewById(R.id.btn_check_updates)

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

        checkForUpdates()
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

        AppUpdater.checkForUpdate(this, object : AppUpdater.CheckCallback {
            override fun onResult(release: AppUpdater.ReleaseInfo, updateAvailable: Boolean) {
                isBusy = false
                btnCheckUpdates.isEnabled = true
                btnCheckUpdates.setText(R.string.update_btn_check)
                if (updateAvailable) {
                    latestRelease = release
                    downloadedApk = null
                    val label = if (release.tagName.isEmpty()) release.name else release.tagName
                    tvUpdateStatus.text = getString(R.string.update_status_available, label)
                    if (release.body.isNotEmpty()) {
                        tvUpdateNotes.text = release.body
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
        })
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
            btnConfig.setOnClickListener {
                val intent = Intent(this, WidgetConfigActivity::class.java)
                intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                startActivity(intent)
            }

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
