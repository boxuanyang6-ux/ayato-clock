package com.adrian.ayatoclock

import android.app.*
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.*
import android.provider.Settings
import android.service.dreams.DreamService
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AlarmItem(
    val id: Long, val hour: Int, val minute: Int, val label: String,
    val enabled: Boolean, val days: Set<Int>, val vibrate: Boolean = true
) {
    fun timeText(): String = "%02d:%02d".format(hour, minute)
    fun daysText(): String = when {
        days.isEmpty() -> "仅一次"
        days == setOf(1,2,3,4,5) -> "工作日"
        days == setOf(6,7) -> "周末"
        days.size == 7 -> "每天"
        else -> days.sorted().joinToString(" ") { listOf("","周一","周二","周三","周四","周五","周六","周日")[it] }
    }
}

object TimeLogic {
    /** 下一次触发时刻; days 为空=仅一次, 1=周一..7=周日 */
    fun nextTrigger(hour: Int, minute: Int, days: Set<Int>, now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        for (add in 0..7) {
            val date = now.toLocalDate().plusDays(add.toLong())
            if (days.isNotEmpty() && date.dayOfWeek.value !in days) continue
            val candidate = LocalDateTime.of(date, LocalTime.of(hour, minute))
            if (candidate.isAfter(now)) return candidate
        }
        return LocalDateTime.of(now.toLocalDate().plusDays(1), LocalTime.of(hour, minute))
    }
    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val h = totalSec / 3600; val m = (totalSec % 3600) / 60; val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }
    fun formatStopwatch(ms: Long): String {
        val cs = (ms % 1000) / 10
        return formatDuration(ms) + ".%02d".format(cs)
    }
    fun parseLrc(lrc: String): List<Pair<Long, String>> {
        val regex = Regex("""\[(\d+):(\d{1,2})(?:[.:](\d{1,3}))?]""")
        val out = mutableListOf<Pair<Long, String>>()
        for (line in lrc.lineSequence()) {
            val matches = regex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val text = line.replace(regex, "").trim()
            if (text.isEmpty()) continue
            for (m in matches) {
                val min = m.groupValues[1].toLong(); val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0
                out.add((min * 60 + sec) * 1000 + frac to text)
            }
        }
        return out.sortedBy { it.first }
    }
    fun lyricIndexAt(lines: List<Pair<Long, String>>, posMs: Long): Int {
        var idx = -1
        for ((i, l) in lines.withIndex()) { if (l.first <= posMs) idx = i else break }
        return idx
    }
}

object AlarmStore {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("alarms", Context.MODE_PRIVATE)
    fun load(ctx: Context): List<AlarmItem> {
        val raw = prefs(ctx).getString("list", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").mapNotNull { line ->
            val p = line.split("|"); if (p.size < 7) return@mapNotNull null
            AlarmItem(p[0].toLong(), p[1].toInt(), p[2].toInt(),
                URLDecoder.decode(p[3], "UTF-8"), p[4] == "1",
                if (p[5].isBlank()) emptySet() else p[5].split(",").map { it.toInt() }.toSet(), p[6] == "1")
        }.sortedWith(compareBy({ it.hour }, { it.minute }))
    }
    fun save(ctx: Context, list: List<AlarmItem>) {
        val raw = list.joinToString("\n") { a ->
            listOf(a.id, a.hour, a.minute, URLEncoder.encode(a.label, "UTF-8"),
                if (a.enabled) 1 else 0, a.days.sorted().joinToString(","), if (a.vibrate) 1 else 0).joinToString("|")
        }
        prefs(ctx).edit().putString("list", raw).apply()
    }
}

object Scheduler {
    const val TIMER_ID = 900001L
    private fun pending(ctx: Context, id: Long, label: String, vibrate: Boolean, kind: String): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java).apply {
            action = "com.adrian.ayatoclock.RING.$id"
            putExtra("id", id); putExtra("label", label); putExtra("vibrate", vibrate); putExtra("kind", kind)
        }
        return PendingIntent.getBroadcast(ctx, id.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    fun scheduleAlarm(ctx: Context, alarm: AlarmItem) {
        cancel(ctx, alarm.id)
        if (!alarm.enabled) return
        val trigger = TimeLogic.nextTrigger(alarm.hour, alarm.minute, alarm.days)
        val millis = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        scheduleAt(ctx, alarm.id, millis, alarm.label.ifBlank { "闹钟" }, alarm.vibrate, "alarm")
    }
    fun scheduleAt(ctx: Context, id: Long, millis: Long, label: String, vibrate: Boolean, kind: String) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val show = PendingIntent.getActivity(ctx, (id + 500000).toInt(),
            Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), pending(ctx, id, label, vibrate, kind))
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending(ctx, id, label, vibrate, kind))
        }
    }
    fun cancel(ctx: Context, id: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pending(ctx, id, "", true, "alarm"))
    }
    fun rescheduleAll(ctx: Context) { AlarmStore.load(ctx).forEach { scheduleAlarm(ctx, it) } }
    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("id", 0)
        val label = intent.getStringExtra("label") ?: "闹钟"
        val vibrate = intent.getBooleanExtra("vibrate", true)
        val kind = intent.getStringExtra("kind") ?: "alarm"
        if (kind == "alarm") {
            val list = AlarmStore.load(context).map { a ->
                if (a.id == id && a.days.isEmpty()) a.copy(enabled = false) else a
            }
            AlarmStore.save(context, list)
            list.firstOrNull { it.id == id && it.days.isNotEmpty() }?.let { Scheduler.scheduleAlarm(context, it) }
        }
        val ring = Intent(context, RingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("id", id); putExtra("label", label); putExtra("vibrate", vibrate); putExtra("kind", kind)
        }
        // 全屏通知兜底锁屏场景
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("ring", "闹钟响铃", NotificationManager.IMPORTANCE_HIGH))
        val full = PendingIntent.getActivity(context, id.toInt(), ring,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(context, "ring")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(label).setContentText("时间到了")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(full, true).setContentIntent(full).setAutoCancel(true).build()
        try { nm.notify(id.toInt(), notif) } catch (e: Exception) { }
        try { context.startActivity(ring) } catch (e: Exception) { }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { Scheduler.rescheduleAll(context) }
}

class RingingActivity : ComponentActivity() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val label = intent.getStringExtra("label") ?: "闹钟"
        val kind = intent.getStringExtra("kind") ?: "alarm"
        val id = intent.getLongExtra("id", 0)
        val vibrate = intent.getBooleanExtra("vibrate", true)
        startRinging(vibrate)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Text(label, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        var now by remember { mutableStateOf(LocalTime.now()) }
                        LaunchedEffect(Unit) { while (true) { now = LocalTime.now(); kotlinx.coroutines.delay(500) } }
                        Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 84.sp, fontWeight = FontWeight.Light)
                        Spacer(Modifier.height(48.dp))
                        Button(onClick = { stopRinging(); finish() },
                            Modifier.fillMaxWidth().height(64.dp)) { Text("关闭", fontSize = 20.sp) }
                        if (kind == "alarm") {
                            Spacer(Modifier.height(16.dp))
                            OutlinedButton(onClick = {
                                Scheduler.scheduleAt(this@RingingActivity, id + 777000,
                                    System.currentTimeMillis() + 5 * 60 * 1000, label, vibrate, "snooze")
                                stopRinging(); finish()
                            }, Modifier.fillMaxWidth().height(56.dp)) { Text("贪睡 5 分钟", fontSize = 18.sp) }
                        }
                    }
                }
            }
        }
    }
    private fun startRinging(vibrate: Boolean) {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(this@RingingActivity, uri); isLooping = true; prepare(); start()
            }
        } catch (e: Exception) { }
        if (vibrate) {
            vibrator = getSystemService(Vibrator::class.java)
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 300, 500, 800), 0))
        }
    }
    private fun stopRinging() {
        try { player?.stop(); player?.release() } catch (e: Exception) { }
        player = null; vibrator?.cancel()
        getSystemService(NotificationManager::class.java).cancel(intent.getLongExtra("id", 0).toInt())
    }
    override fun onDestroy() { stopRinging(); super.onDestroy() }
}

/** 系统屏保: 设置 -> 屏保 -> 时光屏显时钟 */
class ClockDreamService : DreamService() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var timeView: TextView
    private lateinit var dateView: TextView
    private val tick = object : Runnable {
        override fun run() {
            val now = LocalDateTime.now()
            timeView.text = now.format(DateTimeFormatter.ofPattern("HH:mm"))
            dateView.text = now.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA))
            // 防烧屏: 每分钟微移
            val shift = (now.minute % 5 - 2) * 4f
            timeView.translationX = shift; timeView.translationY = -shift
            handler.postDelayed(this, 1000)
        }
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true; isFullscreen = true
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(Color.BLACK)
            setOnClickListener { finish() }
        }
        timeView = TextView(this).apply { textSize = 96f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }
        dateView = TextView(this).apply { textSize = 20f; setTextColor(Color.GRAY); gravity = Gravity.CENTER }
        layout.addView(timeView); layout.addView(dateView)
        setContentView(layout)
    }
    override fun onDreamingStarted() { super.onDreamingStarted(); handler.post(tick) }
    override fun onDreamingStopped() { handler.removeCallbacks(tick); super.onDreamingStopped() }
}

class ClockWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_clock)
            val pi = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            manager.updateAppWidget(id, views)
        }
    }
}

object Haptics {
    fun tap(view: android.view.View) {
        view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
    }
    fun confirm(view: android.view.View) {
        if (Build.VERSION.SDK_INT >= 30)
            view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
        else view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
    }
    fun tick(view: android.view.View) {
        if (Build.VERSION.SDK_INT >= 34)
            view.performHapticFeedback(android.view.HapticFeedbackConstants.SEGMENT_TICK)
        else view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
    }
}

fun openExactAlarmSettings(ctx: Context) {
    if (Build.VERSION.SDK_INT >= 31) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                android.net.Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { }
    }
}
