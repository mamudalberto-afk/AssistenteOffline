package com.assistente.offline

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import java.util.*

class AssistenteVozService : Service(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var sugestao1 = ""
    private var sugestao2 = ""
    private var contactoAtual = ""

    override fun onCreate() {
        super.onCreate()
        criarCanalNotificacao()
        val notif = NotificationCompat.Builder(this, "VIVA_VOZ_CHANNEL")
            .setContentTitle("Assistente Offline Ativo")
            .setContentText("Pronto para ler e responder em viva-voz")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        startForeground(101, notif)

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AssistenteOffline::VozLock")
        tts = TextToSpeech(this, this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val acao = intent?.action
        if (acao == "NOVA_MENSAGEM") {
            contactoAtual = intent.getStringExtra("contacto") ?: "Contacto"
            val texto = intent.getStringExtra("texto") ?: ""
            sugestao1 = intent.getStringExtra("sug1") ?: "Certo"
            sugestao2 = intent.getStringExtra("sug2") ?: "Ocupado agora"

            wakeLock?.acquire(30_000L)
            val fala = "Nova mensagem de $contactoAtual: $texto. Sugestão 1: $sugestao1. Sugestão 2: $sugestao2. Qual deseja enviar?"
            falarEDepoisOuvir(fala)
        }
        return START_STICKY
    }

    private fun falarEDepoisOuvir(texto: String) {
        val params = Bundle()
        params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "PERGUNTA_ID")
        tts?.speak(texto, TextToSpeech.QUEUE_FLUSH, params, "PERGUNTA_ID")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("pt", "PT")
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onError(utteranceId: String?) { liberarWakeLock() }
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == "PERGUNTA_ID") {
                        Handler(Looper.getMainLooper()).post { iniciarEscutaOffline() }
                    } else {
                        liberarWakeLock()
                    }
                }
            })
        }
    }

    private fun iniciarEscutaOffline() {
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-PT")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val falado = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.lowercase() ?: ""
                processarRespostaVocal(falado)
            }
            override fun onError(error: Int) { liberarWakeLock() }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speechRecognizer?.startListening(intent)
    }

    private fun processarRespostaVocal(comando: String) {
        val respostaFinal = when {
            comando.contains("não") || comando.contains("cancelar") || comando.contains("depois") -> null
            comando.contains("1") || comando.contains("primeira") || comando.contains("sim") -> sugestao1
            comando.contains("2") || comando.contains("segunda") -> sugestao2
            comando.isNotBlank() -> comando.replaceFirstChar { it.uppercase() }
            else -> null
        }

        if (respostaFinal != null) {
            WhatsAppListenerService.enviarRespostaPendente(this, contactoAtual, respostaFinal)
            tts?.speak("Enviado.", TextToSpeech.QUEUE_FLUSH, null, "FIM_ID")
        } else {
            tts?.speak("Cancelado.", TextToSpeech.QUEUE_FLUSH, null, "FIM_ID")
        }
    }

    private fun liberarWakeLock() {
        if (wakeLock?.isHeld == true) wakeLock?.release()
    }

    private fun criarCanalNotificacao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("VIVA_VOZ_CHANNEL", "Assistente Viva-Voz", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        speechRecognizer?.destroy()
        liberarWakeLock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
