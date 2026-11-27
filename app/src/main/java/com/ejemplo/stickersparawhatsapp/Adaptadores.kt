package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView

object CargadorImagenes {

    private val cache = LruCache<String, Bitmap>(24)

    fun cargar(actividad: Activity, identificador: String, nombreArchivo: String): Bitmap? {
        val clave = "$identificador/$nombreArchivo"
        cache.get(clave)?.let { return it }
        val interno = RepositorioStickers.abrirArchivo(actividad, identificador, nombreArchivo)
        val bitmap = if (interno != null) {
            BitmapFactory.decodeFile(interno.path)
        } else {
            try {
                actividad.assets.open(clave).use { BitmapFactory.decodeStream(it) }
            } catch (e: Exception) {
                null
            }
        }
        return bitmap?.also { cache.put(clave, it) }
    }

    fun limpiar() {
        cache.evictAll()
    }
}

class AdaptadorPaquetes(
    private val actividad: Activity,
    private val paquetes: List<StickerPack>,
    private val alAbrir: (StickerPack) -> Unit,
    private val alAnadir: (StickerPack) -> Unit
) : BaseAdapter() {

    override fun getCount(): Int = paquetes.size

    override fun getItem(position: Int): StickerPack = paquetes[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val vista = convertView ?: actividad.layoutInflater.inflate(R.layout.itema_paquete, parent, false)
        val paquete = getItem(position)

        vista.findViewById<ImageView>(R.id.icono_paquete).apply {
            setImageBitmap(CargadorImagenes.cargar(actividad, paquete.identifier, paquete.trayImageFile))
            contentDescription = paquete.name
        }
        vista.findViewById<TextView>(R.id.nombre_paquete).text = paquete.name
        vista.findViewById<TextView>(R.id.detalle_paquete).text = actividad.getString(
            R.string.detalle_paquete,
            paquete.getStickers().size,
            paquete.publisher
        )

        val boton = vista.findViewById<Button>(R.id.boton_anadir)
        boton.setText(if (paquete.isWhitelisted) R.string.anadido else R.string.anadir)
        boton.isEnabled = !paquete.isWhitelisted

        vista.setOnClickListener { alAbrir(paquete) }
        boton.setOnClickListener { alAnadir(paquete) }
        Ajustes.aplicarVista(vista)
        return vista
    }
}

class AdaptadorStickers(
    private val actividad: Activity,
    private val paquete: StickerPack
) : BaseAdapter() {

    override fun getCount(): Int = paquete.getStickers().size

    override fun getItem(position: Int): Sticker = paquete.getStickers()[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val vista = convertView ?: actividad.layoutInflater.inflate(R.layout.itema_sticker, parent, false)
        val sticker = getItem(position)
        val imagen = vista.findViewById<ImageView>(R.id.imagen_sticker)
        imagen.setImageBitmap(CargadorImagenes.cargar(actividad, paquete.identifier, sticker.imageFileName))
        imagen.contentDescription = sticker.accessibilityText ?: sticker.emojis.firstOrNull() ?: sticker.imageFileName

        val conAudio = !sticker.audioFileName.isNullOrEmpty() && Ajustes.mostrarAudio(actividad)
        vista.findViewById<TextView>(R.id.etiqueta_audio).apply {
            visibility = if (conAudio) View.VISIBLE else View.GONE
        }
        vista.setOnClickListener {
            if (conAudio) ReproductorAudio.reproducir(actividad, paquete.identifier, sticker)
        }

        val archivo = RepositorioStickers.abrirArchivo(actividad, paquete.identifier, sticker.imageFileName)
        val botonEditar = vista.findViewById<Button>(R.id.boton_editar_sticker)
        botonEditar.visibility = if (archivo != null) View.VISIBLE else View.GONE
        botonEditar.setOnClickListener {
            if (archivo == null) return@setOnClickListener
            val intencion = Intent(actividad, ActividadEditorImagen::class.java)
                .putExtra(ActividadEditorImagen.EXTRA_ARCHIVO, archivo.path)
                .putExtra(ActividadEditorImagen.EXTRA_IDENTIFICADOR, paquete.identifier)
                .putExtra(ActividadEditorImagen.EXTRA_NOMBRE_IMAGEN, sticker.imageFileName)
                .putExtra(ActividadEditorImagen.EXTRA_EMOJIS, sticker.emojis.joinToString(" "))
            sticker.audioFileName?.let { nombre ->
                RepositorioStickers.abrirArchivo(actividad, paquete.identifier, nombre)?.let { audio ->
                    intencion.putExtra(ActividadEditorImagen.EXTRA_AUDIO, audio.path)
                    intencion.putExtra(ActividadEditorImagen.EXTRA_AUDIO_INICIO, sticker.audioStartMs)
                    intencion.putExtra(ActividadEditorImagen.EXTRA_AUDIO_DURACION, sticker.audioDurationMs)
                }
            }
            actividad.startActivity(intencion)
        }
        Ajustes.aplicarVista(vista)
        return vista
    }
}
