package com.ejemplo.stickersparawhatsapp

enum class HerramientaEditor { PINCEL, TEXTO, EMOJI, RECTANGULO, CIRCULO }

sealed class CapaEditor {

    data class Trazo(
        val color: Int,
        val grosor: Float,
        val puntos: List<Pair<Float, Float>>
    ) : CapaEditor()

    data class Texto(
        val contenido: String,
        val x: Float,
        val y: Float,
        val color: Int,
        val tamano: Float
    ) : CapaEditor()

    data class Forma(
        val circulo: Boolean,
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val color: Int,
        val grosor: Float
    ) : CapaEditor()
}
