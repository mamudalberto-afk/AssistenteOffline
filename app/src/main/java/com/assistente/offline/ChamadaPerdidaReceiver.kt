package com.assistente.offline

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import android.telephony.TelephonyManager

class ChamadaPerdidaReceiver : BroadcastReceiver() {

    companion object {
        private var tocou = false
        private var atendeu = false
        private var numeroChamada: String? = null
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val estado = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        val numero = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        if (!numero.isNullOrBlank()) numeroChamada = numero

        when (estado) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                tocou = true
                atendeu = false
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                atendeu = true
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                if (tocou && !atendeu && !numeroChamada.isNullOrBlank()) {
                    enviarSmsAutomatico(context, numeroChamada!!)
                }
                tocou = false
                atendeu = false
            }
        }
    }

    private fun enviarSmsAutomatico(context: Context, numero: String) {
        val prefs = context.getSharedPreferences("ConfigAssistente", Context.MODE_PRIVATE)
        val mensagem = prefs.getString("msg_chamada", "Ligue outra hora, vou ligar de volta quando puder.") ?: return
        try {
            val smsManager = context.getSystemService(SmsManager::class.java)
            smsManager.sendTextMessage(numero, null, mensagem, null, null)
            HistoricoDB(context).adicionarTarefa("Retornar chamada perdida para $numero")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
