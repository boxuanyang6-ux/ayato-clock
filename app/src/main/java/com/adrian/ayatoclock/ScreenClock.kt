package com.adrian.ayatoclock

import android.view.WindowManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

val CITY_FLAGS = mapOf(
    "北京" to "🇨🇳", "东京" to "🇯🇵", "首尔" to "🇰🇷", "新加坡" to "🇸🇬", "迪拜" to "🇦🇪",
    "莫斯科" to "🇷🇺", "伦敦" to "🇬🇧", "巴黎" to "🇫🇷", "柏林" to "🇩🇪", "纽约" to "🇺🇸",
    "芝加哥" to "🇺🇸", "洛杉矶" to "🇺🇸", "悉尼" to "🇦🇺", "奥克兰" to "🇳🇿", "孟买" to "🇮🇳",
    "曼谷" to "🇹🇭", "香港" to "🇭🇰", "台北" to "🇹🇼"
)
val MOTTOS = listOf(
    "不积跬步，无以至千里" to "荀子",
    "路漫漫其修远兮，吾将上下而求索" to "屈原",
    "海内存知己，天涯若比邻" to "王勃",
    "山重水复疑无路，柳暗花明又一村" to "陆游",
    "纸上得来终觉浅，绝知此事要躬行" to "陆游",
    "问渠那得清如许，为有源头活水来" to "朱熹",
    "不畏浮云遮望眼，自缘身在最高层" to "王安石",
    "人生如逆旅，我亦是行人" to "苏轼",
    "且将新火试新茶，诗酒趁年华" to "苏轼",
    "莫愁前路无知己，天下谁人不识君" to "高适",
    "长风破浪会有时，直挂云帆济沧海" to "李白",
    "天生我材必有用，千金散尽还复来" to "李白",
    "会当凌绝顶，一览众山小" to "杜甫",
    "落红不是无情物，化作春泥更护花" to "龚自珍",
    "千磨万击还坚劲，任尔东西南北风" to "郑燮",
    "宝剑锋从磨砺出，梅花香自苦寒来" to "佚名",
    "业精于勤，荒于嬉；行成于思，毁于随" to "韩愈",
    "博观而约取，厚积而薄发" to "苏轼",
    "不经历风雨，怎么见彩虹" to "佚名",
    "时间就是生命，时间就是速度，时间就是力量" to "郭沫若",
    "一寸光阴一寸金，寸金难买寸光阴" to "谚语",
    "明日复明日，明日何其多" to "钱鹤滩",
    "黑发不知勤学早，白首方悔读书迟" to "颜真卿",
    "读书破万卷，下笔如有神" to "杜甫",
    "欲穷千里目，更上一层楼" to "王之涣",
    "沉舟侧畔千帆过，病树前头万木春" to "刘禹锡",
    "山穷水尽疑无路，柳暗花明又一村" to "陆游",
    "竹杖芒鞋轻胜马，谁怕？一蓑烟雨任平生" to "苏轼",
    "回首向来萧瑟处，归去，也无风雨也无晴" to "苏轼",
    "此心安处是吾乡" to "苏轼"
)
val SCREEN_TEMPLATES = listOf("焦点", "海报", "极简", "堆叠", "轨道", "气泡", "表盘", "双块", "混合", "丝带")

data class ScreenPalette(val bg: Color, val fg: Color, val sub: Color, val accent: Color, val card: Color)

/** 单个数字滚动动画 */
@Composable
fun AnimatedDigit(digit: Char, fontSize: Int, color: Color, weight: FontWeight = FontWeight.Light) {
    AnimatedContent(targetState = digit, label = "digit",
        transitionSpec = {
            (slideInVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { it } +
                fadeIn(tween(250))) togetherWith
                (slideOutVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { -it } +
                    fadeOut(tween(200)))
        }) { d ->
        Text(d.toString(), color = color, fontSize = fontSize.sp, fontWeight = weight,
            fontFamily = FontFamily.SansSerif, maxLines = 1, softWrap = false)
    }
}

@Composable
fun AnimatedTimeText(text: String, fontSize: Int, color: Color, weight: FontWeight = FontWeight.Light) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        text.forEach { ch ->
            if (ch.isDigit()) AnimatedDigit(ch, fontSize, color, weight)
            else Text(ch.toString(), color = color, fontSize = fontSize.sp, fontWeight = weight,
                maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun SecondsBadge(second: Int, palette: ScreenPalette, size: Int = 76) {
    val progress by animateFloatAsState(second / 60f, tween(400), label = "secProgress")
    val pulse by animateFloatAsState(if (second % 2 == 0) 1f else 1.06f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "pulse")
    Box(Modifier.size(size.dp).graphicsLayer { scaleX = pulse; scaleY = pulse },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(palette.fg)
            drawArc(palette.accent, -90f, progress * 360f, false,
                topLeft = Offset(4f, 4f), size = Size(this.size.width - 8f, this.size.height - 8f),
                style = Stroke(width = 5f, cap = StrokeCap.Round))
        }
        AnimatedDigit('0' + second / 10, size / 3, palette.bg, FontWeight.Bold)
        // 两位秒并排显示
        Row {
            Text("%02d".format(second), color = palette.bg, fontSize = (size / 3).sp,
                fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun ScreenClock(use24hInit: Boolean, showSecondsInit: Boolean, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val now = rememberNow(200)
    val p = prefs(ctx)
    var showPanel by remember { mutableStateOf(true) }
    var template by remember { mutableIntStateOf(p.getInt("sc_template", 0)) }
    var appearance by remember { mutableIntStateOf(p.getInt("sc_appearance", 1)) } // 0主题 1暗色 2柔和
    var use24h by remember { mutableStateOf(p.getBoolean("sc_24h", use24hInit)) }
    var showSeconds by remember { mutableStateOf(p.getBoolean("sc_seconds", showSecondsInit)) }
    var showDate by remember { mutableStateOf(p.getBoolean("sc_date", true)) }
    var showWorld by remember { mutableStateOf(p.getBoolean("sc_world", false)) }
    var burnIn by remember { mutableStateOf(p.getBoolean("sc_burnin", true)) }
    var keepAwake by remember { mutableStateOf(p.getBoolean("sc_awake", true)) }
    var customBrightness by remember { mutableStateOf(p.getBoolean("sc_custom_bright", false)) }
    var brightness by remember { mutableFloatStateOf(p.getFloat("sc_bright", 0.6f)) }
    var worldCities by remember {
        mutableStateOf(p.getString("sc_cities", "东京,伦敦,纽约")!!.split(",").filter { it.isNotBlank() }.toSet())
    }
    var showCityPicker by remember { mutableStateOf(false) }
    var contentMode by remember { mutableIntStateOf(p.getInt("sc_content", 0)) } // 0歌曲 1格言
    var customMotto by remember { mutableStateOf(p.getString("sc_motto", "") ?: "") }
    var mottoProvider by remember { mutableIntStateOf(p.getInt("sc_motto_provider", 1)) }
    var showProviderPicker by remember { mutableStateOf(false) }
    var mottoRefresh by remember { mutableIntStateOf(0) }
    var onlineMotto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var mottoLoading by remember { mutableStateOf(false) }
    var favorites by remember {
        mutableStateOf((p.getString("sc_favorites", "") ?: "").split("\n").filter { it.isNotBlank() })
    }
    LaunchedEffect(mottoProvider, mottoRefresh, contentMode) {
        if (contentMode == 1 && mottoProvider in 1..3) {
            mottoLoading = true
            onlineMotto = fetchMotto(mottoProvider)
            mottoLoading = false
        }
    }
    fun save(block: android.content.SharedPreferences.Editor.() -> Unit) { p.edit().apply(block).apply() }

    val info = activeNow()
    val pos = rememberPosition(info?.local ?: true, info?.playing ?: false)
    val (lines, lyricsLoading) = rememberLyrics(info?.title ?: "", info?.artist ?: "", info?.durationMs ?: 0)
    val lyricIdx = TimeLogic.lyricIndexAt(lines, pos)

    val scheme = MaterialTheme.colorScheme
    val targetPalette = when (appearance) {
        0 -> ScreenPalette(scheme.primaryContainer, scheme.onPrimaryContainer,
            scheme.onPrimaryContainer.copy(alpha = 0.65f), scheme.primary, scheme.surface.copy(alpha = 0.55f))
        2 -> ScreenPalette(Color(0xFFF2EFE9), Color(0xFF1C1B1A), Color(0xFF8A8580),
            Color(0xFFB08968), Color.White.copy(alpha = 0.7f))
        else -> ScreenPalette(Color.Black, Color.White, Color(0xFF9E9E9E),
            scheme.primary, Color.White.copy(alpha = 0.08f))
    }
    val bg by animateColorAsState(targetPalette.bg, tween(600), label = "bg")
    val fg by animateColorAsState(targetPalette.fg, tween(600), label = "fg")
    val palette = targetPalette.copy(bg = bg, fg = fg)

    DisposableEffect(Unit) {
        val window = (ctx as? android.app.Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val attrs = window?.attributes; attrs?.screenBrightness = -1f; window?.attributes = attrs
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    LaunchedEffect(keepAwake, customBrightness, brightness) {
        val window = (ctx as? android.app.Activity)?.window
        if (keepAwake) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val attrs = window?.attributes
        attrs?.screenBrightness = if (customBrightness) brightness else -1f
        window?.attributes = attrs
    }
    LaunchedEffect(showPanel) { if (showPanel) { delay(6000); showPanel = false } }

    val shiftX = if (burnIn) ((now.minute % 5) - 2) * 3 else 0
    val shiftY = if (burnIn) ((now.minute % 3) - 1) * 3 else 0
    val timeText = now.format(DateTimeFormatter.ofPattern(
        if (use24h) "HH:mm" else "h:mm", Locale.CHINA))
    val dateText = now.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA))

    Box(Modifier.fillMaxSize().background(bg)
        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null) { Haptics.tick(view); showPanel = !showPanel }) {

        Column(Modifier.fillMaxSize().offset(x = shiftX.dp, y = shiftY.dp)
            .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(targetState = template, label = "template",
                transitionSpec = {
                    (fadeIn(tween(450)) + scaleIn(initialScale = 0.92f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow))) togetherWith
                        (fadeOut(tween(250)) + scaleOut(targetScale = 1.05f, animationSpec = tween(250)))
                },
                modifier = Modifier.weight(1f)) { t ->
                TemplateBody(t, now, timeText, dateText, showSeconds, showDate, palette)
            }

            if (showWorld && worldCities.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    ALL_CITIES.filter { it.name in worldCities }.forEach { city ->
                        val zoned = ZonedDateTime.now(ZoneId.of(city.zone))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${CITY_FLAGS[city.name] ?: ""} ${city.name}",
                                color = palette.sub, fontSize = 13.sp, maxLines = 1, softWrap = false)
                            Text(zoned.format(DateTimeFormatter.ofPattern(
                                if (use24h) "HH:mm" else "h:mm a", Locale.CHINA)),
                                color = palette.fg, fontSize = 20.sp, fontWeight = FontWeight.Medium,
                                maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            if (contentMode == 1) {
                Spacer(Modifier.height(18.dp))
                val dayIndex = (now.toLocalDate().toEpochDay() % MOTTOS.size).toInt()
                val motto = when (mottoProvider) {
                    1, 2, 3 -> onlineMotto ?: MOTTOS[dayIndex]
                    4 -> customMotto.ifBlank { MOTTOS[dayIndex].first } to ""
                    5 -> if (favorites.isEmpty()) "还没有收藏, 点下方 ♡ 收藏当前格言" to ""
                        else favorites[(now.toLocalDate().toEpochDay() % favorites.size).toInt()]
                            .split("|").let { it[0] to it.getOrElse(1) { "" } }
                    else -> MOTTOS[dayIndex]
                }
                AnimatedContent(targetState = motto, label = "motto",
                    transitionSpec = {
                        (fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 3 }) togetherWith
                            (fadeOut(tween(400)) + slideOutVertically(tween(400)) { -it / 3 })
                    }) { (text, author) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("“", color = palette.accent, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                        Text(text, color = palette.fg, fontSize = 25.sp, fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center, lineHeight = 36.sp,
                            modifier = Modifier.padding(horizontal = 12.dp))
                        if (author.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text("—— $author", color = palette.sub, fontSize = 15.sp)
                        }
                    }
                }
                if (mottoLoading) {
                    Spacer(Modifier.height(8.dp))
                    LyricsLoading(Modifier.height(50.dp), dark = appearance != 2)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = { Haptics.tick(view); mottoRefresh++ }) {
                        Text("↻ 换一句", color = palette.sub)
                    }
                    val favKey = motto.first + "|" + motto.second
                    TextButton(onClick = {
                        Haptics.confirm(view)
                        favorites = if (favKey in favorites) favorites - favKey else favorites + favKey
                        save { putString("sc_favorites", favorites.joinToString("\n")) }
                    }) {
                        Text(if (favKey in favorites) "♥ 已收藏" else "♡ 收藏",
                            color = if (favKey in favorites) palette.accent else palette.sub)
                    }
                }
            } else if (info != null) {
                Spacer(Modifier.height(18.dp))
                Text("♪ ${info.title} · ${info.artist}", color = palette.sub,
                    fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
                when {
                    lyricIdx >= 0 -> AnimatedContent(targetState = lyricIdx, label = "screenLyric",
                        transitionSpec = {
                            (slideInVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) { it / 2 } +
                                fadeIn(tween(450))) togetherWith
                                (slideOutVertically(animationSpec = tween(350)) { -it / 2 } + fadeOut(tween(250)))
                        }) { idx ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(lines[idx].second, color = palette.fg, fontSize = 24.sp,
                                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            lines.getOrNull(idx + 1)?.let {
                                Spacer(Modifier.height(6.dp))
                                Text(it.second, color = palette.sub, fontSize = 17.sp,
                                    textAlign = TextAlign.Center)
                            }
                        }
                    }
                    lyricsLoading -> LyricsLoading(Modifier.height(80.dp), dark = appearance != 2)
                    else -> Text("暂无歌词", color = palette.sub, fontSize = 15.sp)
                }
            }
            if (burnIn) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(5) { i ->
                        Box(Modifier.size(4.dp).clip(CircleShape)
                            .background(palette.sub.copy(alpha = if (i == now.minute % 5) 0.9f else 0.3f)))
                    }
                }
            }
        }

        AnimatedVisibility(showPanel, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow)) { it } + fadeIn(tween(300)),
            exit = slideOutVertically(animationSpec = tween(300)) { it } + fadeOut(tween(200))) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                .padding(vertical = 14.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(width = 44.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)))
                Spacer(Modifier.height(12.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    item {
                        SettingsCard("时间屏幕", "模板") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SCREEN_TEMPLATES.chunked(3).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { name ->
                                            val idx = SCREEN_TEMPLATES.indexOf(name)
                                            FilterChip(selected = template == idx, onClick = {
                                                Haptics.tick(view); template = idx
                                                save { putInt("sc_template", idx) }
                                            }, label = { Text(name, maxLines = 1, softWrap = false) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SettingsCard("外观", "主题") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("主题", "暗色", "柔和").forEachIndexed { i, label ->
                                    FilterChip(selected = appearance == i, onClick = {
                                        Haptics.tick(view); appearance = i
                                        save { putInt("sc_appearance", i) }
                                    }, label = { Text(label) })
                                }
                            }
                        }
                    }
                    item {
                        SettingsCard("显示内容", "元素") {
                            Column {
                                SettingSwitch("24 小时制", use24h) {
                                    use24h = it; save { putBoolean("sc_24h", it) }
                                }
                                SettingSwitch("秒数", showSeconds) {
                                    showSeconds = it; save { putBoolean("sc_seconds", it) }
                                }
                                SettingSwitch("日期", showDate) {
                                    showDate = it; save { putBoolean("sc_date", it) }
                                }
                            }
                        }
                    }
                    item {
                        SettingsCard("底部内容", "歌曲 / 格言") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                    SegmentedButton(selected = contentMode == 0, onClick = {
                                        Haptics.tick(view); contentMode = 0
                                        save { putInt("sc_content", 0) }
                                    }, shape = SegmentedButtonDefaults.itemShape(0, 2),
                                        modifier = Modifier.weight(1f)) {
                                        Text("♪ 歌曲", maxLines = 1, softWrap = false)
                                    }
                                    SegmentedButton(selected = contentMode == 1, onClick = {
                                        Haptics.tick(view); contentMode = 1
                                        save { putInt("sc_content", 1) }
                                    }, shape = SegmentedButtonDefaults.itemShape(1, 2),
                                        modifier = Modifier.weight(1f)) {
                                        Text("❝ 格言", maxLines = 1, softWrap = false)
                                    }
                                }
                                if (contentMode == 1) {
                                    OutlinedButton(onClick = { showProviderPicker = true },
                                        Modifier.fillMaxWidth()) {
                                        Text("格言服务: ${MOTTO_PROVIDERS[mottoProvider]}")
                                    }
                                    if (mottoProvider == 4) OutlinedTextField(customMotto, {
                                        customMotto = it; save { putString("sc_motto", it) }
                                    }, label = { Text("自定义格言 (留空用每日一句)") },
                                        modifier = Modifier.fillMaxWidth(), maxLines = 3)
                                    Text("在线服务失败时自动用内置格言兜底, 点 ↻ 可换一句。",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                } else {
                                    Text("显示正在播放的歌曲与同步歌词。",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    item {
                        SettingsCard("世界时钟", "城市") {
                            Column {
                                SettingSwitch("显示世界时钟", showWorld) {
                                    showWorld = it; save { putBoolean("sc_world", it) }
                                }
                                Text(worldCities.joinToString(" · ") {
                                    "${CITY_FLAGS[it] ?: ""}$it"
                                }.ifBlank { "未选择城市" },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { showCityPicker = true }) { Text("管理城市") }
                            }
                        }
                    }
                    item {
                        SettingsCard("防烧屏", "点阵保护") {
                            Column {
                                SettingSwitch("点阵保护", burnIn) {
                                    burnIn = it; save { putBoolean("sc_burnin", it) }
                                }
                                Text("画面每分钟微移, 底部点阵指示位置, 保护 OLED 屏幕。",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            }
                        }
                    }
                    item {
                        SettingsCard("屏幕", "常亮与亮度") {
                            Column {
                                SettingSwitch("屏幕常亮", keepAwake) {
                                    keepAwake = it; save { putBoolean("sc_awake", it) }
                                }
                                SettingSwitch("自定义亮度", customBrightness) {
                                    customBrightness = it; save { putBoolean("sc_custom_bright", it) }
                                }
                                if (customBrightness) {
                                    Slider(brightness, {
                                        brightness = it; save { putFloat("sc_bright", it) }
                                    }, valueRange = 0.05f..1f)
                                }
                                if (info != null) {
                                    Row(horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxWidth()) {
                                        IconButton(onClick = {
                                            Haptics.tap(view)
                                            if (info.local) Player.prev()
                                            else ExternalNow.controller?.transportControls?.skipToPrevious()
                                        }) { Text("⏮", fontSize = 22.sp) }
                                        IconButton(onClick = {
                                            Haptics.confirm(view)
                                            if (info.local) Player.toggle()
                                            else ExternalNow.controller?.transportControls?.let {
                                                if (info.playing) it.pause() else it.play()
                                            }
                                        }) { Text(if (info.playing) "❚❚" else "▶", fontSize = 22.sp) }
                                        IconButton(onClick = {
                                            Haptics.tap(view)
                                            if (info.local) Player.next()
                                            else ExternalNow.controller?.transportControls?.skipToNext()
                                        }) { Text("⏭", fontSize = 22.sp) }
                                    }
                                }
                                OutlinedButton(onClick = onExit, Modifier.fillMaxWidth()) { Text("退出屏显") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProviderPicker) {
        AlertDialog(onDismissRequest = { showProviderPicker = false },
            title = { Text("格言提供服务") },
            text = {
                Column {
                    MOTTO_PROVIDERS.forEachIndexed { i, label ->
                        Row(Modifier.fillMaxWidth().clickable {
                            Haptics.tick(view)
                            mottoProvider = i
                            save { putInt("sc_motto_provider", i) }
                            showProviderPicker = false
                        }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(mottoProvider == i, onClick = null)
                            Spacer(Modifier.width(14.dp))
                            Text(label, fontSize = 17.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProviderPicker = false }) { Text("取消") }
            })
    }
    if (showCityPicker) {
        AlertDialog(onDismissRequest = { showCityPicker = false },
            title = { Text("管理城市") },
            text = {
                LazyColumn(Modifier.height(420.dp)) {
                    items(ALL_CITIES) { city ->
                        Row(Modifier.fillMaxWidth().clickable {
                            Haptics.tick(view)
                            worldCities = if (city.name in worldCities)
                                worldCities - city.name else worldCities + city.name
                            save { putString("sc_cities", worldCities.joinToString(",")) }
                        }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${CITY_FLAGS[city.name] ?: ""}  ${city.name}", Modifier.weight(1f))
                            Text(ZonedDateTime.now(ZoneId.of(city.zone))
                                .format(DateTimeFormatter.ofPattern("HH:mm")),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(10.dp))
                            Checkbox(city.name in worldCities, onCheckedChange = null)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCityPicker = false }) { Text("完成") } })
    }
}

@Composable
fun SettingsCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(Modifier.width(300.dp), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))) {
        Column(Modifier.padding(18.dp)) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val view = LocalView.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onCheckedChange = { Haptics.confirm(view); onChange(it) })
    }
}

@Composable
fun TemplateBody(template: Int, now: LocalDateTime, timeText: String, dateText: String,
                 showSeconds: Boolean, showDate: Boolean, palette: ScreenPalette) {
    val hour = timeText.substringBefore(":")
    val minute = timeText.substringAfter(":")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (template) {
            0 -> Column(horizontalAlignment = Alignment.CenterHorizontally) { // 焦点
                if (showDate) Text(dateText, color = palette.sub, fontSize = 18.sp)
                Spacer(Modifier.height(10.dp))
                Box(contentAlignment = Alignment.Center) {
                    AnimatedTimeText(timeText, 96, palette.fg)
                    if (showSeconds) Box(Modifier.align(Alignment.TopEnd).offset(x = 34.dp, y = (-18).dp)) {
                        SecondsBadge(now.second, palette, 72)
                    }
                }
            }
            1 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) { // 海报
                Column {
                    Text("现在", color = palette.accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (showDate) Text(dateText, color = palette.sub, fontSize = 22.sp)
                }
                Column {
                    AnimatedTimeText(timeText, 110, palette.fg, FontWeight.Bold)
                    if (showSeconds) Text(":%02d".format(now.second), color = palette.accent,
                        fontSize = 40.sp, fontWeight = FontWeight.Bold)
                }
            }
            2 -> Column(horizontalAlignment = Alignment.CenterHorizontally) { // 极简
                AnimatedTimeText(timeText, 72, palette.fg)
                if (showDate) Text(dateText, color = palette.sub, fontSize = 16.sp)
            }
            3 -> Column(horizontalAlignment = Alignment.CenterHorizontally) { // 堆叠
                AnimatedTimeText(hour, 130, palette.fg, FontWeight.Bold)
                AnimatedTimeText(minute, 130, palette.accent, FontWeight.Bold)
                if (showSeconds) SecondsBadge(now.second, palette, 64)
                if (showDate) Text(dateText, color = palette.sub, fontSize = 16.sp)
            }
            4 -> Box(contentAlignment = Alignment.Center) { // 轨道
                val secProgress by animateFloatAsState((now.second + now.nano / 1e9f) / 60f,
                    tween(200), label = "orbit")
                Canvas(Modifier.size(300.dp)) {
                    drawCircle(palette.sub.copy(alpha = 0.25f), style = Stroke(3f))
                    drawArc(palette.accent, -90f, secProgress * 360f, false, style = Stroke(6f, cap = StrokeCap.Round))
                    val a = Math.toRadians(secProgress * 360.0 - 90)
                    drawCircle(palette.accent, 12f,
                        Offset(center.x + (size.minDimension / 2 * cos(a)).toFloat(),
                            center.y + (size.minDimension / 2 * sin(a)).toFloat()))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedTimeText(timeText, 64, palette.fg)
                    if (showDate) Text(dateText, color = palette.sub, fontSize = 15.sp)
                }
            }
            5 -> Column(horizontalAlignment = Alignment.CenterHorizontally, // 气泡
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Bubble(hour, palette, 132)
                    Bubble(minute, palette, 132)
                }
                if (showSeconds) SecondsBadge(now.second, palette, 68)
                if (showDate) Text(dateText, color = palette.sub, fontSize = 16.sp)
            }
            6 -> Column(horizontalAlignment = Alignment.CenterHorizontally) { // 表盘
                AnalogClock(now, Modifier.size(290.dp), color = palette.accent)
                Spacer(Modifier.height(14.dp))
                AnimatedTimeText(timeText, 44, palette.fg)
                if (showDate) Text(dateText, color = palette.sub, fontSize = 15.sp)
            }
            7 -> Column(horizontalAlignment = Alignment.CenterHorizontally, // 双块
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Block(hour, "时", palette)
                    Block(minute, "分", palette)
                }
                if (showSeconds) Text("%02d 秒".format(now.second), color = palette.accent, fontSize = 20.sp)
                if (showDate) Text(dateText, color = palette.sub, fontSize = 16.sp)
            }
            8 -> Row(verticalAlignment = Alignment.CenterVertically, // 混合
                horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                AnalogClock(now, Modifier.size(170.dp), color = palette.accent)
                Column {
                    AnimatedTimeText(timeText, 62, palette.fg, FontWeight.Bold)
                    if (showSeconds) Text(":%02d".format(now.second), color = palette.accent, fontSize = 28.sp)
                    if (showDate) Text(dateText, color = palette.sub, fontSize = 15.sp)
                }
            }
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) { // 丝带
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(palette.accent, palette.accent.copy(alpha = 0.45f))))
                    .padding(vertical = 26.dp), contentAlignment = Alignment.Center) {
                    AnimatedTimeText(timeText, 76, Color.White, FontWeight.Bold)
                }
                Spacer(Modifier.height(16.dp))
                if (showSeconds) SecondsBadge(now.second, palette, 64)
                if (showDate) Text(dateText, color = palette.sub, fontSize = 16.sp)
            }
        }
    }
}

@Composable
fun Bubble(text: String, palette: ScreenPalette, size: Int) {
    val scale by animateFloatAsState(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "bubble")
    Box(Modifier.size(size.dp).graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(CircleShape).background(palette.card), contentAlignment = Alignment.Center) {
        AnimatedTimeText(text, 54, palette.fg, FontWeight.Bold)
    }
}

@Composable
fun Block(text: String, label: String, palette: ScreenPalette) {
    Column(Modifier.size(width = 150.dp, height = 170.dp).clip(RoundedCornerShape(28.dp))
        .background(palette.card), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        AnimatedTimeText(text, 72, palette.fg, FontWeight.Bold)
        Text(label, color = palette.sub, fontSize = 15.sp)
    }
}
