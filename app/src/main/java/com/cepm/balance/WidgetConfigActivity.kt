package com.cepm.balance

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView

class WidgetConfigActivity : Activity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        val launchIntent = intent
        if (launchIntent != null && launchIntent.extras != null) {
            appWidgetId = launchIntent.extras!!.getInt(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
        }

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContentView(R.layout.activity_widget_config)

        val etMeter = findViewById<EditText>(R.id.et_meter)
        val rbBar = findViewById<RadioButton>(R.id.rb_style_bar)
        val rbRadial = findViewById<RadioButton>(R.id.rb_style_radial)
        val tvError = findViewById<TextView>(R.id.tv_config_error)
        val btnSave = findViewById<Button>(R.id.btn_save)

        val existingMeter = WidgetPrefs.getMeterId(this, appWidgetId)
        if (existingMeter.isNotEmpty()) {
            etMeter.setText(existingMeter)
            etMeter.setSelection(existingMeter.length)
        }

        val existingStyle = WidgetPrefs.getStyle2x2(this, appWidgetId)
        if (WidgetState.STYLE_RADIAL == existingStyle) {
            rbRadial.isChecked = true
        } else {
            rbBar.isChecked = true
        }

        btnSave.setOnClickListener {
            val meterId = etMeter.text.toString().trim()
            if (meterId.isEmpty()) {
                tvError.setText(R.string.config_meter_required)
                tvError.visibility = TextView.VISIBLE
                return@setOnClickListener
            }
            val style = if (rbRadial.isChecked) WidgetState.STYLE_RADIAL else WidgetState.STYLE_BAR

            WidgetPrefs.saveConfig(this, appWidgetId, meterId, style)

            // Render immediately with current state and trigger background fetch.
            val manager = AppWidgetManager.getInstance(this)
            BalanceWidgetProvider.renderWidget(this, manager, appWidgetId)
            BalanceWidgetProvider.refreshSingleAsync(this, appWidgetId)

            val result = Intent()
            result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(RESULT_OK, result)
            finish()
        }
    }
}
