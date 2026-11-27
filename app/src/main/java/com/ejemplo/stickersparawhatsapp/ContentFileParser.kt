package com.ejemplo.stickersparawhatsapp

import android.text.TextUtils
import android.util.JsonReader
import java.io.InputStream
import java.io.InputStreamReader

object ContentFileParser {

    private const val FIELD_STICKER_IMAGE_FILE = "image_file"
    private const val FIELD_STICKER_EMOJIS = "emojis"
    private const val FIELD_STICKER_ACCESSIBILITY_TEXT = "accessibility_text"
    private const val FIELD_STICKER_AUDIO_FILE = "audio_file"
    private const val FIELD_STICKER_AUDIO_START = "audio_start_ms"
    private const val FIELD_STICKER_AUDIO_DURATION = "audio_duration_ms"

    fun parseStickerPacks(inputStream: InputStream): List<StickerPack> =
        JsonReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            readStickerPacks(reader)
        }

    private fun readStickerPacks(reader: JsonReader): List<StickerPack> {
        val packs = mutableListOf<StickerPack>()
        var playStoreLink: String? = null
        var appStoreLink: String? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "android_play_store_link" -> playStoreLink = reader.nextString()
                "ios_app_store_link" -> appStoreLink = reader.nextString()
                "sticker_packs" -> {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        packs.add(readStickerPack(reader))
                    }
                    reader.endArray()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (packs.isEmpty()) throw IllegalStateException("sticker pack list cannot be empty")
        packs.forEach {
            it.androidPlayStoreLink = playStoreLink
            it.iosAppStoreLink = appStoreLink
        }
        return packs
    }

    private fun readStickerPack(reader: JsonReader): StickerPack {
        var identifier: String? = null
        var name: String? = null
        var publisher: String? = null
        var trayImageFile: String? = null
        var publisherEmail: String? = null
        var publisherWebsite: String? = null
        var privacyPolicyWebsite: String? = null
        var licenseAgreementWebsite: String? = null
        var imageDataVersion = "1"
        var avoidCache = false
        var animated = false
        var stickers: List<Sticker>? = null

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "identifier" -> identifier = reader.nextString()
                "name" -> name = reader.nextString()
                "publisher" -> publisher = reader.nextString()
                "tray_image_file" -> trayImageFile = reader.nextString()
                "publisher_email" -> publisherEmail = reader.nextString()
                "publisher_website" -> publisherWebsite = reader.nextString()
                "privacy_policy_website" -> privacyPolicyWebsite = reader.nextString()
                "license_agreement_website" -> licenseAgreementWebsite = reader.nextString()
                "image_data_version" -> imageDataVersion = reader.nextString()
                "avoid_cache" -> avoidCache = reader.nextBoolean()
                "animated_sticker_pack" -> animated = reader.nextBoolean()
                "stickers" -> stickers = readStickers(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (TextUtils.isEmpty(identifier) || TextUtils.isEmpty(name) ||
            TextUtils.isEmpty(publisher) || TextUtils.isEmpty(trayImageFile)
        ) {
            throw IllegalStateException("identifier, name, publisher and tray_image_file are required")
        }
        if (identifier!!.contains("..") || identifier!!.contains("/")) {
            throw IllegalStateException("identifier should not contain .. or /")
        }
        if (TextUtils.isEmpty(imageDataVersion)) {
            throw IllegalStateException("image_data_version cannot be empty")
        }
        if (stickers.isNullOrEmpty()) throw IllegalStateException("sticker list is empty")

        return StickerPack(
            identifier!!, name!!, publisher!!, trayImageFile!!,
            publisherEmail, publisherWebsite, privacyPolicyWebsite, licenseAgreementWebsite,
            imageDataVersion, avoidCache, animated
        ).also { it.setStickers(stickers!!) }
    }

    private fun readStickers(reader: JsonReader): List<Sticker> {
        val stickers = mutableListOf<Sticker>()

        reader.beginArray()
        while (reader.hasNext()) {
            var imageFile: String? = null
            var accessibilityText: String? = null
            var audioFile: String? = null
            var audioStart = 0L
            var audioDuration = 0L
            val emojis = mutableListOf<String>()

            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    FIELD_STICKER_IMAGE_FILE -> imageFile = reader.nextString()
                    FIELD_STICKER_ACCESSIBILITY_TEXT -> accessibilityText = reader.nextString()
                    FIELD_STICKER_AUDIO_FILE -> audioFile = reader.nextString()
                    FIELD_STICKER_AUDIO_START -> audioStart = reader.nextLong()
                    FIELD_STICKER_AUDIO_DURATION -> audioDuration = reader.nextLong()
                    FIELD_STICKER_EMOJIS -> {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            val emoji = reader.nextString()
                            if (!TextUtils.isEmpty(emoji)) emojis.add(emoji)
                        }
                        reader.endArray()
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()

            if (TextUtils.isEmpty(imageFile)) {
                throw IllegalStateException("sticker image_file cannot be empty")
            }
            if (!imageFile!!.endsWith(".webp")) {
                throw IllegalStateException("sticker images must be WebP files: $imageFile")
            }
            if (imageFile!!.contains("..") || imageFile!!.contains("/")) {
                throw IllegalStateException("sticker file name cannot contain .. or /: $imageFile")
            }
            if (!audioFile.isNullOrEmpty() && (audioFile.contains("..") || audioFile.contains("/"))) {
                throw IllegalStateException("audio file name cannot contain .. or /: $audioFile")
            }
            stickers.add(
                Sticker(imageFile!!, emojis, accessibilityText, audioFile, audioStart, audioDuration)
            )
        }
        reader.endArray()
        return stickers
    }
}
