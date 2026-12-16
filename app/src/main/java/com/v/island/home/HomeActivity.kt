package com.v.island.home

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.v.island.bubble.Island
import com.v.island.vas.Haptics
import kotlin.math.roundToInt

class HomeActivity : ComponentActivity() {
    private lateinit var catalog: AppCatalog
    private lateinit var widgets: HomeWidgets
    private lateinit var assistant: Assistant
    private var state: HomeState? = null
    /* A widget being bound or configured was held only in a field, so a launcher recreated behind the configure screen (stateNotNeeded drops saved state) got the result with nothing pending and the widget never showed; the pending id is kept in the home store, and one whose result lands before home is composed is placed once it is. */
    private val store by lazy { getSharedPreferences(HomeStore.STORE, MODE_PRIVATE) }
    private var pendingWidget: Int
        get() = store.getInt(PENDING_WIDGET, NO_WIDGET)
        set(value) = store.edit().putInt(PENDING_WIDGET, value).apply()
    private var unplacedWidget = NO_WIDGET

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val widgetId = pendingWidget.takeIf { it != NO_WIDGET } ?: return@registerForActivityResult
        if (result.resultCode == RESULT_OK) configure(widgetId) else discard(widgetId)
    }

    private val pickWallpaper = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.let(::previewWallpaper)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        Haptics.attach(this)
        com.v.island.Tuning.attach(this)
        registerReceiver(lockWatch, IntentFilter(Intent.ACTION_USER_PRESENT).apply { addAction(Intent.ACTION_SCREEN_OFF) }, RECEIVER_NOT_EXPORTED)
        onBackPressedDispatcher.addCallback(this) { state?.wallpaperPreview = null }
        catalog = AppCatalog(applicationContext).also { it.start() }
        widgets = HomeWidgets(this)
        assistant = Assistant(applicationContext, lifecycleScope)
        setContent {
            val scope = rememberCoroutineScope()
            val home = remember {
                HomeState(applicationContext, catalog, widgets, scope).also {
                    it.onAddWidget = ::addWidget
                    it.onConfigureWidget = ::reconfigure
                    it.onChooseWallpaper = ::chooseWallpaper
                    it.onSetWallpaper = ::setWallpaper
                    state = it
                    it.healWidgets()
                    unplacedWidget.takeIf { id -> id != NO_WIDGET }?.let { id -> window.decorView.post { place(id) } }
                }
            }
            HomeScreen(home, assistant, ::blur, ::zoom)
        }
    }

    override fun onStart() {
        super.onStart()
        widgets.host.startListening()
        state?.healWidgets()
    }

    override fun onResume() {
        super.onResume()
        state?.isInFront = true
        com.v.island.BubbleService.forgetAppShot()
        Island.now.showHome(true)
        if (!playUnlock()) state?.returnFromApp()
        isArriving = !hasWindowFocus()
        if (isArriving) com.v.island.BubbleService.catchHome(window.decorView)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        isArriving = false
        com.v.island.BubbleService.releaseHome()
        /* Search closed during the go-home catch handed focus back to home while it was still more than half open, and the keyboard came back up for a moment; only search resting open asks for it. */
        if (state?.search?.targetValue == 1f) window.decorView.findFocus()?.let { getSystemService(android.view.inputmethod.InputMethodManager::class.java).showSoftInput(it, 0) }
    }

    /* Lighting the screen resumes home for a moment before the keyguard is back up, which played and disarmed the unlock, so a fingerprint unlock afterwards found nothing armed; only the user-present broadcast, which every unlock sends and nothing else does, plays it now. */
    private var isUnlockPending = false

    private val lockWatch = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                settleArrival()
                return state?.sleep() ?: Unit
            }
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return state?.unlock() ?: Unit
            isUnlockPending = true
            window.decorView.postDelayed({ isUnlockPending = false }, UNLOCK_WINDOW)
        }
    }

    private fun playUnlock(): Boolean {
        if (!isUnlockPending) return false
        isUnlockPending = false
        state?.unlock()
        return true
    }

    /* The system's swipe to recents pauses home about 170 ms into the swipe, and the Now pill then waited out the half-second grace meant for the lock screen covering home, so it left a second late; a user leaving home (recents, an app) is told apart by this hint and sends the pill at once, and home recedes as One UI's own does. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        Island.now.leaveHome()
        state?.recede(true)
    }

    /* Locking during One UI Home's go-home animation froze it, and the unlock showed the app as a recents card that then vanished without animating; starting home again under the lock ends that animation where it was heading. */
    private var isArriving = false

    private fun settleArrival() {
        if (!isArriving) return
        isArriving = false
        if (getSystemService(android.os.PowerManager::class.java).isInteractive) return
        startActivity(Intent(this, HomeActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onPause() {
        super.onPause()
        settleArrival()
        state?.isInFront = false
        com.v.island.BubbleService.releaseHome()
        Island.now.showHome(false)
    }

    override fun onStop() {
        super.onStop()
        widgets.host.stopListening()
        state?.rest()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        /* The home gesture pauses the launcher before its intent lands, so search over home snapped shut instead of leaving; only a launcher brought back from another app snaps. */
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            state?.goHome(isAnimated = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(lockWatch)
        catalog.stop()
        assistant.release()
    }

    private fun blur(radius: Float) {
        if (windowManager.isCrossWindowBlurEnabled) window.setBackgroundBlurRadius(radius.roundToInt())
    }

    /* An activity cannot scale the system wallpaper itself; the zoom-out the system launcher drives is the only handle on it, and it is not in the public SDK. */
    private val zoomOut by lazy {
        runCatching { WallpaperManager::class.java.getMethod("setWallpaperZoomOut", IBinder::class.java, Float::class.javaPrimitiveType) }
            .onFailure { Log.w("IslandBubble", "wallpaper zoom unavailable: $it") }
            .getOrNull()
    }

    private fun zoom(amount: Float) {
        val token = window.decorView.windowToken ?: return
        val method = zoomOut ?: return
        runCatching { method.invoke(WallpaperManager.getInstance(this), token, amount) }
            .onFailure { Log.w("IslandBubble", "wallpaper zoom refused: $it") }
    }

    /* Choose went to the system's wallpaper chooser, which offers only the wallpaper apps; the image is searched for in the image app picked in the launcher settings, and the chooser asks only when that app cannot pick. */
    private fun chooseWallpaper(packageName: String) {
        val pick = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").setPackage(packageName)
        if (pick.resolveActivity(packageManager) == null) pick.setPackage(null)
        runCatching { pickWallpaper.launch(if (pick.`package` == null) Intent.createChooser(pick, "Wallpaper") else pick) }
            .onFailure { Log.w("IslandBubble", "image app refused: $it") }
    }

    /* The system's crop screen showed the image shifted left and the wallpaper moved again once set, with its buttons on a dark band; the image is cut to the screen here, shown as it will stand, and set exactly as shown. */
    private fun previewWallpaper(image: android.net.Uri) {
        val screen = windowManager.maximumWindowMetrics.bounds
        lifecycleScope.launch {
            val cut = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { coverCut(image, screen.width(), screen.height()) }
            state?.wallpaperPreview = cut
        }
    }

    private fun coverCut(image: android.net.Uri, width: Int, height: Int): android.graphics.Bitmap? = runCatching {
        val decoded = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(contentResolver, image)) { decoder, info, _ ->
            val scale = maxOf(width / info.size.width.toFloat(), height / info.size.height.toFloat())
            decoder.setTargetSize(kotlin.math.ceil(info.size.width * scale).toInt().coerceAtLeast(width), kotlin.math.ceil(info.size.height * scale).toInt().coerceAtLeast(height))
            decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        }
        android.graphics.Bitmap.createBitmap(decoded, (decoded.width - width) / 2, (decoded.height - height) / 2, width, height)
    }.onFailure { Log.w("IslandBubble", "wallpaper unreadable: $it") }.getOrNull()

    private fun setWallpaper(image: android.graphics.Bitmap, which: Int) {
        lifecycleScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { WallpaperManager.getInstance(this@HomeActivity).setBitmap(image, null, true, which) }
                    .onFailure { Log.w("IslandBubble", "wallpaper refused: $it") }
            }
            state?.let {
                it.wallpaperPreview = null
                it.wallpaperGeneration += 1
            }
        }
    }

    private fun addWidget(provider: AppWidgetProviderInfo) {
        val widgetId = widgets.host.allocateAppWidgetId()
        pendingWidget = widgetId
        if (widgets.manager.bindAppWidgetIdIfAllowed(widgetId, provider.profile, provider.provider, null)) {
            configure(widgetId)
        } else {
            bindWidget.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile),
            )
        }
    }

    private fun configure(widgetId: Int) {
        val provider = widgets.info(widgetId) ?: return discard(widgetId)
        val needsConfiguration = provider.configure != null &&
            provider.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL == 0
        if (!needsConfiguration) return place(widgetId)
        runCatching { widgets.host.startAppWidgetConfigureActivityForResult(this, widgetId, 0, REQUEST_CONFIGURE, null) }
            .onFailure { place(widgetId) }
    }

    private fun reconfigure(widgetId: Int) {
        runCatching { widgets.host.startAppWidgetConfigureActivityForResult(this, widgetId, 0, REQUEST_RECONFIGURE, null) }
            .onFailure { Log.w("IslandBubble", "widget settings refused: $it") }
    }

    private fun place(widgetId: Int) {
        pendingWidget = NO_WIDGET
        val home = state
        val provider = widgets.info(widgetId)
        if (home == null || provider == null) {
            unplacedWidget = widgetId
            return
        }
        unplacedWidget = NO_WIDGET
        home.placeWidget(widgetId, provider)
    }

    private fun discard(widgetId: Int) {
        pendingWidget = NO_WIDGET
        widgets.host.deleteAppWidgetId(widgetId)
    }

    @Deprecated("The widget host starts its configure activity through the platform's request code, not the result API.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CONFIGURE) return
        val widgetId = pendingWidget.takeIf { it != NO_WIDGET } ?: return
        if (resultCode == RESULT_OK) place(widgetId) else discard(widgetId)
    }

    private companion object {
        const val REQUEST_CONFIGURE = 0x57D
        const val REQUEST_RECONFIGURE = 0x57E
        const val PENDING_WIDGET = "pendingWidget"
        const val NO_WIDGET = -1
        const val UNLOCK_WINDOW = 1_200L
    }
}
