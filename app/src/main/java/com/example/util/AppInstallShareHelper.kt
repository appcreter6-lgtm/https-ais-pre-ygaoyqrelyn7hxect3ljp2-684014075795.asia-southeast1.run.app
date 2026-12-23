package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.StoreSettings

object AppInstallShareHelper {

    fun isValidHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://") && trimmed.length > 10
    }

    fun buildShareText(settings: StoreSettings): String = buildString {
        appendLine("Order fresh cakes, pastries & cafe treats from ${settings.businessName}!")
        if (settings.address.isNotBlank()) {
            appendLine("Address: ${settings.address}")
        }
        if (settings.phone.isNotBlank()) {
            appendLine("WhatsApp/Phone: ${settings.phone}")
        }
        if (isValidHttpsUrl(settings.appDownloadUrl)) {
            appendLine()
            appendLine("Download / Install App:")
            appendLine(settings.appDownloadUrl.trim())
        }
    }.trim()

    fun openInstallLink(context: Context, url: String): Boolean {
        val trimmed = url.trim()
        if (!isValidHttpsUrl(trimmed)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No browser found to open link.", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun shareAppSystemSheet(context: Context, settings: StoreSettings) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, settings.businessName)
            putExtra(Intent.EXTRA_TEXT, buildShareText(settings))
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${settings.businessName}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Could not open share menu.", Toast.LENGTH_SHORT).show()
        }
    }
}
