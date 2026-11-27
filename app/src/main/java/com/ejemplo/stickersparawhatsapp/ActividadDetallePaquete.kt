package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.GridView
import android.widget.TextView
import android.widget.Toast

class ActividadDetallePaquete : Activity() {

    companion object {
        const val EXTRA_PAQUETE = "paquete"
    }

    private lateinit var paquete: StickerPack
    private lateinit var botonAnadir: Button

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_detalle)
        Ajustes.aplicarInterfaz(this, findViewById(android.R.id.content))

        @Suppress("DEPRECATION")
        val recibido = intent.getParcelableExtra(EXTRA_PAQUETE) as? StickerPack
        if (recibido == null) {
            finish()
            return
        }
        paquete = recibido

        findViewById<TextView>(R.id.nombre_paquete_detalle).text = paquete.name
        findViewById<TextView>(R.id.detalle_paquete_detalle).text = getString(
            R.string.detalle_paquete,
            paquete.getStickers().size,
            paquete.publisher
        )
        findViewById<GridView>(R.id.cuadricula_stickers).apply {
            columnWidth = 0
            numColumns = Ajustes.columnas(this@ActividadDetallePaquete)
            adapter = AdaptadorStickers(this@ActividadDetallePaquete, paquete)
        }

        botonAnadir = findViewById(R.id.boton_anadir_detalle)
        botonAnadir.setOnClickListener { ExportadorWhatsApp.exportar(this, paquete) }
        findViewById<Button>(R.id.boton_exportar_paquete).setOnClickListener {
            ExportadorPaquetes.exportar(this, paquete)
        }
        findViewById<Button>(R.id.boton_volver).setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        if (!::paquete.isInitialized) return
        paquete.isWhitelisted = WhitelistCheck.isWhitelisted(this, paquete.identifier)
        botonAnadir.setText(if (paquete.isWhitelisted) R.string.anadido else R.string.exportar_whatsapp)
        botonAnadir.isEnabled = !paquete.isWhitelisted
    }

    override fun onActivityResult(codigo: Int, resultado: Int, datos: Intent?) {
        super.onActivityResult(codigo, resultado, datos)
        if (codigo != LanzadorWhatsApp.CODIGO_SOLICITUD || resultado != RESULT_OK) return
        if (LanzadorWhatsApp.anadidoCorrectamente(datos)) {
            Toast.makeText(this, R.string.paquete_anadido, Toast.LENGTH_SHORT).show()
        }
        paquete.isWhitelisted = WhitelistCheck.isWhitelisted(this, paquete.identifier)
        botonAnadir.setText(if (paquete.isWhitelisted) R.string.anadido else R.string.exportar_whatsapp)
        botonAnadir.isEnabled = !paquete.isWhitelisted
    }

    override fun onDestroy() {
        ReproductorAudio.detener()
        super.onDestroy()
    }
}
