package com.v.island

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.net.Uri
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.service.notification.NotificationListenerService
import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.StatusBarNotification
import android.util.Base64
import android.util.Patterns
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject






class IslandNotificationListener : NotificationListenerService() {

    companion object {
        
        private const val ICON_PIXELS = 72

        




        private const val KILL_GRACE = 700L

        
        private const val PICTURE_MAX_PIXELS = 1080

        





        private val systemPackages = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings"
        )

        /* Samsung's Always On Display posts notices of its own that only the dark screen is meant to show, and the lock screen and the Notification Center listed them. */
        private val alwaysOnPackages = setOf(
            "com.samsung.android.app.aodservice",
        )

        private var instance: IslandNotificationListener? = null

        





        fun shade(): JSONArray {
            val service = instance ?: return JSONArray()
            val active = runCatching { service.activeNotifications }.getOrNull() ?: return JSONArray()
            return JSONArray().apply {
                active.reversed()
                    .filter { service.belongsInList(it) || service.isSystemEntry(it) }
                    // A system group posted the same words under two keys (charging beside Samsung's "More notifications", a timer beside its clock group), and each was listed; one row stands for one group's words.
                    .distinctBy { if (service.isSystemEntry(it)) listOf(it.groupKey, service.titleOf(it.notification), service.textOf(it.notification)) else listOf(it.key) }
                    .forEach { statusBarNotification ->
                        val entry = service.describe(statusBarNotification).put("isSystem", service.isSystemEntry(statusBarNotification))
                        // The timer row was described like any notice, with no end time, so it stood still in the list while the bubble counted down; it carries the timer's own reading.
                        if (TimerWatch.isTimer(statusBarNotification)) entry.put("timer", TimerWatch.describe(statusBarNotification))
                        put(entry)
                    }
            }
        }

        
        fun count(): Int {
            val service = instance ?: return 0
            return service.activeNotifications?.count { service.belongsInList(it) } ?: 0
        }

        







        fun open(key: String): Boolean {
            val service = instance ?: return false
            val posted = service.activeNotifications?.firstOrNull { it.key == key }
            // On SDK 36 `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` means allow-if-visible, so whether a tapped notification opened hung on which of this app's windows were standing at that instant, and a refused start is silent — the menu closed and nothing opened.
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
                )
                .toBundle()

            posted?.notification?.contentIntent?.let { intent ->
                
                
                val sent = runCatching { intent.send(service, 0, null, null, null, null, options) }
                if (sent.isSuccess) return true
            }
            if (NotificationLog.open(key, service, options)) return true
            return service.launch(posted?.packageName)
        }

        
        fun dismiss(key: String) {
            instance?.cancelNotification(key)
        }

        
        fun timer(): StatusBarNotification? =
            instance?.activeNotifications?.firstOrNull { TimerWatch.isTimer(it) }

        
        fun noticeAction(key: String, index: Int) {
            val posted = instance?.activeNotifications?.firstOrNull { it.key == key } ?: return
            val action = posted.notification.actions?.getOrNull(index) ?: return
            runCatching { action.actionIntent.send() }
        }

        fun timerAction(index: Int) {
            timer()?.let { TimerWatch.act(it, index) }
        }

        
        fun publishTimer() {
            if (instance == null) return
            BubbleService.deliverTimer(timer()?.let { TimerWatch.describe(it) })
        }


        
        fun trip(): StatusBarNotification? =
            instance?.activeNotifications?.firstOrNull { DbWatch.isTrip(it) }

        fun tripAction(index: Int) {
            trip()?.let { DbWatch.act(it, index) }
        }

        fun publishTrip() {
            val service = instance ?: return
            BubbleService.deliverTrip(trip()?.let { DbWatch.describe(service, it) })
        }

        fun recording(): StatusBarNotification? =
            instance?.activeNotifications?.firstOrNull { NowWatch.isRecording(it) }

        
        fun transfer(): StatusBarNotification? =
            instance?.activeNotifications
                ?.filter { NowWatch.isTransfer(it) && !isPlayer(it) }
                ?.minByOrNull { it.postTime }

        
        fun recordingAction(index: Int) {
            recording()?.let { NowWatch.act(it, index) }
        }


        fun transferAction(index: Int) {
            transfer()?.let { NowWatch.act(it, index) }
        }

        




        fun publishNowMods() {
            if (instance == null) return
            val active = transfer()
            shownTransfer = active?.key
            deliverNowMods(active?.let { NowWatch.describeTransfer(it) })
        }

        private fun deliverNowMods(transfer: JSONObject?) {
            BubbleService.deliverNowMods(
                JSONObject()
                    .put("recording", recording()?.let { NowWatch.describeRecording(it) } ?: JSONObject.NULL)
                    .put("transfer", transfer ?: JSONObject.NULL)
            )
        }

        private val transferRatios = HashMap<String, Float>()
        private var shownTransfer: String? = null

        fun trackTransfer(statusBarNotification: StatusBarNotification) {
            transferRatios[statusBarNotification.key] = NowWatch.ratioOf(statusBarNotification)
            publishNowMods()
        }

        // A finished download is rewritten without its bar, so it no longer read as a transfer and nothing republished: the bubble kept the last tick forever. A tracked key that loses its bar or goes away is told across once as done or failed.
        fun endTransfer(statusBarNotification: StatusBarNotification, isRemoved: Boolean): Boolean {
            val lastRatio = transferRatios.remove(statusBarNotification.key) ?: return false
            if (statusBarNotification.key == shownTransfer) {
                val outcome = NowWatch.outcomeOf(statusBarNotification, lastRatio, isRemoved)
                deliverNowMods(NowWatch.describeTransfer(statusBarNotification).put("state", outcome))
            }
            publishNowMods()
            return true
        }

        
        fun call(): StatusBarNotification? =
            instance?.activeNotifications?.firstOrNull { CallWatch.isCall(it) }

        
        fun publishCall() {
            val service = instance ?: return
            BubbleService.deliverCall(call()?.let { CallWatch.describe(service, it) })
        }

        
        fun isPlayer(statusBarNotification: StatusBarNotification): Boolean =
            statusBarNotification.notification.extras
                .containsKey(Notification.EXTRA_MEDIA_SESSION)

        












        fun avatar(icon: Icon?): Any {
            val service = instance ?: return JSONObject.NULL
            val drawable = icon?.let { runCatching { it.loadDrawable(service) }.getOrNull() } ?: return JSONObject.NULL
            return service.dataUri(service.toBitmap(drawable))
        }

        fun isOfferingPlayer(packageName: String): Boolean? {
            val service = instance ?: return null
            return runCatching {
                service.activeNotifications.any { it.packageName == packageName && isPlayer(it) }
            }.getOrNull()
        }
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    
    override fun onListenerConnected() {
        AppStyles.learnFrom(this)
        instance = this
        MediaControl.refresh()
        publishTimer()
        publishCall()
        publishTrip()
        iconWorker.execute { shade() }
    }

    override fun onListenerDisconnected() {
        instance = null
    }

    private fun traceVerdict(statusBarNotification: StatusBarNotification) {
        val notification = statusBarNotification.notification
        val ranking = Ranking()
        val isRanked = currentRanking.getRanking(statusBarNotification.key, ranking)
        android.util.Log.d(
            "IslandBubble",
            "posted ${statusBarNotification.packageName} key=${statusBarNotification.key} " +
                "flags=${notification.flags} category=${notification.category} channel=${notification.channelId} " +
                "visibility=${notification.visibility} lockscreen=${if (isRanked) ranking.lockscreenVisibilityOverride else null} " +
                "extras=${notification.extras.keySet().filter { it.startsWith("samsung") || it.startsWith("sem") || it.contains("aod", ignoreCase = true) }} " +
                "belongs=${belongsInList(statusBarNotification)} worth=${isWorthShowing(statusBarNotification)} " +
                "ranked=$isRanked importance=${if (isRanked) ranking.importance else -1} " +
                "filter=${if (isRanked) ranking.matchesInterruptionFilter() else null} " +
                "player=${isPlayer(statusBarNotification)} transfer=${NowWatch.isTransfer(statusBarNotification)} " +
                "title=${!notification.extras.getCharSequence(Notification.EXTRA_TITLE).isNullOrBlank()} " +
                "text=${!notification.extras.getCharSequence(Notification.EXTRA_TEXT).isNullOrBlank()}"
        )
    }

    private fun traceDiscord(notification: Notification) {
        val extras = notification.extras
        val messages = messages(notification)
        android.util.Log.d(
            "IslandBubble",
            "discord extras: title=${extras.getCharSequence(Notification.EXTRA_TITLE)} " +
                "titleBig=${extras.getCharSequence(Notification.EXTRA_TITLE_BIG)} " +
                "subText=${extras.getCharSequence(Notification.EXTRA_SUB_TEXT)} " +
                "conversationTitle=${extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)} " +
                "isGroup=${extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)} " +
                "lastSender=${messages.optJSONObject(messages.length() - 1)?.optString("sender")}"
        )
    }

    override fun onNotificationPosted(statusBarNotification: StatusBarNotification) {
        traceVerdict(statusBarNotification)
        if (statusBarNotification.packageName == "com.discord") traceDiscord(statusBarNotification.notification)
        if (statusBarNotification.packageName == DbWatch.PACKAGE) DbWatch.dump(this, statusBarNotification)
        if (DbWatch.isTrip(statusBarNotification)) {
            publishTrip()
            return
        }

        
        if (TimerWatch.isTimer(statusBarNotification)) {
            publishTimer()
            return
        }
        
        
        if (CallWatch.isCall(statusBarNotification)) {
            publishCall()
            return
        }
        
        if (AlarmWatch.isAlarm(statusBarNotification)) return
        
        
        
        



        // A player is asked about before a transfer now that a transfer is recognised by its progress bar alone: a media notification carrying one — which is most of them — would otherwise be read as a file in flight and never reach the media session at all.
        if (isPlayer(statusBarNotification)) {
            MediaControl.refresh()
            if (!MediaControl.isIgnored(statusBarNotification.packageName)) MediaControl.offer { standInFor(statusBarNotification) }
            return
        }
        if (NowWatch.isTransfer(statusBarNotification)) {
            trackTransfer(statusBarNotification)
            return
        }
        if (endTransfer(statusBarNotification, isRemoved = false)) return
        if (NowWatch.isRecording(statusBarNotification)) {
            publishNowMods()
            return
        }
        BubbleService.deliverCount(count())
        if (!isWorthShowing(statusBarNotification)) {
            if (belongsInList(statusBarNotification)) iconWorker.execute { iconOf(statusBarNotification) }
            return
        }

        val notification = statusBarNotification.notification
        
        val payload = describe(statusBarNotification)
            .put("imageBase64", encodePicture(notification))
            .put("mediaState", JSONObject.NULL)

        NotificationLog.add(statusBarNotification.key, payload, notification.contentIntent)

        
        
        
        
        
        
        
        val key = statusBarNotification.key
        val arrivedDark = BubbleService.isDarkArrival()
        handler.postDelayed({ if (isStillShowable(key)) pushToIsland(payload, arrivedDark) }, KILL_GRACE)
    }

    // A summary standing alone is announced, so the grace re-asks whether its children have landed since — a summary posted a moment before its child would otherwise announce the same message twice.
    private fun isStillShowable(key: String): Boolean =
        runCatching { activeNotifications }.getOrNull()
            ?.firstOrNull { it.key == key }
            ?.let { belongsInList(it) } == true

    private fun hasChildren(summary: StatusBarNotification): Boolean =
        runCatching { activeNotifications }.getOrNull()?.any {
            it.key != summary.key &&
                it.groupKey == summary.groupKey &&
                it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0
        } == true

    private fun titleOf(notification: Notification): String {
        val extras = notification.extras
        return listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TITLE_BIG, Notification.EXTRA_CONVERSATION_TITLE)
            .firstNotNullOfOrNull { extras.getCharSequence(it)?.toString()?.takeIf(String::isNotBlank) }
            .orEmpty()
    }

    private fun textOf(notification: Notification): String {
        val extras = notification.extras
        val messages = messages(notification)
        return listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.lastOrNull(),
            messages.optJSONObject(messages.length() - 1)?.optString("text"),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
            notification.tickerText
        ).map { it.toString() }.firstOrNull { it.isNotBlank() }.orEmpty()
    }

    override fun onNotificationRemoved(statusBarNotification: StatusBarNotification) {
        NotificationLog.forget(statusBarNotification.key)
        icons.remove(statusBarNotification.key)
        
        
        BubbleService.deliverGone(statusBarNotification.key)
        if (TimerWatch.isTimer(statusBarNotification)) publishTimer()
        if (CallWatch.isCall(statusBarNotification)) publishCall()
        if (DbWatch.isTrip(statusBarNotification)) publishTrip()
        if (!endTransfer(statusBarNotification, isRemoved = true) && NowWatch.isRecording(statusBarNotification)) {
            publishNowMods()
        }
        
        if (isPlayer(statusBarNotification)) MediaControl.refresh()
        
        
        BubbleService.deliverCount(count())
    }


    




    private fun standInFor(statusBarNotification: StatusBarNotification): JSONObject {
        val notification = statusBarNotification.notification
        val extras = notification.extras
        val style = AppStyles.of(statusBarNotification.packageName)
        return JSONObject()
            .put("app", style.key)
            .put("accent", style.accent)
            .put("package", statusBarNotification.packageName)
            .put("title", extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty())
            .put("artist", extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty())
            .put("artBase64", encodeIcon(notification))
            .put("isPlaying", notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
            .put("position", 0)
            .put("duration", 0)
            .put("canAdd", false)
    }

    





    private fun describe(statusBarNotification: StatusBarNotification): JSONObject {
        val style = AppStyles.of(statusBarNotification.packageName)
        return JSONObject()
            .put("key", statusBarNotification.key)
            .put("app", style.key)
            .put("appName", labelOf(statusBarNotification.packageName))
            .put("accent", style.accent)
            
            .put("gradient", style.gradient ?: JSONObject.NULL)
            .put("package", statusBarNotification.packageName)
            .put("title", titleOf(statusBarNotification.notification))
            .put("text", textOf(statusBarNotification.notification))
            .put("lines", messages(statusBarNotification.notification))
            .put("iconBase64", iconOf(statusBarNotification))
            .put("appIconBase64", encodeAppIcon(statusBarNotification.packageName))
            
            
            
            
            .put("postedAt", statusBarNotification.postTime)
            .put("link", linkOf(statusBarNotification.notification))
            .put("actions", JSONArray().apply {
                statusBarNotification.notification.actions?.forEachIndexed { index, action ->
                    if (action.remoteInputs.isNullOrEmpty() && !action.title.isNullOrBlank()) put(JSONObject().put("index", index).put("title", action.title.toString()))
                }
            })
    }

    








    private fun linkOf(notification: Notification): Any {
        val extras = notification.extras
        val messages = messages(notification)
        val texts = listOf(
            titleOf(notification),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty(),
        ) + (0 until messages.length()).map { messages.getJSONObject(it).optString("text") }
        val found = texts.firstNotNullOfOrNull { text ->
            Patterns.WEB_URL.matcher(text).let { matcher -> if (matcher.find()) matcher.group() else null }
        } ?: return JSONObject.NULL
        return if (found.contains("://")) found else "https://$found"
    }

    private fun messages(notification: Notification): JSONArray {
        val raw = notification.extras
            .getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java)
            ?: return JSONArray()
        return JSONArray().apply {
            raw.forEach { message ->
                val text = message.getCharSequence("text")?.toString().orEmpty()
                if (text.isBlank()) return@forEach
                put(
                    JSONObject()
                        .put("text", text)
                        .put("sender", message.getCharSequence("sender")?.toString().orEmpty())
                        .put("time", message.getLong("time"))
                )
            }
        }
    }

    





    private fun belongsInList(statusBarNotification: StatusBarNotification): Boolean {
        if (statusBarNotification.packageName == packageName && statusBarNotification.notification.channelId != DebugNotifications.CHANNEL) return false
        if (statusBarNotification.packageName in systemPackages) return false
        if (statusBarNotification.packageName in alwaysOnPackages) return false
        
        if (isPlayer(statusBarNotification)) return false
        
        
        if (CallWatch.isCall(statusBarNotification)) return false
        val notification = statusBarNotification.notification
        // Reddit posts some messages as a group summary with no child, and as a summary the message was never announced nor listed, while the shade showed it.
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 && hasChildren(statusBarNotification)) return false
        // Reading only the plain title and text dropped every notification that carries its words in a style's own fields — big text, inbox lines, messages — while the shade drew them.
        return titleOf(notification).isNotBlank() || textOf(notification).isNotBlank()
    }

    private fun isSystemEntry(statusBarNotification: StatusBarNotification): Boolean {
        if (statusBarNotification.packageName == packageName) return false
        if (statusBarNotification.packageName in alwaysOnPackages) return false
        if (isPlayer(statusBarNotification) || CallWatch.isCall(statusBarNotification)) return false
        val notification = statusBarNotification.notification
        // A system group's summary was admitted beside the children it summarises, which belongsInList already refused, so every system group was listed twice.
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 && hasChildren(statusBarNotification)) return false
        val isReactive = statusBarNotification.packageName in systemPackages || notification.flags and Notification.FLAG_ONGOING_EVENT != 0
        return isReactive && (titleOf(notification).isNotBlank() || textOf(notification).isNotBlank())
    }

    private fun launch(target: String?): Boolean {
        val intent = target?.let { packageManager.getLaunchIntentForPackage(it) } ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { startActivity(intent) }.isSuccess
    }

    



    private fun isWorthShowing(statusBarNotification: StatusBarNotification): Boolean {
        if (!belongsInList(statusBarNotification)) return false
        val notification = statusBarNotification.notification
        if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) return false
        return isAllowedToInterrupt(statusBarNotification)
    }

    





    private fun isAllowedToInterrupt(statusBarNotification: StatusBarNotification): Boolean {
        val ranking = Ranking()
        if (!currentRanking.getRanking(statusBarNotification.key, ranking)) return true
        if (ranking.importance <= NotificationManager.IMPORTANCE_MIN) return false
        return ranking.matchesInterruptionFilter()
    }

    
    private fun labelOf(packageName: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    

    private val appIcons = ConcurrentHashMap<String, Any>()

    // Opening the menu reads the shade synchronously from the page, and every notification's icon was PNG-encoded inside that read, so the page stood still for as long as the encoding took; each icon is encoded once per post now, off the main thread.
    private val icons = ConcurrentHashMap<String, Pair<Long, Any>>()
    private val iconWorker = Executors.newSingleThreadExecutor()

    private fun iconOf(statusBarNotification: StatusBarNotification): Any {
        icons[statusBarNotification.key]?.let { (postedAt, icon) ->
            if (postedAt == statusBarNotification.postTime) return icon
        }
        return encodeIcon(statusBarNotification.notification)
            .also { icons[statusBarNotification.key] = statusBarNotification.postTime to it }
    }


    private fun encodeAppIcon(packageName: String): Any = appIcons.getOrPut(packageName) {
        runCatching { dataUri(toBitmap(packageManager.getApplicationIcon(packageName))) }
            .getOrDefault(JSONObject.NULL)
    }

    private fun encodeIcon(notification: Notification): Any {
        val drawable = notification.getLargeIcon()?.loadDrawable(this)
            ?: notification.smallIcon?.loadDrawable(this)
            ?: return JSONObject.NULL
        return dataUri(toBitmap(drawable))
    }

    



    // Telegram and other messengers attach a photo to the newest message as an image URI rather than as EXTRA_PICTURE, and a picture Icon that loads as anything but a BitmapDrawable was thrown away, so those alerts arrived without the image One UI showed.
    private fun encodePicture(notification: Notification): Any {
        val extras = notification.extras
        val bitmap = extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
            ?: extras.getParcelable(Notification.EXTRA_PICTURE_ICON, Icon::class.java)
                ?.let { icon -> runCatching { icon.loadDrawable(this) }.getOrNull() }
                ?.let { drawable -> toBitmap(drawable, drawable.intrinsicWidth, drawable.intrinsicHeight) }
            ?: messagePicture(notification)
            ?: return JSONObject.NULL
        return dataUri(scaleDown(bitmap))
    }

    private fun messagePicture(notification: Notification): Bitmap? {
        val newest = notification.extras
            .getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java)
            ?.lastOrNull() ?: return null
        if (newest.getString("type")?.startsWith("image/") != true) return null
        val uri = newest.getParcelable("uri", Uri::class.java) ?: return null
        return runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > PICTURE_MAX_PIXELS) {
                    val scale = PICTURE_MAX_PIXELS.toFloat() / longest
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
            }
        }.getOrNull()
    }

    private fun toBitmap(drawable: Drawable, width: Int = ICON_PIXELS, height: Int = ICON_PIXELS): Bitmap =
        (drawable as? BitmapDrawable)?.bitmap?.takeIf { !it.isRecycled }
            ?: Bitmap.createBitmap(width.takeIf { it > 0 } ?: ICON_PIXELS, height.takeIf { it > 0 } ?: ICON_PIXELS, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
            }

    
    private fun scaleDown(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= PICTURE_MAX_PIXELS) return bitmap
        val scale = PICTURE_MAX_PIXELS.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true
        )
    }

    private fun dataUri(bitmap: Bitmap): String {
        val bytes = ByteArrayOutputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.toByteArray()
        }
        return "data:image/png;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
