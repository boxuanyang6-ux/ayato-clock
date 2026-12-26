package com.adrian.ayatoclock

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AppTheme { App() } }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme, content = content)
}

fun prefs(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

@Composable
fun rememberNow(intervalMs: Long = 500): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(intervalMs) { while (true) { now = LocalDateTime.now(); delay(intervalMs) } }
    return now
}

data class City(val name: String, val zone: String)
val ALL_CITIES = listOf(
    City("北京", "Asia/Shanghai"), City("东京", "Asia/Tokyo"), City("首尔", "Asia/Seoul"),
    City("新加坡", "Asia/Singapore"), City("迪拜", "Asia/Dubai"), City("莫斯科", "Europe/Moscow"),
    City("伦敦", "Europe/London"), City("巴黎", "Europe/Paris"), City("柏林", "Europe/Berlin"),
    City("纽约", "America/New_York"), City("芝加哥", "America/Chicago"), City("洛杉矶", "America/Los_Angeles"),
    City("悉尼", "Australia/Sydney"), City("奥克兰", "Pacific/Auckland"), City("孟买", "Asia/Kolkata"),
    City("曼谷", "Asia/Bangkok"), City("香港", "Asia/Hong_Kong"), City("台北", "Asia/Taipei")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    var screenClock by remember { mutableStateOf(false) }
    var use24h by remember { mutableStateOf(prefs(ctx).getBoolean("24h", true)) }
    var showSeconds by remember { mutableStateOf(prefs(ctx).getBoolean("seconds", true)) }
    if (screenClock) {
        ScreenClock(use24h, showSeconds) { screenClock = false }
        return
    }
    val tabs = listOf("时钟", "闹钟", "秒表", "计时", "音乐", "屏显", "工具")
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, label ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i; Haptics.tick(view) },
                        icon = { Text(listOf("◷", "⏰", "⏱", "◔", "♪", "▦", "✦")[i], fontSize = 18.sp) },
                        label = { Text(label) })
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                0 -> ClockScreen(use24h, showSeconds,
                    on24h = { use24h = it; prefs(ctx).edit().putBoolean("24h", it).apply() },
                    onSeconds = { showSeconds = it; prefs(ctx).edit().putBoolean("seconds", it).apply() },
                    onScreenClock = { screenClock = true })
                1 -> AlarmScreen()
                2 -> StopwatchScreen()
                3 -> TimerScreen()
                4 -> MusicScreen()
                5 -> ScreenClockEntry { screenClock = true }
                6 -> ToolsScreen()
            }
        }
    }
}

@Composable
fun AnalogClock(now: LocalDateTime, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(color.copy(alpha = 0.12f), r, c)
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0 - 90)
            val long = i % 5 == 0
            val r1 = r * if (long) 0.86f else 0.92f
            drawLine(if (long) onSurface else onSurface.copy(alpha = 0.4f),
                Offset(c.x + (r1 * cos(a)).toFloat(), c.y + (r1 * sin(a)).toFloat()),
                Offset(c.x + (r * 0.97f * cos(a)).toFloat(), c.y + (r * 0.97f * sin(a)).toFloat()),
                strokeWidth = if (long) 4f else 2f, cap = StrokeCap.Round)
        }
        fun hand(angleDeg: Double, len: Float, width: Float, col: Color) {
            val a = Math.toRadians(angleDeg - 90)
            drawLine(col, c, Offset(c.x + (r * len * cos(a)).toFloat(), c.y + (r * len * sin(a)).toFloat()),
                strokeWidth = width, cap = StrokeCap.Round)
        }
        val sec = now.second + now.nano / 1e9
        val min = now.minute + sec / 60
        val hour = (now.hour % 12) + min / 60
        hand(hour * 30, 0.5f, 10f, onSurface)
        hand(min * 6, 0.74f, 7f, onSurface)
        hand(sec * 6, 0.84f, 3f, color)
        drawCircle(color, 8f, c)
    }
}

fun timePattern(use24h: Boolean, seconds: Boolean) = when {
    use24h && seconds -> "HH:mm:ss"; use24h -> "HH:mm"
    seconds -> "h:mm:ss a"; else -> "h:mm a"
}

@Composable
fun ClockScreen(use24h: Boolean, showSeconds: Boolean, on24h: (Boolean) -> Unit,
                onSeconds: (Boolean) -> Unit, onScreenClock: () -> Unit) {
    val ctx = LocalContext.current
    val now = rememberNow(200)
    var selected by remember {
        mutableStateOf(prefs(ctx).getString("cities", "东京,伦敦,纽约")!!.split(",").filter { it.isNotBlank() }.toSet())
    }
    var showCityPicker by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                AnalogClock(now, Modifier.size(220.dp))
                Spacer(Modifier.height(8.dp))
                Text(now.format(DateTimeFormatter.ofPattern(timePattern(use24h, showSeconds), Locale.CHINA)),
                    fontSize = 52.sp, fontWeight = FontWeight.Light, fontFamily = FontFamily.SansSerif)
                Text(now.format(DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val next = AlarmStore.load(ctx).filter { it.enabled }
                    .map { TimeLogic.nextTrigger(it.hour, it.minute, it.days) }.minOrNull()
                if (next != null) {
                    Spacer(Modifier.height(6.dp))
                    AssistChip(onClick = {}, label = {
                        Text("下个闹钟 " + next.format(DateTimeFormatter.ofPattern("M月d日 HH:mm")))
                    })
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("世界时钟", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showCityPicker = true }) { Text("添加城市") }
            }
        }
        items(ALL_CITIES.filter { it.name in selected }) { city ->
            val zoned = ZonedDateTime.now(ZoneId.of(city.zone))
            val localOffset = ZoneId.systemDefault().rules.getOffset(Instant.now()).totalSeconds
            val diffH = (zoned.offset.totalSeconds - localOffset) / 3600
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(city.name, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Text((if (diffH >= 0) "+$diffH" else "$diffH") + " 小时 · " +
                            zoned.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                    Text(zoned.format(DateTimeFormatter.ofPattern(timePattern(use24h, false), Locale.CHINA)),
                        fontSize = 30.sp, fontWeight = FontWeight.Light)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("24 小时制", Modifier.weight(1f)); Switch(use24h, on24h)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("显示秒", Modifier.weight(1f)); Switch(showSeconds, onSeconds)
                    }
                    Button(onClick = onScreenClock, Modifier.fillMaxWidth()) { Text("进入屏显时钟") }
                }
            }
        }
    }
    if (showCityPicker) {
        AlertDialog(onDismissRequest = { showCityPicker = false },
            title = { Text("选择城市") },
            text = {
                LazyColumn(Modifier.height(400.dp)) {
                    items(ALL_CITIES) { city ->
                        Row(Modifier.fillMaxWidth().clickable {
                            selected = if (city.name in selected) selected - city.name else selected + city.name
                            prefs(ctx).edit().putString("cities", selected.joinToString(",")).apply()
                        }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(city.name, Modifier.weight(1f))
                            Checkbox(city.name in selected, onCheckedChange = null)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCityPicker = false }) { Text("完成") } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmScreen() {
    val ctx = LocalContext.current
    var alarms by remember { mutableStateOf(AlarmStore.load(ctx)) }
    var editing by remember { mutableStateOf<AlarmItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun persist(list: List<AlarmItem>) {
        alarms = list.sortedWith(compareBy({ it.hour }, { it.minute }))
        AlarmStore.save(ctx, alarms)
        alarms.forEach { Scheduler.scheduleAlarm(ctx, it) }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("闹钟", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                if (!Scheduler.canExact(ctx)) {
                    Spacer(Modifier.height(8.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("未授予「精确闹钟」权限, 闹钟可能不准时", fontWeight = FontWeight.Bold)
                            TextButton(onClick = { openExactAlarmSettings(ctx) }) { Text("去授权") }
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = {
                    Scheduler.scheduleAt(ctx, 888001L, System.currentTimeMillis() + 10000, "测试闹钟", true, "alarm")
                }) { Text("10 秒后测试响铃") }
            }
            if (alarms.isEmpty()) item {
                Text("还没有闹钟, 点右下角添加。", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 40.dp))
            }
            items(alarms, key = { it.id }) { alarm ->
                Card(Modifier.fillMaxWidth().clickable { editing = alarm; showEditor = true },
                    shape = RoundedCornerShape(20.dp)) {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).alpha(if (alarm.enabled) 1f else 0.45f)) {
                            Text(alarm.timeText(), fontSize = 40.sp, fontWeight = FontWeight.Light)
                            Text(listOf(alarm.label, alarm.daysText()).filter { it.isNotBlank() }.joinToString(" · "),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (alarm.enabled) Text("下次 " + TimeLogic.nextTrigger(alarm.hour, alarm.minute, alarm.days)
                                .format(DateTimeFormatter.ofPattern("M月d日 HH:mm")),
                                color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                        }
                        val alarmView = LocalView.current
                        Switch(alarm.enabled, onCheckedChange = { on -> Haptics.confirm(alarmView)
                            if (on && Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            persist(alarms.map { if (it.id == alarm.id) it.copy(enabled = on) else it })
                        })
                    }
                }
            }
        }
        val fabView = LocalView.current
        FloatingActionButton(onClick = { Haptics.tap(fabView); editing = null; showEditor = true },
            Modifier.align(Alignment.BottomEnd).padding(20.dp)) { Text("＋", fontSize = 24.sp) }
    }
    if (showEditor) {
        val base = editing
        val picker = rememberTimePickerState(base?.hour ?: 7, base?.minute ?: 0, true)
        var label by remember { mutableStateOf(base?.label ?: "") }
        var days by remember { mutableStateOf(base?.days ?: emptySet()) }
        var vibrate by remember { mutableStateOf(base?.vibrate ?: true) }
        AlertDialog(onDismissRequest = { showEditor = false },
            title = { Text(if (base == null) "新建闹钟" else "编辑闹钟") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(picker)
                    OutlinedTextField(label, { label = it }, label = { Text("标签") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("一","二","三","四","五","六","日").forEachIndexed { i, d ->
                            val day = i + 1
                            FilterChip(selected = day in days, onClick = {
                                days = if (day in days) days - day else days + day
                            }, label = { Text(d) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("振动", Modifier.weight(1f)); Switch(vibrate, { vibrate = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val item = AlarmItem(base?.id ?: System.currentTimeMillis(), picker.hour, picker.minute,
                        label.trim(), true, days, vibrate)
                    persist(if (base == null) alarms + item else alarms.map { if (it.id == base.id) item else it })
                    showEditor = false
                }) { Text("保存") }
            },
            dismissButton = {
                Row {
                    if (base != null) TextButton(onClick = {
                        Scheduler.cancel(ctx, base.id); persist(alarms.filter { it.id != base.id }); showEditor = false
                    }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { showEditor = false }) { Text("取消") }
                }
            })
    }
}

@Composable
fun StopwatchScreen() {
    var running by remember { mutableStateOf(false) }
    var baseElapsed by remember { mutableLongStateOf(0L) }
    var startAt by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf<List<Long>>(emptyList()) }
    LaunchedEffect(running) {
        while (running) { elapsed = baseElapsed + (SystemClock.elapsedRealtime() - startAt); delay(16) }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("秒表", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.Start))
        Spacer(Modifier.height(40.dp))
        Text(TimeLogic.formatStopwatch(elapsed), fontSize = 64.sp, fontWeight = FontWeight.Light,
            fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val swView = LocalView.current
            OutlinedButton(onClick = {
                Haptics.tick(swView)
                if (running) laps = listOf(elapsed) + laps
                else { elapsed = 0; baseElapsed = 0; laps = emptyList() }
            }, Modifier.size(width = 110.dp, height = 56.dp)) { Text(if (running) "计圈" else "重置") }
            Button(onClick = {
                Haptics.confirm(swView)
                if (running) { baseElapsed = elapsed; running = false }
                else { startAt = SystemClock.elapsedRealtime(); running = true }
            }, Modifier.size(width = 130.dp, height = 56.dp)) { Text(if (running) "暂停" else "开始", fontSize = 18.sp) }
        }
        Spacer(Modifier.height(24.dp))
        LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(laps) { i, lap ->
                val prev = laps.getOrNull(i + 1) ?: 0L
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                        Text("第 ${laps.size - i} 圈", Modifier.weight(1f))
                        Text("+" + TimeLogic.formatStopwatch(lap - prev),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(16.dp))
                        Text(TimeLogic.formatStopwatch(lap), fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

@Composable
fun TimerScreen() {
    val ctx = LocalContext.current
    var minutes by remember { mutableFloatStateOf(5f) }
    var totalMs by remember { mutableLongStateOf(0L) }
    var endAt by remember { mutableLongStateOf(0L) }
    var remainMs by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    var pausedRemain by remember { mutableLongStateOf(0L) }
    LaunchedEffect(running, endAt) {
        while (running) {
            remainMs = (endAt - System.currentTimeMillis()).coerceAtLeast(0)
            if (remainMs == 0L) { running = false; break }
            delay(100)
        }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("计时器", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.Start))
        Spacer(Modifier.height(32.dp))
        Box(contentAlignment = Alignment.Center) {
            val progress = if (totalMs > 0) remainMs.toFloat() / totalMs else 1f
            CircularProgressIndicator(progress = { progress }, Modifier.size(260.dp), strokeWidth = 12.dp)
            Text(if (totalMs == 0L) TimeLogic.formatDuration(minutes.toLong() * 60000)
                else TimeLogic.formatDuration(remainMs + 999),
                fontSize = 56.sp, fontWeight = FontWeight.Light, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.height(28.dp))
        if (totalMs == 0L) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 10, 15, 30, 60).forEach { m ->
                    FilterChip(selected = minutes.toInt() == m, onClick = { minutes = m.toFloat() },
                        label = { Text("${m}分") })
                }
            }
            Slider(minutes, { minutes = it }, valueRange = 1f..180f, steps = 178,
                modifier = Modifier.padding(horizontal = 8.dp))
            Text("${minutes.toInt()} 分钟", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (totalMs > 0) OutlinedButton(onClick = {
                Scheduler.cancel(ctx, Scheduler.TIMER_ID)
                running = false; totalMs = 0; remainMs = 0
            }, Modifier.size(width = 110.dp, height = 56.dp)) { Text("取消") }
            val timerView = LocalView.current
            Button(onClick = {
                Haptics.confirm(timerView)
                when {
                    running -> { pausedRemain = remainMs; running = false; Scheduler.cancel(ctx, Scheduler.TIMER_ID) }
                    totalMs > 0 -> {
                        endAt = System.currentTimeMillis() + pausedRemain; running = true
                        Scheduler.scheduleAt(ctx, Scheduler.TIMER_ID, endAt, "计时结束", true, "timer")
                    }
                    else -> {
                        totalMs = minutes.toLong() * 60000; remainMs = totalMs
                        endAt = System.currentTimeMillis() + totalMs; running = true
                        Scheduler.scheduleAt(ctx, Scheduler.TIMER_ID, endAt, "计时结束", true, "timer")
                    }
                }
            }, Modifier.size(width = 130.dp, height = 56.dp)) {
                Text(if (running) "暂停" else if (totalMs > 0) "继续" else "开始", fontSize = 18.sp)
            }
        }
    }
}
