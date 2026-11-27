package com.ejemplo.stickersparawhatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import java.util.ArrayDeque
import kotlin.math.min

class LienzoEditor @JvmOverloads constructor(
    contexto: Context,
    atributos: AttributeSet? = null
) : View(contexto, atributos) {

    var base: Bitmap? = null
    var herramienta: HerramientaEditor = HerramientaEditor.PINCEL
    var color: Int = Color.BLACK
    var grosor: Float = 16f
    var alPedirTexto: ((Float, Float) -> Unit)? = null

    private val capas = mutableListOf<CapaEditor>()
    private val deshechas = ArrayDeque<List<CapaEditor>>()
    private val rehechas = ArrayDeque<List<CapaEditor>>()
    private var trazo: MutableList<Pair<Float, Float>>? = null
    private var forma: CapaEditor.Forma? = null

    private val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val relleno = Paint(Paint.ANTI_ALIAS_FLAG)
    private val claro = Paint().apply { color = 0x22FFFFFF.toInt() }

    val numeroCapas: Int get() = capas.size

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        dibujarFondo(canvas)
        dibujarContenido(canvas)
    }

    private fun dibujarFondo(canvas: Canvas) {
        val paso = 32f
        var y = 0f
        while (y < height) {
            var x = 0f
            while (x < width) {
                canvas.drawRect(x, y, x + paso, y + paso, claro)
                x += paso * 2
            }
            y += paso * 2
        }
    }

    private fun dibujarContenido(canvas: Canvas) {
        base?.let { bitmap ->
            val escala = min(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
            val ancho = bitmap.width * escala
            val alto = bitmap.height * escala
            canvas.drawBitmap(bitmap, (width - ancho) / 2f, (height - alto) / 2f, relleno)
        }
        capas.forEach { dibujarCapa(canvas, it) }
        trazo?.let { if (it.isNotEmpty()) dibujarCapa(canvas, CapaEditor.Trazo(color, grosor, it)) }
        forma?.let { dibujarCapa(canvas, it) }
    }

    private fun dibujarCapa(canvas: Canvas, capa: CapaEditor) {
        when (capa) {
            is CapaEditor.Trazo -> {
                pincel.color = capa.color
                pincel.strokeWidth = capa.grosor
                if (capa.puntos.size == 1) {
                    val punto = capa.puntos[0]
                    canvas.drawPoint(punto.first, punto.second, pincel)
                } else {
                    for (i in 1 until capa.puntos.size) {
                        val anterior = capa.puntos[i - 1]
                        val actual = capa.puntos[i]
                        canvas.drawLine(anterior.first, anterior.second, actual.first, actual.second, pincel)
                    }
                }
            }
            is CapaEditor.Texto -> {
                relleno.color = capa.color
                relleno.textSize = capa.tamano
                relleno.textAlign = Paint.Align.CENTER
                canvas.drawText(capa.contenido, capa.x, capa.y, relleno)
            }
            is CapaEditor.Forma -> {
                pincel.color = capa.color
                pincel.strokeWidth = capa.grosor
                val rect = RectF(
                    min(capa.x1, capa.x2), min(capa.y1, capa.y2),
                    kotlin.math.max(capa.x1, capa.x2), kotlin.math.max(capa.y1, capa.y2)
                )
                if (capa.circulo) canvas.drawOval(rect, pincel) else canvas.drawRect(rect, pincel)
            }
        }
    }

    override fun onTouchEvent(evento: MotionEvent): Boolean {
        val x = evento.x
        val y = evento.y
        when (evento.actionMasked) {
            MotionEvent.ACTION_DOWN -> when (herramienta) {
                HerramientaEditor.PINCEL -> {
                    guardarEstado()
                    trazo = mutableListOf(x to y)
                }
                HerramientaEditor.TEXTO, HerramientaEditor.EMOJI -> alPedirTexto?.invoke(x, y)
                HerramientaEditor.RECTANGULO, HerramientaEditor.CIRCULO -> {
                    guardarEstado()
                    forma = CapaEditor.Forma(
                        herramienta == HerramientaEditor.CIRCULO, x, y, x, y, color, grosor
                    )
                }
            }
            MotionEvent.ACTION_MOVE -> {
                trazo?.add(x to y)
                forma = forma?.copy(x2 = x, y2 = y)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                trazo?.let { if (it.isNotEmpty()) capas.add(CapaEditor.Trazo(color, grosor, it.toList())) }
                forma?.let { capas.add(it) }
                trazo = null
                forma = null
                invalidate()
            }
        }
        return true
    }

    private fun guardarEstado() {
        deshechas.addLast(capas.toList())
        if (deshechas.size > 20) deshechas.removeFirst()
        rehechas.clear()
    }

    fun agregarTexto(contenido: String, x: Float, y: Float, emoji: Boolean) {
        if (contenido.isBlank()) return
        guardarEstado()
        capas.add(CapaEditor.Texto(contenido.trim(), x, y, color, if (emoji) 72f else 48f))
        invalidate()
    }

    fun deshacer() {
        val anterior = deshechas.pollLast() ?: return
        rehechas.addLast(capas.toList())
        capas.clear()
        capas.addAll(anterior)
        invalidate()
    }

    fun rehacer() {
        val siguiente = rehechas.pollLast() ?: return
        deshechas.addLast(capas.toList())
        capas.clear()
        capas.addAll(siguiente)
        invalidate()
    }

    fun borrarUltima() {
        if (capas.isEmpty()) return
        guardarEstado()
        capas.removeAt(capas.size - 1)
        invalidate()
    }

    fun exportar(): Bitmap {
        val resultado = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val lienzo = Canvas(resultado)
        val ancho = width.coerceAtLeast(1)
        val alto = height.coerceAtLeast(1)
        lienzo.scale(512f / ancho, 512f / alto)
        dibujarContenido(lienzo)
        return resultado
    }
}
