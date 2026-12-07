package com.v.island

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.media.browse.MediaBrowser
import android.os.SystemClock
import android.service.media.MediaBrowserService
import android.util.Base64
import android.view.KeyEvent
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import org.json.JSONObject









object MediaControl {

    
    private const val ART_PIXELS = 320

    private var manager: MediaSessionManager? = null
    private var listener: ComponentName? = null
    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { attach(it.orEmpty()) }

    
    private var controllers: List<MediaController> = emptyList()

    
    private var controller: MediaController? = null

    




    private var hasSounded = false

    private var onChanged: (JSONObject?) -> Unit = {}

    private var appContext: Context? = null
    private var lastPackage: String? = null
    private var keptSong: String? = null

    /* Telegram's voice and video messages hold a media session like any player, so a voice note took over Main, the satellites, the Now pill and the lock screen. */
    private val IGNORED_PLAYERS = setOf("org.telegram.messenger", "org.telegram.messenger.web")

    fun isIgnored(packageName: String): Boolean = packageName in IGNORED_PLAYERS

    
    private var artKey: String? = null
    private var artUri: String? = null

    // The WebP encode ran on the main thread, which is also the thread pacing the WebView, so every song change dropped frames out of the very swipe that asked for it.
    private var artEncoding: String? = null
    private const val ART_PENDING = "pending"
    private val artWorker = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val mainThread = android.os.Handler(android.os.Looper.getMainLooper())

    









    private var artSent: String? = null

    
    private const val POSITION_SLACK = 2_000L

    private var publishedState: String? = null
    private var publishedPosition = 0L
    private var publishedPlaying = false
    private var publishedAt = 0L

    private val controllerCallback = object : MediaController.Callback() {
        
        
        
        override fun onMetadataChanged(metadata: MediaMetadata?) = select()
        override fun onPlaybackStateChanged(state: PlaybackState?) = select()
        
        
        override fun onSessionDestroyed() = refresh()
    }

    fun start(context: Context, onChanged: (JSONObject?) -> Unit) {
        this.onChanged = onChanged
        appContext = context.applicationContext
        lastPackage = Preferences.lastSong(context)?.optString("package")?.takeIf { it.isNotEmpty() }
        val component = ComponentName(context, IslandNotificationListener::class.java)
        val sessions = context.getSystemService(MediaSessionManager::class.java) ?: return
        manager = sessions
        listener = component
        runCatching {
            sessions.addOnActiveSessionsChangedListener(sessionsChanged, component)
        }.onFailure { android.util.Log.w("IslandBubble", "media listener refused", it) }
        refresh()
    }

    






    fun refresh() {
        val sessions = manager ?: return
        val component = listener ?: return
        runCatching { attach(sessions.getActiveSessions(component)) }
            .onFailure { android.util.Log.w("IslandBubble", "no media sessions", it) }
    }

    fun republish() {
        publishedState = null
        artSent = null
        refresh()
    }

    // The sessions listener was never removed, so every restart of the service added one more and each session change was attached once per restart.
    fun stop() {
        manager?.removeOnActiveSessionsChangedListener(sessionsChanged)
        controllers.forEach { it.unregisterCallback(controllerCallback) }
        controllers = emptyList()
        controller = null
        hasSounded = false
        onChanged = {}
    }

    





    private fun attach(sessions: List<MediaController>) {
        val next = sessions.filterNot { isIgnored(it.packageName) }
        if (next.map { it.sessionToken } != controllers.map { it.sessionToken }) {
            controllers.forEach { it.unregisterCallback(controllerCallback) }
            controllers = next
            controllers.forEach { it.registerCallback(controllerCallback) }
        }
        select()
    }

    


























    private fun select() {
        
        
        
        /* A player that starts posts its notification seconds after its session plays, and the session was ignored until then, so the Now pill picked a new song up 1 to 6 s late; a playing session is taken at once, only a silent one needs the notification to prove it is not a closed player's leftover. */
        val offered = controllers.filter {
            it.playbackState?.state == PlaybackState.STATE_PLAYING || IslandNotificationListener.isOfferingPlayer(it.packageName) != false
        }
        val next = offered.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: offered.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
            ?: offered.firstOrNull { it.sessionToken == controller?.sessionToken && isOngoing(it) }

        if (next?.sessionToken != controller?.sessionToken) hasSounded = false
        controller = next
        publish()
    }

    






    private fun isOngoing(candidate: MediaController): Boolean = hasSounded &&
        when (candidate.playbackState?.state) {
            PlaybackState.STATE_STOPPED, PlaybackState.STATE_ERROR, null -> false
            else -> true
        }

    
    val packageName: String? get() = controller?.packageName

    






    // The stand-in PNG-encodes the notification's cover on the main thread, which paces the WebView, and it was built on every post of a player notification only to be thrown away whenever a session was already answering — every play, pause and song change spent a full-size PNG encode on the thread the bubble's frames wait for.
    fun offer(fallback: () -> JSONObject) {
        if (controller != null) return
        onChanged(fallback())
    }

    fun command(action: String) {
        val transport = controller?.transportControls
        if (transport == null) {
            if (action == "play") lastPackage?.let(::resume)
            return
        }
        when (action) {
            "play" -> transport.play()
            "pause" -> transport.pause()
            "next" -> transport.skipToNext()
            "previous" -> transport.skipToPrevious()
        }
    }

    






    fun open(context: Context, launch: ActivityOptions? = null): Boolean {
        val options = (launch ?: ActivityOptions.makeBasic())
            .setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
            )
            .toBundle()
        controller?.sessionActivity?.let { intent ->
            if (runCatching { intent.send(context, 0, null, null, null, null, options) }
                    .isSuccess
            ) return true
        }
        val fallback = controller?.packageName
            ?.let { context.packageManager.getLaunchIntentForPackage(it) }
            ?: return false
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(fallback, launch?.toBundle()) }.isSuccess
    }


    





    /* With no session left the Now pill still shows the last song, and play went to no controller; the stored player is woken with a media button, or through its browser service where it has no button receiver, which starts it even when it was closed. */
    private fun resume(target: String) {
        val context = appContext ?: return
        val button = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(target)
        val receiver = context.packageManager.queryBroadcastReceivers(button, 0).firstOrNull()?.activityInfo
        if (receiver != null) {
            button.component = ComponentName(receiver.packageName, receiver.name)
            listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
                context.sendBroadcast(Intent(button).putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PLAY)))
            }
            return
        }
        val service = context.packageManager.queryIntentServices(Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(target), 0).firstOrNull()?.serviceInfo ?: return
        var browser: MediaBrowser? = null
        browser = MediaBrowser(context, ComponentName(service.packageName, service.name), object : MediaBrowser.ConnectionCallback() {
            override fun onConnected() {
                val connected = browser ?: return
                MediaController(context, connected.sessionToken).transportControls.play()
                connected.disconnect()
            }
        }, null)
        browser.connect()
    }

    fun setSpeed(rate: Float) {
        controller?.transportControls?.setPlaybackSpeed(rate)
    }

    fun seek(milliseconds: Long) {
        controller?.transportControls?.seekTo(milliseconds)
    }

    private fun publish() {
        val current = controller
        if (current == null) {
            artKey = null
            artUri = null
            artEncoding = null
            artSent = null
            publishedState = null
            onChanged(null)
            return
        }

        val metadata = current.metadata
        val state = current.playbackState
        
        
        if (state?.state == PlaybackState.STATE_PLAYING ||
            state?.state == PlaybackState.STATE_PAUSED
        ) hasSounded = true
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()

        /* A new song's title and play state waited for its cover to be encoded; they go out at once and the cover follows. */
        val art = encodeArt(metadata, title + artist).let { if (it === ART_PENDING) artSent else it }
        val payload = JSONObject()
            .put("app", AppStyles.of(current.packageName).key)
            .put("package", current.packageName)
            .put("title", title)
            .put("artist", artist)
            .put("isPlaying", state?.state == PlaybackState.STATE_PLAYING)
            .put("duration", metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L)
        keepSong(payload, art, state?.position ?: 0L)
        if (art != artSent) {
            artSent = art
            payload.put("artBase64", art ?: JSONObject.NULL)
        }

        
        
        
        
        
        
        val position = state?.position ?: 0L
        val elapsed = SystemClock.elapsedRealtime() - publishedAt
        val expected = if (publishedPlaying) publishedPosition + elapsed else publishedPosition
        
        
        val fingerprint = payload.toString()
        if (fingerprint == publishedState && abs(position - expected) < POSITION_SLACK) return
        publishedState = fingerprint
        publishedPosition = position
        publishedPlaying = state?.state == PlaybackState.STATE_PLAYING
        publishedAt = SystemClock.elapsedRealtime()

        onChanged(payload.put("position", position))
    }

    










    private fun keepSong(payload: JSONObject, art: String?, position: Long) {
        val context = appContext ?: return
        if (!hasSounded || payload.optString("title").isEmpty()) return
        lastPackage = payload.optString("package")
        val song = JSONObject(payload.toString()).put("isPlaying", false).put("artBase64", art ?: JSONObject.NULL)
        val fingerprint = song.toString()
        if (fingerprint == keptSong) return
        keptSong = fingerprint
        Preferences.keepLastSong(context, song.put("position", position))
    }

    private fun encodeArt(metadata: MediaMetadata?, key: String): String? {
        val bitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: return null
        
        
        val stamp = "$key#${bitmap.width}x${bitmap.height}"
        if (stamp == artKey) return artUri
        if (stamp == artEncoding) return ART_PENDING
        artEncoding = stamp
        artWorker.execute {
            val uri = "data:image/webp;base64," + Base64.encodeToString(toWebp(scaleDown(bitmap)), Base64.NO_WRAP)
            mainThread.post {
                if (artEncoding != stamp) return@post
                artEncoding = null
                artKey = stamp
                artUri = uri
                publish()
            }
        }
        return ART_PENDING
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= ART_PIXELS) return bitmap
        val scale = ART_PIXELS.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true
        )
    }

    






    private fun toWebp(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().use { stream ->
        bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 85, stream)
        stream.toByteArray()
    }
}
