package com.v.island.home

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import com.v.island.Preferences
import java.io.File

class DownloadProgress(val bytes: Long, val total: Long)

object Gemma {
    const val NAME = "Gemma 4 E4B"
    const val SIZE = "3.7 GB"
    private const val FILE = "gemma-4-E4B-it.litertlm"
    private const val URL = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/$FILE"

    fun isEnabled(context: Context) = Preferences.get(Preferences.of(context), Preferences.AI_SERVICES) == 1

    fun file(context: Context) = File(context.getExternalFilesDir(null), FILE)

    fun isDownloaded(context: Context) = progress(context) == null && file(context).length() > 0

    fun isDownloading(context: Context) = progress(context) != null

    fun download(context: Context) {
        if (isDownloading(context)) return
        file(context).delete()
        val request = DownloadManager.Request(Uri.parse(URL))
            .setTitle(NAME)
            .setDescription("On-device AI for VADOS search")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(false)
            .setDestinationInExternalFilesDir(context, null, FILE)
        val id = context.getSystemService(DownloadManager::class.java).enqueue(request)
        Preferences.of(context).edit().putLong(Preferences.GEMMA_DOWNLOAD, id).apply()
    }

    fun progress(context: Context): DownloadProgress? {
        val preferences = Preferences.of(context)
        val id = preferences.getLong(Preferences.GEMMA_DOWNLOAD, -1L)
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
            file(context).delete()
        }
        preferences.edit().remove(Preferences.GEMMA_DOWNLOAD).apply()
        return null
    }
}
