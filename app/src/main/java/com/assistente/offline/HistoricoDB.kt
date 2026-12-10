package com.assistente.offline

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class HistoricoDB(context: Context) : SQLiteOpenHelper(context, "AssistenteOffline.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE mensagens (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                contacto TEXT,
                texto TEXT,
                tipo TEXT,
                timestamp LONG
            )
        """)
        db.execSQL("""
            CREATE TABLE tarefas (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                descricao TEXT,
                concluida INTEGER DEFAULT 0
            )
        """)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS mensagens")
        db.execSQL("DROP TABLE IF EXISTS tarefas")
        onCreate(db)
    }

    fun salvarMensagem(contacto: String, texto: String, tipo: String) {
        val values = ContentValues().apply {
            put("contacto", contacto)
            put("texto", texto)
            put("tipo", tipo)
            put("timestamp", System.currentTimeMillis())
        }
        writableDatabase.insert("mensagens", null, values)
    }

    fun gerarSugestoes(contacto: String, mensagemAtual: String): List<String> {
        val historico = mutableListOf<String>()
        val cursor = readableDatabase.rawQuery(
            "SELECT texto FROM mensagens WHERE contacto = ? ORDER BY id DESC LIMIT 5",
            arrayOf(contacto)
        )
        while (cursor.moveToNext()) {
            historico.add(cursor.getString(0).lowercase())
        }
        cursor.close()

        val msg = mensagemAtual.lowercase()
        val sugestoes = mutableListOf<String>()

        when {
            msg.contains("onde") || msg.contains("chega") || msg.contains("hora") -> {
                sugestoes.add("Estou a caminho, chego em breve.")
                sugestoes.add("Assim que me despachar eu aviso.")
            }
            msg.contains("tudo bem") || msg.contains("oi") || msg.contains("olá") -> {
                sugestoes.add("Tudo ótimo por aqui, e contigo?")
                sugestoes.add("Olá! Estou um pouco ocupado agora, mas já falamos.")
            }
            historico.any { it.contains("reunião") || it.contains("trabalho") || it.contains("documento") } -> {
                sugestoes.add("Já estou a tratar desse assunto do trabalho.")
                sugestoes.add("Te retorno sobre isso assim que sair daqui.")
            }
            else -> {
                sugestoes.add("Certo, entendido!")
                sugestoes.add("Estou ocupado agora, respondo assim que puder.")
            }
        }
        return sugestoes
    }

    fun adicionarTarefa(descricao: String) {
        val values = ContentValues().apply { put("descricao", descricao) }
        writableDatabase.insert("tarefas", null, values)
    }

    fun listarTarefas(): List<String> {
        val lista = mutableListOf<String>()
        val cursor = readableDatabase.rawQuery("SELECT id, descricao FROM tarefas WHERE concluida = 0", null)
        while (cursor.moveToNext()) {
            lista.add("${cursor.getInt(0)}. ${cursor.getString(1)}")
        }
        cursor.close()
        return lista
    }
}
