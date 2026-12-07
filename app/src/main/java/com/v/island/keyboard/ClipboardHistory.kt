package com.v.island.keyboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class Clip(val id: Long, val text: String?, val image: String?, val isPinned: Boolean) {
    fun pinned(isPinned: Boolean) = Clip(id, text, image, isPinned)
}

object ClipboardHistory {
    private const val STORE = "clipboard"
    private const val CLIPS = "clips"
    private const val LIMIT = 40

    val clips = mutableStateListOf<Clip>()
    private var context: Context? = null
    private val listener = ClipboardManager.OnPrimaryClipChangedListener { take() }

    fun attach(context: Context) {
        if (this.context != null) return
        this.context = context.applicationContext
        load()
        context.getSystemService(ClipboardManager::class.java).addPrimaryClipChangedListener(listener)
    }

    fun detach() {
        val context = context ?: return
        context.getSystemService(ClipboardManager::class.java).removePrimaryClipChangedListener(listener)
        this.context = null
    }

    fun imageFile(clip: Clip): File? {
        val context = context ?: return null
        return clip.image?.let { File(folder(context), it) }
    }

    fun pin(clip: Clip) = replace(clip, clip.pinned(!clip.isPinned))

    fun delete(clip: Clip) {
        clips.removeAll { it.id == clip.id }
        imageFile(clip)?.delete()
        save()
    }

    fun clearUnpinned() {
        clips.filter { !it.isPinned }.forEach { imageFile(it)?.delete() }
        clips.removeAll { !it.isPinned }
        save()
    }

    private fun replace(old: Clip, new: Clip) {
        val index = clips.indexOfFirst { it.id == old.id }
        if (index < 0) return
        clips[index] = new
        sort()
        save()
    }

    private fun take() {
        val context = context ?: return
        val manager = context.getSystemService(ClipboardManager::class.java)
        val clip = manager.primaryClip ?: return
        val description = clip.description
        if (description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true) return
        val item = clip.getItemAt(0) ?: return
        val id = System.currentTimeMillis()
        val uri = item.uri
        val mime = (0 until description.mimeTypeCount).map { description.getMimeType(it) }.firstOrNull { it.startsWith("image/") }
        val entry = if (uri != null && mime != null) {
            val name = "$id.${mime.substringAfter('/').substringBefore('+')}"
            val isCopied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input -> File(folder(context), name).outputStream().use { input.copyTo(it) } }
            }.getOrNull() != null
            if (!isCopied) return
            Clip(id, null, name, false)
        } else {
            val text = item.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() } ?: return
            val existing = clips.firstOrNull { it.text == text }
            if (existing != null) clips.remove(existing)
            Clip(id, text, null, existing?.isPinned ?: false)
        }
        clips.add(0, entry)
        sort()
        while (clips.count { !it.isPinned } > LIMIT) {
            val oldest = clips.last { !it.isPinned }
            imageFile(oldest)?.delete()
            clips.remove(oldest)
        }
        save()
    }

    private fun sort() {
        val sorted = clips.sortedWith(compareByDescending<Clip> { it.isPinned }.thenByDescending { it.id })
        clips.clear()
        clips.addAll(sorted)
    }

    private fun folder(context: Context) = File(context.filesDir, "clips").apply { mkdirs() }

    private fun load() {
        val context = context ?: return
        val stored = context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getString(CLIPS, null) ?: return
        val array = runCatching { JSONArray(stored) }.getOrNull() ?: return
        clips.clear()
        for (index in 0 until array.length()) {
            val json = array.getJSONObject(index)
            clips.add(Clip(json.getLong("id"), json.optString("text").ifEmpty { null }, json.optString("image").ifEmpty { null }, json.optBoolean("pinned")))
        }
    }

    private fun save() {
        val context = context ?: return
        val array = JSONArray()
        clips.forEach { clip ->
            array.put(JSONObject().put("id", clip.id).put("text", clip.text ?: "").put("image", clip.image ?: "").put("pinned", clip.isPinned))
        }
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putString(CLIPS, array.toString()).apply()
    }
}
