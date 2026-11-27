package com.ejemplo.stickersparawhatsapp

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

class ProveedorArchivos : ContentProvider() {

    companion object {
        private const val CARPETA = "exportados"
        private const val CODIGO_ARCHIVO = 1
        private val AUTORIDAD = BuildConfig.APPLICATION_ID + ".archivos"

        fun uri(nombre: String): Uri = Uri.parse("content://$AUTORIDAD/$CARPETA/$nombre")
    }

    private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(AUTORIDAD, "$CARPETA/*", CODIGO_ARCHIVO)
    }

    override fun onCreate(): Boolean = true

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (matcher.match(uri) != CODIGO_ARCHIVO) return null
        val nombre = uri.lastPathSegment ?: return null
        if (nombre.contains("..") || nombre.contains("/") || nombre.contains("\\")) return null
        val archivo = File(context!!.cacheDir, "$CARPETA/$nombre")
        if (!archivo.exists()) return null
        return AssetFileDescriptor(
            ParcelFileDescriptor.open(archivo, ParcelFileDescriptor.MODE_READ_ONLY),
            0,
            AssetFileDescriptor.UNKNOWN_LENGTH
        )
    }

    override fun getType(uri: Uri): String? =
        if (matcher.match(uri) == CODIGO_ARCHIVO) "application/zip" else null

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<String>?
    ): Int = 0
}
