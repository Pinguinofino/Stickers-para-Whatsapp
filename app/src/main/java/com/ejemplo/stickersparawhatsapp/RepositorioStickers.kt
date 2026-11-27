package com.ejemplo.stickersparawhatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object RepositorioStickers {

    private const val ARCHIVO_CREADOS = "mis_paquetes.json"
    private const val CONTENTS = "contents.json"
    const val IDENTIFICADOR_CREADOS = "creados"
    private const val MAX_STICKERS = 30

    fun cargarPaquetes(context: Context): List<StickerPack> {
        val paquetes = mutableListOf<StickerPack>()
        context.assets.open(CONTENTS).use { entrada ->
            paquetes.addAll(ContentFileParser.parseStickerPacks(entrada))
        }

        val archivo = File(context.filesDir, ARCHIVO_CREADOS)
        if (archivo.exists()) {
            try {
                val raiz = JSONObject(archivo.readText())
                val lista = raiz.optJSONArray("sticker_packs") ?: JSONArray()
                for (i in 0 until lista.length()) {
                    val json = lista.optJSONObject(i) ?: continue
                    val identificador = json.optString("identifier")
                    if (identificador.isEmpty() || identificadorInseguro(identificador)) continue
                    val stickersJson = json.optJSONArray("stickers") ?: JSONArray()
                    val stickers = mutableListOf<Sticker>()
                    for (j in 0 until stickersJson.length()) {
                        val stickerJson = stickersJson.optJSONObject(j) ?: continue
                        val imagen = stickerJson.optString("image_file")
                        if (imagen.isEmpty()) continue
                        val emojisJson = stickerJson.optJSONArray("emojis") ?: JSONArray()
                        val emojis = mutableListOf<String>()
                        for (k in 0 until emojisJson.length()) emojis.add(emojisJson.optString(k))
                        stickers.add(
                            Sticker(
                                imagen,
                                emojis,
                                stickerJson.optString("accessibility_text").ifEmpty { null },
                                stickerJson.optString("audio_file")
                                    .ifEmpty { null }
                                    .takeUnless { it == "null" },
                                stickerJson.optLong("audio_start_ms"),
                                stickerJson.optLong("audio_duration_ms")
                            )
                        )
                    }
                    if (stickers.isEmpty()) continue
                    val pack = StickerPack(
                        identificador,
                        json.optString("name", "Mis stickers"),
                        json.optString("publisher", "Tú"),
                        json.optString("tray_image_file", "tray.png"),
                        null, null, null, null,
                        json.optString("image_data_version", "1"),
                        false,
                        false
                    )
                    pack.setStickers(stickers)
                    paquetes.add(pack)
                }
            } catch (e: Exception) {
                Log.e("RepositorioStickers", "No se pudo leer $ARCHIVO_CREADOS", e)
            }
        }
        return paquetes
    }

    fun contarCreados(context: Context): Int {
        val archivo = File(context.filesDir, ARCHIVO_CREADOS)
        if (!archivo.exists()) return 0
        return try {
            val raiz = JSONObject(archivo.readText())
            val lista = raiz.optJSONArray("sticker_packs") ?: return 0
            for (i in 0 until lista.length()) {
                val pack = lista.optJSONObject(i) ?: continue
                if (pack.optString("identifier") == IDENTIFICADOR_CREADOS) {
                    return pack.optJSONArray("stickers")?.length() ?: 0
                }
            }
            0
        } catch (e: Exception) {
            0
        }
    }

    fun guardarPaqueteImportado(context: Context, pack: JSONObject): Boolean {
        val identificador = pack.optString("identifier")
        if (identificador.isEmpty() || identificadorInseguro(identificador) ||
            identificador == IDENTIFICADOR_CREADOS
        ) return false

        val archivo = File(context.filesDir, ARCHIVO_CREADOS)
        val raiz = try {
            if (archivo.exists()) JSONObject(archivo.readText()) else JSONObject()
        } catch (e: Exception) {
            JSONObject()
        }
        val lista = raiz.optJSONArray("sticker_packs") ?: JSONArray().also {
            raiz.put("sticker_packs", it)
        }
        for (i in 0 until lista.length()) {
            if (lista.optJSONObject(i)?.optString("identifier") == identificador) return false
        }
        lista.put(pack)
        archivo.writeText(raiz.toString())
        StickerContentProvider.notificar(context)
        return true
    }

    fun guardarSticker(
        context: Context,
        webp: ByteArray,
        audio: ByteArray?,
        audioExtension: String?,
        audioStartMs: Long,
        audioDurationMs: Long,
        emojis: List<String>,
        descripcion: String?
    ): Boolean {
        val carpeta = File(context.filesDir, IDENTIFICADOR_CREADOS)
        if (!carpeta.exists() && !carpeta.mkdirs()) return false

        val sello = System.currentTimeMillis()
        val nombreImagen = "s_$sello.webp"
        val archivoImagen = File(carpeta, nombreImagen)
        archivoImagen.writeBytes(webp)

        var nombreAudio: String? = null
        val archivoAudio: File?
        if (audio != null && audio.isNotEmpty()) {
            val extension = audioExtension?.takeIf { it.matches(Regex("[a-z0-9]{2,4}")) } ?: "m4a"
            nombreAudio = "a_$sello.$extension"
            archivoAudio = File(carpeta, nombreAudio)
            archivoAudio.writeBytes(audio)
        } else {
            archivoAudio = null
        }

        val tray = File(carpeta, "tray.png")
        if (!tray.exists()) {
            BitmapFactory.decodeByteArray(webp, 0, webp.size)?.let { bitmap ->
                FileOutputStream(tray).use { salida ->
                    Bitmap.createScaledBitmap(bitmap, 96, 96, true)
                        .compress(Bitmap.CompressFormat.PNG, 100, salida)
                }
            }
        }

        val archivo = File(context.filesDir, ARCHIVO_CREADOS)
        val raiz = try {
            if (archivo.exists()) JSONObject(archivo.readText()) else JSONObject()
        } catch (e: Exception) {
            JSONObject()
        }
        val lista = raiz.optJSONArray("sticker_packs") ?: JSONArray().also {
            raiz.put("sticker_packs", it)
        }

        var pack: JSONObject? = null
        for (i in 0 until lista.length()) {
            val candidato = lista.optJSONObject(i) ?: continue
            if (candidato.optString("identifier") == IDENTIFICADOR_CREADOS) {
                pack = candidato
                break
            }
        }
        if (pack == null) {
            pack = JSONObject()
                .put("identifier", IDENTIFICADOR_CREADOS)
                .put("name", "Mis stickers")
                .put("publisher", "Tú")
                .put("tray_image_file", "tray.png")
                .put("image_data_version", sello.toString())
                .put("avoid_cache", false)
                .put("animated_sticker_pack", false)
            lista.put(pack)
        }

        val paquete = pack!!
        val stickers = paquete.optJSONArray("stickers") ?: JSONArray().also {
            paquete.put("stickers", it)
        }
        if (stickers.length() >= MAX_STICKERS) {
            archivoImagen.delete()
            archivoAudio?.delete()
            return false
        }

        val emojisJson = JSONArray()
        emojis.take(3).forEach { emojisJson.put(it) }
        val entrada = JSONObject()
            .put("image_file", nombreImagen)
            .put("emojis", emojisJson)
            .put("accessibility_text", descripcion ?: "")
            .put("audio_start_ms", audioStartMs)
            .put("audio_duration_ms", audioDurationMs)
        if (nombreAudio != null) entrada.put("audio_file", nombreAudio)
        stickers.put(entrada)
        paquete.put("image_data_version", System.currentTimeMillis().toString())
        archivo.writeText(raiz.toString())
        StickerContentProvider.notificar(context)
        return true
    }

    fun actualizarSticker(
        context: Context,
        identificador: String,
        nombreImagen: String,
        webp: ByteArray,
        audio: ByteArray?,
        audioExtension: String?,
        audioStartMs: Long,
        audioDurationMs: Long,
        emojis: List<String>,
        descripcion: String?
    ): Boolean {
        if (identificadorInseguro(identificador)) return false
        if (nombreImagen.contains("..") || nombreImagenInseguro(nombreImagen)) return false

        val archivo = File(context.filesDir, ARCHIVO_CREADOS)
        if (!archivo.exists()) return false
        val raiz = try {
            JSONObject(archivo.readText())
        } catch (e: Exception) {
            return false
        }
        val lista = raiz.optJSONArray("sticker_packs") ?: return false
        var pack: JSONObject? = null
        var entrada: JSONObject? = null
        for (i in 0 until lista.length()) {
            val candidato = lista.optJSONObject(i) ?: continue
            if (candidato.optString("identifier") != identificador) continue
            val stickers = candidato.optJSONArray("stickers") ?: continue
            for (j in 0 until stickers.length()) {
                val sticker = stickers.optJSONObject(j) ?: continue
                if (sticker.optString("image_file") == nombreImagen) {
                    pack = candidato
                    entrada = sticker
                    break
                }
            }
            if (entrada != null) break
        }
        val destino = entrada ?: return false

        val carpeta = File(context.filesDir, identificador)
        val archivoImagen = File(carpeta, nombreImagen)
        if (!archivoImagen.exists()) return false
        archivoImagen.writeBytes(webp)

        var nombreAudio = destino.optString("audio_file")
            .ifEmpty { null }
            ?.takeUnless { it == "null" }
        if (audio != null) {
            val extension = audioExtension?.takeIf { it.matches(Regex("[a-z0-9]{2,4}")) } ?: "m4a"
            nombreAudio = "a_${System.currentTimeMillis()}.$extension"
            File(carpeta, nombreAudio).writeBytes(audio)
        }

        val emojisJson = JSONArray()
        emojis.take(3).forEach { emojisJson.put(it) }
        destino.put("emojis", emojisJson)
        destino.put("accessibility_text", descripcion ?: destino.optString("accessibility_text"))
        destino.put("audio_start_ms", audioStartMs)
        destino.put("audio_duration_ms", audioDurationMs)
        if (nombreAudio != null) destino.put("audio_file", nombreAudio) else destino.remove("audio_file")
        pack?.put("image_data_version", System.currentTimeMillis().toString())
        archivo.writeText(raiz.toString())
        StickerContentProvider.notificar(context)
        return true
    }

    private fun nombreImagenInseguro(nombre: String): Boolean = nombre.contains("/") || nombre.contains("\\")

    private fun identificadorInseguro(identificador: String): Boolean =
        identificador.contains("..") || identificador.contains("/") || identificador.contains("\\")

    fun abrirArchivo(context: Context, identificador: String, nombre: String): File? {
        if (nombre.contains("..") || nombreImagenInseguro(nombre) || identificadorInseguro(identificador)) return null
        val archivo = File(File(context.filesDir, identificador), nombre)
        return if (archivo.exists()) archivo else null
    }

    fun leerUri(context: Context, uri: Uri): ByteArray? = try {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } catch (e: Exception) {
        null
    }

    fun extensionPara(mime: String?): String = when {
        mime == null -> "m4a"
        mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
        mime.contains("ogg") -> "ogg"
        mime.contains("wav") -> "wav"
        mime.contains("video") -> "mp4"
        else -> "m4a"
    }

    @Suppress("DEPRECATION")
    fun comprimirWebp(bitmap: Bitmap, maximoBytes: Int = 100_000): ByteArray? {
        var imagen = bitmap
        var calidad = 90
        var resultado: ByteArray
        while (true) {
            val salida = ByteArrayOutputStream()
            imagen.compress(Bitmap.CompressFormat.WEBP, calidad, salida)
            resultado = salida.toByteArray()
            if (resultado.size <= maximoBytes || calidad <= 20) {
                if (resultado.size <= maximoBytes) return resultado
                if (imagen.width <= 320) return null
                imagen = Bitmap.createScaledBitmap(imagen, imagen.width * 3 / 4, imagen.height * 3 / 4, true)
                calidad = 90
            } else {
                calidad -= 10
            }
        }
    }
}
