package com.ipdial.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.widget.Toast

object AppShareHelper {
    const val RELEASES_URL = "https://github.com/nahidalam2233/DualCalling/releases/latest"

    fun buildShareSubject(): String = "Try DualCalling for Android"

    fun buildShareMessage(versionName: String): String {
        val cleanVersion = versionName.trim().trimStart('v', 'V').ifBlank { "latest" }
        return "Check out DualCalling (v$cleanVersion) — dual SIP & SIM dialer for Android with call recording, stats & carrier balance:\n$RELEASES_URL"
    }

    fun shareApp(context: Context) {
        val versionName = UpdateChecker.getCurrentVersionName(context)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, buildShareSubject())
            putExtra(Intent.EXTRA_TEXT, buildShareMessage(versionName))
        }
        val chooser = Intent.createChooser(sendIntent, "Share DualCalling").apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "No app available to share DualCalling", Toast.LENGTH_SHORT).show()
        }
    }
}
