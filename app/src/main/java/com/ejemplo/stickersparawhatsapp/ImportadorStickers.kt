package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

object ImportadorStickers {

    const val CODIGO_IMPORTAR = 303
    private const val MAX_STICKERS = 30

    private data class EntradaImportada(val emojis: List<String>, val audio: String?)

    fun mimeTypes(): Array<String> = arrayOf(
        "image/*",
        "video/*",
        "application/zip",
        "application/x-zip-compressed",
        "application/octet-stream"
    )

    fun abrirSelector(actividad: Activity) {
        val selector = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes())
        }
        actividad.startActivityForResult(
            Intent.createChooser(selector, actividad.getString(R.string.importar_modificar)),
            CODIGO_IMPORTAR
        )
    }

    fun procesar(actividad: Activity, uri: Uri): Boolean {
        val mime = actividad.contentResolver.getType(uri) ?: ""
        val nombre = nombreArchivo(actividad, uri) ?: "importado"
        return when {
            mime.startsWith("video/") || extension(nombre) == "mp4" ->
                abrirEditor(actividad, uri, nombre, ActividadEditorVideo::class.java, ".mp4")

            mime.startsWith("image/") || esImagen(nombre) ->
                abrirEditor(actividad, uri, nombre, ActividadEditorImagen::class.java, extensionImagen(mime, nombre))

            else -> importarZip(actividad, uri)
        }
    }

    fun extraerZip(contexto: Context, uri: Uri, directorio: File): Boolean = try {
        val entrada = contexto.contentResolver.openInputStream(uri) ?: return false
        ZipInputStream(entrada).use { zip ->
            var elemento = zip.nextEntry
            while (elemento != null) {
                val nombre = elemento.name.replace('\\', '/')
                if (!nombre.startsWith("/") && !nombre.split('/').any { it == ".." }) {
                    val destino = File(directorio, nombre)
                    if (elemento.isDirectory) {
                        destino.mkdirs()
                    } else {
                        destino.parentFile?.mkdirs()
                        FileOutputStream(destino).use { it.write(zip.readBytes()) }
                    }
                }
                zip.closeEntry()
                elemento = zip.nextEntry
            }
        }
        true
    } catch (e: Exception) {
        false
    }

    private fun abrirEditor(
        actividad: Activity,
        uri: Uri,
        nombre: String,
        destino: Class<*>,
        extension: String
    ): Boolean {
        val bytes = RepositorioStickers.leerUri(actividad, uri)
        if (bytes == null) {
            Toast.makeText(actividad, R.string.importar_error, Toast.LENGTH_SHORT).show()
            return false
        }
        val archivo = File(actividad.cacheDir, "importado_${System.currentTimeMillis()}$extension")
        archivo.writeBytes(bytes)
        val intencion = Intent(actividad, destino)
            .putExtra(ActividadCrearSticker.EXTRA_ARCHIVO, archivo.path)
        if (destino == ActividadEditorVideo::class.java) {
            intencion.putExtra(ActividadEditorVideo.EXTRA_ARCHIVO, archivo.path)
        }
        actividad.startActivity(intencion)
        return true
    }

    private fun importarZip(actividad: Activity, uri: Uri): Boolean {
        val directorio = File(actividad.cacheDir, "paquete_${System.currentTimeMillis()}")
        if (!directorio.mkdirs()) {
            Toast.makeText(actividad, R.string.importar_error, Toast.LENGTH_SHORT).show()
            return false
        }
        try {
            if (!extraerZip(actividad, uri, directorio)) return false

            val imagenes = listarImagenes(directorio)
            if (imagenes.isEmpty()) {
                Toast.makeText(actividad, R.string.zip_no_stickers, Toast.LENGTH_LONG).show()
                return false
            }

            val indice = leerIndice(directorio)
            val libres = MAX_STICKERS - RepositorioStickers.contarCreados(actividad)
            var importados = 0
            for (archivo in imagenes.take(libres.coerceAtLeast(0))) {
                val bitmap = BitmapFactory.decodeFile(archivo.path) ?: continue
                val webp = RepositorioStickers.comprimirWebp(bitmap) ?: continue
                val datos = indice[archivo.name]
                val audio = datos?.audio?.let { buscarArchivo(directorio, it)?.readBytes() }
                val guardado = RepositorioStickers.guardarSticker(
                    actividad,
                    webp,
                    audio,
                    datos?.audio?.let { extension(it) },
                    0,
                    0,
                    datos?.emojis ?: emptyList(),
                    null
                )
                if (guardado) importados++
            }

            if (importados > 0) {
                Toast.makeText(
                    actividad,
                    actividad.getString(R.string.importados, importados),
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(actividad, R.string.importar_error, Toast.LENGTH_LONG).show()
            }
            return importados > 0
        } catch (e: Exception) {
            Toast.makeText(actividad, R.string.importar_error, Toast.LENGTH_LONG).show()
            return false
        }
    }

    private fun leerIndice(directorio: File): Map<String, EntradaImportada> {
        val archivo = File(directorio, "contents.json")
        if (!archivo.exists()) return emptyMap()
        return try {
            val resultado = mutableMapOf<String, EntradaImportada>()
            val raiz = JSONObject(archivo.readText())
            val paquetes = raiz.optJSONArray("sticker_packs") ?: return emptyMap()
            for (i in 0 until paquetes.length()) {
                val paquete = paquetes.optJSONObject(i) ?: continue
                val stickers = paquete.optJSONArray("stickers") ?: continue
                for (j in 0 until stickers.length()) {
                    val sticker = stickers.optJSONObject(j) ?: continue
                    val imagen = sticker.optString("image_file")
                    if (imagen.isEmpty()) continue
                    val emojisJson = sticker.optJSONArray("emojis")
                    val emojis = mutableListOf<String>()
                    if (emojisJson != null) {
                        for (k in 0 until emojisJson.length()) {
                            val emoji = emojisJson.optString(k)
                            if (emoji.isNotEmpty()) emojis.add(emoji)
                        }
                    }
                    val audio = sticker.optString("audio_file").ifEmpty { null }
                    resultado[File(imagen.replace('\\', '/')).name] = EntradaImportada(emojis, audio)
                }
            }
            resultado
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun listarImagenes(directorio: File): List<File> {
        val webp = mutableListOf<File>()
        val otras = mutableListOf<File>()
        directorio.walkTopDown().filter { it.isFile }.forEach { archivo ->
            when {
                archivo.name.endsWith(".webp", true) -> webp.add(archivo)
                esImagen(archivo.name) -> otras.add(archivo)
            }
        }
        return webp + otras
    }

    fun buscarArchivo(directorio: File, nombre: String): File? {
        val directo = File(directorio, nombre)
        if (directo.exists()) return directo
        val simple = nombre.replace('\\', '/').substringAfterLast('/')
        return directorio.walkTopDown().firstOrNull { it.isFile && it.name == simple }
    }

    private fun nombreArchivo(actividad: Activity, uri: Uri): String? =
        actividad.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val indice = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (indice >= 0 && cursor.moveToFirst()) cursor.getString(indice) else null
        } ?: uri.lastPathSegment

    private fun extension(nombre: String): String? =
        nombre.substringAfterLast('.', "").takeIf { it.isNotEmpty() }?.lowercase()

    private fun extensionImagen(mime: String, nombre: String): String = when {
        mime.contains("png") || extension(nombre) == "png" -> ".png"
        mime.contains("webp") || extension(nombre) == "webp" -> ".webp"
        else -> ".jpg"
    }

    private fun esImagen(nombre: String): Boolean = extension(nombre) in setOf(
        "webp", "png", "jpg", "jpeg", "gif", "bmp"
    )
}
