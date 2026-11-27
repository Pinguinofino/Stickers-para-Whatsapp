package com.ejemplo.stickersparawhatsapp

import android.net.Uri

object DescargadorVideo {

    private val disposicionNombre = Regex("filename\\*=UTF-8''([^;]+)|filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)

    fun esYouTube(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host == "youtu.be" || host.endsWith("youtube.com")
    }

    fun idYouTube(url: String): String? {
        val uri = Uri.parse(url)
        val host = uri.host ?: return null
        if (host == "youtu.be") return uri.lastPathSegment
        uri.getQueryParameter("v")?.let { return it }
        val segmentos = uri.pathSegments
        val indice = segmentos.indexOfFirst { it == "shorts" || it == "embed" || it == "live" }
        if (indice >= 0 && segmentos.size > indice + 1) return segmentos[indice + 1]
        return null
    }

    fun miniatura(url: String): String? = idYouTube(url)?.let { "https://i.ytimg.com/vi/$it/maxresdefault.jpg" }

    fun comando(url: String, calidad: String): String {
        val argumentos = when (calidad) {
            "1080" -> "-f \"bestvideo[height<=1080]+bestaudio/best[height<=1080]\" --merge-output-format mp4"
            "720" -> "-f \"bestvideo[height<=720]+bestaudio/best[height<=720]\" --merge-output-format mp4"
            "audio" -> "-x --audio-format mp3"
            else -> "-f \"bestvideo+bestaudio/best\" --merge-output-format mp4"
        }
        return "yt-dlp --no-playlist $argumentos \"$url\""
    }

    fun nombreArchivo(url: String, contentDisposition: String?): String {
        val encontrado = contentDisposition?.let { disposicionNombre.find(it) }
        val candidato = encontrado?.groupValues?.firstOrNull { it.isNotEmpty() }?.let { Uri.decode(it) }
            ?: Uri.parse(url).lastPathSegment
            ?: "descarga"
        val limpio = candidato.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_')
        return limpio.ifEmpty { "descarga" }
    }
}
