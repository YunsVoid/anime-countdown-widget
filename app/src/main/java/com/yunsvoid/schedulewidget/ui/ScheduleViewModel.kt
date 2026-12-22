package com.yunsvoid.schedulewidget.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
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
import com.yunsvoid.schedulewidget.widget.ScheduleWidgetReceiver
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

    /** One-shot user feedback (Toast), e.g. background applied / failed. */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun consumeMessage() {
        _message.value = null
    }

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

    /** Image waiting on the crop screen; null when not cropping. */
    private val _cropSource = MutableStateFlow<android.graphics.Bitmap?>(null)
    val cropSource: StateFlow<android.graphics.Bitmap?> = _cropSource.asStateFlow()

    /** Picked image goes to the crop screen first, not straight in. */
    fun beginCropFromUri(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val (bitmap, failure) = withContext(Dispatchers.IO) {
                WidgetBackgroundImage.decodePicked(app, uri)
            }
            if (bitmap != null) {
                _cropSource.value = bitmap
            } else {
                _message.value = failure ?: "这张图打不开，换一张试试"
            }
        }
    }

    /** Re-crop the already-chosen background without re-picking. */
    fun beginRecrop() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val bitmap = withContext(Dispatchers.IO) {
                WidgetBackgroundImage.loadOriginal(app)
            }
            if (bitmap != null) {
                _cropSource.value = bitmap
            } else {
                _message.value = "原图找不到了，重新选一张吧"
            }
        }
    }

    fun cancelCrop() {
        _cropSource.value = null
    }

    /** Applies the crop-screen region as the widget background. */
    fun applyCrop(left: Int, top: Int, width: Int, height: Int) {
        val original = _cropSource.value ?: return
        viewModelScope.launch {
            val app = getApplication<Application>()
            val failure = withContext(Dispatchers.IO) {
                WidgetBackgroundImage.saveCropped(app, original, left, top, width, height)
            }
            if (failure == null) {
                _cropSource.value = null
                updateSettings(_widgetSettings.value.copy(hasCustomBackground = true))
                _backgroundVersion.value++
                _message.value = "背景已应用到小部件"
            } else {
                _message.value = failure
            }
        }
    }

    fun clearWidgetBackground() {
        val app = getApplication<Application>()
        WidgetSettings.clearBackground(app)
        _widgetSettings.value = WidgetSettings.load(app)
        _backgroundVersion.value++
        _message.value = "已恢复默认背景"
        viewModelScope.launch { refreshWidget() }
    }

    /** Apply any customization change, persist and refresh widgets. */
    fun updateWidgetSettings(transform: (WidgetSettingsData) -> WidgetSettingsData) {
        updateSettings(transform(_widgetSettings.value))
    }

    /**
     * Slider-drag updates: persist + preview state only, no widget
     * refresh per pixel. The finished value goes through
     * [updateWidgetSettings], which refreshes the widget once.
     */
    fun updateWidgetSettingsLive(transform: (WidgetSettingsData) -> WidgetSettingsData) {
        val settings = transform(_widgetSettings.value)
        WidgetSettings.save(getApplication(), settings)
        _widgetSettings.value = settings
    }

    private fun updateSettings(settings: WidgetSettingsData) {
        val app = getApplication<Application>()
        WidgetSettings.save(app, settings)
        _widgetSettings.value = settings
        viewModelScope.launch { refreshWidget() }
    }

    private suspend fun refreshWidget() {
        // Push the change to every placed widget right away instead of
        // waiting for the periodic update. Belt and braces: Glance
        // updateAll plus an explicit APPWIDGET_UPDATE broadcast, which
        // some OEM launchers honor more reliably.
        val app = getApplication<Application>()
        try {
            ScheduleWidget().updateAll(app)
        } catch (e: Exception) {
            // fall through to the broadcast below
        }
        try {
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(
                ComponentName(app, ScheduleWidgetReceiver::class.java)
            )
            if (ids.isNotEmpty()) {
                val intent = Intent(app, ScheduleWidgetReceiver::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                app.sendBroadcast(intent)
            }
        } catch (e: Exception) {
            // widget may not be placed yet; nothing to refresh
        }
    }
}
