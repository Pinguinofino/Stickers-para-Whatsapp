package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast

object LanzadorWhatsApp {

    private const val ACCION_ANADIR = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
    private const val ID_PAQ = "sticker_pack_id"
    private const val AUTORIDAD_PAQ = "sticker_pack_authority"
    private const val NOMBRE_PAQ = "sticker_pack_name"

    const val CODIGO_SOLICITUD = 200

    fun anadirPaquete(actividad: Activity, paquete: StickerPack) {
        val intencion = Intent().apply {
            action = ACCION_ANADIR
            putExtra(ID_PAQ, paquete.identifier)
            putExtra(AUTORIDAD_PAQ, StickerContentProvider.AUTHORITY)
            putExtra(NOMBRE_PAQ, paquete.name)
        }
        try {
            actividad.startActivityForResult(intencion, CODIGO_SOLICITUD)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(actividad, R.string.error_whatsapp, Toast.LENGTH_LONG).show()
        }
    }

    fun anadidoCorrectamente(datos: Intent?): Boolean =
        datos?.getBooleanExtra("add_successful", false) == true ||
            datos?.getBooleanExtra("already_added", false) == true
}
