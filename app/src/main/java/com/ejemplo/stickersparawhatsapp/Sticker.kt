package com.ejemplo.stickersparawhatsapp

import android.os.Parcel
import android.os.Parcelable

class Sticker(
    val imageFileName: String,
    val emojis: List<String>,
    val accessibilityText: String?,
    val audioFileName: String? = null,
    val audioStartMs: Long = 0,
    val audioDurationMs: Long = 0
) : Parcelable {

    var size: Long = 0

    private constructor(parcel: Parcel) : this(
        parcel.readString() ?: "",
        parcel.createStringArrayList() ?: emptyList(),
        parcel.readString(),
        parcel.readString(),
        parcel.readLong(),
        parcel.readLong()
    ) {
        size = parcel.readLong()
    }

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(imageFileName)
        dest.writeStringList(emojis)
        dest.writeString(accessibilityText)
        dest.writeString(audioFileName)
        dest.writeLong(audioStartMs)
        dest.writeLong(audioDurationMs)
        dest.writeLong(size)
    }

    companion object {
        @JvmField
        val CREATOR = object : Parcelable.Creator<Sticker> {
            override fun createFromParcel(source: Parcel): Sticker = Sticker(source)

            override fun newArray(size: Int): Array<Sticker?> = arrayOfNulls(size)
        }
    }
}
