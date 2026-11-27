package com.ejemplo.stickersparawhatsapp

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import java.io.File
import kotlin.math.max

class ActividadEditorImagen : Activity() {

    companion object {
        const val EXTRA_ARCHIVO = "archivo"
        const val EXTRA_AUDIO = "audio"
        const val EXTRA_AUDIO_INICIO = "audio_inicio"
        const val EXTRA_AUDIO_DURACION = "audio_duracion"
        const val EXTRA_IDENTIFICADOR = "identificador"
        const val EXTRA_NOMBRE_IMAGEN = "nombre_imagen"
        const val EXTRA_EMOJIS = "emojis"
        private const val PEDIR_AUDIO = 4
    }

    private lateinit var lienzo: LienzoEditor
    private lateinit var textoAudio: TextView
    private var rutaAudio: String? = null
    private var inicioAudio: Long = 0
    private var duracionAudio: Long = 0
    private var grabadora: MediaRecorder? = null
    private val manejador = Handler(Looper.getMainLooper())

    private val colores = listOf(Color.BLACK, Color.WHITE, Color.RED, Color.YELLOW, Color.BLUE, Color.GREEN)
    private val grosores = listOf(8f, 16f, 28f, 48f)
    private var indiceColor = 0
    private var indiceGrosor = 1

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_editor_imagen)
        Ajustes.aplicarInterfaz(this, findViewById(android.R.id.content))

        val ruta = intent.getStringExtra(EXTRA_ARCHIVO)
        val bitmap = ruta?.let { BitmapFactory.decodeFile(it) }
        if (bitmap == null) {
            Toast.makeText(this, R.string.imagen_no_cargada, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        lienzo = findViewById(R.id.lienzo)
        lienzo.base = ajustar(bitmap)
        lienzo.color = colores[indiceColor]
        lienzo.grosor = grosores[indiceGrosor]
        lienzo.alPedirTexto = { x, y -> preguntarTexto(x, y) }

        textoAudio = findViewById(R.id.texto_audio)
        intent.getStringExtra(EXTRA_AUDIO)?.let {
            if (File(it).exists()) {
                rutaAudio = it
                inicioAudio = intent.getLongExtra(EXTRA_AUDIO_INICIO, 0)
                duracionAudio = intent.getLongExtra(EXTRA_AUDIO_DURACION, 0)
                textoAudio.text = getString(R.string.audio_adjunto)
            }
        }
        intent.getStringExtra(EXTRA_EMOJIS)?.let { emoji ->
            if (emoji.isNotEmpty()) findViewById<EditText>(R.id.campo_emojis).setText(emoji)
        }

        findViewById<Button>(R.id.boton_pincel).setOnClickListener {
            lienzo.herramienta = HerramientaEditor.PINCEL
        }
        findViewById<Button>(R.id.boton_texto).setOnClickListener {
            lienzo.herramienta = HerramientaEditor.TEXTO
        }
        findViewById<Button>(R.id.boton_emoji).setOnClickListener {
            lienzo.herramienta = HerramientaEditor.EMOJI
        }
        findViewById<Button>(R.id.boton_rectangulo).setOnClickListener {
            lienzo.herramienta = HerramientaEditor.RECTANGULO
        }
        findViewById<Button>(R.id.boton_circulo).setOnClickListener {
            lienzo.herramienta = HerramientaEditor.CIRCULO
        }
        findViewById<Button>(R.id.boton_color).setOnClickListener {
            indiceColor = (indiceColor + 1) % colores.size
            lienzo.color = colores[indiceColor]
            (it as Button).text = "${getString(R.string.herramienta_color)} ${indiceColor + 1}"
        }
        findViewById<Button>(R.id.boton_grosor).setOnClickListener {
            indiceGrosor = (indiceGrosor + 1) % grosores.size
            lienzo.grosor = grosores[indiceGrosor]
            (it as Button).text = "${getString(R.string.herramienta_grosor)} ${grosores[indiceGrosor].toInt()}"
        }
        findViewById<Button>(R.id.boton_deshacer).setOnClickListener { lienzo.deshacer() }
        findViewById<Button>(R.id.boton_rehacer).setOnClickListener { lienzo.rehacer() }
        findViewById<Button>(R.id.boton_borrar_capa).setOnClickListener { lienzo.borrarUltima() }

        findViewById<Button>(R.id.boton_audio_importar).setOnClickListener {
            PermisosMultimedia.solicitar(
                this,
                PermisosMultimedia.permisosGaleria(),
                PermisosMultimedia.CODIGO_GALERIA
            )
            val selector = Intent(Intent.ACTION_GET_CONTENT).apply { type = "audio/*" }
            startActivityForResult(
                Intent.createChooser(selector, getString(R.string.audio_importar)),
                PEDIR_AUDIO
            )
        }
        findViewById<Button>(R.id.boton_audio_grabar).setOnClickListener {
            if (grabadora != null) {
                detenerGrabacion()
            } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                iniciarGrabacion()
            } else {
                PermisosMultimedia.solicitar(
                    this,
                    PermisosMultimedia.permisosGrabacion(),
                    PermisosMultimedia.CODIGO_GRABACION
                )
            }
        }
        findViewById<Button>(R.id.boton_guardar).setOnClickListener { guardar() }
    }

    private fun ajustar(bitmap: Bitmap): Bitmap {
        val mayor = max(bitmap.width, bitmap.height)
        if (mayor <= 1024) return bitmap
        val escala = 1024f / mayor
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * escala).toInt(),
            (bitmap.height * escala).toInt(),
            true
        )
    }

    private fun preguntarTexto(x: Float, y: Float) {
        val esEmoji = lienzo.herramienta == HerramientaEditor.EMOJI
        val campo = EditText(this).apply {
            hint = getString(if (esEmoji) R.string.emoji_dialogo_titulo else R.string.texto_dialogo_titulo)
        }
        AlertDialog.Builder(this)
            .setTitle(if (esEmoji) R.string.emoji_dialogo_titulo else R.string.texto_dialogo_titulo)
            .setView(campo)
            .setPositiveButton(R.string.aceptar) { _, _ ->
                lienzo.agregarTexto(campo.text.toString(), x, y, esEmoji)
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun iniciarGrabacion() {
        val archivo = File(cacheDir, "voz_${System.currentTimeMillis()}.m4a")
        val recorder = MediaRecorder()
        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(64000)
            recorder.setAudioSamplingRate(44100)
            recorder.setMaxDuration(10000)
            recorder.setOutputFile(archivo.path)
            recorder.prepare()
            recorder.start()
            grabadora = recorder
            rutaAudio = archivo.path
            inicioAudio = 0
            duracionAudio = 10000
            textoAudio.text = getString(R.string.grabando)
            manejador.postDelayed({ detenerGrabacion() }, 10000)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.audio_no_disponible, Toast.LENGTH_SHORT).show()
        }
    }

    private fun detenerGrabacion() {
        grabadora?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                ignored(e)
            }
            try {
                it.release()
            } catch (e: Exception) {
                ignored(e)
            }
        }
        grabadora = null
        if (::textoAudio.isInitialized && !isFinishing) {
            textoAudio.text = getString(R.string.grabacion_listo)
        }
    }

    private fun ignored(e: Exception) {
        e.printStackTrace()
    }

    override fun onActivityResult(codigo: Int, resultado: Int, datos: Intent?) {
        super.onActivityResult(codigo, resultado, datos)
        if (codigo != PEDIR_AUDIO || resultado != RESULT_OK) return
        val uri = datos?.data ?: return
        val bytes = RepositorioStickers.leerUri(this, uri)
        if (bytes == null) {
            Toast.makeText(this, R.string.audio_no_disponible, Toast.LENGTH_SHORT).show()
            return
        }
        val extension = RepositorioStickers.extensionPara(contentResolver.getType(uri))
        val archivo = File(cacheDir, "audio_${System.currentTimeMillis()}.$extension")
        archivo.writeBytes(bytes)
        rutaAudio = archivo.path
        inicioAudio = 0
        duracionAudio = 0
        textoAudio.text = getString(R.string.audio_adjunto)
    }

    override fun onRequestPermissionsResult(
        codigo: Int,
        permisos: Array<String>,
        resultados: IntArray
    ) {
        super.onRequestPermissionsResult(codigo, permisos, resultados)
        val concedido = resultados.isNotEmpty() && resultados.all {
            it == PackageManager.PERMISSION_GRANTED
        }
        if (codigo == PermisosMultimedia.CODIGO_GRABACION && concedido) {
            iniciarGrabacion()
        } else if (!concedido) {
            Toast.makeText(this, R.string.permisos_denegados, Toast.LENGTH_LONG).show()
        }
    }

    private fun guardar() {
        val webp = RepositorioStickers.comprimirWebp(lienzo.exportar())
        if (webp == null) {
            Toast.makeText(this, R.string.sticker_no_guardado, Toast.LENGTH_SHORT).show()
            return
        }
        val textoEmojis = findViewById<EditText>(R.id.campo_emojis).text.toString()
        val emojis = textoEmojis.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(3)
        val audio = rutaAudio?.let { File(it) }?.takeIf { it.exists() }?.readBytes()
        val extension = rutaAudio?.substringAfterLast('.', "m4a")

        val identificador = intent.getStringExtra(EXTRA_IDENTIFICADOR)
        val nombreImagen = intent.getStringExtra(EXTRA_NOMBRE_IMAGEN)
        val guardado = if (!identificador.isNullOrEmpty() && !nombreImagen.isNullOrEmpty()) {
            RepositorioStickers.actualizarSticker(
                this,
                identificador,
                nombreImagen,
                webp,
                audio,
                extension,
                inicioAudio,
                duracionAudio,
                emojis,
                null
            )
        } else {
            RepositorioStickers.guardarSticker(
                this,
                webp,
                audio,
                extension,
                inicioAudio,
                duracionAudio,
                emojis,
                null
            )
        }
        val mensaje = when {
            !guardado -> R.string.sticker_no_guardado
            !identificador.isNullOrEmpty() -> R.string.sticker_actualizado
            else -> R.string.sticker_guardado
        }
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
        if (guardado) finish()
    }

    override fun onDestroy() {
        detenerGrabacion()
        ReproductorAudio.detener()
        super.onDestroy()
    }
}
