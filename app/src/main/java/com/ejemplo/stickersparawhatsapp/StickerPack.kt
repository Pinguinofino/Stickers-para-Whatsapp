package com.ejemplo.stickersparawhatsapp

import android.os.Parcel
import android.os.Parcelable

class StickerPack(
    val identifier: String,
    val name: String,
    val publisher: String,
    val trayImageFile: String,
    val publisherEmail: String?,
    val publisherWebsite: String?,
    val privacyPolicyWebsite: String?,
    val licenseAgreementWebsite: String?,
    val imageDataVersion: String,
    val avoidCache: Boolean,
    val animatedStickerPack: Boolean
) : Parcelable {

    var androidPlayStoreLink: String? = null
    var iosAppStoreLink: String? = null
    var isWhitelisted: Boolean = false

    private var stickers: List<Sticker> = emptyList()
    private var totalSize: Long = 0

    fun setStickers(value: List<Sticker>) {
        stickers = value
        totalSize = value.sumOf { it.size }
    }

    fun getStickers(): List<Sticker> = stickers

    fun getTotalSize(): Long = totalSize

    private constructor(parcel: Parcel) : this(
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString() ?: "",
        parcel.readString(),
        parcel.readString(),
        parcel.readString(),
        parcel.readString(),
        parcel.readString() ?: "1",
        parcel.readByte() != 0.toByte(),
        parcel.readByte() != 0.toByte()
    ) {
        iosAppStoreLink = parcel.readString()
        stickers = parcel.createTypedArrayList(Sticker.CREATOR) ?: emptyList()
        totalSize = parcel.readLong()
        androidPlayStoreLink = parcel.readString()
        isWhitelisted = parcel.readByte() != 0.toByte()
    }

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(identifier)
        dest.writeString(name)
        dest.writeString(publisher)
        dest.writeString(trayImageFile)
        dest.writeString(publisherEmail)
        dest.writeString(publisherWebsite)
        dest.writeString(privacyPolicyWebsite)
        dest.writeString(licenseAgreementWebsite)
        dest.writeString(imageDataVersion)
        dest.writeByte(if (avoidCache) 1 else 0)
        dest.writeByte(if (animatedStickerPack) 1 else 0)
        dest.writeString(iosAppStoreLink)
        dest.writeTypedList(stickers)
        dest.writeLong(totalSize)
        dest.writeString(androidPlayStoreLink)
        dest.writeByte(if (isWhitelisted) 1 else 0)
    }

    companion object {
        @JvmField
        val CREATOR = object : Parcelable.Creator<StickerPack> {
            override fun createFromParcel(source: Parcel): StickerPack = StickerPack(source)

            override fun newArray(size: Int): Array<StickerPack?> = arrayOfNulls(size)
        }
    }
}
