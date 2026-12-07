package com.nahidalam.dualcalling

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String
)

@Composable
fun InAppUpdateChecker() {
    val context = LocalContext.current
    var releaseInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var isDownloading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val latest = checkGitHubUpdate(context)
        if (latest != null) {
            releaseInfo = latest
        }
    }

    if (isDownloading) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("আপডেট ডাউনলোড হচ্ছে...") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text("নতুন ভার্সন ডাউনলোড হচ্ছে, অনুগ্রহ করে অপেক্ষা করুন।")
                }
            },
            confirmButton = {}
        )
    }

    releaseInfo?.let { info ->
        if (!isDownloading) {
            AlertDialog(
                onDismissRequest = { releaseInfo = null },
                title = {
                    Text(
                        text = "নতুন আপডেট পাওয়া গেছে (${info.versionName})",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column {
                        Text("DualCalling অ্যাপের নতুন ভার্সন উপলব্ধ রয়েছে।")
                        if (info.releaseNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "নতুন যা যুক্ত হয়েছে:\n${info.releaseNotes}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                !context.packageManager.canRequestPackageInstalls()
                            ) {
                                Toast.makeText(
                                    context,
                                    "আপডেট ইনস্টল করতে অনুমতি (Allow) দিন",
                                    Toast.LENGTH_LONG
                                ).show()
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            } else {
                                isDownloading = true
                                downloadAndInstallApk(
                                    context = context,
                                    apkUrl = info.apkDownloadUrl,
                                    onComplete = {
                                        isDownloading = false
                                        releaseInfo = null
                                    }
                                )
                            }
                        }
                    ) {
                        Text("আপডেট করুন")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { releaseInfo = null }) {
                        Text("পরে করব")
                    }
                }
            )
        }
    }
}

private suspend fun checkGitHubUpdate(context: Context): ReleaseInfo? = withContext(Dispatchers.IO) {
    try {
        val apiUrl = URL("https://api.github.com/repos/nahidalam2233/DualCalling/releases/latest")
        val connection = apiUrl.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
        connection.setRequestProperty("User-Agent", "DualCalling-Android-App")
        connection.connectTimeout = 10000
        connection.readTimeout = 10000

        if (connection.responseCode == HttpURLConnection.HTTP_OK) {
            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)

            val tagName = json.optString("tag_name", "")
            val body = json.optString("body", "")
            val assets = json.optJSONArray("assets")

            var apkUrl = ""
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val downloadUrl = asset.optString("browser_download_url", "")
                    if (downloadUrl.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = downloadUrl
                        break
                    }
                }
            }

            if (tagName.isNotEmpty() && apkUrl.isNotEmpty()) {
                val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                val currentVersion = packageInfo.versionName ?: "1.0"

                if (isNewerVersion(latest = tagName, current = currentVersion)) {
                    return@withContext ReleaseInfo(
                        versionName = tagName,
                        releaseNotes = body,
                        apkDownloadUrl = apkUrl
                    )
                }
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return@withContext null
}

private fun isNewerVersion(latest: String, current: String): Boolean {
    val cleanLatest = latest.removePrefix("v").removePrefix("V").trim()
    val cleanCurrent = current.removePrefix("v").removePrefix("V").trim()

    val latestParts = cleanLatest.split(".").map { it.toIntOrNull() ?: 0 }
    val currentParts = cleanCurrent.split(".").map { it.toIntOrNull() ?: 0 }

    val maxLength = maxOf(latestParts.size, currentParts.size)
    for (i in 0 until maxLength) {
        val l = latestParts.getOrElse(i) { 0 }
        val c = currentParts.getOrElse(i) { 0 }
        if (l > c) return true
        if (l < c) return false
    }
    return false
}

private fun downloadAndInstallApk(
    context: Context,
    apkUrl: String,
    onComplete: () -> Unit
) {
    val fileName = "DualCalling-update.apk"
    val destinationFile = File(
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
        fileName
    )
    if (destinationFile.exists()) {
        destinationFile.delete()
    }

    val request = DownloadManager.Request(Uri.parse(apkUrl))
        .setTitle("DualCalling আপডেট")
        .setDescription("নতুন ভার্সন ডাউনলোড হচ্ছে...")
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
        .setAllowedOverMetered(true)
        .setAllowedOverRoaming(true)

    val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val downloadId = downloadManager.enqueue(request)

    val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id == downloadId) {
                try {
                    context.unregisterReceiver(this)
                } catch (_: Exception) {
                }
                onComplete()
                installApk(context, destinationFile)
            }
        }
    }

    ContextCompat.registerReceiver(
        context,
        receiver,
        IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
        ContextCompat.RECEIVER_EXPORTED
    )
}

private fun installApk(context: Context, apkFile: File) {
    if (!apkFile.exists()) {
        Toast.makeText(context, "আপডেট ফাইলটি পাওয়া যায়নি!", Toast.LENGTH_SHORT).show()
        return
    }

    val apkUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.provider",
        apkFile
    )

    val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
    }
    context.startActivity(installIntent)
}
