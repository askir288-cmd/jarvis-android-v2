package com.askir.jarvis

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tvStatus: TextView
    private lateinit var appLauncher: AppLauncher
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var torchEnabled = false

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceInput()
        else setStatus("Нет разрешения на микрофон.")
    }

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val command = matches?.firstOrNull()?.lowercase(Locale("ru")) ?: ""
            handleCommand(command)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            runOnUiThread {
                if (::tvStatus.isInitialized) {
                    tvStatus.text = "Сбой перехвачен: ${throwable.localizedMessage ?: "ошибка"}"
                }
            }
        }

        setContentView(R.layout.activity_main)
        tvStatus = findViewById(R.id.tvStatus)
        appLauncher = AppLauncher(this)
        tts = TextToSpeech(this, this)

        findViewById<Button>(R.id.btnListen).setOnClickListener { ensureMicAndListen() }
        findViewById<Button>(R.id.btnYouTube).setOnClickListener { handleCommand("открой ютуб") }
        findViewById<Button>(R.id.btnTorch).setOnClickListener { toggleTorch() }
        findViewById<Button>(R.id.btnGuests).setOnClickListener {
            activateProtocol("гости", 0.6f, "https://music.youtube.com")
        }
        findViewById<Button>(R.id.btnGame).setOnClickListener {
            activateProtocol("игровой режим", 0.85f, null)
        }
        findViewById<Button>(R.id.btnDev).setOnClickListener {
            activateProtocol("разработчик", 0.3f, "https://github.com")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale("ru", "RU"))
            ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            if (ttsReady) {
                speak("Джарвис на связи.")
            }
        }
    }

    private fun ensureMicAndListen() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) startVoiceInput()
        else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажите команду")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            setStatus("Распознавание речи недоступно на устройстве.")
        }
    }

    private fun handleCommand(raw: String) {
        val command = raw.trim().lowercase(Locale("ru"))
        if (command.isBlank()) return

        when {
            command.startsWith("открой ") || command.startsWith("запусти ") -> {
                val target = command
                    .removePrefix("открой ")
                    .removePrefix("запусти ")
                    .trim()

                if (target == "ютуб" || target == "youtube") {
                    openUrl("Открываю YouTube", "https://www.youtube.com")
                } else {
                    val res = appLauncher.launchByQuery(command)
                    if (res.success) {
                        sayAndShow(res.message)
                    } else if ("ютуб" in target || "youtube" in target) {
                        val query = target.replace("ютуб", "").replace("youtube", "").trim()
                        val url = if (query.isNotEmpty()) {
                            "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
                        } else {
                            "https://www.youtube.com"
                        }
                        openUrl("Открываю YouTube", url)
                    } else {
                        sayAndShow(res.message)
                    }
                }
            }
            "ютуб" in command || "youtube" in command -> {
                val query = command
                    .removePrefix("открой")
                    .removePrefix("включи")
                    .replace("ютуб", "")
                    .replace("youtube", "")
                    .trim()
                val url = if (query.isNotEmpty()) {
                    "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
                } else {
                    "https://www.youtube.com"
                }
                openUrl("Открываю YouTube", url)
            }
            "найди" in command || "загугли" in command || "поиск" in command -> {
                val query = command.substringAfter("найди").substringAfter("загугли").trim()
                val url = "https://www.google.com/search?q=${Uri.encode(query.ifEmpty { command })}"
                openUrl("Ищу в Google", url)
            }
            "телеграм" in command || "telegram" in command -> openUrl("Открываю Telegram", "https://t.me")
            "гитхаб" in command || "github" in command -> openUrl("Открываю GitHub", "https://github.com")
            "настройк" in command -> {
                sayAndShow("Открываю настройки.")
                safeStartActivity(Intent(Settings.ACTION_SETTINGS))
            }
            "фонарик" in command -> toggleTorch()
            "время" in command || "который час" in command -> {
                val time = SimpleDateFormat("HH:mm", Locale("ru")).format(Date())
                sayAndShow("Текущее время: $time.")
            }
            "громкость" in command -> {
                val number = Regex("\\d+").find(command)?.value?.toIntOrNull()
                if (number != null) {
                    setVolume((number.coerceIn(0, 100)) / 100f)
                    sayAndShow("Громкость установлена на $number процентов.")
                } else if ("макс" in command || "погромче" in command) {
                    setVolume(1f)
                    sayAndShow("Максимальная громкость.")
                } else if ("тише" in command || "без звука" in command) {
                    setVolume(0.1f)
                    sayAndShow("Громкость снижена.")
                }
            }
            "гост" in command -> activateProtocol("гости", 0.6f, "https://music.youtube.com")
            "игр" in command -> activateProtocol("игровой режим", 0.85f, null)
            "разраб" in command -> activateProtocol("разработчик", 0.3f, "https://github.com")
            else -> sayAndShow("Команда не распознана: $command")
        }
    }

    private fun toggleTorch() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull() ?: return
            torchEnabled = !torchEnabled
            cm.setTorchMode(cameraId, torchEnabled)
            sayAndShow(if (torchEnabled) "Фонарик включён." else "Фонарик выключен.")
        } catch (_: Exception) {
            sayAndShow("Не удалось переключить фонарик.")
        }
    }

    private fun activateProtocol(name: String, volumeRatio: Float, url: String?) {
        setVolume(volumeRatio)
        sayAndShow("Активирован протокол $name.")
        if (url != null) openUrl("Открываю ссылку", url)
    }

    private fun openUrl(message: String, url: String) {
        sayAndShow(message)
        safeStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun safeStartActivity(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: Exception) {
            setStatus("Не удалось открыть приложение или ссылку.")
        }
    }

    private fun setVolume(ratio: Float) {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (max * ratio).toInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }

    private fun sayAndShow(text: String) {
        setStatus(text)
        speak(text)
    }

    private fun speak(text: String) {
        if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_utt")
        }
    }

    private fun setStatus(text: String) {
        tvStatus.text = text
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
