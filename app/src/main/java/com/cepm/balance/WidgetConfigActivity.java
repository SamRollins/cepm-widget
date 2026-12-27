package com.cepm.balance;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.TextView;

public class WidgetConfigActivity extends Activity {

    private int appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setResult(RESULT_CANCELED);

        Intent intent = getIntent();
        if (intent != null && intent.getExtras() != null) {
            appWidgetId = intent.getExtras().getInt(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
        }

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }

        setContentView(R.layout.activity_widget_config);
        SystemBarInsets.apply(findViewById(R.id.root_scroll));

        EditText etMeter = findViewById(R.id.et_meter);
        RadioButton rbBar = findViewById(R.id.rb_style_bar);
        RadioButton rbRadial = findViewById(R.id.rb_style_radial);
        TextView tvError = findViewById(R.id.tv_config_error);
        Button btnSave = findViewById(R.id.btn_save);

        String existingMeter = WidgetPrefs.getMeterId(this, appWidgetId);
        if (!existingMeter.isEmpty()) {
            etMeter.setText(existingMeter);
            etMeter.setSelection(existingMeter.length());
        }

        String existingStyle = WidgetPrefs.getStyle2x2(this, appWidgetId);
        if (WidgetState.STYLE_RADIAL.equals(existingStyle)) {
            rbRadial.setChecked(true);
        } else {
            rbBar.setChecked(true);
        }

        btnSave.setOnClickListener(v -> {
            String meterId = etMeter.getText().toString().trim();
            if (meterId.isEmpty()) {
                tvError.setText(R.string.config_meter_required);
                tvError.setVisibility(TextView.VISIBLE);
                return;
            }
            String style = rbRadial.isChecked()
                    ? WidgetState.STYLE_RADIAL
                    : WidgetState.STYLE_BAR;

            WidgetPrefs.saveConfig(this, appWidgetId, meterId, style);

            // Render immediately with current state and trigger background fetch.
            AppWidgetManager manager = AppWidgetManager.getInstance(this);
            BalanceWidgetProvider.renderWidget(this, manager, appWidgetId);
            BalanceWidgetProvider.refreshSingleAsync(this, appWidgetId);

            Intent result = new Intent();
            result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
            setResult(RESULT_OK, result);
            finish();
        });
    }
}
