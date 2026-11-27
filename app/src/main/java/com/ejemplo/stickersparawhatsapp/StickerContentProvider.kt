package com.ejemplo.stickersparawhatsapp

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.TextUtils
import java.io.IOException

class StickerContentProvider : ContentProvider() {

    companion object {
        const val STICKER_PACK_IDENTIFIER_IN_QUERY = "sticker_pack_identifier"
        const val STICKER_PACK_NAME_IN_QUERY = "sticker_pack_name"
        const val STICKER_PACK_PUBLISHER_IN_QUERY = "sticker_pack_publisher"
        const val STICKER_PACK_ICON_IN_QUERY = "sticker_pack_icon"
        const val ANDROID_APP_DOWNLOAD_LINK_IN_QUERY = "android_play_store_link"
        const val IOS_APP_DOWNLOAD_LINK_IN_QUERY = "ios_app_download_link"
        const val PUBLISHER_EMAIL = "sticker_pack_publisher_email"
        const val PUBLISHER_WEBSITE = "sticker_pack_publisher_website"
        const val PRIVACY_POLICY_WEBSITE = "sticker_pack_privacy_policy_website"
        const val LICENSE_AGREEMENT_WEBSITE = "sticker_pack_license_agreement_website"
        const val IMAGE_DATA_VERSION = "image_data_version"
        const val AVOID_CACHE = "whatsapp_will_not_cache_stickers"
        const val ANIMATED_STICKER_PACK = "animated_sticker_pack"

        const val STICKER_FILE_NAME_IN_QUERY = "sticker_file_name"
        const val STICKER_FILE_EMOJI_IN_QUERY = "sticker_emoji"
        const val STICKER_FILE_ACCESSIBILITY_TEXT_IN_QUERY = "sticker_accessibility_text"

        const val AUTHORITY = BuildConfig.APPLICATION_ID + ".stickercontentprovider"

        private const val METADATA = "metadata"
        private const val STICKERS = "stickers"
        private const val STICKERS_ASSET = "stickers_asset"

        private const val METADATA_CODE = 1
        private const val METADATA_CODE_FOR_SINGLE_PACK = 2
        private const val STICKERS_CODE = 3

        val AUTHORITY_URI: Uri = Uri.Builder()
            .scheme(ContentResolver.SCHEME_CONTENT)
            .authority(AUTHORITY)
            .appendPath(METADATA)
            .build()

        private val MATCHER = UriMatcher(UriMatcher.NO_MATCH)

        fun notificar(context: Context) {
            context.contentResolver.notifyChange(AUTHORITY_URI, null)
        }
    }

    override fun onCreate(): Boolean {
        val context = context ?: return false
        val paquete = context.packageName as String
        if (!AUTHORITY.startsWith(paquete)) {
            throw IllegalStateException("authority must start with package name: ${context.packageName}")
        }

        MATCHER.addURI(AUTHORITY, METADATA, METADATA_CODE)
        MATCHER.addURI(AUTHORITY, "$METADATA/*", METADATA_CODE_FOR_SINGLE_PACK)
        MATCHER.addURI(AUTHORITY, "$STICKERS/*", STICKERS_CODE)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): Cursor = when (MATCHER.match(uri)) {
        METADATA_CODE -> getStickerPackInfo(uri, getStickerPackList())
        METADATA_CODE_FOR_SINGLE_PACK -> {
            val identifier = uri.lastPathSegment
            getStickerPackInfo(uri, getStickerPackList().filter { it.identifier == identifier })
        }
        STICKERS_CODE -> getStickersForStickerPack(uri)
        else -> throw IllegalArgumentException("Unknown URI: $uri")
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? =
        if (uri.pathSegments.firstOrNull() == STICKERS_ASSET) getImageAsset(uri) else null

    override fun getType(uri: Uri): String {
        val segmentos = uri.pathSegments
        return when {
            segmentos.firstOrNull() == STICKERS_ASSET ->
                if (segmentos.lastOrNull()?.endsWith(".png") == true) "image/png" else "image/webp"
            else -> when (MATCHER.match(uri)) {
                METADATA_CODE -> "vnd.android.cursor.dir/vnd.$AUTHORITY.$METADATA"
                METADATA_CODE_FOR_SINGLE_PACK -> "vnd.android.cursor.item/vnd.$AUTHORITY.$METADATA"
                STICKERS_CODE -> "vnd.android.cursor.dir/vnd.$AUTHORITY.$STICKERS"
                else -> throw IllegalArgumentException("Unknown URI: $uri")
            }
        }
    }

    private fun getStickerPackList(): List<StickerPack> =
        RepositorioStickers.cargarPaquetes(context ?: throw IllegalStateException("provider has no context"))

    private fun getStickerPackInfo(uri: Uri, packs: List<StickerPack>): MatrixCursor {
        val cursor = MatrixCursor(
            arrayOf(
                STICKER_PACK_IDENTIFIER_IN_QUERY,
                STICKER_PACK_NAME_IN_QUERY,
                STICKER_PACK_PUBLISHER_IN_QUERY,
                STICKER_PACK_ICON_IN_QUERY,
                ANDROID_APP_DOWNLOAD_LINK_IN_QUERY,
                IOS_APP_DOWNLOAD_LINK_IN_QUERY,
                PUBLISHER_EMAIL,
                PUBLISHER_WEBSITE,
                PRIVACY_POLICY_WEBSITE,
                LICENSE_AGREEMENT_WEBSITE,
                IMAGE_DATA_VERSION,
                AVOID_CACHE,
                ANIMATED_STICKER_PACK
            )
        )
        for (pack in packs) {
            cursor.newRow().apply {
                add(pack.identifier)
                add(pack.name)
                add(pack.publisher)
                add(pack.trayImageFile)
                add(pack.androidPlayStoreLink)
                add(pack.iosAppStoreLink)
                add(pack.publisherEmail)
                add(pack.publisherWebsite)
                add(pack.privacyPolicyWebsite)
                add(pack.licenseAgreementWebsite)
                add(pack.imageDataVersion)
                add(if (pack.avoidCache) 1 else 0)
                add(if (pack.animatedStickerPack) 1 else 0)
            }
        }
        cursor.setNotificationUri(context!!.contentResolver, uri)
        return cursor
    }

    private fun getStickersForStickerPack(uri: Uri): MatrixCursor {
        val identifier = uri.lastPathSegment
        val cursor = MatrixCursor(
            arrayOf(
                STICKER_FILE_NAME_IN_QUERY,
                STICKER_FILE_EMOJI_IN_QUERY,
                STICKER_FILE_ACCESSIBILITY_TEXT_IN_QUERY
            )
        )
        for (pack in getStickerPackList()) {
            if (pack.identifier == identifier) {
                for (sticker in pack.getStickers()) {
                    cursor.addRow(
                        arrayOf<Any?>(
                            sticker.imageFileName,
                            TextUtils.join(",", sticker.emojis),
                            sticker.accessibilityText
                        )
                    )
                }
            }
        }
        cursor.setNotificationUri(context!!.contentResolver, uri)
        return cursor
    }

    private fun getImageAsset(uri: Uri): AssetFileDescriptor? {
        val segments = uri.pathSegments
        if (segments.size != 3) throw IllegalArgumentException("path segments should be 3, uri is: $uri")

        val fileName = segments[2]
        val identifier = segments[1]
        if (TextUtils.isEmpty(identifier) || TextUtils.isEmpty(fileName)) {
            throw IllegalArgumentException("identifier and file name must not be empty, uri is: $uri")
        }

        for (pack in getStickerPackList()) {
            if (pack.identifier != identifier) continue
            val requested = pack.getStickers().any { it.imageFileName == fileName }
            if (requested || pack.trayImageFile == fileName) {
                try {
                    return context!!.assets.openFd("$identifier/$fileName")
                } catch (e: IOException) {
                    val archivo = RepositorioStickers.abrirArchivo(context!!, identifier, fileName)
                    return archivo?.let {
                        AssetFileDescriptor(
                            ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY),
                            0,
                            AssetFileDescriptor.UNKNOWN_LENGTH
                        )
                    }
                }
            }
        }
        return null
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int =
        throw UnsupportedOperationException("Not supported")

    override fun insert(uri: Uri, values: ContentValues?): Uri =
        throw UnsupportedOperationException("Not supported")

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int =
        throw UnsupportedOperationException("Not supported")
}
