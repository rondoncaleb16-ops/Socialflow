package com.example.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
        copyTextToClipboard(context, formattedText)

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
                clipData = ClipData.newRawUri("media", streamUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (network == SocialNetwork.X_TWITTER) {
            return shareToX(context, baseIntent, formattedText, streamUri)
        }

        val targetPackage = network.packageName
        if (targetPackage != null) {
            val targeted = Intent(baseIntent).apply {
                setPackage(targetPackage)
            }
            try {
                context.startActivity(targeted)
                return Result.success("Abriendo ${network.displayName} (texto copiado por respaldo)...")
            } catch (_: ActivityNotFoundException) {
                // App not installed; fall back to system share sheet
            } catch (_: Exception) {
                // Fall back to system share sheet
            }
        }

        return openSystemChooser(
            context = context,
            baseIntent = baseIntent,
            network = network,
            notInstalled = targetPackage != null
        )
    }

    private fun shareToX(
        context: Context,
        baseIntent: Intent,
        formattedText: String,
        streamUri: Uri?
    ): Result<String> {
        val packageName = SocialNetwork.X_TWITTER.packageName!!
        val targeted = Intent(baseIntent).apply { setPackage(packageName) }

        val resolved = queryActivities(context, targeted)
        val composerMatch = resolved.firstOrNull { info ->
            val name = info.activityInfo.name.lowercase()
            !name.contains("dm") &&
                !name.contains("chat") &&
                !name.contains("message") &&
                (name.contains("composer") || name.contains("tweet") || name.contains("post"))
        } ?: resolved.firstOrNull { info ->
            val name = info.activityInfo.name.lowercase()
            !name.contains("dm") && !name.contains("chat") && !name.contains("message")
        }

        if (composerMatch != null) {
            try {
                val directComposer = Intent(targeted).apply {
                    component = ComponentName(
                        composerMatch.activityInfo.packageName,
                        composerMatch.activityInfo.name
                    )
                }
                context.startActivity(directComposer)
                return Result.success("Abriendo compositor de publicaciones en X...")
            } catch (_: Exception) {
                // Fall through to web intent or chooser
            }
        }

        // For text-only X posts (or if Android only exposed X Chat), deep-link into X Post Web Intent
        if (streamUri == null) {
            try {
                val encodedText = Uri.encode(formattedText.take(280))
                val xIntentUri = Uri.parse("https://twitter.com/intent/tweet?text=$encodedText")
                val webIntent = Intent(Intent.ACTION_VIEW, xIntentUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                return Result.success("Abriendo X para publicar (texto copiado)...")
            } catch (_: Exception) {
                // Fall through to chooser
            }
        }

        return openSystemChooser(
            context = context,
            baseIntent = baseIntent,
            network = SocialNetwork.X_TWITTER,
            notInstalled = resolved.isEmpty()
        )
    }

    private fun queryActivities(context: Context, intent: Intent) = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun openSystemChooser(
        context: Context,
        baseIntent: Intent,
        network: SocialNetwork,
        notInstalled: Boolean
    ): Result<String> {
        return try {
            val chooser = Intent.createChooser(baseIntent, "Publicar en ${network.displayName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            val msg = if (notInstalled) {
                "${network.displayName} no está instalada; abriendo selector general (texto copiado)."
            } else {
                "Selector abierto (texto copiado al portapapeles)."
            }
            Result.success(msg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun copyTextToClipboard(context: Context, text: String) {
        if (text.isBlank()) return
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("SocialFlow Post", text))
        } catch (_: Exception) {
            // Non-fatal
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
