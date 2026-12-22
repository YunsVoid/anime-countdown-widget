package com.yunsvoid.schedulewidget.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yunsvoid.schedulewidget.data.EventColor
import com.yunsvoid.schedulewidget.data.EventType
import com.yunsvoid.schedulewidget.data.ScheduleEvent
import com.yunsvoid.schedulewidget.data.WidgetSettings
import com.yunsvoid.schedulewidget.data.WidgetSettingsData
import com.yunsvoid.schedulewidget.domain.CountdownItem
import com.yunsvoid.schedulewidget.domain.countdownLabel
import com.yunsvoid.schedulewidget.domain.dateLabel
import com.yunsvoid.schedulewidget.domain.daysBetween
import com.yunsvoid.schedulewidget.domain.expiredEvents
import com.yunsvoid.schedulewidget.domain.occursOn
import com.yunsvoid.schedulewidget.domain.todayTitle
import com.yunsvoid.schedulewidget.domain.upcomingCountdowns
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@Composable
fun ScheduleApp(
    openAddSignal: Int = 0,
    viewModel: ScheduleViewModel = viewModel()
) {
    val events by viewModel.events.collectAsState()
    val widgetSettings by viewModel.widgetSettings.collectAsState()
    val backgroundVersion by viewModel.backgroundVersion.collectAsState()
    val today = remember { LocalDate.now() }

    var selectedDate by remember { mutableStateOf(today) }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(today)) }

    var showEditor by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<ScheduleEvent?>(null) }
    var editorInitialDate by remember { mutableStateOf(today) }

    // Widget "+" tap: open the add editor straight away.
    var handledSignal by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(openAddSignal) {
        if (openAddSignal > handledSignal) {
            handledSignal = openAddSignal
            editingEvent = null
            editorInitialDate = today
            showEditor = true
        }
    }

    val countdowns = remember(events, today) { upcomingCountdowns(events, today) }
    val expired = remember(events, today) { expiredEvents(events, today) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingEvent = null
                    editorInitialDate = selectedDate
                    showEditor = true
                },
                containerColor = AccentPinkDeep,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(Icons.Filled.Add, contentDescription = "添加事项")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isSystemInDarkTheme()) AnimeGradientDark else AnimeGradient)
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = "🌸 倒计时 ♪",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "主动添加的事项，会同步显示在桌面小部件上 ✨",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "🌸✨♪",
                        fontSize = 18.sp,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }
            }

            item {
                MonthCalendarCard(
                    month = displayedMonth,
                    today = today,
                    selectedDate = selectedDate,
                    events = events,
                    onMonthChange = { displayedMonth = it },
                    onSelectDate = { date ->
                        selectedDate = date
                        displayedMonth = YearMonth.from(date)
                    }
                )
                Text(
                    text = "在日历上选好日期，点右下角「＋」添加；长按桌面可添加「日程小部件」",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                )
            }

            item {
                WidgetBackgroundCard(
                    settings = widgetSettings,
                    backgroundVersion = backgroundVersion,
                    onPickImage = { uri -> viewModel.setWidgetBackground(uri) },
                    onClearImage = { viewModel.clearWidgetBackground() },
                    onOverlayChange = { viewModel.setOverlayAlpha(it) },
                    onLightTextChange = { viewModel.setLightText(it) }
                )
            }

            item {
                Text(
                    text = "已添加 ♪",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (countdowns.isEmpty() && expired.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🎂", fontSize = 36.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "还没有事项",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "点「＋」添加第一个吧，比如朋友生日",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(countdowns, key = { it.event.id }) { item ->
                CountdownCard(item = item, today = today) {
                    editingEvent = item.event
                    editorInitialDate = item.event.date
                    showEditor = true
                }
            }

            if (expired.isNotEmpty()) {
                item {
                    Text(
                        text = "已过期",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(expired, key = { "expired-${it.id}" }) { event ->
                    ExpiredCard(event = event, today = today) {
                        editingEvent = event
                        editorInitialDate = event.date
                        showEditor = true
                    }
                }
            }

            item { Spacer(Modifier.height(88.dp)) }
        }
    }

    if (showEditor) {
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
                    showEditor = false
                }
            }
        )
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
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${month.year}年${month.monthValue}月",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "上个月")
                }
                IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "下个月")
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
                                            if (isSelected) AccentPinkDeep else Color.Transparent
                                        )
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(1.5.dp, AccentPinkDeep, CircleShape)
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
                                            isToday -> AccentPinkDeep
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (hasEvent) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) Color.White else AccentPink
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

@Composable
private fun CountdownCard(item: CountdownItem, today: LocalDate, onClick: () -> Unit) {
    val event = item.event
    val isBirthday = event.isBirthday
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isBirthday) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            if (isBirthday) {
                Text("🎂", fontSize = 26.sp)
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
                    text = if (item.isToday) todayTitle(event) else event.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(dateLabel(item.occurrenceDate, today))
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
                text = countdownLabel(item.daysUntil),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (isBirthday) AccentPinkDeep else eventColor(event.color)
            )
        }
    }
}

@Composable
private fun ExpiredCard(event: ScheduleEvent, today: LocalDate, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(0.55f)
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
                    text = event.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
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
private fun WidgetBackgroundCard(
    settings: WidgetSettingsData,
    backgroundVersion: Int,
    onPickImage: (android.net.Uri) -> Unit,
    onClearImage: () -> Unit,
    onOverlayChange: (Float) -> Unit,
    onLightTextChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    // System Photo Picker: no gallery permission needed.
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickImage(uri)
    }

    var sliderValue by remember(settings.overlayAlpha) {
        mutableStateOf(settings.overlayAlpha)
    }
    val previewBitmap = remember(backgroundVersion, settings.hasCustomBackground) {
        if (settings.hasCustomBackground) {
            val file = WidgetSettings.backgroundFile(context)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        } else {
            null
        }
    }
    val previewTextColor = if (settings.hasCustomBackground && settings.lightText) {
        Color.White
    } else {
        Color(0xFF4A2B3D)
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "小部件背景 🌸",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Live preview approximating the widget.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(AnimeGradient)
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "小部件背景预览",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                (if (settings.lightText) Color.Black else Color.White)
                                    .copy(alpha = sliderValue)
                            )
                    )
                }
                Text(
                    text = "🌸✨♪",
                    fontSize = 16.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                )
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "1月11日 星期一",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = previewTextColor
                    )
                    Text(
                        text = "我的倒计时",
                        fontSize = 12.sp,
                        color = previewTextColor.copy(alpha = 0.75f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "🎂 朋友生日    还有19天",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = previewTextColor
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("选择背景图")
                }
                OutlinedButton(
                    onClick = onClearImage,
                    enabled = settings.hasCustomBackground,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("恢复默认")
                }
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "遮罩浓度",
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(sliderValue * 100).toInt()}%",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = { onOverlayChange(sliderValue) },
                    valueRange = 0f..0.8f,
                    enabled = settings.hasCustomBackground
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("文字颜色", color = MaterialTheme.colorScheme.onSurface)
                FilterChip(
                    selected = !settings.lightText,
                    onClick = { onLightTextChange(false) },
                    label = { Text("深色文字") }
                )
                FilterChip(
                    selected = settings.lightText,
                    onClick = { onLightTextChange(true) },
                    label = { Text("浅色文字") }
                )
            }

            Text(
                text = "选图走系统相册选择器，不需要相册权限；图片只存在本机，不联网。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
    var showDatePicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (existing == null) "添加事项" else "编辑事项",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题") },
                    placeholder = { Text("比如：朋友生日") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                        label = { Text("普通") }
                    )
                    FilterChip(
                        selected = type == EventType.BIRTHDAY,
                        onClick = {
                            type = EventType.BIRTHDAY
                            // Birthdays repeat yearly and use the pink highlight.
                            repeatYearly = true
                            color = EventColor.PINK
                        },
                        label = { Text("🎂 生日") }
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
                    Switch(checked = repeatYearly, onCheckedChange = { repeatYearly = it })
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

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（可选）") },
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
                                createdAt = existing?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("保存")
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
