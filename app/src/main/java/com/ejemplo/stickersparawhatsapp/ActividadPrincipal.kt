package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ListView
import android.widget.Toast

class ActividadPrincipal : Activity() {

    private var paquetes: List<StickerPack> = emptyList()
    private lateinit var adaptador: AdaptadorPaquetes
    private var firmaAjustes: String = ""

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_principal)
        Ajustes.aplicarInterfaz(this, findViewById(android.R.id.content))
        firmaAjustes = Ajustes.firma(this)
        findViewById<android.widget.TextView>(R.id.titulo_app).text = Ajustes.nombre(this)

        findViewById<Button>(R.id.boton_navegador).setOnClickListener {
            startActivity(Intent(this, ActividadNavegador::class.java))
        }
        findViewById<Button>(R.id.boton_ajustes).setOnClickListener {
            startActivity(Intent(this, ActividadAjustes::class.java))
        }
        findViewById<Button>(R.id.boton_comunidad).setOnClickListener {
            val intencion = Intent(this, ActividadNavegador::class.java)
                .putExtra(ActividadNavegador.EXTRA_URL, Ajustes.servidor(this))
            startActivity(intencion)
        }
        findViewById<Button>(R.id.boton_crear).setOnClickListener {
            startActivity(Intent(this, ActividadCrearSticker::class.java))
        }
        findViewById<Button>(R.id.boton_importar).setOnClickListener {
            ImportadorStickers.abrirSelector(this)
        }
        findViewById<Button>(R.id.boton_importar_paquete).setOnClickListener {
            ImportadorPaquetes.abrirSelector(this)
        }
        cargarPaquetes()
    }

    private fun cargarPaquetes() {
        CargadorImagenes.limpiar()
        paquetes = RepositorioStickers.cargarPaquetes(this)
        actualizarWhitelist()
        adaptador = AdaptadorPaquetes(
            this,
            paquetes,
            { paquete ->
                val intencion = Intent(this, ActividadDetallePaquete::class.java)
                intencion.putExtra(ActividadDetallePaquete.EXTRA_PAQUETE, paquete)
                startActivity(intencion)
            },
            { paquete -> ExportadorWhatsApp.exportar(this, paquete) }
        )
        findViewById<ListView>(R.id.lista_paquetes).adapter = adaptador
    }

    private fun actualizarWhitelist() {
        paquetes.forEach { it.isWhitelisted = WhitelistCheck.isWhitelisted(this, it.identifier) }
        if (::adaptador.isInitialized) adaptador.notifyDataSetChanged()
    }

    override fun onResume() {
        super.onResume()
        val actual = Ajustes.firma(this)
        if (firmaAjustes.isNotEmpty() && actual != firmaAjustes) {
            recreate()
            return
        }
        firmaAjustes = actual
        Ajustes.aplicarInterfaz(this, findViewById(android.R.id.content))
        findViewById<android.widget.TextView>(R.id.titulo_app).text = Ajustes.nombre(this)
        cargarPaquetes()
    }

    override fun onActivityResult(codigo: Int, resultado: Int, datos: Intent?) {
        super.onActivityResult(codigo, resultado, datos)
        if (codigo == ImportadorPaquetes.CODIGO_IMPORTAR_PAQUETE) {
            if (resultado == RESULT_OK) {
                datos?.data?.let { ImportadorPaquetes.procesar(this, it) }
                cargarPaquetes()
            }
            return
        }
        if (codigo == ImportadorStickers.CODIGO_IMPORTAR) {
            if (resultado == RESULT_OK) {
                datos?.data?.let { ImportadorStickers.procesar(this, it) }
                cargarPaquetes()
            }
            return
        }
        if (codigo != LanzadorWhatsApp.CODIGO_SOLICITUD || resultado != RESULT_OK) return
        if (LanzadorWhatsApp.anadidoCorrectamente(datos)) {
            Toast.makeText(this, R.string.paquete_anadido, Toast.LENGTH_SHORT).show()
        }
        actualizarWhitelist()
    }

    override fun onDestroy() {
        ReproductorAudio.detener()
        super.onDestroy()
    }
}
