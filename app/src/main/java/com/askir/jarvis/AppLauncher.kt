package com.askir.jarvis

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import java.util.Locale

class AppLauncher(private val context: Context) {

    private data class AppEntry(
        val label: String,
        val normalizedLabel: String,
        val packageName: String
    )

    private val aliases = mapOf(
        "ютуб" to "youtube",
        "ютюб" to "youtube",
        "телеграм" to "telegram",
        "тг" to "telegram",
        "дискорд" to "discord",
        "дс" to "discord",
        "хром" to "chrome",
        "браузер" to "browser",
        "камера" to "camera",
        "галерея" to "gallery",
        "фото" to "photos",
        "настройки" to "settings",
        "майнкрафт" to "minecraft",
        "ватсап" to "whatsapp",
        "вотсап" to "whatsapp",
        "тикток" to "tiktok",
        "тик ток" to "tiktok",
        "спотифай" to "spotify",
        "музыка" to "music",
        "карты" to "maps",
        "гитхаб" to "github"
    )

    fun launchByQuery(rawQuery: String): LaunchResult {
        val cleaned = extractAppQuery(rawQuery)
        if (cleaned.isBlank()) {
            return LaunchResult(false, "Не понял, какое приложение открыть.")
        }

        val apps = loadInstalledApps()
        if (apps.isEmpty()) {
            return LaunchResult(false, "Список установленных приложений недоступен.")
        }

        val expandedTerms = expandTerms(cleaned)

        // 1. Точное совпадение
        val exact = apps.firstOrNull { app ->
            expandedTerms.any { term -> app.normalizedLabel == term }
        }

        // 2. Вхождение по названию
        val containsLabel = exact ?: apps.firstOrNull { app ->
            expandedTerms.any { term -> app.normalizedLabel.contains(term) }
        }

        // 3. Совпадение по packageName
        val containsPkg = containsLabel ?: apps.firstOrNull { app ->
            expandedTerms.any { term -> app.packageName.lowercase(Locale.ROOT).contains(term) }
        }

        val match = containsPkg
            ?: return LaunchResult(false, "Приложение «$cleaned» не найдено.")

        val launchIntent = context.packageManager.getLaunchIntentForPackage(match.packageName)
            ?: return LaunchResult(false, "Не удалось создать запуск для ${match.label}.")

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launchIntent)
            LaunchResult(true, "Запускаю ${match.label}.")
        } catch (_: Exception) {
            LaunchResult(false, "Ошибка при запуске ${match.label}.")
        }
    }

    private fun extractAppQuery(raw: String): String {
        return raw.lowercase(Locale("ru"))
            .replace(Regex("^(открой|запусти|включи|открыть|запустить)\\s+"), "")
            .replace(Regex("\\s+(приложение|программу)$"), "")
            .trim()
    }

    private fun expandTerms(query: String): List<String> {
        val result = linkedSetOf(normalize(query))
        aliases.forEach { (ru, en) ->
            if (query.contains(ru)) {
                result.add(normalize(en))
                result.add(normalize(query.replace(ru, en)))
            }
        }
        return result.filter { it.isNotBlank() }
    }

    private fun normalize(text: String): String {
        return text.lowercase(Locale("ru"))
            .replace('ё', 'е')
            .replace(Regex("[^a-zа-я0-9]"), "")
    }

    private fun loadInstalledApps(): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        return resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
            if (label.isEmpty()) return@mapNotNull null
            AppEntry(
                label = label,
                normalizedLabel = normalize(label),
                packageName = pkg
            )
        }.distinctBy { it.packageName }
    }

    data class LaunchResult(
        val success: Boolean,
        val message: String
    )
}
