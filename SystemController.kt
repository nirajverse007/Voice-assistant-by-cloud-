package com.sara.voiceassistant.system

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import androidx.core.content.getSystemService

/**
 * Controls system-level features: WiFi, Bluetooth, flashlight, volume, brightness, etc.
 */
class SystemController(private val context: Context) {

    companion object {
        private const val TAG = "SystemController"
    }

    private val audioManager: AudioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    private val cameraManager: CameraManager by lazy {
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    }

    private var isTorchOn = false

    // ─── WiFi ───────────────────────────────────────────────────────────────

    /**
     * Enable or disable WiFi.
     * Note: On Android 10+, this opens Settings since apps can't change WiFi directly.
     */
    fun setWifiEnabled(enabled: Boolean): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ - cannot directly control WiFi, open panel
            val panelIntent = Intent(Settings.Panel.ACTION_WIFI).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(panelIntent)
            if (enabled) "Opening WiFi settings to turn on WiFi" 
            else "Opening WiFi settings to turn off WiFi"
        } else {
            @Suppress("DEPRECATION")
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            wifiManager.isWifiEnabled = enabled
            if (enabled) "WiFi turned on" else "WiFi turned off"
        }
    }

    /**
     * Get current WiFi state.
     */
    fun isWifiEnabled(): Boolean {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return wifiManager.isWifiEnabled
    }

    // ─── Bluetooth ──────────────────────────────────────────────────────────

    /**
     * Enable or disable Bluetooth.
     */
    fun setBluetoothEnabled(enabled: Boolean): String {
        return try {
            val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
            val adapter = bluetoothManager?.adapter

            if (adapter == null) {
                return "Bluetooth is not available on this device"
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Android 13+ requires user confirmation via Settings
                val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Opening Bluetooth settings"
            } else {
                @Suppress("DEPRECATION")
                if (enabled) {
                    adapter.enable()
                    "Bluetooth turned on"
                } else {
                    adapter.disable()
                    "Bluetooth turned off"
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "No Bluetooth permission: ${e.message}")
            "I don't have permission to control Bluetooth"
        }
    }

    /**
     * Check if Bluetooth is enabled.
     */
    fun isBluetoothEnabled(): Boolean {
        val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
        return bluetoothManager?.adapter?.isEnabled == true
    }

    // ─── Flashlight ─────────────────────────────────────────────────────────

    /**
     * Toggle the flashlight on or off.
     */
    fun setTorchEnabled(enabled: Boolean): String {
        return try {
            val cameraId = cameraManager.cameraIdList.firstOrNull() ?: return "No camera found"
            cameraManager.setTorchMode(cameraId, enabled)
            isTorchOn = enabled
            if (enabled) "Flashlight turned on" else "Flashlight turned off"
        } catch (e: Exception) {
            Log.e(TAG, "Error controlling torch: ${e.message}")
            "Sorry, I couldn't control the flashlight"
        }
    }

    /**
     * Toggle torch state.
     */
    fun toggleTorch(): String {
        return setTorchEnabled(!isTorchOn)
    }

    // ─── Volume ─────────────────────────────────────────────────────────────

    /**
     * Adjust media volume up or down.
     * @param direction 1 for up, -1 for down
     */
    fun adjustVolume(direction: Int): String {
        val flag = if (direction > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            flag,
            AudioManager.FLAG_SHOW_UI
        )
        val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val percent = (currentVolume * 100) / maxVolume
        return if (direction > 0) "Volume increased to $percent percent" else "Volume decreased to $percent percent"
    }

    /**
     * Mute or unmute the device.
     */
    fun setMute(mute: Boolean): String {
        if (mute) {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_MUTE,
                AudioManager.FLAG_SHOW_UI
            )
            return "Device muted"
        } else {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_UNMUTE,
                AudioManager.FLAG_SHOW_UI
            )
            return "Device unmuted"
        }
    }

    /**
     * Set volume to a specific percentage (0-100).
     */
    fun setVolumePercent(percent: Int): String {
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val targetVolume = (maxVolume * percent.coerceIn(0, 100)) / 100
        audioManager.setStreamVolume(
            AudioManager.STREAM_MUSIC,
            targetVolume,
            AudioManager.FLAG_SHOW_UI
        )
        return "Volume set to $percent percent"
    }

    /**
     * Get current volume as percentage.
     */
    fun getVolumePercent(): Int {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return if (max > 0) (current * 100) / max else 0
    }

    // ─── Brightness ─────────────────────────────────────────────────────────

    /**
     * Set screen brightness (requires WRITE_SETTINGS permission).
     * @param percent 0-100
     */
    fun setBrightness(percent: Int): String {
        return if (Settings.System.canWrite(context)) {
            val value = (percent.coerceIn(0, 100) * 255) / 100
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value
            )
            // Switch to manual mode
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            "Brightness set to $percent percent"
        } else {
            // Open settings to grant permission
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Please grant permission to change brightness"
        }
    }

    /**
     * Increase brightness.
     */
    fun increaseBrightness(): String {
        val current = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            128
        )
        val newValue = (current + 51).coerceAtMost(255)
        return setBrightness((newValue * 100) / 255)
    }

    /**
     * Decrease brightness.
     */
    fun decreaseBrightness(): String {
        val current = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            128
        )
        val newValue = (current - 51).coerceAtLeast(0)
        return setBrightness((newValue * 100) / 255)
    }

    // ─── Do Not Disturb ─────────────────────────────────────────────────────

    /**
     * Enable Do Not Disturb mode.
     * Requires notification policy access.
     */
    fun setDoNotDisturb(enabled: Boolean): String {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        return if (notificationManager.isNotificationPolicyAccessGranted) {
            if (enabled) {
                notificationManager.setInterruptionFilter(
                    android.app.NotificationManager.INTERRUPTION_FILTER_NONE
                )
                "Do Not Disturb mode enabled"
            } else {
                notificationManager.setInterruptionFilter(
                    android.app.NotificationManager.INTERRUPTION_FILTER_ALL
                )
                "Do Not Disturb mode disabled"
            }
        } else {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Please grant Do Not Disturb access"
        }
    }

    // ─── Airplane Mode ───────────────────────────────────────────────────────

    /**
     * Toggle airplane mode.
     * Note: On Android 4.2+, apps cannot toggle airplane mode directly.
     */
    fun toggleAirplaneMode(): String {
        val intent = Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "Opening airplane mode settings"
    }

    // ─── Battery ─────────────────────────────────────────────────────────────

    /**
     * Get current battery percentage.
     */
    fun getBatteryPercent(): Int {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    /**
     * Check if device is currently charging.
     */
    fun isCharging(): Boolean {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return batteryManager.isCharging
    }
}
