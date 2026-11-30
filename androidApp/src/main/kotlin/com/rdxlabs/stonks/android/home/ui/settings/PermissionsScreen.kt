package com.rdxlabs.stonks.android.home.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rdxlabs.stonks.android.design.components.SheetListItem

private class PermissionRow(
    val label: String,
    val description: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val permissions: List<String>,
)

/**
 * Runtime permissions the app may need, with live grant state. Media access
 * uses the photo picker where possible; these are the features that require
 * a system grant.
 */
@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }

    val mediaPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    val rows = remember(mediaPermissions) {
        listOf(
            PermissionRow(
                label = "Notifications",
                description = "Message and mention alerts",
                icon = Icons.Default.Notifications,
                permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    listOf(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    emptyList()
                },
            ),
            PermissionRow(
                label = "Microphone",
                description = "Voice messages and calls",
                icon = Icons.Default.Mic,
                permissions = listOf(Manifest.permission.RECORD_AUDIO),
            ),
            PermissionRow(
                label = "Camera",
                description = "Video calls and capturing photos",
                icon = Icons.Default.CameraAlt,
                permissions = listOf(Manifest.permission.CAMERA),
            ),
            PermissionRow(
                label = "Photos & videos",
                description = "Attaching media from your library",
                icon = Icons.Default.PhotoLibrary,
                permissions = mediaPermissions,
            ),
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshTick++
    }

    SettingsScaffold(title = "App permissions", onBack = onBack) {
        SettingsSectionLabel("Permissions")
        rows.forEach { row ->
            // Recomputed on every recomposition (refreshTick) — never cached.
            @Suppress("UNUSED_EXPRESSION") refreshTick
            val granted = if (row.permissions.isEmpty()) {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            } else {
                row.permissions.all {
                    ContextCompat.checkSelfPermission(context, it) ==
                        PackageManager.PERMISSION_GRANTED
                }
            }
            SheetListItem(
                title = row.label,
                subtitle = row.description,
                onClick = {
                    if (granted || row.permissions.isEmpty()) {
                        openAppSettings(context)
                    } else {
                        launcher.launch(row.permissions.toTypedArray())
                    }
                },
                leading = {
                    Icon(
                        row.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailing = {
                    Text(
                        text = if (granted) "Granted" else "Not granted",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (granted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                },
            )
        }

        Text(
            text = "Tap a permission to request it. If Android no longer offers the " +
                "prompt, you are taken to the app settings instead. " +
                "Stonks only asks for what the feature you use needs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
