package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Bundle
import android.widget.Button
import android.widget.MediaController
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import java.io.File
import java.io.FileOutputStream

class ActividadEditorVideo : Activity() {

    companion object {
        const val EXTRA_ARCHIVO = "archivo"
    }

    private lateinit var video: VideoView
    private lateinit var inicio: SeekBar
    private lateinit var fin: SeekBar
    private lateinit var textoRecorte: TextView
    private var ruta: String? = null
    private var duracion: Int = 0
    private var preparado = false

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_editor_video)
        Ajustes.aplicarInterfaz(this, findViewById(android.R.id.content))

        ruta = intent.getStringExtra(EXTRA_ARCHIVO)?.takeIf { File(it).exists() }
        if (ruta == null) {
            Toast.makeText(this, R.string.video_no_disponible, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        video = findViewById(R.id.video)
        video.setVideoPath(ruta)
        val controles = MediaController(this).apply { setAnchorView(video) }
        video.setMediaController(controles)

        inicio = findViewById(R.id.inicio)
        fin = findViewById(R.id.fin)
        textoRecorte = findViewById(R.id.texto_recorte)
        fin.progress = 100

        val alMover = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(barra: SeekBar, progreso: Int, delUsuario: Boolean) {
                if (inicio.progress >= fin.progress) {
                    if (barra === inicio) {
                        fin.progress = (inicio.progress + 1).coerceAtMost(100)
                    } else {
                        inicio.progress = (fin.progress - 1).coerceAtLeast(0)
                    }
                }
                actualizarTexto()
            }

            override fun onStartTrackingTouch(barra: SeekBar) = Unit

            override fun onStopTrackingTouch(barra: SeekBar) = Unit
        }
        inicio.setOnSeekBarChangeListener(alMover)
        fin.setOnSeekBarChangeListener(alMover)

        video.setOnPreparedListener { reproductor: MediaPlayer ->
            duracion = reproductor.duration
            preparado = true
            actualizarTexto()
        }
        video.setOnErrorListener { _, _, _ ->
            Toast.makeText(this, R.string.video_no_disponible, Toast.LENGTH_SHORT).show()
            true
        }

        findViewById<Button>(R.id.boton_usar_fotograma).setOnClickListener { usarFotograma() }
        findViewById<Button>(R.id.boton_volver_video).setOnClickListener { finish() }
    }

    private fun actualizarTexto() {
        val inicioMs = milisegundos(inicio.progress)
        val finMs = milisegundos(fin.progress)
        textoRecorte.text = "${getString(R.string.video_recorte)}\n${formato(inicioMs)} - ${formato(finMs)}"
    }

    private fun milisegundos(progreso: Int): Long =
        if (preparado && duracion > 0) progreso * duracion.toLong() / 100 else 0L

    private fun formato(milisegundos: Long): String {
        val total = milisegundos / 1000
        return "${total / 60}:${String.format("%02d", total % 60)}"
    }

    private fun usarFotograma() {
        val origen = ruta ?: return
        val recover = MediaMetadataRetriever()
        try {
            recover.setDataSource(origen)
            val bitmap: Bitmap? = recover.getFrameAtTime(
                milisegundos(inicio.progress) * 1000,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )
            if (bitmap == null) {
                Toast.makeText(this, R.string.video_no_disponible, Toast.LENGTH_SHORT).show()
                return
            }
            val archivo = File(cacheDir, "fotograma_${System.currentTimeMillis()}.png")
            FileOutputStream(archivo).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

            val inicioMs = milisegundos(inicio.progress)
            val duracionAudio = milisegundos(fin.progress) - inicioMs
            val intencion = Intent(this, ActividadEditorImagen::class.java)
                .putExtra(ActividadEditorImagen.EXTRA_ARCHIVO, archivo.path)
                .putExtra(ActividadEditorImagen.EXTRA_AUDIO, origen)
                .putExtra(ActividadEditorImagen.EXTRA_AUDIO_INICIO, inicioMs)
                .putExtra(ActividadEditorImagen.EXTRA_AUDIO_DURACION, duracionAudio)
            startActivity(intencion)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.video_no_disponible, Toast.LENGTH_SHORT).show()
        } finally {
            recover.release()
        }
    }

    override fun onDestroy() {
        video.stopPlayback()
        super.onDestroy()
    }
}
