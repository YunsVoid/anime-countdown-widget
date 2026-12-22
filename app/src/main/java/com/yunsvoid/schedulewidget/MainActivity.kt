package com.yunsvoid.schedulewidget

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yunsvoid.schedulewidget.ui.ScheduleViewModel
import com.yunsvoid.schedulewidget.ui.ScheduleApp
import com.yunsvoid.schedulewidget.ui.ScheduleWidgetTheme

class MainActivity : ComponentActivity() {

    /**
     * Incremented every time the widget's "+" asks us to open the add
     * editor. A counter (not a Boolean) so repeated taps re-trigger.
     */
    private var openAddSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(EXTRA_OPEN_ADD, false) == true) {
            openAddSignal++
        }
        setContent {
            val viewModel: ScheduleViewModel = viewModel()
            val settings by viewModel.widgetSettings.collectAsState()
            ScheduleWidgetTheme(preset = settings.preset) {
                ScheduleApp(openAddSignal = openAddSignal, viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_ADD, false)) {
            openAddSignal++
        }
    }

    companion object {
        const val EXTRA_OPEN_ADD = "com.yunsvoid.schedulewidget.EXTRA_OPEN_ADD"
    }
}
