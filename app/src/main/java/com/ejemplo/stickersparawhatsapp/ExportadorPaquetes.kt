package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportadorPaquetes {

    fun exportar(actividad: Activity, paquete: StickerPack): Boolean {
        return try {
        val sello = System.currentTimeMillis()
        val identificador = paquete.identifier.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifEmpty { "paquete" }
        val temporal = File(actividad.cacheDir, "exportando_$sello")
        val raiz = File(temporal, "assets/$identificador")
        if (!raiz.mkdirs()) {
            Toast.makeText(actividad, R.string.paquete_no_exportado, Toast.LENGTH_SHORT).show()
            return false
        }

        val destino = File(actividad.cacheDir, "exportados")
        if (!destino.exists() && !destino.mkdirs()) {
            Toast.makeText(actividad, R.string.paquete_no_exportado, Toast.LENGTH_SHORT).show()
            return false
        }

        var trayCopiado = false
        val tray = leerArchivo(actividad, paquete.identifier, paquete.trayImageFile)
        if (tray != null) {
            File(raiz, "tray.png").writeBytes(tray)
            trayCopiado = true
        }

        val stickersSalida = JSONArray()
        var primero: Bitmap? = null
        for ((i, sticker) in paquete.getStickers().withIndex()) {
            val bytes = leerArchivo(actividad, paquete.identifier, sticker.imageFileName) ?: continue
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (i == 0) primero = bitmap
            val webp = if (sticker.imageFileName.endsWith(".webp", true)) {
                bytes
            } else {
                bitmap?.let { RepositorioStickers.comprimirWebp(it) }
            }
            if (webp == null) continue

            val nombreImagen = "s_$i.webp"
            File(raiz, nombreImagen).writeBytes(webp)

            var nombreAudio: String? = null
            val nombreAudioOrigen = sticker.audioFileName
            if (!nombreAudioOrigen.isNullOrEmpty()) {
                val audio = leerArchivo(actividad, paquete.identifier, nombreAudioOrigen)
                if (audio != null) {
                    val extension = nombreAudioOrigen.substringAfterLast('.', "").lowercase()
                        .takeIf { it.matches(Regex("[a-z0-9]{2,4}")) } ?: "m4a"
                    nombreAudio = "a_$i.$extension"
                    File(raiz, nombreAudio).writeBytes(audio)
                }
            }

            val emojis = JSONArray()
            sticker.emojis.forEach { if (it.isNotEmpty()) emojis.put(it) }
            val entrada = JSONObject()
                .put("image_file", nombreImagen)
                .put("emojis", emojis)
                .put("accessibility_text", sticker.accessibilityText ?: "")
            if (nombreAudio != null) {
                entrada.put("audio_file", nombreAudio)
                entrada.put("audio_start_ms", sticker.audioStartMs)
                entrada.put("audio_duration_ms", sticker.audioDurationMs)
            }
            stickersSalida.put(entrada)
        }

        if (stickersSalida.length() == 0) {
            Toast.makeText(actividad, R.string.paquete_no_exportado, Toast.LENGTH_SHORT).show()
            return false
        }
        if (!trayCopiado && primero != null) guardarTray(primero, File(raiz, "tray.png"))

        val pack = JSONObject()
            .put("identifier", identificador)
            .put("name", paquete.name)
            .put("publisher", paquete.publisher)
            .put("tray_image_file", "tray.png")
            .put("image_data_version", sello.toString())
            .put("avoid_cache", paquete.avoidCache)
            .put("animated_sticker_pack", paquete.animatedStickerPack)
            .put("stickers", stickersSalida)
        paquete.publisherEmail?.let { pack.put("publisher_email", it) }
        paquete.publisherWebsite?.let { pack.put("publisher_website", it) }
        paquete.privacyPolicyWebsite?.let { pack.put("privacy_policy_website", it) }
        paquete.licenseAgreementWebsite?.let { pack.put("license_agreement_website", it) }

        val contents = File(temporal, "contents.json")
        contents.writeText(JSONObject().put("sticker_packs", JSONArray().put(pack)).toString())

        val nombreZip = "stickers_${identificador}_$sello.zip"
        val archivoZip = File(destino, nombreZip)
        ZipOutputStream(FileOutputStream(archivoZip)).use { zip ->
            escribir(zip, contents, "contents.json")
            raiz.listFiles()?.forEach { escribir(zip, it, "assets/$identificador/${it.name}") }
        }

        val intencion = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, ProveedorArchivos.uri(nombreZip))
            putExtra(Intent.EXTRA_SUBJECT, paquete.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        actividad.startActivity(
            Intent.createChooser(intencion, actividad.getString(R.string.compartir_paquete))
        )
        Toast.makeText(actividad, R.string.paquete_exportado, Toast.LENGTH_SHORT).show()
        true
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(actividad, R.string.paquete_no_exportado, Toast.LENGTH_SHORT).show()
        false
    } catch (e: Exception) {
        Toast.makeText(actividad, R.string.paquete_no_exportado, Toast.LENGTH_SHORT).show()
        false
    }
    }

    private fun leerArchivo(actividad: Activity, identificador: String, nombre: String): ByteArray? {
        if (nombre.contains("..") || nombre.contains("/") || nombre.contains("\\")) return null
        RepositorioStickers.abrirArchivo(actividad, identificador, nombre)?.let { return it.readBytes() }
        return try {
            actividad.assets.open("$identificador/$nombre").use { it.readBytes() }
        } catch (e: Exception) {
            null
        }
    }

    private fun guardarTray(bitmap: Bitmap, destino: File) {
        FileOutputStream(destino).use { salida ->
            Bitmap.createScaledBitmap(bitmap, 96, 96, true)
                .compress(Bitmap.CompressFormat.PNG, 100, salida)
        }
    }

    private fun escribir(zip: ZipOutputStream, archivo: File, ruta: String) {
        zip.putNextEntry(ZipEntry(ruta))
        archivo.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }
}
