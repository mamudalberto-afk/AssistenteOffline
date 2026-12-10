package com.assistente.offline

import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class WhatsAppListenerService : NotificationListenerService() {

    companion object {
        private val acoesPendentes = mutableMapOf<String, android.app.Notification.Action>()

        fun enviarRespostaPendente(context: Context, contacto: String, resposta: String) {
            val action = acoesPendentes[contacto] ?: return
            val remoteInputs = action.remoteInputs ?: return
            val intent = Intent()
            val bundle = Bundle()
            for (input in remoteInputs) {
                bundle.putCharSequence(input.resultKey, resposta)
            }
            RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
            try {
                action.actionIntent.send(context, 0, intent)
                HistoricoDB(context).salvarMensagem(contacto, resposta, "ENVIADA")
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != "com.whatsapp") return
        val extras = sbn.notification.extras
        val contacto = extras.getString("android.title") ?: return
        val texto = extras.getCharSequence("android.text")?.toString() ?: return

        if (texto.contains("novas mensagens") || texto.contains("Chamada")) return

        val replyAction = sbn.notification.actions?.firstOrNull { it.remoteInputs != null } ?: return
        acoesPendentes[contacto] = replyAction

        val db = HistoricoDB(this)
        val sugestoes = db.gerarSugestoes(contacto, texto)
        db.salvarMensagem(contacto, texto, "RECEBIDA")

        val vozIntent = Intent(this, AssistenteVozService::class.java).apply {
            action = "NOVA_MENSAGEM"
            putExtra("contacto", contacto)
            putExtra("texto", texto)
            putExtra("sug1", sugestoes.getOrElse(0) { "Certo" })
            putExtra("sug2", sugestoes.getOrElse(1) { "Já respondo" })
        }
        startForegroundService(vozIntent)
    }
}
