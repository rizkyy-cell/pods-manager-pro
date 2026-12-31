package io.github.rizkyycell.podsmanager

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.rizkyycell.podsmanager.data.WidgetStore
import io.github.rizkyycell.podsmanager.system.BatteryWidget
import io.github.rizkyycell.podsmanager.ui.AppTheme
import io.github.rizkyycell.podsmanager.ui.Backdrop
import io.github.rizkyycell.podsmanager.ui.PageFrame
import io.github.rizkyycell.podsmanager.ui.WidgetEditor

class WidgetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(Activity.RESULT_CANCELED, result)
        val widget = BatteryWidget.placed(this).firstOrNull { it.id == id }
        if (widget == null) {
            finish()
            return
        }
        setContent {
            AppTheme {
                Backdrop {
                    PageFrame("Atur widget", R.drawable.ic_widget, { finish() }) {
                        WidgetEditor(widget.size, WidgetStore.look(id, widget.size), "Simpan", false) { _, look ->
                            WidgetStore.save(id, look)
                            BatteryWidget.refresh(this)
                            setResult(Activity.RESULT_OK, result)
                            finish()
                        }
                    }
                }
            }
        }
    }
}
