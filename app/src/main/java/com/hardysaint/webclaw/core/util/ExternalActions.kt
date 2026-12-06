package com.hardysaint.webclaw.core.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.hardysaint.webclaw.domain.model.MediaItem

object ExternalActions {

    fun openExternalUrl(context: Context, url: String?): Boolean {
        val safeUrl = UrlValidator.sanitizeHttpsUrl(url) ?: run {
            Toast.makeText(context, "Invalid or unsafe URL", Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            Toast.makeText(context, "No application found to open link", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun shareMedia(context: Context, item: MediaItem) {
        val shareUrl = item.sourceUrl.ifBlank { item.fullUrl ?: item.thumbnailUrl }
        val text = buildString {
            append(item.title)
            if (!item.author.isNullOrBlank()) {
                append(" — by ").append(item.author)
            }
            append("\nvia ").append(item.providerId.displayName)
            if (!item.license?.shortName.isNullOrBlank()) {
                append(" (").append(item.license?.shortName).append(')')
            }
            append("\n").append(shareUrl)
        }
        shareText(context, text, "Share ${item.title}")
    }

    fun shareText(context: Context, text: String, chooserTitle: String = "Share") {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(
                Intent.createChooser(intent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open share menu", Toast.LENGTH_SHORT).show()
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String, feedback: String = "Copied to clipboard") {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        manager?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, feedback, Toast.LENGTH_SHORT).show()
    }

    fun openLocalUri(context: Context, uriString: String, mimeType: String?): Boolean {
        return try {
            val uri = Uri.parse(uriString)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            Toast.makeText(context, "No compatible viewer app installed for this file", Toast.LENGTH_SHORT).show()
            false
        }
    }
}
