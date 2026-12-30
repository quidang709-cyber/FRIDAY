package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import com.example.model.PendingDeviceAction
import java.util.Calendar
import java.util.UUID

sealed class ParsedVoiceCommand {
    data class VoiceSpeedChange(val newSpeed: Float?, val resetToNormal: Boolean, val description: String) : ParsedVoiceCommand()
    data class DeviceAction(val pending: PendingDeviceAction) : ParsedVoiceCommand()
    data class ResearchUrl(val url: String) : ParsedVoiceCommand()
    data class CodingRequest(val prompt: String) : ParsedVoiceCommand()
    data object StopSpeaking : ParsedVoiceCommand()
    data object None : ParsedVoiceCommand()
}

class DeviceControlEngine(private val context: Context) {

    fun parseCommand(rawInput: String, currentSpeed: Float): ParsedVoiceCommand {
        val lower = rawInput.trim().lowercase()

        // 1. Stop speaking command
        if (lower in listOf("stop", "stop speaking", "be quiet", "quiet", "chup", "ruko", "रुको", "चुप हो जाओ")) {
            return ParsedVoiceCommand.StopSpeaking
        }

        // 2. Intelligent voice speed commands (English + Hindi)
        if (lower.contains("speak faster") || lower.contains("talk faster") ||
            lower.contains("faster voice") || lower.contains("speed up") ||
            lower.contains("तेज बोलो") || lower.contains("तेज़ बोलो") || lower.contains("तेज बोलिए")
        ) {
            val next = (currentSpeed + 0.2f).coerceIn(0.6f, 2.0f)
            return ParsedVoiceCommand.VoiceSpeedChange(
                newSpeed = next,
                resetToNormal = false,
                description = "Voice speed increased to ${"%.1f".format(next)}x."
            )
        }
        if (lower.contains("speak slower") || lower.contains("talk slower") ||
            lower.contains("slower voice") || lower.contains("slow down") ||
            lower.contains("धीरे बोलो") || lower.contains("धीरे बोलिए") || lower.contains("आहिस्ता बोलो")
        ) {
            val next = (currentSpeed - 0.2f).coerceIn(0.6f, 2.0f)
            return ParsedVoiceCommand.VoiceSpeedChange(
                newSpeed = next,
                resetToNormal = false,
                description = "Voice speed lowered to ${"%.1f".format(next)}x."
            )
        }
        if (lower.contains("speak normally") || lower.contains("normal speed") ||
            lower.contains("normal voice") || lower.contains("reset speed") ||
            lower.contains("सामान्य बोलो") || lower.contains("नॉर्मल स्पीड")
        ) {
            return ParsedVoiceCommand.VoiceSpeedChange(
                newSpeed = 1.0f,
                resetToNormal = true,
                description = "Voice speed reset to natural 1.0x."
            )
        }

        // 3. Explicit URL check for Web Research
        val urlMatch = Regex("https?://[^\\s]+").find(rawInput)
        if (urlMatch != null && (lower.contains("summarize") || lower.contains("research") || lower.contains("read"))) {
            return ParsedVoiceCommand.ResearchUrl(urlMatch.value)
        }

        // 4. Autonomous Coding Agent routing
        if (lower.startsWith("friday, create a") || lower.startsWith("create a new android") ||
            lower.startsWith("build a website") || lower.startsWith("write python code") ||
            lower.startsWith("create a complete software")
        ) {
            return ParsedVoiceCommand.CodingRequest(rawInput)
        }

        // 5. Device Control Operations (confirmation-gated)
        if (lower.contains("open youtube") || lower.contains("launch youtube") || lower.contains("यूट्यूब खोलो")) {
            return ParsedVoiceCommand.DeviceAction(
                confirmOpenApp("Open YouTube", "com.google.android.youtube", "https://www.youtube.com")
            )
        }
        if (lower.contains("open chrome") || lower.contains("open browser") || lower.contains("open the browser") || lower.contains("ब्राउज़र खोलो")) {
            return ParsedVoiceCommand.DeviceAction(
                confirmOpenUrl("Open Browser", "https://www.google.com")
            )
        }
        if (lower.contains("open maps") || lower.contains("launch maps") || lower.contains("मैप्स खोलो")) {
            return ParsedVoiceCommand.DeviceAction(
                confirmOpenApp("Open Google Maps", "com.google.android.apps.maps", "https://maps.google.com")
            )
        }
        if (lower.contains("open whatsapp") || lower.contains("व्हाट्सएप खोलो")) {
            return ParsedVoiceCommand.DeviceAction(
                confirmOpenApp("Open WhatsApp", "com.whatsapp", null)
            )
        }
        if (lower.contains("open gmail") || lower.contains("open email")) {
            return ParsedVoiceCommand.DeviceAction(
                confirmOpenApp("Open Gmail", "com.google.android.gm", "https://mail.google.com")
            )
        }
        if (lower.contains("open camera") || lower.contains("launch camera") || lower.contains("launch the camera") || lower.contains("कैमरा खोलो")) {
            return ParsedVoiceCommand.DeviceAction(
                PendingDeviceAction(
                    id = UUID.randomUUID().toString(),
                    title = "Launch Camera",
                    description = "Opens your device camera app using an authorized Android Intent.",
                    execute = { launchIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Camera launched.") }
                )
            )
        }
        if (lower.contains("open wifi") || lower.contains("wi-fi settings") || lower.contains("वाईफाई सेटिंग")) {
            return ParsedVoiceCommand.DeviceAction(
                confirmSettings("Open Wi-Fi Settings", Settings.ACTION_WIFI_SETTINGS)
            )
        }
        if (lower.contains("open bluetooth") || lower.contains("bluetooth settings")) {
            return ParsedVoiceCommand.DeviceAction(
                confirmSettings("Open Bluetooth Settings", Settings.ACTION_BLUETOOTH_SETTINGS)
            )
        }
        if (lower.contains("open my settings") || lower.contains("open settings") || lower.contains("सेटिंग्स खोलो")) {
            return ParsedVoiceCommand.DeviceAction(
                confirmSettings("Open Android Settings", Settings.ACTION_SETTINGS)
            )
        }
        if (lower.contains("create a reminder") || lower.contains("set a reminder") || lower.contains("रिमाइंडर")) {
            val cleanTitle = rawInput
                .replace(Regex("(?i)(friday,?\\s*)?(create|set)\\s+(a\\s+)?reminder\\s*(to|for)?\\s*"), "")
                .trim()
                .ifEmpty { "FRIDAY Reminder" }
            return ParsedVoiceCommand.DeviceAction(createReminderAction(cleanTitle))
        }
        if (lower.contains("set an alarm") || lower.contains("create an alarm") || lower.contains("अलार्म")) {
            return ParsedVoiceCommand.DeviceAction(createAlarmAction(hour = 8, minute = 0, label = "FRIDAY Alarm"))
        }
        if (lower.contains("send a message") || lower.contains("prepare a message") || lower.contains("compose message") || lower.contains("मैसेज भेजो")) {
            val body = rawInput
                .replace(Regex("(?i)(friday,?\\s*)?(send|prepare|compose)\\s+(a\\s+)?message\\s*(saying|that)?\\s*"), "")
                .trim()
            return ParsedVoiceCommand.DeviceAction(prepareSmsAction("", body))
        }

        // Open website: "open example.com"
        val siteMatch = Regex("(?i)open\\s+([a-z0-9\\-]+\\.[a-z]{2,}(/[^\\s]*)?)").find(rawInput)
        if (siteMatch != null) {
            val url = "https://${siteMatch.groupValues[1]}"
            return ParsedVoiceCommand.DeviceAction(confirmOpenUrl("Open Website", url))
        }

        return ParsedVoiceCommand.None
    }

    fun confirmOpenApp(title: String, packageName: String, fallbackUrl: String?): PendingDeviceAction {
        return PendingDeviceAction(
            id = UUID.randomUUID().toString(),
            title = title,
            description = "Launches $packageName via Android Intent." +
                if (fallbackUrl != null) " Falls back to browser if the app isn't installed." else "",
            execute = {
                val launch = context.packageManager.getLaunchIntentForPackage(packageName)
                if (launch != null) {
                    launchIntent(launch, "$title opened.")
                } else if (fallbackUrl != null) {
                    launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)), "App not installed; opened in browser.")
                } else {
                    Result.failure(IllegalStateException("$packageName is not installed on this device."))
                }
            }
        )
    }

    fun confirmSettings(title: String, action: String): PendingDeviceAction {
        return PendingDeviceAction(
            id = UUID.randomUUID().toString(),
            title = title,
            description = "Opens the system settings screen ($action).",
            execute = { launchIntent(Intent(action), "$title opened.") }
        )
    }

    fun confirmOpenUrl(title: String, url: String): PendingDeviceAction {
        val safeUrl = if (url.startsWith("https://") || url.startsWith("http://")) url else "https://$url"
        return PendingDeviceAction(
            id = UUID.randomUUID().toString(),
            title = title,
            description = "Opens $safeUrl in your default browser.",
            execute = { launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)), "Opened $safeUrl.") }
        )
    }

    fun createReminderAction(title: String): PendingDeviceAction {
        return PendingDeviceAction(
            id = UUID.randomUUID().toString(),
            title = "Create Reminder",
            description = "Opens Calendar to save reminder: \"$title\".",
            execute = {
                val cal = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
                val intent = Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    putExtra(CalendarContract.Events.TITLE, title)
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, cal.timeInMillis)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, cal.timeInMillis + 30 * 60 * 1000L)
                }
                launchIntent(intent, "Calendar reminder prepared.")
            }
        )
    }

    fun createAlarmAction(hour: Int, minute: Int, label: String): PendingDeviceAction {
        return PendingDeviceAction(
            id = UUID.randomUUID().toString(),
            title = "Set Alarm",
            description = "Creates a device alarm at %02d:%02d ($label).".format(hour, minute),
            execute = {
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, minute)
                    putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                }
                launchIntent(intent, "Alarm screen opened for %02d:%02d.".format(hour, minute))
            }
        )
    }

    fun prepareSmsAction(phone: String, message: String): PendingDeviceAction {
        return PendingDeviceAction(
            id = UUID.randomUUID().toString(),
            title = "Prepare Message",
            description = "Opens SMS composer without sending automatically. You review and send.",
            execute = {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("smsto:${phone.trim()}")
                    putExtra("sms_body", message)
                }
                launchIntent(intent, "Message draft opened in SMS app.")
            }
        )
    }

    fun isPackageInstalled(pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
        true
    } catch (_: Exception) {
        false
    }

    private fun launchIntent(intent: Intent, successMessage: String): Result<String> {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Result.success(successMessage)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("No compatible app found to handle this action: ${e.localizedMessage}"))
        }
    }
}
