package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

object ImportadorPaquetes {

    const val CODIGO_IMPORTAR_PAQUETE = 304
    private const val MAX_STICKERS = 30

    fun abrirSelector(actividad: Activity) {
        val selector = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "application/zip"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
            )
        }
        actividad.startActivityForResult(
            Intent.createChooser(selector, actividad.getString(R.string.importar_paquete)),
            CODIGO_IMPORTAR_PAQUETE
        )
    }

    fun procesar(actividad: Activity, uri: Uri): Boolean {
        val temporal = File(actividad.cacheDir, "paquete_importado_${System.currentTimeMillis()}")
        if (!temporal.mkdirs()) {
            Toast.makeText(actividad, R.string.importar_error, Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            if (!ImportadorStickers.extraerZip(actividad, uri, temporal)) {
                Toast.makeText(actividad, R.string.importar_error, Toast.LENGTH_SHORT).show()
                return false
            }

            val indice = File(temporal, "contents.json")
            if (!indice.exists()) {
                Toast.makeText(actividad, R.string.zip_no_stickers, Toast.LENGTH_LONG).show()
                return false
            }
            val raiz = JSONObject(indice.readText())
            val paquetes = raiz.optJSONArray("sticker_packs")
            val fuente = if (paquetes != null && paquetes.length() > 0) {
                paquetes.optJSONObject(0)
            } else {
                null
            }
            if (fuente == null) {
                Toast.makeText(actividad, R.string.zip_no_stickers, Toast.LENGTH_LONG).show()
                return false
            }

            val sello = System.currentTimeMillis()
            val identificador = "importado_$sello"
            val carpeta = File(actividad.filesDir, identificador)
            if (!carpeta.mkdirs()) {
                Toast.makeText(actividad, R.string.importar_error, Toast.LENGTH_SHORT).show()
                return false
            }

            val destino = JSONObject()
                .put("identifier", identificador)
                .put("name", fuente.optString("name", "Stickers importados"))
                .put("publisher", fuente.optString("publisher", "Importado"))
                .put("tray_image_file", "tray.png")
                .put("image_data_version", sello.toString())
                .put("avoid_cache", false)
                .put("animated_sticker_pack", false)

            val stickersEntrada = fuente.optJSONArray("stickers") ?: JSONArray()
            val stickersSalida = JSONArray()
            var importados = 0
            for (i in 0 until stickersEntrada.length().coerceAtMost(MAX_STICKERS)) {
                val sticker = stickersEntrada.optJSONObject(i) ?: continue
                val imagen = sticker.optString("image_file")
                if (imagen.isEmpty()) continue
                val archivo = ImportadorStickers.buscarArchivo(temporal, imagen) ?: continue
                val bitmap = BitmapFactory.decodeFile(archivo.path) ?: continue
                val webp = RepositorioStickers.comprimirWebp(bitmap) ?: continue

                val nombreImagen = "s_${sello}_$i.webp"
                File(carpeta, nombreImagen).writeBytes(webp)
                if (importados == 0) guardarTray(bitmap, File(carpeta, "tray.png"))

                var nombreAudio: String? = null
                val audio = sticker.optString("audio_file").ifEmpty { null }
                val archivoAudio = audio?.let { ImportadorStickers.buscarArchivo(temporal, it) }
                if (archivoAudio != null) {
                    val extension = archivoAudio.name.substringAfterLast('.', "").lowercase()
                        .takeIf { it.matches(Regex("[a-z0-9]{2,4}")) } ?: "m4a"
                    nombreAudio = "a_${sello}_$i.$extension"
                    File(carpeta, nombreAudio).writeBytes(archivoAudio.readBytes())
                }

                val emojisJson = JSONArray()
                val emojis = sticker.optJSONArray("emojis") ?: JSONArray()
                for (j in 0 until emojis.length()) {
                    val emoji = emojis.optString(j)
                    if (emoji.isNotEmpty()) emojisJson.put(emoji)
                }

                val entrada = JSONObject()
                    .put("image_file", nombreImagen)
                    .put("emojis", emojisJson)
                    .put("accessibility_text", sticker.optString("accessibility_text"))
                if (nombreAudio != null) {
                    entrada.put("audio_file", nombreAudio)
                    entrada.put("audio_start_ms", sticker.optLong("audio_start_ms"))
                    entrada.put("audio_duration_ms", sticker.optLong("audio_duration_ms"))
                }
                stickersSalida.put(entrada)
                importados++
            }

            if (importados == 0) {
                Toast.makeText(actividad, R.string.zip_no_stickers, Toast.LENGTH_LONG).show()
                return false
            }
            destino.put("stickers", stickersSalida)
            if (!RepositorioStickers.guardarPaqueteImportado(actividad, destino)) {
                Toast.makeText(actividad, R.string.importar_error, Toast.LENGTH_SHORT).show()
                return false
            }

            Toast.makeText(
                actividad,
                actividad.getString(R.string.paquete_importado, importados),
                Toast.LENGTH_LONG
            ).show()
            true
        } catch (e: Exception) {
            Toast.makeText(actividad, R.string.importar_error, Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun guardarTray(bitmap: Bitmap, destino: File) {
        FileOutputStream(destino).use { salida ->
            Bitmap.createScaledBitmap(bitmap, 96, 96, true)
                .compress(Bitmap.CompressFormat.PNG, 100, salida)
        }
    }
}
