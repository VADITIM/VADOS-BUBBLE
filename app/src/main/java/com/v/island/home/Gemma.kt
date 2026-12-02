package com.v.island.home

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.v.island.Preferences
import java.io.File

class DownloadProgress(val bytes: Long, val total: Long)

enum class GemmaModel(val title: String, val size: String, val fileName: String, val url: String) {
    Uncensored(
        "Gemma 4 E4B Uncensored", "5.3 GB", "Gemma-4-E4B-Uncensored-HauhauCS-Aggressive-Q4_K_M.gguf",
        "https://huggingface.co/HauhauCS/Gemma-4-E4B-Uncensored-HauhauCS-Aggressive/resolve/main/Gemma-4-E4B-Uncensored-HauhauCS-Aggressive-Q4_K_M.gguf",
    ),
    Standard(
        "Gemma 4 E4B", "3.7 GB", "gemma-4-E4B-it.litertlm",
        "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
    );

    fun file(context: Context) = when (this) {
        Uncensored -> File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fileName)
        Standard -> File(context.getExternalFilesDir(null), fileName)
    }

    val other get() = if (this == Uncensored) Standard else Uncensored
}

object Gemma {
    init {
        System.loadLibrary("vados_llama")
    }

    external fun load(path: String, temperature: Float, topP: Float, topK: Int): Boolean
    external fun forget(instruction: String)
    external fun ask(question: String): Boolean
    external fun next(): String?
    external fun unload()

    fun model(context: Context): GemmaModel = GemmaModel.entries.getOrElse(Preferences.of(context).getInt(Preferences.GEMMA_MODEL, 0)) { GemmaModel.Uncensored }

    fun choose(context: Context, model: GemmaModel) {
        Preferences.of(context).edit().putInt(Preferences.GEMMA_MODEL, model.ordinal).apply()
    }

    fun isEnabled(context: Context) = Preferences.get(Preferences.of(context), Preferences.AI_SERVICES) == 1

    fun isDownloaded(context: Context) = progress(context) == null && model(context).file(context).length() > 0

    fun isDownloading(context: Context) = progress(context) != null

    fun download(context: Context) {
        if (isDownloading(context)) return
        val model = model(context)
        model.file(context).delete()
        val request = DownloadManager.Request(Uri.parse(model.url))
            .setTitle(model.title)
            .setDescription("On-device AI for VADOS search")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(false)
        when (model) {
            GemmaModel.Uncensored -> request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, model.fileName)
            GemmaModel.Standard -> request.setDestinationInExternalFilesDir(context, null, model.fileName)
        }
        val id = context.getSystemService(DownloadManager::class.java).enqueue(request)
        Preferences.of(context).edit().putLong(downloadKey(model), id).apply()
    }

    fun progress(context: Context): DownloadProgress? {
        val preferences = Preferences.of(context)
        val model = model(context)
        val id = preferences.getLong(downloadKey(model), -1L)
        if (id == -1L) return null
        val manager = context.getSystemService(DownloadManager::class.java)
        val status = manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
            if (!cursor.moveToFirst()) null
            else Triple(
                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
            )
        }
        if (status != null && status.first != DownloadManager.STATUS_SUCCESSFUL && status.first != DownloadManager.STATUS_FAILED) {
            return DownloadProgress(status.second, status.third)
        }
        if (status == null || status.first == DownloadManager.STATUS_FAILED) {
            manager.remove(id)
            model.file(context).delete()
        }
        preferences.edit().remove(downloadKey(model)).apply()
        return null
    }

    private fun downloadKey(model: GemmaModel) = if (model == GemmaModel.Standard) Preferences.GEMMA_DOWNLOAD else Preferences.GEMMA_DOWNLOAD + model.name
}
