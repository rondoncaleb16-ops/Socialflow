package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.SocialNetwork
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ShareHelper {

    fun copyImageToAppStorage(context: Context, sourceUri: Uri): String? {
        return try {
            val dir = File(context.filesDir, "shared_images").apply { mkdirs() }
            val target = File(dir, "post_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            target.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun buildFormattedPostText(
        caption: String,
        hashtags: String,
        attachedLinkUrl: String?
    ): String {
        return buildString {
            append(caption.trim())
            if (hashtags.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                append(hashtags.trim())
            }
            if (!attachedLinkUrl.isNullOrBlank()) {
                if (isNotEmpty()) append("\n\n")
                append(attachedLinkUrl.trim())
            }
        }
    }

    fun shareToNetwork(
        context: Context,
        network: SocialNetwork,
        formattedText: String,
        imagePath: String?
    ): Result<String> {
        val streamUri = imagePath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                try {
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                } catch (_: Exception) {
                    null
                }
            } else null
        }

        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, formattedText)
            if (streamUri != null) {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, streamUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
        }

        val targetPackage = network.packageName
        if (targetPackage != null) {
            val targeted = Intent(baseIntent).apply {
                setPackage(targetPackage)
            }
            try {
                context.startActivity(targeted)
                return Result.success("Abriendo ${network.displayName}...")
            } catch (_: ActivityNotFoundException) {
                // App not installed; fall back to system share sheet
            } catch (_: Exception) {
                // Fall back to system share sheet
            }
        }

        return try {
            val chooser = Intent.createChooser(baseIntent, "Publicar en ${network.displayName}")
            context.startActivity(chooser)
            val msg = if (targetPackage != null) {
                "${network.displayName} no está instalada; abriendo selector general."
            } else {
                "Selector de redes abierto."
            }
            Result.success(msg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openExternalLink(context: Context, rawUrl: String): Result<Unit> {
        return try {
            val trimmed = rawUrl.trim()
            val normalized = if (
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("tg://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val uri = Uri.parse(normalized)
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
