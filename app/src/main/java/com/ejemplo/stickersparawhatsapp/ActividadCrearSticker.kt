package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import java.io.File

class ActividadCrearSticker : Activity() {

    companion object {
        const val EXTRA_ARCHIVO = "archivo"
        private const val PEDIR_IMAGEN = 1
        private const val PEDIR_VIDEO = 2
    }

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_crear)
        Ajustes.aplicarInterfaz(this, findViewById(android.R.id.content))

        PermisosMultimedia.solicitar(
            this,
            PermisosMultimedia.permisosGaleria(),
            PermisosMultimedia.CODIGO_GALERIA
        )

        findViewById<Button>(R.id.boton_importar_imagen).setOnClickListener {
            abrirSelector("image/*", R.string.importar_imagen, PEDIR_IMAGEN)
        }
        findViewById<Button>(R.id.boton_importar_video).setOnClickListener {
            abrirSelector("video/*", R.string.importar_video, PEDIR_VIDEO)
        }
        findViewById<Button>(R.id.boton_permisos).setOnClickListener {
            PermisosMultimedia.solicitar(
                this,
                PermisosMultimedia.permisosGaleria(),
                PermisosMultimedia.CODIGO_GALERIA
            )
        }
    }

    private fun abrirSelector(mime: String, titulo: Int, codigo: Int) {
        if (RepositorioStickers.contarCreados(this) >= 30) {
            Toast.makeText(this, R.string.maximo_stickers, Toast.LENGTH_SHORT).show()
            return
        }
        val selector = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = mime
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(mime))
        }
        startActivityForResult(Intent.createChooser(selector, getString(titulo)), codigo)
    }

    override fun onActivityResult(codigo: Int, resultado: Int, datos: Intent?) {
        super.onActivityResult(codigo, resultado, datos)
        val uri = datos?.data ?: return
        if (resultado != RESULT_OK) return

        when (codigo) {
            PEDIR_IMAGEN -> copiarYAbrir(uri, ActividadEditorImagen::class.java, "imagen_", ".png")
            PEDIR_VIDEO -> copiarYAbrir(uri, ActividadEditorVideo::class.java, "video_", ".mp4")
        }
    }

    private fun copiarYAbrir(uri: Uri, actividad: Class<*>, prefijo: String, extension: String) {
        val bytes = RepositorioStickers.leerUri(this, uri)
        if (bytes == null) {
            Toast.makeText(this, R.string.imagen_no_cargada, Toast.LENGTH_SHORT).show()
            return
        }
        val archivo = File(cacheDir, "$prefijo${System.currentTimeMillis()}$extension")
        archivo.writeBytes(bytes)
        startActivity(Intent(this, actividad).putExtra(EXTRA_ARCHIVO, archivo.path))
    }

    override fun onRequestPermissionsResult(
        codigo: Int,
        permisos: Array<String>,
        resultados: IntArray
    ) {
        super.onRequestPermissionsResult(codigo, permisos, resultados)
        if (codigo == PermisosMultimedia.CODIGO_GALERIA &&
            resultados.any { it != android.content.pm.PackageManager.PERMISSION_GRANTED }
        ) {
            Toast.makeText(this, R.string.permisos_denegados, Toast.LENGTH_LONG).show()
        }
    }
}
