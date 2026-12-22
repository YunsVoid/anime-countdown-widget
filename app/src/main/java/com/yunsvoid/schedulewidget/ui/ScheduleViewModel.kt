package com.yunsvoid.schedulewidget.ui

import android.app.Application
import android.net.Uri
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yunsvoid.schedulewidget.data.ScheduleDatabase
import com.yunsvoid.schedulewidget.data.ScheduleEvent
import com.yunsvoid.schedulewidget.data.WidgetBackgroundImage
import com.yunsvoid.schedulewidget.data.WidgetSettings
import com.yunsvoid.schedulewidget.data.WidgetSettingsData
import com.yunsvoid.schedulewidget.widget.ScheduleWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScheduleViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = ScheduleDatabase.getInstance(application).scheduleDao()

    val events: StateFlow<List<ScheduleEvent>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _widgetSettings = MutableStateFlow(WidgetSettings.load(application))
    val widgetSettings: StateFlow<WidgetSettingsData> = _widgetSettings.asStateFlow()

    /** Bumped whenever the background image file changes, to reload previews. */
    private val _backgroundVersion = MutableStateFlow(0)
    val backgroundVersion: StateFlow<Int> = _backgroundVersion.asStateFlow()

    fun save(event: ScheduleEvent) {
        viewModelScope.launch {
            dao.upsert(event)
            refreshWidget()
        }
    }

    fun delete(event: ScheduleEvent) {
        viewModelScope.launch {
            dao.delete(event)
            refreshWidget()
        }
    }

    /** Copies the picked image into internal storage, then refreshes. */
    fun setWidgetBackground(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val ok = withContext(Dispatchers.IO) {
                WidgetBackgroundImage.saveFromUri(app, uri)
            }
            if (ok) {
                updateSettings(_widgetSettings.value.copy(hasCustomBackground = true))
                _backgroundVersion.value++
            }
        }
    }

    fun clearWidgetBackground() {
        val app = getApplication<Application>()
        WidgetSettings.clearBackground(app)
        _widgetSettings.value = WidgetSettings.load(app)
        _backgroundVersion.value++
        viewModelScope.launch { refreshWidget() }
    }

    fun setOverlayAlpha(alpha: Float) {
        updateSettings(_widgetSettings.value.copy(overlayAlpha = alpha))
    }

    fun setLightText(light: Boolean) {
        updateSettings(_widgetSettings.value.copy(lightText = light))
    }

    private fun updateSettings(settings: WidgetSettingsData) {
        val app = getApplication<Application>()
        WidgetSettings.save(app, settings)
        _widgetSettings.value = settings
        viewModelScope.launch { refreshWidget() }
    }

    private suspend fun refreshWidget() {
        // Push the change to every placed widget right away instead of
        // waiting for the periodic update.
        ScheduleWidget().updateAll(getApplication())
    }
}
