package com.ejemplo.stickersparawhatsapp

import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri

object WhitelistCheck {

    private const val AUTHORITY_QUERY_PARAM = "authority"
    private const val IDENTIFIER_QUERY_PARAM = "identifier"
    private const val CONSUMER_WHATSAPP_PACKAGE_NAME = "com.whatsapp"
    private const val SMB_WHATSAPP_PACKAGE_NAME = "com.whatsapp.w4b"
    private const val CONTENT_PROVIDER = ".provider.sticker_whitelist_check"
    private const val QUERY_PATH = "is_whitelisted"
    private const val QUERY_RESULT_COLUMN_NAME = "result"

    fun isWhitelisted(context: Context, identifier: String): Boolean = try {
        if (!isPackageInstalled(context, CONSUMER_WHATSAPP_PACKAGE_NAME) &&
            !isPackageInstalled(context, SMB_WHATSAPP_PACKAGE_NAME)
        ) {
            false
        } else {
            isWhitelistedFromProvider(context, identifier, CONSUMER_WHATSAPP_PACKAGE_NAME) &&
                isWhitelistedFromProvider(context, identifier, SMB_WHATSAPP_PACKAGE_NAME)
        }
    } catch (e: Exception) {
        false
    }

    private fun isWhitelistedFromProvider(
        context: Context,
        identifier: String,
        whatsappPackageName: String
    ): Boolean {
        if (!isPackageInstalled(context, whatsappPackageName)) return true

        val authority = whatsappPackageName + CONTENT_PROVIDER
        if (context.packageManager.resolveContentProvider(
                authority,
                PackageManager.GET_META_DATA
            ) == null
        ) {
            return false
        }

        val uri = Uri.Builder()
            .scheme(ContentResolver.SCHEME_CONTENT)
            .authority(authority)
            .appendPath(QUERY_PATH)
            .appendQueryParameter(AUTHORITY_QUERY_PARAM, StickerContentProvider.AUTHORITY)
            .appendQueryParameter(IDENTIFIER_QUERY_PARAM, identifier)
            .build()

        val cursor: Cursor? = context.contentResolver.query(uri, null, null, null, null)
        return cursor?.use {
            if (it.moveToFirst()) {
                it.getInt(it.getColumnIndexOrThrow(QUERY_RESULT_COLUMN_NAME)) == 1
            } else {
                false
            }
        } ?: false
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean = try {
        context.packageManager.getApplicationInfo(packageName, 0).enabled
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }
}
