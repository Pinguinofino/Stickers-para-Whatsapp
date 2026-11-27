package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.Manifest
import android.os.Build

object PermisosMultimedia {

    const val CODIGO_GALERIA = 301
    const val CODIGO_GRABACION = 302

    fun permisosGaleria(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO
        )
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun permisosGrabacion(): Array<String> = arrayOf(Manifest.permission.RECORD_AUDIO)

    private fun faltan(context: Context, permisos: Array<String>): Boolean =
        permisos.any { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    fun solicitar(activity: Activity, permisos: Array<String>, codigo: Int) {
        if (faltan(activity, permisos)) activity.requestPermissions(permisos, codigo)
    }
}
