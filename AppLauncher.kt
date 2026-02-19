package com.sara.voiceassistant.commands

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Log

/**
 * Handles launching installed apps by their spoken name.
 * Uses fuzzy matching to find the right app even with imperfect recognition.
 */
class AppLauncher(private val context: Context) {

    companion object {
        private const val TAG = "AppLauncher"

        // Common app name aliases for better recognition
        private val APP_ALIASES = mapOf(
            "youtube" to listOf("you tube", "utube", "yt"),
            "whatsapp" to listOf("whats app", "what's app", "watsapp", "whatsap"),
            "instagram" to listOf("insta", "instagram", "instgram"),
            "facebook" to listOf("fb", "face book"),
            "chrome" to listOf("google chrome", "browser", "chromium"),
            "gmail" to listOf("google mail", "gee mail"),
            "maps" to listOf("google maps", "navigation", "gps"),
            "spotify" to listOf("music", "spotify music"),
            "netflix" to listOf("net flix"),
            "amazon" to listOf("amazon shopping", "amazon app"),
            "flipkart" to listOf("flip kart"),
            "paytm" to listOf("pay tm", "paytm wallet"),
            "phonepe" to listOf("phone pay", "phonepay"),
            "gpay" to listOf("google pay", "googlepay"),
            "uber" to listOf("ola", "cab"),
            "swiggy" to listOf("food delivery"),
            "zomato" to listOf("food app"),
            "calculator" to listOf("calc"),
            "camera" to listOf("cam"),
            "gallery" to listOf("photos", "photo gallery"),
            "clock" to listOf("alarm"),
            "contacts" to listOf("contact list", "phonebook"),
            "dialer" to listOf("phone", "call"),
            "messages" to listOf("sms", "text messages"),
            "settings" to listOf("setting", "configuration"),
            "play store" to listOf("playstore", "google play", "app store"),
            "zoom" to listOf("zoom meeting"),
            "teams" to listOf("microsoft teams"),
            "telegram" to listOf("tele gram"),
            "twitter" to listOf("x", "twitter x"),
            "linkedin" to listOf("linked in"),
            "snapchat" to listOf("snap chat", "snap"),
            "tiktok" to listOf("tik tok", "tick tock")
        )
    }

    // Cache of installed apps (populated on first use)
    private var installedApps: Map<String, String>? = null

    /**
     * Launch an app by its spoken name.
     * @param appName Name of the app as spoken by the user
     * @return CommandResult indicating success or failure
     */
    fun launchApp(appName: String): CommandResult {
        val normalizedName = appName.lowercase().trim()
        Log.d(TAG, "Attempting to launch app: $normalizedName")

        // Get package name using best match
        val packageName = findBestMatch(normalizedName)
            ?: return CommandResult(
                success = false,
                response = "I couldn't find $appName on your device. Make sure it's installed.",
                action = CommandAction.SPEAK_ONLY
            )

        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return CommandResult(
                    success = false,
                    response = "I found $appName but couldn't open it. The app may not have a launch screen.",
                    action = CommandAction.SPEAK_ONLY
                )

            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)

            val displayName = getAppDisplayName(packageName)
            CommandResult(
                success = true,
                response = "Opening $displayName",
                action = CommandAction.OPEN_APP,
                data = packageName
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error launching $packageName: ${e.message}")
            CommandResult(
                success = false,
                response = "Sorry, I had trouble opening $appName. Please try again.",
                action = CommandAction.SPEAK_ONLY
            )
        }
    }

    /**
     * Get all installed apps as a name → package map.
     */
    private fun getInstalledApps(): Map<String, String> {
        if (installedApps != null) return installedApps!!

        val pm = context.packageManager
        val apps = mutableMapOf<String, String>()

        try {
            val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            for (pkg in packages) {
                // Only include apps that can be launched (have a launcher icon)
                if (pm.getLaunchIntentForPackage(pkg.packageName) != null) {
                    val label = pm.getApplicationLabel(pkg).toString().lowercase()
                    apps[label] = pkg.packageName
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting installed apps: ${e.message}")
        }

        installedApps = apps
        Log.d(TAG, "Found ${apps.size} launchable apps")
        return apps
    }

    /**
     * Invalidate the app cache (call after apps are installed/uninstalled).
     */
    fun invalidateCache() {
        installedApps = null
    }

    /**
     * Find the best matching package name for the given app name.
     * Uses exact match, alias match, and fuzzy matching in that priority order.
     */
    private fun findBestMatch(appName: String): String? {
        val apps = getInstalledApps()

        // 1. Direct exact match
        apps[appName]?.let { return it }

        // 2. Check aliases
        for ((canonical, aliases) in APP_ALIASES) {
            if (appName == canonical || aliases.any { it == appName }) {
                // Try to find this canonical name in installed apps
                apps.entries.firstOrNull { it.key.contains(canonical) }?.value?.let { return it }
            }
        }

        // 3. Partial match - app name contains the spoken name
        apps.entries.firstOrNull { it.key.contains(appName) }?.value?.let { return it }

        // 4. Spoken name contains the app name
        apps.entries.firstOrNull { appName.contains(it.key) }?.value?.let { return it }

        // 5. Fuzzy match - find closest app name
        return fuzzyMatch(appName, apps)
    }

    /**
     * Simple fuzzy matching using character overlap ratio.
     */
    private fun fuzzyMatch(query: String, apps: Map<String, String>): String? {
        var bestScore = 0.6  // Minimum threshold (60% similarity required)
        var bestPackage: String? = null

        for ((name, pkg) in apps) {
            val score = similarity(query, name)
            if (score > bestScore) {
                bestScore = score
                bestPackage = pkg
            }
        }

        Log.d(TAG, "Fuzzy match for '$query': package=$bestPackage, score=$bestScore")
        return bestPackage
    }

    /**
     * Calculate similarity between two strings (0.0 to 1.0).
     * Uses Jaccard similarity on character bigrams.
     */
    private fun similarity(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0

        val bigrams1 = s1.zipWithNext().toSet()
        val bigrams2 = s2.zipWithNext().toSet()

        val intersection = bigrams1.intersect(bigrams2).size
        val union = bigrams1.union(bigrams2).size

        return if (union == 0) 0.0 else intersection.toDouble() / union.toDouble()
    }

    /**
     * Get the display name of an installed app by package name.
     */
    private fun getAppDisplayName(packageName: String): String {
        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            packageName
        }
    }
}
