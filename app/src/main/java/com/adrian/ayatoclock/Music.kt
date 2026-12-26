package com.adrian.ayatoclock

import android.app.*
import android.content.*
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.*
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Song(val id: Long, val title: String, val artist: String, val album: String,
                val durationMs: Long, val uri: Uri, val albumId: Long) {
    fun artUri(): Uri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
}

object LocalLibrary {
    fun query(ctx: Context): List<Song> {
        val out = mutableListOf<Song>()
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID)
        try {
            ctx.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection,
                "${MediaStore.Audio.Media.IS_MUSIC}=1 AND ${MediaStore.Audio.Media.DURATION}>10000",
                null, MediaStore.Audio.Media.TITLE + " ASC")?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    out.add(Song(id, c.getString(1) ?: "未知歌曲", c.getString(2) ?: "未知歌手",
                        c.getString(3) ?: "", c.getLong(4),
                        ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id), c.getLong(5)))
                }
            }
        } catch (e: Exception) { }
        return out
    }
    fun loadArt(ctx: Context, song: Song): Bitmap? = try {
        ctx.contentResolver.openInputStream(song.artUri())?.use { BitmapFactory.decodeStream(it) }
    } catch (e: Exception) { null }
}

/** 本地播放器单例, 状态直接供 Compose 读取 */
object Player {
    var queue by mutableStateOf<List<Song>>(emptyList())
    var index by mutableStateOf(-1)
    var playing by mutableStateOf(false)
    var positionMs by mutableStateOf(0L)
    var shuffle by mutableStateOf(false)
    var repeatMode by mutableStateOf(0) // 0顺序 1单曲 2列表循环
    val current: Song? get() = queue.getOrNull(index)
    private var mp: MediaPlayer? = null
    private var appCtx: Context? = null

    fun play(ctx: Context, songs: List<Song>, startIndex: Int) {
        appCtx = ctx.applicationContext
        queue = songs; index = startIndex
        startCurrent()
    }
    private fun startCurrent() {
        val ctx = appCtx ?: return
        val song = current ?: return
        try { mp?.release() } catch (e: Exception) { }
        mp = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            setDataSource(ctx, song.uri)
            setOnPreparedListener { it.start(); playing = true; PlaybackService.refresh(ctx) }
            setOnCompletionListener {
                when {
                    repeatMode == 1 -> { seekTo(0); start() }
                    shuffle && queue.isNotEmpty() -> { index = queue.indices.random(); startCurrent() }
                    index < queue.lastIndex -> { index++; startCurrent() }
                    repeatMode == 2 && queue.isNotEmpty() -> { index = 0; startCurrent() }
                    else -> { playing = false; PlaybackService.refresh(ctx) }
                }
            }
            prepareAsync()
        }
        positionMs = 0
    }
    fun toggle() {
        val p = mp ?: return
        if (p.isPlaying) { p.pause(); playing = false } else { p.start(); playing = true }
        appCtx?.let { PlaybackService.refresh(it) }
    }
    fun next() { if (queue.isEmpty()) return
        index = if (shuffle) queue.indices.random() else (index + 1) % queue.size; startCurrent() }
    fun prev() { if (queue.isEmpty()) return
        if (positionMs > 3000) { mp?.seekTo(0); return }
        index = if (index <= 0) queue.lastIndex else index - 1; startCurrent() }
    fun seekTo(ms: Long) { mp?.seekTo(ms.toInt()); positionMs = ms }
    fun refreshPosition() { try { positionMs = mp?.currentPosition?.toLong() ?: positionMs } catch (e: Exception) { } }
    fun stop(ctx: Context) {
        try { mp?.stop(); mp?.release() } catch (e: Exception) { }
        mp = null; playing = false; index = -1
        ctx.stopService(Intent(ctx, PlaybackService::class.java))
    }
}

class PlaybackService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "toggle" -> Player.toggle()
            "next" -> Player.next()
            "prev" -> Player.prev()
        }
        val song = Player.current
        if (song == null) { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("music", "音乐播放", NotificationManager.IMPORTANCE_LOW))
        fun action(a: String, code: Int) = PendingIntent.getService(this, code,
            Intent(this, PlaybackService::class.java).setAction(a),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, "music")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(song.title).setContentText(song.artist)
            .setContentIntent(open).setOngoing(Player.playing)
            .addAction(android.R.drawable.ic_media_previous, "上一首", action("prev", 1))
            .addAction(if (Player.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (Player.playing) "暂停" else "播放", action("toggle", 2))
            .addAction(android.R.drawable.ic_media_next, "下一首", action("next", 3))
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(42, notif,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            else startForeground(42, notif)
        } catch (e: Exception) { try { nm.notify(42, notif) } catch (e2: Exception) { } }
        return START_STICKY
    }
    companion object {
        fun refresh(ctx: Context) {
            try { ctx.startForegroundService(Intent(ctx, PlaybackService::class.java)) } catch (e: Exception) { }
        }
    }
}

/** 其他音乐软件的当前播放 (经系统 MediaSession) */
object ExternalNow {
    var connected by mutableStateOf(false)
    var appName by mutableStateOf("")
    var title by mutableStateOf("")
    var artist by mutableStateOf("")
    var album by mutableStateOf("")
    var playing by mutableStateOf(false)
    var durationMs by mutableStateOf(0L)
    var art by mutableStateOf<Bitmap?>(null)
    var controller: MediaController? = null
    private var basePos = 0L
    private var baseTime = 0L
    private var speed = 1f

    fun positionMs(): Long =
        if (playing) basePos + ((System.currentTimeMillis() - baseTime) * speed).toLong() else basePos

    fun update(ctx: Context, c: MediaController) {
        controller = c
        val md = c.metadata
        title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        album = md?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        durationMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0
        art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        appName = try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(c.packageName, 0)).toString()
        } catch (e: Exception) { c.packageName }
        updateState(c.playbackState)
    }
    fun updateState(state: PlaybackState?) {
        if (state == null) return
        playing = state.state == PlaybackState.STATE_PLAYING
        basePos = state.position; baseTime = System.currentTimeMillis(); speed = state.playbackSpeed
    }
    fun clear() { title = ""; artist = ""; album = ""; playing = false; controller = null; art = null }
}

class MediaListenerService : NotificationListenerService() {
    private var manager: MediaSessionManager? = null
    private val callbacks = mutableMapOf<String, MediaController.Callback>()
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindSessions(controllers ?: emptyList())
    }
    override fun onListenerConnected() {
        ExternalNow.connected = true
        manager = getSystemService(MediaSessionManager::class.java)
        val component = ComponentName(this, MediaListenerService::class.java)
        try {
            manager?.addOnActiveSessionsChangedListener(sessionsListener, component)
            bindSessions(manager?.getActiveSessions(component) ?: emptyList())
        } catch (e: Exception) { }
    }
    override fun onListenerDisconnected() {
        ExternalNow.connected = false
        try { manager?.removeOnActiveSessionsChangedListener(sessionsListener) } catch (e: Exception) { }
    }
    private fun bindSessions(controllers: List<MediaController>) {
        val external = controllers.filter { it.packageName != packageName }
        if (external.isEmpty()) { ExternalNow.clear(); return }
        // 优先正在播放的
        val chosen = external.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: external.first()
        ExternalNow.update(this, chosen)
        for (c in external) {
            if (callbacks.containsKey(c.packageName)) continue
            val cb = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) { ExternalNow.update(this@MediaListenerService, c) }
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    if (state?.state == PlaybackState.STATE_PLAYING) ExternalNow.update(this@MediaListenerService, c)
                    else if (ExternalNow.controller?.packageName == c.packageName) ExternalNow.updateState(state)
                }
                override fun onSessionDestroyed() { callbacks.remove(c.packageName) }
            }
            callbacks[c.packageName] = cb
            try { c.registerCallback(cb) } catch (e: Exception) { }
        }
    }
    override fun onNotificationPosted(sbn: StatusBarNotification?) { /* 会话变化由上面的监听处理 */ }
}

/** LRCLIB 同步歌词 (免费开放接口), 按歌名+歌手匹配, 本地缓存 */
object Lyrics {
    private val cache = mutableMapOf<String, List<Pair<Long, String>>>()
    suspend fun fetch(ctx: Context, title: String, artist: String, durationMs: Long): List<Pair<Long, String>> {
        if (title.isBlank()) return emptyList()
        val key = "$artist|$title"
        cache[key]?.let { return it }
        val file = File(ctx.cacheDir, "lyric_" + key.hashCode() + ".lrc")
        if (file.exists()) {
            val lines = TimeLogic.parseLrc(file.readText())
            if (lines.isNotEmpty()) { cache[key] = lines; return lines }
        }
        return withContext(Dispatchers.IO) {
            try {
                val q = "artist_name=${URLEncoder.encode(artist, "UTF-8")}" +
                    "&track_name=${URLEncoder.encode(title, "UTF-8")}" +
                    if (durationMs > 0) "&duration=${durationMs / 1000}" else ""
                val conn = URL("https://lrclib.net/api/get?$q").openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 8000
                conn.setRequestProperty("User-Agent", "AyatoClock/1.0 (Android)")
                if (conn.responseCode != 200) return@withContext emptyList()
                val json = JSONObject(conn.inputStream.bufferedReader().readText())
                val synced = json.optString("syncedLyrics", "")
                val plain = json.optString("plainLyrics", "")
                val lines = if (synced.isNotBlank()) TimeLogic.parseLrc(synced)
                    else plain.lineSequence().filter { it.isNotBlank() }
                        .mapIndexed { i, t -> i * 4000L to t.trim() }.toList()
                if (lines.isNotEmpty()) {
                    file.writeText(if (synced.isNotBlank()) synced else plain)
                    cache[key] = lines
                }
                lines
            } catch (e: Exception) { emptyList() }
        }
    }
}
