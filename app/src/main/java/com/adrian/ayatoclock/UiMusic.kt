package com.adrian.ayatoclock

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter
import java.util.Locale

data class NowInfo(val title: String, val artist: String, val source: String,
                   val playing: Boolean, val durationMs: Long, val art: Bitmap?, val local: Boolean)

@Composable
fun activeNow(): NowInfo? {
    val local = Player.current
    return when {
        Player.playing || (local != null && ExternalNow.title.isBlank()) ->
            local?.let { NowInfo(it.title, it.artist, "本地音乐", Player.playing, it.durationMs, null, true) }
        ExternalNow.title.isNotBlank() ->
            NowInfo(ExternalNow.title, ExternalNow.artist, ExternalNow.appName,
                ExternalNow.playing, ExternalNow.durationMs, ExternalNow.art, false)
        local != null -> NowInfo(local.title, local.artist, "本地音乐", Player.playing, local.durationMs, null, true)
        else -> null
    }
}

@Composable
fun rememberLyrics(title: String, artist: String, durationMs: Long): Pair<List<Pair<Long, String>>, Boolean> {
    val ctx = LocalContext.current
    var lines by remember(title, artist) { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var loading by remember(title, artist) { mutableStateOf(title.isNotBlank()) }
    LaunchedEffect(title, artist) {
        loading = title.isNotBlank()
        lines = if (title.isBlank()) emptyList() else Lyrics.fetch(ctx, title, artist, durationMs)
        loading = false
    }
    return lines to loading
}

@Composable
fun LyricsLoading(modifier: Modifier = Modifier, dark: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "lyricLoading")
    val alpha by transition.animateFloat(0.35f, 1f,
        infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "alpha")
    var dots by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(350); dots = (dots + 1) % 4 } }
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { i ->
                    val scale by transition.animateFloat(0.6f, 1.25f,
                        infiniteRepeatable(tween(500, delayMillis = i * 140, easing = FastOutSlowInEasing),
                            RepeatMode.Reverse), label = "dot$i")
                    Box(Modifier.size(9.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(CircleShape)
                        .background(if (dark) Color.White else MaterialTheme.colorScheme.primary))
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("正在加载歌词" + ".".repeat(dots),
                color = (if (dark) Color.Gray else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = alpha))
        }
    }
}

@Composable
fun rememberPosition(local: Boolean, playing: Boolean): Long {
    var pos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(local, playing) {
        while (true) {
            pos = if (local) { Player.refreshPosition(); Player.positionMs } else ExternalNow.positionMs()
            delay(400)
        }
    }
    return pos
}

@Composable
fun Artwork(bitmap: Bitmap?, modifier: Modifier = Modifier, corner: Int = 24) {
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), contentDescription = "专辑封面",
            modifier.clip(RoundedCornerShape(corner.dp)), contentScale = ContentScale.Crop)
    } else {
        Box(modifier.clip(RoundedCornerShape(corner.dp))
            .background(Brush.linearGradient(listOf(
                MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))),
            contentAlignment = Alignment.Center) {
            Text("♪", fontSize = 64.sp, color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
fun LyricsView(lines: List<Pair<Long, String>>, posMs: Long, modifier: Modifier = Modifier,
               dark: Boolean = false, loading: Boolean = false, onSeek: ((Long) -> Unit)? = null) {
    if (lines.isEmpty()) {
        if (loading) LyricsLoading(modifier, dark)
        else Box(modifier, contentAlignment = Alignment.Center) {
            Text("暂无歌词",
                color = if (dark) Color.Gray else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
        }
        return
    }
    val current = TimeLogic.lyricIndexAt(lines, posMs)
    val listState = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem((current - 2).coerceAtLeast(0), scrollOffset = -40)
    }
    LazyColumn(modifier, state = listState, horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 60.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(lines) { i, line ->
            val active = i == current
            val color by animateColorAsState(when {
                active && dark -> Color.White
                active -> MaterialTheme.colorScheme.primary
                dark -> Color.Gray
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }, animationSpec = tween(450), label = "lyricColor")
            val scale by animateFloatAsState(if (active) 1.12f else 0.96f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow), label = "lyricScale")
            val lineAlpha by animateFloatAsState(if (active) 1f else 0.55f,
                animationSpec = tween(450), label = "lyricAlpha")
            Text(line.second, color = color, textAlign = TextAlign.Center,
                fontSize = 18.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale; alpha = lineAlpha }
                    .clickable(enabled = onSeek != null) { onSeek?.invoke(line.first) })
        }
    }
}

@Composable
fun MusicScreen() {
    val ctx = LocalContext.current
    var source by remember { mutableIntStateOf(0) } // 0本地 1其他软件
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var hasPermission by remember {
        mutableStateOf(Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }
    LaunchedEffect(hasPermission) {
        if (hasPermission) songs = withContext(Dispatchers.IO) { LocalLibrary.query(ctx) }
    }
    val now = rememberNow(1000)
    val view = LocalView.current
    val info = activeNow()
    val filtered = songs.filter {
        query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("音乐", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(now.format(DateTimeFormatter.ofPattern("HH:mm:ss · M月d日 EEEE", Locale.CHINA)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                SingleChoiceSegmentedButtonRow {
                    SegmentedButton(selected = source == 0, onClick = { source = 0; Haptics.tick(view) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                        Text("本地", maxLines = 1, softWrap = false)
                    }
                    SegmentedButton(selected = source == 1, onClick = { source = 1; Haptics.tick(view) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                        Text("外部", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        if (info != null) item { NowPlayingCard(info) }
        if (source == 1) {
            item { ExternalPanel() }
        } else if (!hasPermission) {
            item {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("需要「音乐和音频」权限才能扫描本地歌曲。只读你设备上的音乐, 不上传。")
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= 33) permLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
                    }) { Text("授予权限") }
                }
            }
        } else {
            item {
                OutlinedTextField(query, { query = it }, placeholder = { Text("搜索歌曲 / 歌手") },
                    singleLine = true, shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp))
                if (filtered.isEmpty()) {
                    Text(if (songs.isEmpty()) "没扫到本地音乐。把歌曲放进手机的 Music 文件夹再回来。"
                        else "没有匹配的歌曲。",
                        Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(filtered, key = { it.id }) { song ->
                val isCurrent = Player.current?.id == song.id
                ListItem(
                    headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal) },
                    supportingContent = { Text("${song.artist} · ${TimeLogic.formatDuration(song.durationMs)}",
                        maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = {
                        var art by remember(song.id) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(song.id) {
                            art = withContext(Dispatchers.IO) { LocalLibrary.loadArt(ctx, song) }
                        }
                        Artwork(art, Modifier.size(52.dp), corner = 12)
                    },
                    trailingContent = { if (isCurrent) Text(if (Player.playing) "▶" else "❚❚",
                        color = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(16.dp)).clickable {
                            Haptics.tap(view)
                            Player.play(ctx, filtered, filtered.indexOf(song))
                        }
                )
            }
        }
    }
}

@Composable
fun NowPlayingCard(info: NowInfo) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val pos = rememberPosition(info.local, info.playing)
    val (lines, lyricsLoading) = rememberLyrics(info.title, info.artist, info.durationMs)
    var localArt by remember(info.title) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(info.title, info.local) {
        localArt = if (info.local) Player.current?.let {
            withContext(Dispatchers.IO) { LocalLibrary.loadArt(ctx, it) }
        } else null
    }
    val art = info.art ?: localArt
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(28.dp)) {
        Box {
            if (art != null) {
                Image(art.asImageBitmap(), null, Modifier.matchParentSize().blur(48.dp),
                    contentScale = ContentScale.Crop)
                Box(Modifier.matchParentSize().background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)))
            }
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Artwork(art, Modifier.size(84.dp))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(info.title, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(info.artist, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        AssistChip(onClick = {}, label = { Text(info.source, fontSize = 11.sp) })
                    }
                }
                LyricsView(lines, pos, Modifier.fillMaxWidth().height(190.dp), loading = lyricsLoading, onSeek = { target ->
                    Haptics.tick(view)
                    if (info.local) Player.seekTo(target)
                    else ExternalNow.controller?.transportControls?.seekTo(target)
                })
                if (info.durationMs > 0) {
                    var scrub by remember { mutableStateOf<Float?>(null) }
                    Slider(value = scrub ?: (pos.toFloat() / info.durationMs).coerceIn(0f, 1f),
                        onValueChange = { scrub = it },
                        onValueChangeFinished = {
                            val target = ((scrub ?: 0f) * info.durationMs).toLong()
                            if (info.local) Player.seekTo(target)
                            else ExternalNow.controller?.transportControls?.seekTo(target)
                            scrub = null
                        })
                    Row(Modifier.fillMaxWidth()) {
                        Text(TimeLogic.formatDuration(pos), fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        Text(TimeLogic.formatDuration(info.durationMs), fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (info.local) {
                        IconButton(onClick = { Haptics.tick(view); Player.shuffle = !Player.shuffle }) {
                            Text("⇄", fontSize = 20.sp,
                                color = if (Player.shuffle) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = {
                        Haptics.tap(view)
                        if (info.local) Player.prev()
                        else ExternalNow.controller?.transportControls?.skipToPrevious()
                    }, Modifier.size(52.dp)) { Text("⏮", fontSize = 24.sp) }
                    FilledIconButton(onClick = {
                        Haptics.confirm(view)
                        if (info.local) Player.toggle()
                        else ExternalNow.controller?.transportControls?.let {
                            if (info.playing) it.pause() else it.play()
                        }
                    }, Modifier.size(68.dp), shape = CircleShape) {
                        Text(if (info.playing) "❚❚" else "▶", fontSize = 26.sp)
                    }
                    IconButton(onClick = {
                        Haptics.tap(view)
                        if (info.local) Player.next()
                        else ExternalNow.controller?.transportControls?.skipToNext()
                    }, Modifier.size(52.dp)) { Text("⏭", fontSize = 24.sp) }
                    if (info.local) {
                        IconButton(onClick = { Haptics.tick(view); Player.repeatMode = (Player.repeatMode + 1) % 3 }) {
                            Text(listOf("↻", "↻¹", "↻∞")[Player.repeatMode], fontSize = 18.sp,
                                color = if (Player.repeatMode > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExternalPanel(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!ExternalNow.connected) {
            Text("连接其他音乐软件", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("QQ音乐、网易云音乐、Spotify、Apple Music 等只要在系统里暴露媒体会话, " +
                "这里就能看到正在播放的歌曲并控制它, 歌词按歌名自动匹配。\n\n" +
                "需要你在系统设置里给「时光时钟」开启通知使用权, 这是读取媒体会话的系统要求, " +
                "我们不读你的通知内容, 只读播放状态。")
            Button(onClick = {
                try { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                catch (e: Exception) { }
            }) { Text("去开启通知使用权") }
        } else if (ExternalNow.title.isBlank()) {
            Text("已连接。", fontWeight = FontWeight.Bold)
            Text("现在没有其他软件在播放。去 QQ音乐 / 网易云 / Spotify 放首歌, 回来就能看到歌词和控制按钮。",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("正在从「${ExternalNow.appName}」读取播放状态, 上方卡片可直接控制。",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ScreenClockEntry(onEnter: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("屏显时钟", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("全屏大时钟, 适合放床头 / 桌面当座钟。常亮、防烧屏微移、AMOLED 纯黑省电, " +
            "播放音乐时同时显示歌词。点一下屏幕出控制, 再点隐藏。")
        Button(onClick = onEnter, Modifier.fillMaxWidth().height(56.dp)) { Text("进入屏显时钟", fontSize = 18.sp) }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("设为系统屏保", fontWeight = FontWeight.Bold)
                Text("充电或放底座时自动显示。去系统「屏保」设置里选「时光屏显时钟」。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = {
                    try { ctx.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) } catch (e: Exception) { }
                }) { Text("打开屏保设置") }
            }
        }
    }
}
