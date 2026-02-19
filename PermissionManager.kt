package com.sara.voiceassistant.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/**
 * Manages runtime permission requests for Sara.
 */
class PermissionManager(private val activity: AppCompatActivity) {

    companion object {
        val REQUIRED_PERMISSIONS = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_SMS,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.BLUETOOTH)
                add(Manifest.permission.BLUETOOTH_ADMIN)
            }
        }.toTypedArray()
    }

    private var onPermissionsResult: ((Boolean) -> Unit)? = null

    private val permissionLauncher: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val allGranted = results.values.all { it }
            onPermissionsResult?.invoke(allGranted)
        }

    /**
     * Check if all required permissions are granted.
     */
    fun hasAllPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(activity, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Request all required permissions.
     */
    fun requestPermissions(onResult: (Boolean) -> Unit) {
        onPermissionsResult = onResult

        val missing = REQUIRED_PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(activity, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            onResult(true)
            return
        }

        // Show rationale for any permissions that need explanation
        val needsRationale = missing.any { activity.shouldShowRequestPermissionRationale(it) }
        if (needsRationale) {
            AlertDialog.Builder(activity)
                .setTitle("Permissions Required")
                .setMessage("Sara needs microphone, contacts, and other permissions to work as your voice assistant.")
                .setPositiveButton("Grant") { _, _ -> permissionLauncher.launch(missing.toTypedArray()) }
                .setNegativeButton("Cancel") { _, _ -> onResult(false) }
                .show()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    /**
     * Check if a specific permission is granted.
     */
    fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Open app settings so user can manually grant denied permissions.
     */
    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", activity.packageName, null)
        }
        activity.startActivity(intent)
    }

    /**
     * Request battery optimization whitelist (so service isn't killed).
     */
    fun requestBatteryOptimizationWhitelist() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = activity.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            if (!pm.isIgnoringBatteryOptimizations(activity.packageName)) {
                AlertDialog.Builder(activity)
                    .setTitle("Battery Optimization")
                    .setMessage("To keep Sara running in the background, please disable battery optimization for this app.")
                    .setPositiveButton("Disable") { _, _ ->
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${activity.packageName}")
                        }
                        activity.startActivity(intent)
                    }
                    .setNegativeButton("Skip") { _, _ -> }
                    .show()
            }
        }
    }
}
