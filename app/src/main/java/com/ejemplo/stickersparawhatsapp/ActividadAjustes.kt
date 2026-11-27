package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast

class ActividadAjustes : Activity() {

    private val temas = listOf("claro", "oscuro", "auto")
    private val acentos = listOf("naranja", "azul", "verde", "morado", "rosa", "rojo")
    private val tamanos = listOf("pequeno", "normal", "grande")
    private val columnas = listOf("2", "3", "4")
    private val calidades = listOf("mejor", "1080", "720", "audio")

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_ajustes)
        Ajustes.aplicarInterfaz(this, findViewById(android.R.id.content))

        cargarValores()

        findViewById<Button>(R.id.boton_guardar_ajustes).setOnClickListener { guardar() }
        findViewById<Button>(R.id.boton_restablecer_ajustes).setOnClickListener { restablecer() }
        findViewById<Button>(R.id.boton_volver_ajustes).setOnClickListener { finish() }
    }

    private fun cargarValores() {
        val prefs = Ajustes.prefs(this)
        findViewById<EditText>(R.id.campo_nombre).setText(Ajustes.nombre(this))
        findViewById<Spinner>(R.id.lista_tema).setSelection(indice(temas, prefs.getString(Ajustes.TEMA, "claro")))
        findViewById<Spinner>(R.id.lista_acento).setSelection(indice(acentos, prefs.getString(Ajustes.ACENTO, "naranja")))
        findViewById<Spinner>(R.id.lista_tamano).setSelection(indice(tamanos, prefs.getString(Ajustes.TAMANO, "normal")))
        findViewById<Spinner>(R.id.lista_columnas).setSelection(indice(columnas, prefs.getString(Ajustes.COLUMNAS, "3")))
        findViewById<CheckBox>(R.id.casilla_audio).isChecked = Ajustes.mostrarAudio(this)
        findViewById<CheckBox>(R.id.casilla_compacto).isChecked = Ajustes.compacto(this)
        findViewById<EditText>(R.id.campo_url_inicio).setText(Ajustes.urlInicio(this))
        findViewById<Spinner>(R.id.lista_calidad).setSelection(indice(calidades, Ajustes.calidad(this)))
        findViewById<CheckBox>(R.id.casilla_confirmar).isChecked = Ajustes.confirmarDescargas(this)
        findViewById<EditText>(R.id.campo_servidor).setText(Ajustes.servidor(this))
    }

    private fun guardar() {
        val nombre = findViewById<EditText>(R.id.campo_nombre).text.toString().trim()
            .ifEmpty { getString(R.string.nombre_app) }
        val inicio = findViewById<EditText>(R.id.campo_url_inicio).text.toString()
        val servidor = findViewById<EditText>(R.id.campo_servidor).text.toString()
        Ajustes.prefs(this).edit().apply {
            putString(Ajustes.NOMBRE, nombre)
            putString(Ajustes.TEMA, valor(temas, R.id.lista_tema))
            putString(Ajustes.ACENTO, valor(acentos, R.id.lista_acento))
            putString(Ajustes.TAMANO, valor(tamanos, R.id.lista_tamano))
            putString(Ajustes.COLUMNAS, valor(columnas, R.id.lista_columnas))
            putBoolean(Ajustes.MOSTRAR_AUDIO, findViewById<CheckBox>(R.id.casilla_audio).isChecked)
            putBoolean(Ajustes.COMPACTO, findViewById<CheckBox>(R.id.casilla_compacto).isChecked)
            putString(Ajustes.URL_INICIO, Ajustes.normalizarUrl(inicio))
            putString(Ajustes.CALIDAD, valor(calidades, R.id.lista_calidad))
            putBoolean(Ajustes.CONFIRMAR_DESCARGAS, findViewById<CheckBox>(R.id.casilla_confirmar).isChecked)
            putString(Ajustes.SERVIDOR, Ajustes.normalizarUrl(servidor, "https://github.com/Pinguinofino/Stickers-para-Whatsapp"))
        }.apply()
        Toast.makeText(this, R.string.ajustes_guardados, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun restablecer() {
        Ajustes.prefs(this).edit().clear().apply()
        cargarValores()
        Ajustes.aplicarInterfaz(this, findViewById(android.R.id.content))
        Toast.makeText(this, R.string.ajustes_restablecidos, Toast.LENGTH_SHORT).show()
    }

    private fun indice(opciones: List<String>, valor: String?): Int =
        opciones.indexOf(valor).takeIf { it >= 0 } ?: 0

    private fun valor(opciones: List<String>, id: Int): String =
        opciones.getOrElse(findViewById<Spinner>(id).selectedItemPosition) { opciones.first() }
}
