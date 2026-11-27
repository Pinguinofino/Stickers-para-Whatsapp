package com.ejemplo.stickersparawhatsapp

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper

object ReproductorAudio {

    private var reproductor: MediaPlayer? = null
    private var tareaParada: Runnable? = null
    private val manejador = Handler(Looper.getMainLooper())

    fun reproducir(context: Context, identificador: String, sticker: Sticker) {
        detener()
        val nombre = sticker.audioFileName ?: return
        val archivo = RepositorioStickers.abrirArchivo(context, identificador, nombre) ?: return

        val mediaPlayer = MediaPlayer()
        reproductor = mediaPlayer
        try {
            mediaPlayer.setDataSource(archivo.path)
            mediaPlayer.setOnPreparedListener { reproductorPreparado ->
                if (sticker.audioStartMs > 0) {
                    reproductorPreparado.seekTo(sticker.audioStartMs.toInt())
                }
                reproductorPreparado.start()
                if (sticker.audioDurationMs > 0) {
                    val tarea = Runnable { detener() }
                    tareaParada = tarea
                    manejador.postDelayed(tarea, sticker.audioDurationMs)
                }
            }
            mediaPlayer.setOnCompletionListener { detener() }
            mediaPlayer.setOnErrorListener { _, _, _ ->
                detener()
                true
            }
            mediaPlayer.prepareAsync()
        } catch (e: Exception) {
            detener()
        }
    }

    fun detener() {
        tareaParada?.let { manejador.removeCallbacks(it) }
        tareaParada = null
        reproductor?.let {
            try {
                if (it.isPlaying) it.stop()
            } catch (e: IllegalStateException) {
                ignored(e)
            }
            try {
                it.release()
            } catch (e: Exception) {
                ignored(e)
            }
        }
        reproductor = null
    }

    private fun ignored(e: Exception) {
        e.printStackTrace()
    }
}
