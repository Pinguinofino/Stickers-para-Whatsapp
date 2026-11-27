package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.widget.Toast

object ExportadorWhatsApp {

    fun exportar(actividad: Activity, paquete: StickerPack) {
        if (paquete.getStickers().size < 3) {
            Toast.makeText(actividad, R.string.min_stickers, Toast.LENGTH_LONG).show()
            return
        }
        LanzadorWhatsApp.anadirPaquete(actividad, paquete)
    }
}
