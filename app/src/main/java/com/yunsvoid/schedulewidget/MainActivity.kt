package com.yunsvoid.schedulewidget

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yunsvoid.schedulewidget.ui.ScheduleViewModel
import com.yunsvoid.schedulewidget.ui.ScheduleApp
import com.yunsvoid.schedulewidget.ui.ScheduleWidgetTheme
import com.yunsvoid.schedulewidget.widget.WidgetRefreshScheduler

class MainActivity : ComponentActivity() {

    /**
     * Incremented every time the widget's "+" asks us to open the add
     * editor. A counter (not a Boolean) so repeated taps re-trigger.
     */
    private var openAddSignal by mutableIntStateOf(0)

    /** Event id the widget row asked to edit; -1 = none. Counter-paired. */
    private var editEventId by mutableLongStateOf(-1L)
    private var editSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Re-arm the midnight refresh whenever the app is opened,
        // in case the alarm was dropped (force-stop, OEM cleaner).
        WidgetRefreshScheduler.scheduleNextMidnight(this)
        handleIntent(intent)
        setContent {
            val viewModel: ScheduleViewModel = viewModel()
            val settings by viewModel.widgetSettings.collectAsState()
            ScheduleWidgetTheme(preset = settings.preset) {
                ScheduleApp(openAddSignal = openAddSignal, editEventId = editEventId, editSignal = editSignal, viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_ADD, false) == true) {
            openAddSignal++
            // Consume the extra: after rotation the same intent is
            // redelivered and must not reopen the editor, while a
            // fresh widget tap always carries a fresh extra. (The
            // handled-signal counters in the UI are plain remember,
            // not saveable, for the same reason: after process death
            // the counter restarts at 1 and must still trigger.)
            intent?.removeExtra(EXTRA_OPEN_ADD)
        }
        val id = intent?.getLongExtra(EXTRA_EDIT_EVENT_ID, -1L) ?: -1L
        if (id > 0) {
            editEventId = id
            editSignal++
            intent?.removeExtra(EXTRA_EDIT_EVENT_ID)
        }
    }

    companion object {
        const val EXTRA_OPEN_ADD = "com.yunsvoid.schedulewidget.EXTRA_OPEN_ADD"
        const val EXTRA_EDIT_EVENT_ID =
            "com.yunsvoid.schedulewidget.EXTRA_EDIT_EVENT_ID"
    }
}
