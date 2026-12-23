package com.yunsvoid.schedulewidget.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.content.ComponentName
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yunsvoid.schedulewidget.R
import com.yunsvoid.schedulewidget.data.CountdownColor
import com.yunsvoid.schedulewidget.data.EventColor
import com.yunsvoid.schedulewidget.data.EventIcon
import com.yunsvoid.schedulewidget.data.RowStyle
import com.yunsvoid.schedulewidget.data.TextColorMode
import com.yunsvoid.schedulewidget.data.ThemePresets
import com.yunsvoid.schedulewidget.data.EventType
import com.yunsvoid.schedulewidget.data.ScheduleEvent
import com.yunsvoid.schedulewidget.data.WidgetSettings
import com.yunsvoid.schedulewidget.data.WidgetSettingsData
import com.yunsvoid.schedulewidget.domain.CountdownItem
import com.yunsvoid.schedulewidget.domain.CropMath
import com.yunsvoid.schedulewidget.domain.CountdownStyle
import com.yunsvoid.schedulewidget.domain.weekdayLabel
import com.yunsvoid.schedulewidget.domain.countdownLabel
import com.yunsvoid.schedulewidget.domain.dateLabel
import com.yunsvoid.schedulewidget.domain.daysBetween
import com.yunsvoid.schedulewidget.domain.expiredEvents
import com.yunsvoid.schedulewidget.domain.occursOn
import com.yunsvoid.schedulewidget.domain.upcomingCountdowns
import com.yunsvoid.schedulewidget.widget.ScheduleWidgetReceiver
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@Composable
fun ScheduleApp(
    openAddSignal: Int = 0,
    editEventId: Long = -1L,
    editSignal: Int = 0,
    viewModel: ScheduleViewModel = viewModel()
) {
    val events by viewModel.events.collectAsState()
    val widgetSettings by viewModel.widgetSettings.collectAsState()
    val backgroundVersion by viewModel.backgroundVersion.collectAsState()
    val message by viewModel.message.collectAsState()
    val appContext = LocalContext.current
    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(appContext, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeMessage()
        }
    }
    // "Today" must not freeze at first composition: if the app sits
    // in the background across midnight, refresh on resume so the
    // countdowns and calendar roll over with the date.
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                today = LocalDate.now()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedDate by remember { mutableStateOf(today) }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(today)) }

    var showEditor by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<ScheduleEvent?>(null) }
    var editorInitialDate by remember { mutableStateOf(today) }

    // Widget "+" tap: open the add editor straight away.
    var handledSignal by remember { mutableIntStateOf(0) }
    LaunchedEffect(openAddSignal) {
        if (openAddSignal > handledSignal) {
            handledSignal = openAddSignal
            editingEvent = null
            editorInitialDate = today
            showEditor = true
        }
    }

    // Widget row tap: open that item's editor once it is loaded.
    var handledEditSignal by remember { mutableIntStateOf(0) }
    LaunchedEffect(editSignal, events) {
        if (editSignal > handledEditSignal && editEventId > 0) {
            val target = events.firstOrNull { it.id == editEventId }
            if (target != null) {
                handledEditSignal = editSignal
                editingEvent = target
                editorInitialDate = target.date
                showEditor = true
            }
        }
    }

    // Delete undo snackbar state.
    var lastDeleted by remember { mutableStateOf<ScheduleEvent?>(null) }
    LaunchedEffect(lastDeleted) {
        if (lastDeleted != null) {
            kotlinx.coroutines.delay(5000)
            lastDeleted = null
        }
    }

    val countdowns = remember(events, today) { upcomingCountdowns(events, today) }
    val expired = remember(events, today) { expiredEvents(events, today) }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    val cropSource by viewModel.cropSource.collectAsState()

    CompositionLocalProvider(
        LocalAccent provides widgetSettings.preset.brightAccent,
        LocalAccentDeep provides widgetSettings.preset.accent
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Bundled artwork background, focal point shifted up so the
        // character's face stays visible above the cards.
        Image(
            painter = painterResource(R.drawable.app_background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = androidx.compose.ui.BiasAlignment(0f, -0.3f),
            modifier = Modifier.fillMaxSize()
        )
        // Deep plum wash darkens the pale artwork so white text and
        // dark glass cards read clearly; the character stays visible.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF2A1622).copy(alpha = 0.55f),
                            Color(0xFF2A1622).copy(alpha = 0.44f),
                            Color(0xFF2A1622).copy(alpha = 0.34f)
                        )
                    )
                )
        )
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            // Floating glass capsule nav, not edge-to-edge.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .shadow(10.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(GlassDark.copy(alpha = 0.42f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    NavCapsuleItem(
                        selected = tab == 0, label = "倒计时",
                        icon = Icons.Filled.DateRange,
                        modifier = Modifier.weight(1f)
                    ) { tab = 0 }
                    NavCapsuleItem(
                        selected = tab == 1, label = "装扮",
                        icon = Icons.Filled.Palette,
                        modifier = Modifier.weight(1f)
                    ) { tab = 1 }
                }
            }
        },
        floatingActionButton = {
            if (tab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingEvent = null
                        editorInitialDate = selectedDate
                        showEditor = true
                    },
                    containerColor = LocalAccentDeep.current.copy(alpha = 0.92f),
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "添加事项")
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (tab == 0) {
                HomePage(
                    today = today,
                    month = displayedMonth,
                    selectedDate = selectedDate,
                    events = events,
                    countdowns = countdowns,
                    expired = expired,
                    settings = widgetSettings,
                    onMonthChange = { displayedMonth = it },
                    onSelectDate = { date ->
                        if (date == selectedDate) {
                            editingEvent = null
                            editorInitialDate = date
                            showEditor = true
                        } else {
                            selectedDate = date
                            displayedMonth = YearMonth.from(date)
                        }
                    },
                    onEdit = { event ->
                        editingEvent = event
                        editorInitialDate = event.date
                        showEditor = true
                    },
                    onAdd = {
                        editingEvent = null
                        editorInitialDate = selectedDate
                        showEditor = true
                    }
                )
            } else {
                CustomizePage(
                    settings = widgetSettings,
                    backgroundVersion = backgroundVersion,
                    countdowns = countdowns,
                    today = today,
                    onPickImage = { uri -> viewModel.beginCropFromUri(uri) },
                    onRecrop = { viewModel.beginRecrop() },
                    onExport = { uri -> viewModel.exportEvents(uri) },
                    onImport = { uri -> viewModel.importEvents(uri) },
                    onClearImage = { viewModel.clearWidgetBackground() },
                    onUpdate = { transform -> viewModel.updateWidgetSettings(transform) },
                    onUpdateLive = { transform -> viewModel.updateWidgetSettingsLive(transform) }
                )
            }
        }
    }
    }

    if (cropSource != null) {
        CropOverlay(
            bitmap = cropSource!!,
            onCancel = { viewModel.cancelCrop() },
            onConfirm = { left, top, w, h -> viewModel.applyCrop(left, top, w, h) }
        )
    }
    if (lastDeleted != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 96.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF2E1B26).copy(alpha = 0.94f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    "已删除「${displayTitle(lastDeleted!!, false)}」",
                    color = Color.White, fontSize = 14.sp,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    "撤销",
                    color = LocalAccent.current,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            viewModel.restore(lastDeleted!!)
                            lastDeleted = null
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
    } // CompositionLocalProvider

    if (showEditor) {
      CompositionLocalProvider(
        LocalAccent provides widgetSettings.preset.brightAccent,
        LocalAccentDeep provides widgetSettings.preset.accent
      ) {
        EventEditorDialog(
            existing = editingEvent,
            initialDate = editorInitialDate,
            onDismiss = { showEditor = false },
            onSave = { event ->
                viewModel.save(event)
                showEditor = false
            },
            onDelete = editingEvent?.let { event ->
                {
                    viewModel.delete(event)
                    lastDeleted = event
                    showEditor = false
                }
            }
        )
      }
    }
}


/** Single-layer dark glass card: translucent, thin white rim, big radius. */
@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    bgAlpha: Float = 0.32f,
    bgColor: Color = GlassDark,
    content: @Composable () -> Unit
) {
    // No drop shadow: through the translucent glass it showed up
    // as a hard-edged inner rectangle on HyperOS.
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor.copy(alpha = bgAlpha))
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
    ) { content() }
}

@Composable
private fun NavCapsuleItem(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(
                    if (selected) LocalAccentDeep.current.copy(alpha = 0.55f)
                    else Color.Transparent
                )
                .then(
                    if (selected) Modifier.border(
                        1.dp, Color.White.copy(alpha = 0.45f), CircleShape
                    ) else Modifier
                )
                .clickable { onClick() }
                .padding(top = 9.dp)
        ) {
            Icon(
                icon, contentDescription = label,
                tint = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(24.dp)
            )
            Text(
                label, fontSize = 11.sp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
            )
        }
    }
}

@Composable
private fun glassChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Color.White.copy(alpha = 0.12f),
    labelColor = Color.White,
    selectedContainerColor = LocalAccentDeep.current.copy(alpha = 0.6f),
    selectedLabelColor = Color.White
)

@Composable
private fun glassChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
    enabled = true,
    selected = selected,
    borderColor = Color.White.copy(alpha = 0.35f),
    selectedBorderColor = Color.White.copy(alpha = 0.6f)
)

@Composable
private fun glassSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = LocalAccentDeep.current.copy(alpha = 0.8f),
    checkedBorderColor = Color.White.copy(alpha = 0.5f),
    uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
    uncheckedTrackColor = Color.White.copy(alpha = 0.22f),
    uncheckedBorderColor = Color.White.copy(alpha = 0.4f)
)

@Composable
private fun glassFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedContainerColor = Color.White.copy(alpha = 0.1f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
    focusedBorderColor = LocalAccent.current,
    unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
    focusedLabelColor = LocalAccent.current,
    unfocusedLabelColor = TextSub,
    cursorColor = LocalAccent.current,
    focusedPlaceholderColor = Color.White.copy(alpha = 0.5f),
    unfocusedPlaceholderColor = Color.White.copy(alpha = 0.5f)
)

/**
 * Add-to-desktop guidance. HyperOS silently drops the pin request
 * unless the app holds the "create shortcut" permission, and often
 * shows no confirmation at all, so never promise a system popup:
 * try the request, then always show this guide.
 */
@Composable
private fun PinHelpDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF2E1B26).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "添加到桌面",
                    fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White
                )
                Text(
                    "如果桌面没弹出确认框，多半是没开「创建快捷方式」权限：",
                    fontSize = 14.sp, color = TextSub
                )
                Button(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + context.packageName)
                                )
                            )
                        } catch (e: Exception) {
                            Toast.makeText(
                                context, "打不开设置页，去系统设置里找本应用吧",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LocalAccentDeep.current.copy(alpha = 0.6f),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("去开启权限", fontWeight = FontWeight.SemiBold) }
                Text(
                    "在设置页里找到「创建快捷方式」或「桌面快捷方式」打开，再回来点一次。也可以手动添加：",
                    fontSize = 14.sp, color = TextSub
                )
                listOf(
                    "1. 回到桌面，长按空白处",
                    "2. 点「小部件」→「全部应用」",
                    "3. 拉到底「安卓小部件」，找「倒计时小部件」",
                    "4. 长按拖到桌面，大小可以再拉伸"
                ).forEach { step ->
                    Text(step, fontSize = 15.sp, color = Color.White)
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("知道了", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

/** Home tab: title, month calendar, countdown list. Nothing else. */
@Composable
private fun HomePage(
    today: LocalDate,
    month: YearMonth,
    selectedDate: LocalDate,
    events: List<ScheduleEvent>,
    countdowns: List<CountdownItem>,
    expired: List<ScheduleEvent>,
    settings: WidgetSettingsData,
    onMonthChange: (YearMonth) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onEdit: (ScheduleEvent) -> Unit,
    onAdd: () -> Unit
) {
    var expiredExpanded by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            val context = LocalContext.current
            val pinSupported = remember {
                AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
            }
            var showPinHelp by rememberSaveable { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "倒计时 ♪",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        // Try the one-tap request (with success
                        // callback), but HyperOS may silently drop
                        // it without the shortcut permission and show
                        // nothing. Always open the guide; never claim
                        // a system popup is coming.
                        try {
                            if (pinSupported) {
                                val callback = PendingIntent.getBroadcast(
                                    context, 0,
                                    Intent(context, ScheduleWidgetReceiver::class.java)
                                        .setAction(
                                            AppWidgetManager.ACTION_APPWIDGET_UPDATE
                                        ),
                                    PendingIntent.FLAG_UPDATE_CURRENT or
                                        PendingIntent.FLAG_IMMUTABLE
                                )
                                AppWidgetManager.getInstance(context)
                                    .requestPinAppWidget(
                                        ComponentName(
                                            context, ScheduleWidgetReceiver::class.java
                                        ),
                                        null,
                                        callback
                                    )
                            }
                        } catch (e: Exception) {
                            // guide below covers it
                        }
                        showPinHelp = true
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LocalAccentDeep.current.copy(alpha = 0.55f),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                ) {
                    Text("添加到桌面", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (showPinHelp) {
                PinHelpDialog { showPinHelp = false }
            }
        }
        item {
            MonthCalendarCard(
                month = month,
                today = today,
                selectedDate = selectedDate,
                events = events,
                onMonthChange = onMonthChange,
                onSelectDate = onSelectDate
            )
        }
        if (countdowns.isEmpty() && expired.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "还没有事项",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "添加第一个吧，比如朋友生日",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onAdd,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LocalAccentDeep.current.copy(alpha = 0.7f),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                        ) { Text("＋ 添加事项", fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
        items(countdowns, key = { it.event.id }) { item ->
            CountdownCard(item = item, today = today, settings = settings) {
                onEdit(item.event)
            }
        }
        if (expired.isNotEmpty()) {
            item {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    bgAlpha = 0.26f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expiredExpanded = !expiredExpanded }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "已过期 ${expired.size} 条",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            if (expiredExpanded) {
                                Icons.Filled.KeyboardArrowUp
                            } else {
                                Icons.Filled.KeyboardArrowDown
                            },
                            contentDescription = if (expiredExpanded) "收起" else "展开",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (expiredExpanded) {
                items(expired, key = { "expired-${it.id}" }) { event ->
                    ExpiredCard(event = event, today = today) { onEdit(event) }
                }
            }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}


/** Tap the month title: jump straight to a year/month. */
@Composable
private fun MonthJumpDialog(
    current: YearMonth,
    onDismiss: () -> Unit,
    onPick: (YearMonth) -> Unit
) {
    var year by remember { mutableIntStateOf(current.year) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF2E1B26).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = { if (year > 1900) year-- }) {
                        Icon(
                            Icons.Filled.ChevronLeft,
                            contentDescription = "上一年", tint = Color.White
                        )
                    }
                    Text(
                        "${year}年", fontSize = 19.sp,
                        fontWeight = FontWeight.Bold, color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (year < 2200) year++ }) {
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "下一年", tint = Color.White
                        )
                    }
                }
                (1..12).chunked(4).forEach { rowMonths ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowMonths.forEach { m ->
                            val selected = year == current.year &&
                                m == current.monthValue
                            FilterChip(
                                selected = selected,
                                onClick = { onPick(YearMonth.of(year, m)) },
                                label = { Text("${m}月") },
                                colors = glassChipColors(),
                                border = glassChipBorder(selected),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("取消") }
            }
        }
    }
}

@Composable
private fun MonthCalendarCard(
    month: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    events: List<ScheduleEvent>,
    onMonthChange: (YearMonth) -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    var showMonthJump by remember { mutableStateOf(false) }
    if (showMonthJump) {
        MonthJumpDialog(
            current = month,
            onDismiss = { showMonthJump = false },
            onPick = {
                onMonthChange(it)
                showMonthJump = false
            }
        )
    }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${month.year}年${month.monthValue}月 ▾",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showMonthJump = true }
                )
                IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "上个月", tint = Color.White)
                }
                IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "下个月", tint = Color.White)
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))

            val firstDay = month.atDay(1)
            val leadingBlanks = firstDay.dayOfWeek.value - 1 // Monday-first grid
            val cellCount = leadingBlanks + month.lengthOfMonth()
            val rows = (cellCount + 6) / 7
            for (row in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val dayNumber = row * 7 + col - leadingBlanks + 1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dayNumber in 1..month.lengthOfMonth()) {
                                val date = month.atDay(dayNumber)
                                val isSelected = date == selectedDate
                                val isToday = date == today
                                val hasEvent = events.any { occursOn(it, date) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) LocalAccentDeep.current else Color.Transparent
                                        )
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(1.5.dp, LocalAccent.current, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { onSelectDate(date) }
                                        .padding(top = 6.dp)
                                ) {
                                    Text(
                                        text = dayNumber.toString(),
                                        fontSize = 15.sp,
                                        fontWeight = if (isToday || isSelected) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        },
                                        color = when {
                                            isSelected -> Color.White
                                            isToday -> LocalAccent.current
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (hasEvent) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) Color.White else LocalAccent.current
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Never a blank title row: fall back to the type name. */
private fun displayTitle(event: ScheduleEvent, isToday: Boolean): String {
    val base = event.title.trim().ifEmpty {
        if (event.isBirthday) "生日" else "事项"
    }
    return if (isToday) {
        if (event.isBirthday) "今天是$base" else base
    } else base
}

@Composable
private fun CountdownCard(item: CountdownItem, today: LocalDate, settings: WidgetSettingsData, onClick: () -> Unit) {
    val event = item.event
    val isBirthday = event.isBirthday
    GlassCard(
        shape = RoundedCornerShape(24.dp),
        bgAlpha = if (isBirthday) 0.38f else 0.32f,
        // Birthday tint follows the chosen theme color.
        bgColor = if (isBirthday) LocalAccentDeep.current else GlassDark,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            if (event.displayIcon.isNotEmpty()) {
                Text(event.displayIcon, fontSize = 26.sp)
                Spacer(Modifier.width(12.dp))
            } else {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(eventColor(event.color))
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle(event, item.isToday),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(dateLabel(item.occurrenceDate, today))
                    if (event.pinned) append(" · 置顶")
                    if (event.repeatYearly) append(" · 每年重复")
                    if (event.note.isNotBlank()) append(" · ${event.note}")
                }
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = countdownLabel(item.daysUntil, settings.countdownStyle),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (isBirthday) LocalAccent.current else eventColor(event.color)
            )
        }
    }
}

@Composable
private fun ExpiredCard(event: ScheduleEvent, today: LocalDate, onClick: () -> Unit) {
    GlassCard(
        shape = RoundedCornerShape(24.dp),
        bgAlpha = 0.22f,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(36.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle(event, false),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dateLabel(event.date, today),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "已过去${daysBetween(event.date, today)}天",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun ChipChoices(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(3).forEach { rowOptions ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowOptions.forEach { (key, label) ->
                    FilterChip(
                        selected = selected == key,
                        onClick = { onSelect(key) },
                        label = { Text(label) },
                        colors = glassChipColors(),
                        border = glassChipBorder(selected == key)
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onChange, colors = glassSwitchColors())
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onLive: (Float) -> Unit,
    onFinished: (Float) -> Unit
) {
    var local by remember { mutableStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) local = value }
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = format(local),
                color = LocalAccent.current,
                fontWeight = FontWeight.SemiBold
            )
        }
        GlassSlider(
            value = local,
            range = range,
            onChange = {
                dragging = true
                local = it
                onLive(it)
            },
            onFinished = {
                dragging = false
                onFinished(local)
            }
        )
    }
}

/**
 * Reference-style slider: thin track, round pink thumb.
 * Custom gesture handling so drags are never swallowed by the
 * scrolling parent or a collapsible header.
 */
@Composable
private fun GlassSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit
) {
    val fraction = ((value - range.start) / (range.endInclusive - range.start))
        .coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(range) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitFirstDown()
                        fun update(x: Float) {
                            val f = (x / size.width).coerceIn(0f, 1f)
                            onChange(
                                range.start + f * (range.endInclusive - range.start)
                            )
                        }
                        update(down.position.x)
                        down.consume()
                        var change = down
                        while (change.pressed) {
                            val event = awaitPointerEvent()
                            change = event.changes.firstOrNull() ?: break
                            if (change.pressed) {
                                update(change.position.x)
                                change.consume()
                            }
                        }
                        onFinished()
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.3f))
        )
        // Active track
        Box(
            modifier = Modifier
                .width(maxWidth * fraction)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(LocalAccentDeep.current)
        )
        // Thumb
        Box(
            modifier = Modifier
                .offset(x = (maxWidth - 24.dp) * fraction)
                .size(24.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(LocalAccent.current)
                .border(2.dp, Color.White, CircleShape)
        )
    }
}

/** One collapsible settings group on the customize tab. */
@Composable
private fun SettingGroup(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(vertical = 12.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp
                    else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (expanded) {
                Column(
                    modifier = Modifier.padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    content()
                }
            }
        }
    }
}

/** Customize tab: fixed preview on top, grouped collapsible settings below. */
@Composable
private fun CustomizePage(
    settings: WidgetSettingsData,
    backgroundVersion: Int,
    countdowns: List<CountdownItem>,
    today: LocalDate,
    onPickImage: (android.net.Uri) -> Unit,
    onRecrop: () -> Unit,
    onExport: (android.net.Uri) -> Unit,
    onImport: (android.net.Uri) -> Unit,
    onClearImage: () -> Unit,
    onUpdate: ((WidgetSettingsData) -> WidgetSettingsData) -> Unit,
    onUpdateLive: ((WidgetSettingsData) -> WidgetSettingsData) -> Unit
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickImage(uri) }

    val previewBitmap = remember(backgroundVersion, settings.hasCustomBackground) {
        if (settings.hasCustomBackground) {
            val file = WidgetSettings.backgroundFile(context)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        } else null
    }
    val preset = settings.preset
    // Dark-glass widget: white text unless the user explicitly picked
    // dark text. Mirrors the real widget palette.
    val lightText = settings.textColorMode != TextColorMode.DARK
    val previewText = if (lightText) Color.White else Color(0xFF4A343C)
    val previewSub = if (lightText) TextSub else Color(0xFF8A6B74)
    val countdownColor = when (settings.countdownColor) {
        CountdownColor.PINK -> Color(0xFFF0567E)
        CountdownColor.PURPLE -> Color(0xFF8B5CF6)
        CountdownColor.BLUE -> Color(0xFF2E8FE8)
        CountdownColor.ORANGE -> Color(0xFFF07830)
        else -> preset.brightAccent
    }
    val scale = settings.fontScale

    var bgExpanded by rememberSaveable { mutableStateOf(true) }
    var textExpanded by rememberSaveable { mutableStateOf(false) }
    var layoutExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = "装扮",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(14.dp))

            // ---- Live preview simulating the widget ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .shadow(8.dp, RoundedCornerShape(settings.cornerRadiusDp.dp))
                    .clip(RoundedCornerShape(settings.cornerRadiusDp.dp))
                    .background(Color(0xFF2E1B26).copy(alpha = settings.widgetOpacity))
                    .border(
                        1.dp, Color.White.copy(alpha = 0.35f),
                        RoundedCornerShape(settings.cornerRadiusDp.dp)
                    )
            ) {
                if (previewBitmap == null) {
                    Image(
                        painter = painterResource(R.drawable.app_background),
                        contentDescription = "小部件默认背景预览",
                        contentScale = ContentScale.Crop,
                        alignment = androidx.compose.ui.BiasAlignment(0f, -0.6f),
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(settings.widgetOpacity)
                            .blur((settings.blurAmount * 18).dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (lightText) {
                                    Color(0xFF2A1622)
                                        .copy(alpha = 0.25f + settings.overlayAlpha * 0.65f)
                                } else {
                                    Color.White.copy(alpha = settings.overlayAlpha)
                                }
                            )
                    )
                }
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "小部件背景预览",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(settings.widgetOpacity)
                            .blur((settings.blurAmount * 18).dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (lightText) {
                                    Color(0xFF2A1622)
                                        .copy(alpha = 0.25f + settings.overlayAlpha * 0.65f)
                                } else {
                                    Color.White.copy(alpha = settings.overlayAlpha)
                                }
                            )
                    )
                }
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    horizontalAlignment = if (settings.alignCenter) {
                        Alignment.CenterHorizontally
                    } else {
                        Alignment.Start
                    },
                    verticalArrangement = Arrangement.spacedBy(
                        if (settings.compactRows) 4.dp else 8.dp
                    )
                ) {
                    if (settings.showHeader) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${today.monthValue}月${today.dayOfMonth}日 ${weekdayLabel(today)}",
                                fontSize = (22 * scale).sp,
                                fontWeight = FontWeight.Bold,
                                color = previewText
                            )
                            Spacer(Modifier.weight(1f))
                            if (settings.showPlus) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(LocalAccentDeep.current)
                                ) {
                                    Text("+", color = Color.White, fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (settings.showDecor) {
                            Text(
                                text = "🌸 我的倒计时 ♪",
                                fontSize = (12 * scale).sp,
                                color = previewSub
                            )
                        }
                    }
                    val previewItems = countdowns.take(2)
                    if (previewItems.isEmpty()) {
                        PreviewRow(
                            title = "🎂 朋友生日", date = "1月11日 · 全天",
                            label = countdownLabel(19, settings.countdownStyle),
                            settings = settings, textColor = previewText,
                            subColor = previewSub, labelColor = countdownColor,
                            capsuleBg = LocalAccent.current.copy(alpha = 0.35f)
                        )
                        PreviewRow(
                            title = "📝 交周报", date = "12月28日",
                            label = countdownLabel(5, settings.countdownStyle),
                            settings = settings, textColor = previewText,
                            subColor = previewSub, labelColor = countdownColor,
                            capsuleBg = if (lightText) Color(0x29FFFFFF) else Color(0xB3FFFFFF)
                        )
                    } else {
                        previewItems.forEach { item ->
                            PreviewRow(
                                title = (item.event.displayIcon + " " +
                                    displayTitle(item.event, item.isToday)).trim(),
                                date = dateLabel(item.occurrenceDate, today),
                                label = countdownLabel(item.daysUntil, settings.countdownStyle),
                                settings = settings, textColor = previewText,
                                subColor = previewSub,
                                // Mirror the widget: THEME color on a
                                // normal item means its event color.
                                labelColor = if (
                                    settings.countdownColor == CountdownColor.THEME &&
                                    !item.event.isBirthday
                                ) eventColor(item.event.color) else countdownColor,
                                capsuleBg = if (item.event.isBirthday) {
                                    LocalAccent.current.copy(alpha = 0.35f)
                                } else if (lightText) {
                                    Color(0x29FFFFFF)
                                } else {
                                    Color(0xB3FFFFFF)
                                }
                            )
                        }
                    }
                }
            }

        Spacer(Modifier.height(16.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingGroup("背景", bgExpanded, { bgExpanded = !bgExpanded }) {
            SectionLabel("主题色（软件和小部件一起变）")
            ChipChoices(
                options = ThemePresets.ALL.map { it.key to it.label },
                selected = settings.themePreset,
                onSelect = { key -> onUpdate { it.copy(themePreset = key) } }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LocalAccentDeep.current.copy(alpha = 0.55f),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) { Text("选择背景图", fontWeight = FontWeight.SemiBold) }
                OutlinedButton(
                    onClick = onRecrop,
                    enabled = settings.hasCustomBackground,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White,
                        disabledContentColor = Color.White.copy(alpha = 0.4f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        Color.White.copy(
                            alpha = if (settings.hasCustomBackground) 0.45f else 0.2f
                        )
                    ),
                    modifier = Modifier.weight(1f)
                ) { Text("重新裁剪") }
            }
            if (settings.hasCustomBackground) {
                TextButton(
                    onClick = onClearImage,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("恢复默认背景", color = TextSub) }
            }
            SliderRow(
                label = "遮罩浓度", value = settings.overlayAlpha,
                range = 0f..0.8f,
                format = { v -> "${(v * 100).toInt()}%" },
                onLive = { v -> onUpdateLive { it.copy(overlayAlpha = v) } }
            ) { v -> onUpdate { it.copy(overlayAlpha = v) } }
            SliderRow(
                label = "背景图模糊", value = settings.blurAmount,
                range = 0f..1f,
                format = { v -> "${(v * 100).toInt()}%" },
                onLive = { v -> onUpdateLive { it.copy(blurAmount = v) } }
            ) { v -> onUpdate { it.copy(blurAmount = v) } }
            SliderRow(
                label = "小部件透明度", value = settings.widgetOpacity,
                range = 0.3f..1f,
                format = { v -> "${(v * 100).toInt()}%" },
                onLive = { v -> onUpdateLive { it.copy(widgetOpacity = v) } }
            ) { v -> onUpdate { it.copy(widgetOpacity = v) } }

                }
            }
            item {
                SettingGroup("文字", textExpanded, { textExpanded = !textExpanded }) {
            SectionLabel("文字颜色")
            ChipChoices(
                options = listOf(
                    TextColorMode.DARK to "深色", TextColorMode.LIGHT to "浅色",
                    TextColorMode.THEME to "跟随主题"
                ),
                selected = settings.textColorMode,
                onSelect = { key -> onUpdate { it.copy(textColorMode = key) } }
            )
            SectionLabel("倒计时数字颜色")
            ChipChoices(
                options = listOf(
                    CountdownColor.THEME to "跟随主题", CountdownColor.PINK to "粉",
                    CountdownColor.PURPLE to "紫", CountdownColor.BLUE to "蓝",
                    CountdownColor.ORANGE to "橙"
                ),
                selected = settings.countdownColor,
                onSelect = { key -> onUpdate { it.copy(countdownColor = key) } }
            )
            SliderRow(
                label = "字号大小", value = settings.fontScale,
                range = 0.8f..1.3f,
                format = { v -> "${(v * 100).toInt()}%" },
                onLive = { v -> onUpdateLive { it.copy(fontScale = v) } }
            ) { v -> onUpdate { it.copy(fontScale = v) } }
            SectionLabel("倒计时文案")
            ChipChoices(
                options = listOf(
                    CountdownStyle.REMAIN to "还有19天",
                    CountdownStyle.AFTER to "19天后",
                    CountdownStyle.DDAY to "D-19"
                ),
                selected = settings.countdownStyle,
                onSelect = { key -> onUpdate { it.copy(countdownStyle = key) } }
            )
                }
            }
            item {
                SettingGroup("版式", layoutExpanded, { layoutExpanded = !layoutExpanded }) {
            SliderRow(
                label = "圆角大小", value = settings.cornerRadiusDp.toFloat(),
                range = 0f..32f,
                format = { v -> "${v.toInt()}dp" },
                onLive = { v -> onUpdateLive { it.copy(cornerRadiusDp = v.toInt()) } }
            ) { v -> onUpdate { it.copy(cornerRadiusDp = v.toInt()) } }

            SectionLabel("显示开关")
            SwitchRow("顶部日期标题行", settings.showHeader) { v ->
                onUpdate { it.copy(showHeader = v) }
            }
            SwitchRow("「＋」快速添加按钮", settings.showPlus) { v ->
                onUpdate { it.copy(showPlus = v) }
            }
            SwitchRow("装饰 🌸✨♪", settings.showDecor) { v ->
                onUpdate { it.copy(showDecor = v) }
            }
            SwitchRow("每条的日期小字", settings.showDate) { v ->
                onUpdate { it.copy(showDate = v) }
            }
            SwitchRow("居中对齐", settings.alignCenter) { v ->
                onUpdate { it.copy(alignCenter = v) }
            }
            SwitchRow("紧凑行间距", settings.compactRows) { v ->
                onUpdate { it.copy(compactRows = v) }
            }

            SectionLabel("行样式")
            ChipChoices(
                options = listOf(
                    RowStyle.PLAIN to "纯文字行",
                    RowStyle.CAPSULE to "半透明胶囊卡"
                ),
                selected = settings.rowStyle,
                onSelect = { key -> onUpdate { it.copy(rowStyle = key) } }
            )

                }
            }
            item {
                val exportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json")
                ) { uri -> if (uri != null) onExport(uri) }
                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri -> if (uri != null) onImport(uri) }
                GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "事项备份", fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold, color = Color.White
                        )
                        Text(
                            "导出成文件，卸载重装或换手机后导入回来",
                            fontSize = 13.sp, color = TextSub
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    exportLauncher.launch("倒计时事项备份.json")
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(
                                    1.dp, Color.White.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) { Text("导出事项") }
                            OutlinedButton(
                                onClick = {
                                    importLauncher.launch(
                                        arrayOf("application/json", "*/*")
                                    )
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(
                                    1.dp, Color.White.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) { Text("导入事项") }
                        }
                    }
                }
            }
            item {
            Text(
                text = "选图走系统相册选择器，不需要相册权限；图片只存在本机，不联网。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/**
 * Full-screen crop screen: drag / pinch the image under a fixed
 * frame to choose exactly which part the widget shows (long images
 * no longer get center-cropped behind the user's back).
 */
@Composable
private fun CropOverlay(
    bitmap: android.graphics.Bitmap,
    onCancel: () -> Unit,
    onConfirm: (left: Int, top: Int, width: Int, height: Int) -> Unit
) {
    val accent = LocalAccent.current
    val accentDeep = LocalAccentDeep.current
    val aspects = listOf(
        "4×2" to 2f, "2×1" to 2.4f, "1×1" to 1f,
        "自由" to (bitmap.width.toFloat() / bitmap.height)
    )
    var aspectLabel by remember(bitmap) { mutableStateOf("4×2") }
    val aspect = aspects.first { it.first == aspectLabel }.second
    var scale by remember(bitmap, aspectLabel) { mutableFloatStateOf(1f) }
    var frameWPx by remember { mutableFloatStateOf(640f) }
    var frameHPx by remember { mutableFloatStateOf(320f) }
    var offsetX by remember(bitmap, aspectLabel) { mutableFloatStateOf(0f) }
    var offsetY by remember(bitmap, aspectLabel) { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1218).copy(alpha = 0.97f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text(
                "选择显示范围", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "拖动图片、双指缩放，框里就是小部件显示的部分",
                fontSize = 13.sp, color = TextSub
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                aspects.forEach { (label, _) ->
                    FilterChip(
                        selected = aspectLabel == label,
                        onClick = { aspectLabel = label },
                        label = { Text(label) },
                        colors = glassChipColors(),
                        border = glassChipBorder(aspectLabel == label)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val density = LocalDensity.current
                val maxFrameW = with(density) { maxWidth.toPx() }
                val maxFrameH = with(density) { maxHeight.toPx() }
                var frameW = maxFrameW
                var frameH = frameW / aspect
                if (frameH > maxFrameH) {
                    frameH = maxFrameH
                    frameW = frameH * aspect
                }
                SideEffect {
                    frameWPx = frameW
                    frameHPx = frameH
                }
                val (coverW, coverH) = CropMath.coverSize(
                    bitmap.width, bitmap.height, frameW, frameH
                )
                val dispW = coverW * scale
                val dispH = coverH * scale
                val frameWDp = with(density) { frameW.toDp() }
                val frameHDp = with(density) { frameH.toDp() }

                Box(
                    modifier = Modifier
                        .size(frameWDp, frameHDp)
                        .clip(RoundedCornerShape(20.dp))
                        .pointerInput(bitmap, aspectLabel, frameW, frameH) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = CropMath.clampScale(scale * zoom)
                                val (cx, cy) = CropMath.clampOffset(
                                    offsetX + pan.x, offsetY + pan.y,
                                    bitmap.width, bitmap.height,
                                    frameW, frameH, scale
                                )
                                offsetX = cx
                                offsetY = cy
                            }
                        }
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "待裁剪的背景图",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .size(
                                with(density) { dispW.toDp() },
                                with(density) { dispH.toDp() }
                            )
                            .offset(
                                x = with(density) {
                                    ((frameW - dispW) / 2f + offsetX).toDp()
                                },
                                y = with(density) {
                                    ((frameH - dispH) / 2f + offsetY).toDp()
                                }
                            )
                    )
                    // Frame rim so the visible region reads clearly.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(2.dp, accent, RoundedCornerShape(20.dp))
                    )
                }
                // Dim everything outside the frame.
                // (Drawn as four bars around the centered frame.)
                val sideW = ((maxWidth - frameWDp) / 2).coerceAtLeast(0.dp)
                val sideH = ((maxHeight - frameHDp) / 2).coerceAtLeast(0.dp)
                if (sideH > 0.dp) {
                    Box(
                        Modifier.fillMaxWidth().height(sideH)
                            .align(Alignment.TopCenter)
                            .background(Color.Black.copy(alpha = 0.55f))
                    )
                    Box(
                        Modifier.fillMaxWidth().height(sideH)
                            .align(Alignment.BottomCenter)
                            .background(Color.Black.copy(alpha = 0.55f))
                    )
                }
                if (sideW > 0.dp) {
                    Box(
                        Modifier.width(sideW).height(frameHDp)
                            .align(Alignment.CenterStart)
                            .background(Color.Black.copy(alpha = 0.55f))
                    )
                    Box(
                        Modifier.width(sideW).height(frameHDp)
                            .align(Alignment.CenterEnd)
                            .background(Color.Black.copy(alpha = 0.55f))
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) { Text("取消") }
                Button(
                    onClick = {
                        val (cx, cy) = CropMath.clampOffset(
                            offsetX, offsetY, bitmap.width, bitmap.height,
                            frameWPx, frameHPx, scale
                        )
                        val rect = CropMath.cropRect(
                            bitmap.width, bitmap.height, frameWPx, frameHPx,
                            scale, cx, cy
                        )
                        onConfirm(rect.left, rect.top, rect.width, rect.height)
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentDeep.copy(alpha = 0.85f),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) { Text("使用这张", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}


@Composable
private fun PreviewRow(
    title: String,
    date: String,
    label: String,
    settings: WidgetSettingsData,
    textColor: Color,
    subColor: Color,
    labelColor: Color,
    capsuleBg: Color
) {
    val capsule = settings.rowStyle == RowStyle.CAPSULE || capsuleBg.alpha in 0.3f..0.4f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (capsule) {
                    Modifier.clip(RoundedCornerShape(14.dp)).background(capsuleBg)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                } else {
                    Modifier
                }
            )
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = (15 * settings.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (settings.alignCenter) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
            if (settings.showDate) {
                Text(
                    text = date,
                    fontSize = (12 * settings.fontScale).sp,
                    color = subColor,
                    maxLines = 1,
                    textAlign = if (settings.alignCenter) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = (15 * settings.fontScale).sp,
            fontWeight = FontWeight.Bold,
            color = labelColor
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventEditorDialog(
    existing: ScheduleEvent?,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (ScheduleEvent) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var date by remember { mutableStateOf(existing?.date ?: initialDate) }
    var type by remember { mutableStateOf(existing?.type ?: EventType.NORMAL) }
    var repeatYearly by remember { mutableStateOf(existing?.repeatYearly ?: false) }
    var color by remember { mutableStateOf(existing?.color ?: EventColor.BLUE) }
    var icon by remember { mutableStateOf(existing?.icon ?: "") }
    var pinned by remember { mutableStateOf(existing?.pinned ?: false) }
    var showDatePicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF2E1B26).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = if (existing == null) "添加事项" else "编辑事项",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val titleFocus = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    if (existing == null) titleFocus.requestFocus()
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(60) },
                    label = { Text("标题") },
                    placeholder = { Text("比如：朋友生日") },
                    singleLine = true,
                    colors = glassFieldColors(),
                    modifier = Modifier.fillMaxWidth().focusRequester(titleFocus)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "日期",
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { showDatePicker = true }) {
                        Text(
                            text = "${date.year}年${date.monthValue}月${date.dayOfMonth}日",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == EventType.NORMAL,
                        onClick = { type = EventType.NORMAL },
                        label = { Text("普通") },
                        colors = glassChipColors(),
                        border = glassChipBorder(type == EventType.NORMAL)
                    )
                    FilterChip(
                        selected = type == EventType.BIRTHDAY,
                        onClick = {
                            type = EventType.BIRTHDAY
                            // Birthdays repeat yearly and use the pink highlight.
                            repeatYearly = true
                            color = EventColor.PINK
                        },
                        label = { Text("🎂 生日") },
                        colors = glassChipColors(),
                        border = glassChipBorder(type == EventType.BIRTHDAY)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("每年重复", color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "过了自动算到下一年",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = repeatYearly, onCheckedChange = { repeatYearly = it }, colors = glassSwitchColors())
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("颜色", color = MaterialTheme.colorScheme.onSurface)
                    EventColor.ALL.forEach { key ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(eventColor(key))
                                .clickable { color = key }
                        ) {
                            if (color == key) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "已选颜色",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("图标", color = MaterialTheme.colorScheme.onSurface)
                    EventIcon.ALL.chunked(5).forEach { rowIcons ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowIcons.forEach { emoji ->
                                FilterChip(
                                    selected = icon == emoji,
                                    onClick = { icon = emoji },
                                    label = { Text(if (emoji.isEmpty()) "无" else emoji) },
                                    colors = glassChipColors(),
                                    border = glassChipBorder(icon == emoji)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("置顶显示", color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "在小部件里优先显示，即使天数更远",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = pinned, onCheckedChange = { pinned = it }, colors = glassSwitchColors())
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("备注（可选）") },
                    colors = glassFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onSave(
                            ScheduleEvent(
                                id = existing?.id ?: 0L,
                                title = title.trim(),
                                note = note.trim(),
                                dateEpochDay = date.toEpochDay(),
                                type = type,
                                color = color,
                                repeatYearly = repeatYearly,
                                icon = icon,
                                pinned = pinned,
                                createdAt = existing?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    enabled = title.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LocalAccentDeep.current.copy(alpha = 0.6f),
                        contentColor = Color.White,
                        disabledContainerColor = Color.White.copy(alpha = 0.15f),
                        disabledContentColor = Color.White.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("保存", fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (onDelete != null) {
                        TextButton(onClick = onDelete) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("删除", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    TextButton(onClick = onDismiss) { Text("取消") }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        date = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
