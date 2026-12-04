package com.example.cncreport

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.io.File

data class AppUpdateInfo(
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val apkUrl: String = "",
    val releaseNotes: String = ""
)

class AppUpdater(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val configDoc = firestore.collection("app_config").document("update")

    suspend fun fetchUpdateInfo(): AppUpdateInfo? {
        return try {
            val snap = configDoc.get().await()
            if (!snap.exists()) return null
            val code = (snap.getLong("latestVersionCode") ?: 1L).toInt()
            val name = snap.getString("latestVersionName") ?: "1.0"
            val url = snap.getString("apkUrl").orEmpty().trim()
            val notes = snap.getString("releaseNotes").orEmpty().trim()
            AppUpdateInfo(
                latestVersionCode = code,
                latestVersionName = name,
                apkUrl = url,
                releaseNotes = notes
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun publishUpdateInfo(info: AppUpdateInfo): Result<Unit> {
        return try {
            val data = mapOf(
                "latestVersionCode" to info.latestVersionCode,
                "latestVersionName" to info.latestVersionName,
                "apkUrl" to info.apkUrl.trim(),
                "releaseNotes" to info.releaseNotes.trim()
            )
            configDoc.set(data).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun startApkDownloadAndInstall(context: Context, info: AppUpdateInfo) {
        if (info.apkUrl.isBlank()) {
            Toast.makeText(context, "Ссылка на APK не указана", Toast.LENGTH_LONG).show()
            return
        }

        val fileName = "ds300-v${info.latestVersionName}.apk"
        val targetFile = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            fileName
        )
        if (targetFile.exists()) {
            targetFile.delete()
        }

        val request = DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle("Обновление ${context.getString(R.string.app_name)} (${info.latestVersionName})")
            .setDescription("Скачивание нового APK...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val downloadId = dm.enqueue(request)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val completedId = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                if (completedId != downloadId) return
                try {
                    ctx?.unregisterReceiver(this)
                } catch (_: Exception) {
                }

                val query = DownloadManager.Query().setFilterById(downloadId)
                dm.query(query)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else -1
                        if (status == DownloadManager.STATUS_SUCCESSFUL && targetFile.exists()) {
                            installApkFile(context, targetFile)
                        } else {
                            Toast.makeText(context, "Не удалось скачать APK", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }

        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }

        Toast.makeText(context, "Скачивание обновления...", Toast.LENGTH_SHORT).show()
    }

    private fun installApkFile(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            Toast.makeText(
                context,
                "Разрешите установку из этого источника и повторите",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}

@Composable
fun UpdateAvailableDialog(
    updateInfo: AppUpdateInfo,
    onDismiss: () -> Unit,
    onDownload: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CncColors.CardSurface,
        title = {
            Text(
                text = "Доступно обновление (${updateInfo.latestVersionName})",
                color = CncColors.MintAccent,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Текущая версия: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) → Новая: ${updateInfo.latestVersionName} (${updateInfo.latestVersionCode})",
                    color = CncColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                if (updateInfo.releaseNotes.isNotBlank()) {
                    Text(
                        text = updateInfo.releaseNotes,
                        color = CncColors.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = CncColors.MintAccent),
                onClick = onDownload
            ) {
                Text("Скачать и установить", color = CncColors.TopBarBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Позже", color = CncColors.TextSecondary)
            }
        }
    )
}

@Composable
fun BrigadierPublishUpdateDialog(
    currentInfo: AppUpdateInfo?,
    onDismiss: () -> Unit,
    onSave: (AppUpdateInfo) -> Unit
) {
    var codeText by remember(currentInfo) {
        mutableStateOf(((currentInfo?.latestVersionCode ?: BuildConfig.VERSION_CODE) + 1).toString())
    }
    var nameText by remember(currentInfo) {
        mutableStateOf(currentInfo?.latestVersionName ?: BuildConfig.VERSION_NAME)
    }
    var urlText by remember(currentInfo) {
        mutableStateOf(currentInfo?.apkUrl.orEmpty())
    }
    var notesText by remember(currentInfo) {
        mutableStateOf(currentInfo?.releaseNotes.orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CncColors.CardSurface,
        title = {
            Text("Публикация обновления", color = CncColors.TextPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = codeText,
                    onValueChange = { codeText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("versionCode (число)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("versionName (например, 1.1)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    label = { Text("Прямая ссылка на APK (GitHub Releases)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Что нового") },
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            val parsedCode = codeText.toIntOrNull() ?: 0
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = CncColors.MintAccent),
                enabled = parsedCode > 0 && urlText.isNotBlank(),
                onClick = {
                    onSave(
                        AppUpdateInfo(
                            latestVersionCode = parsedCode,
                            latestVersionName = nameText.trim().ifEmpty { parsedCode.toString() },
                            apkUrl = urlText.trim(),
                            releaseNotes = notesText.trim()
                        )
                    )
                }
            ) {
                Text("Опубликовать", color = CncColors.TopBarBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = CncColors.TextSecondary)
            }
        }
    )
}