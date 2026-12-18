package com.askir.jarvis

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tvStatus: TextView
    private var tts: TextToSpeech? = null
    private var ttsReady = false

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
                tvStatus.text = "Сбой перехвачен: ${throwable.localizedMessage ?: "ошибка"}"
            }
        }

        setContentView(R.layout.activity_main)
        tvStatus = findViewById(R.id.tvStatus)

        tts = TextToSpeech(this, this)

        findViewById<Button>(R.id.btnListen).setOnClickListener {
            ensureMicAndListen()
        }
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

    private fun handleCommand(command: String) {
        when {
            "гост" in command -> activateProtocol("гости", 0.6f, "https://music.youtube.com")
            "игр" in command -> activateProtocol("игровой режим", 0.85f, null)
            "разраб" in command || "гит" in command -> activateProtocol("разработчик", 0.3f, "https://github.com")
            command.isNotBlank() -> setStatus("Команда: $command")
        }
    }

    private fun activateProtocol(name: String, volumeRatio: Float, url: String?) {
        setVolume(volumeRatio)
        val msg = "Активирован протокол $name."
        setStatus(msg)
        speak(msg)
        if (url != null) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {
                // Игнорируем отсутствие браузера
            }
        }
    }

    private fun setVolume(ratio: Float) {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (max * ratio).toInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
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
