package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Toast

class ActividadNavegador : Activity() {

    companion object {
        const val EXTRA_URL = "url_inicial"
        private const val PAQUETE_YOUTUBE = "com.google.android.youtube"
    }

    private lateinit var campoUrl: EditText
    private lateinit var progreso: ProgressBar
    private lateinit var web: WebView

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_navegador)
        Ajustes.aplicarInterfaz(this, findViewById(android.R.id.content))

        campoUrl = findViewById(R.id.campo_url)
        progreso = findViewById(R.id.progreso_web)
        web = findViewById(R.id.navegador_web)
        configurarWeb()

        findViewById<Button>(R.id.boton_ir).setOnClickListener {
            cargar(campoUrl.text.toString())
        }
        findViewById<Button>(R.id.boton_copiar).setOnClickListener {
            copiar(urlActual(), R.string.enlace_copiado)
        }
        findViewById<Button>(R.id.boton_compartir).setOnClickListener {
            compartir(urlActual())
        }
        findViewById<Button>(R.id.boton_descargar).setOnClickListener {
            val actual = urlActual()
            if (DescargadorVideo.esYouTube(actual)) accionesYouTube(actual) else descargar(actual)
        }

        val inicial = intent.getStringExtra(EXTRA_URL) ?: intent.data?.toString() ?: Ajustes.urlInicio(this)
        cargar(inicial)
    }

    private fun configurarWeb() {
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(vista: WebView?, direccion: String?): Boolean {
                val destino = direccion ?: return false
                if (destino.startsWith("http://") || destino.startsWith("https://")) return false
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(destino)))
                    true
                } catch (e: Exception) {
                    true
                }
            }

            override fun onPageFinished(vista: WebView?, direccion: String?) {
                direccion?.let { campoUrl.setText(it) }
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(vista: WebView?, progresoNuevo: Int) {
                progreso.progress = progresoNuevo
                progreso.visibility = if (progresoNuevo >= 100) View.GONE else View.VISIBLE
            }
        }
        web.setDownloadListener(DownloadListener { direccion, _, disposicion, tipo, _ ->
            descargar(direccion, disposicion, tipo)
        })
    }

    private fun cargar(valor: String) {
        val destino = Ajustes.normalizarUrl(valor)
        if (!destino.startsWith("http://") && !destino.startsWith("https://")) {
            Toast.makeText(this, R.string.url_no_valida, Toast.LENGTH_SHORT).show()
            return
        }
        campoUrl.setText(destino)
        web.loadUrl(destino)
    }

    private fun urlActual(): String = campoUrl.text.toString().ifBlank { web.url ?: Ajustes.urlInicio(this) }

    private fun copiar(texto: String, mensaje: Int) {
        val portapapeles = getSystemService(ClipboardManager::class.java)
        portapapeles.setPrimaryClip(ClipData.newPlainText("PixelHub", texto))
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
    }

    private fun compartir(enlace: String) {
        val intencion = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, enlace)
        }
        startActivity(Intent.createChooser(intencion, getString(R.string.compartir_enlace)))
    }

    private fun accionesYouTube(enlace: String) {
        val acciones = arrayOf(
            getString(R.string.youtube_miniatura),
            getString(R.string.youtube_comando),
            getString(R.string.youtube_compartir),
            getString(R.string.youtube_abrir),
            getString(R.string.descargar_con_otra_app)
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.youtube_acciones)
            .setItems(acciones) { _, indice ->
                when (indice) {
                    0 -> DescargadorVideo.miniatura(enlace)?.let { descargar(it, null, "image/jpeg") }
                        ?: Toast.makeText(this, R.string.url_no_valida, Toast.LENGTH_SHORT).show()
                    1 -> copiar(DescargadorVideo.comando(enlace, Ajustes.calidad(this)), R.string.comando_copiado)
                    2 -> compartir(enlace)
                    3 -> abrirEnYouTube(enlace)
                    4 -> compartir(enlace)
                }
            }
            .show()
    }

    private fun abrirEnYouTube(enlace: String) {
        val intencion = Intent(Intent.ACTION_VIEW, Uri.parse(enlace)).setPackage(PAQUETE_YOUTUBE)
        try {
            startActivity(intencion)
        } catch (e: Exception) {
            compartir(enlace)
        }
    }

    private fun descargar(enlace: String, disposicion: String? = null, tipo: String? = null) {
        if (!enlace.startsWith("http://") && !enlace.startsWith("https://")) {
            Toast.makeText(this, R.string.url_no_valida, Toast.LENGTH_SHORT).show()
            return
        }
        val nombre = DescargadorVideo.nombreArchivo(enlace, disposicion)
        if (Ajustes.confirmarDescargas(this)) {
            AlertDialog.Builder(this)
                .setTitle(R.string.confirmar_descarga_titulo)
                .setMessage(getString(R.string.confirmar_descarga_mensaje, nombre))
                .setPositiveButton(R.string.descargar) { _, _ -> iniciarDescarga(enlace, nombre, tipo) }
                .setNegativeButton(R.string.cancelar, null)
                .show()
        } else {
            iniciarDescarga(enlace, nombre, tipo)
        }
    }

    private fun iniciarDescarga(enlace: String, nombre: String, tipo: String?) {
        val peticion = DownloadManager.Request(Uri.parse(enlace)).apply {
            setMimeType(tipo?.takeIf { it.isNotBlank() && it != "*/*" } ?: "application/octet-stream")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalFilesDir(this@ActividadNavegador, Environment.DIRECTORY_DOWNLOADS, nombre)
        }
        try {
            getSystemService(DownloadManager::class.java).enqueue(peticion)
            Toast.makeText(this, R.string.descarga_iniciada, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, R.string.descarga_no_disponible, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
