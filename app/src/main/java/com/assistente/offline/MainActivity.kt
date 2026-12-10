package com.assistente.offline

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {

    private lateinit var db: HistoricoDB

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = HistoricoDB(this)

        ActivityCompat.requestPermissions(this, arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.SEND_SMS,
            Manifest.permission.POST_NOTIFICATIONS
        ), 1)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        val btnNotif = Button(this).apply {
            text = "1. Ativar Acesso ao WhatsApp (Notificações)"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }

        val btnServico = Button(this).apply {
            text = "2. Iniciar Assistente Viva-Voz (Tela Bloqueada)"
            setOnClickListener { startForegroundService(Intent(this@MainActivity, AssistenteVozService::class.java)) }
        }

        val prefs = getSharedPreferences("ConfigAssistente", Context.MODE_PRIVATE)
        val edtSms = EditText(this).apply {
            setText(prefs.getString("msg_chamada", "Ligue outra hora, vou ligar de volta quando puder."))
        }

        val btnSalvarSms = Button(this).apply {
            text = "Salvar Mensagem de Chamada Perdida"
            setOnClickListener {
                prefs.edit().putString("msg_chamada", edtSms.text.toString()).apply()
                Toast.makeText(this@MainActivity, "Mensagem salva!", Toast.LENGTH_SHORT).show()
            }
        }

        val edtTarefa = EditText(this).apply { hint = "Nova tarefa do dia a dia..." }
        val txtLista = TextView(this).apply { textSize = 16f }

        val btnAddTarefa = Button(this).apply {
            text = "Adicionar Tarefa"
            setOnClickListener {
                if (edtTarefa.text.isNotBlank()) {
                    db.adicionarTarefa(edtTarefa.text.toString())
                    edtTarefa.text.clear()
                    txtLista.text = db.listarTarefas().joinToString("\n")
                }
            }
        }

        txtLista.text = db.listarTarefas().joinToString("\n")

        layout.addView(btnNotif)
        layout.addView(btnServico)
        layout.addView(edtSms)
        layout.addView(btnSalvarSms)
        layout.addView(edtTarefa)
        layout.addView(btnAddTarefa)
        layout.addView(txtLista)

        setContentView(layout)
    }
}
