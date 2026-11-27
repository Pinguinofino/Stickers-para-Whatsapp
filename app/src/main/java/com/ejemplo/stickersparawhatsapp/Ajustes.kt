package com.ejemplo.stickersparawhatsapp

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PorterDuff
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView

object Ajustes {

    const val ARCHIVO = "pixelhub_ajustes"
    const val NOMBRE = "nombre_app_personalizado"
    const val TEMA = "tema"
    const val ACENTO = "acento"
    const val TAMANO = "tamano_texto"
    const val COLUMNAS = "columnas"
    const val MOSTRAR_AUDIO = "mostrar_audio"
    const val COMPACTO = "modo_compacto"
    const val URL_INICIO = "url_inicio"
    const val CALIDAD = "calidad_ytdlp"
    const val CONFIRMAR_DESCARGAS = "confirmar_descargas"
    const val SERVIDOR = "servidor_comunidad"

    private const val DEFECTO_URL_INICIO = "https://www.youtube.com"
    private const val DEFECTO_SERVIDOR = "https://github.com/Pinguinofino/Stickers-para-Whatsapp"

    fun prefs(contexto: Context) = contexto.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun nombre(contexto: Context): String =
        prefs(contexto).getString(NOMBRE, contexto.getString(R.string.nombre_app))?.takeIf { it.isNotBlank() }
            ?: contexto.getString(R.string.nombre_app)

    fun esOscuro(contexto: Context): Boolean {
        return when (prefs(contexto).getString(TEMA, "claro")) {
            "oscuro" -> true
            "auto" -> (contexto.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            else -> false
        }
    }

    fun colorAcento(contexto: Context): Int {
        val color = when (prefs(contexto).getString(ACENTO, "naranja")) {
            "azul" -> R.color.acento_azul
            "verde" -> R.color.acento_verde
            "morado" -> R.color.acento_morado
            "rosa" -> R.color.acento_rosa
            "rojo" -> R.color.acento_rojo
            else -> R.color.acento_naranja
        }
        return contexto.resources.getColor(color, contexto.theme)
    }

    fun escalaTexto(contexto: Context): Float = when (prefs(contexto).getString(TAMANO, "normal")) {
        "pequeno" -> 0.9f
        "grande" -> 1.15f
        else -> 1f
    }

    fun columnas(contexto: Context): Int = when (prefs(contexto).getString(COLUMNAS, "3")) {
        "2" -> 2
        "4" -> 4
        else -> 3
    }

    fun mostrarAudio(contexto: Context): Boolean = prefs(contexto).getBoolean(MOSTRAR_AUDIO, true)

    fun compacto(contexto: Context): Boolean = prefs(contexto).getBoolean(COMPACTO, false)

    fun urlInicio(contexto: Context): String =
        normalizarUrl(prefs(contexto).getString(URL_INICIO, DEFECTO_URL_INICIO), DEFECTO_URL_INICIO)

    fun servidor(contexto: Context): String =
        normalizarUrl(prefs(contexto).getString(SERVIDOR, DEFECTO_SERVIDOR), DEFECTO_SERVIDOR)

    fun calidad(contexto: Context): String = prefs(contexto).getString(CALIDAD, "mejor") ?: "mejor"

    fun confirmarDescargas(contexto: Context): Boolean = prefs(contexto).getBoolean(CONFIRMAR_DESCARGAS, true)

    fun firma(contexto: Context): String {
        val p = prefs(contexto)
        return listOf(
            nombre(contexto),
            p.getString(TEMA, "claro"),
            p.getString(ACENTO, "naranja"),
            p.getString(TAMANO, "normal"),
            p.getString(COLUMNAS, "3"),
            p.getBoolean(MOSTRAR_AUDIO, true),
            p.getBoolean(COMPACTO, false)
        ).joinToString("|")
    }

    fun normalizarUrl(valor: String?, defecto: String = DEFECTO_URL_INICIO): String {
        val limpio = valor?.trim().orEmpty()
        if (limpio.isEmpty()) return defecto
        if (limpio.startsWith("http://") || limpio.startsWith("https://")) return limpio
        return "https://$limpio"
    }

    fun aplicarTema(actividad: Activity) {
        val tema = prefs(actividad).getString(TEMA, "claro")
        val oscuro = tema == "oscuro" || (tema == "auto" &&
            (actividad.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
        actividad.setTheme(if (oscuro) R.style.TemaOscuro else R.style.TemaClaro)
    }

    fun aplicarInterfaz(actividad: Activity, raiz: View) {
        actividad.title = nombre(actividad)
        val acento = colorAcento(actividad)
        val oscurecido = oscurecer(acento)
        actividad.window.statusBarColor = oscurecido
        actividad.window.navigationBarColor = oscurecido
        val fondo = if (esOscuro(actividad)) R.color.fondo_oscuro else R.color.crema
        raiz.setBackgroundColor(actividad.resources.getColor(fondo, actividad.theme))
        if (raiz is ViewGroup) {
            for (indice in 0 until raiz.childCount) aplicarVista(raiz.getChildAt(indice))
        } else {
            aplicarVista(raiz)
        }
    }

    fun aplicarVista(vista: View) {
        val contexto = vista.context
        val acento = colorAcento(contexto)
        val oscuro = esOscuro(contexto)
        val factorTexto = escalaTexto(contexto)

        when (vista) {
            is Button -> {
                vista.background?.mutate()?.setColorFilter(acento, PorterDuff.Mode.SRC_IN)
                vista.setTextColor(Color.WHITE)
            }
            is EditText -> {
                vista.setTextColor(if (oscuro) contexto.resources.getColor(R.color.texto_claro, contexto.theme)
                else contexto.resources.getColor(R.color.hierro, contexto.theme))
                vista.setHintTextColor(contexto.resources.getColor(R.color.texto_suave, contexto.theme))
            }
            is TextView -> {
                val original = (vista.getTag(R.id.ajuste_texto_original) as? Float)
                    ?: (vista.textSize / vista.resources.displayMetrics.scaledDensity).also {
                        vista.setTag(R.id.ajuste_texto_original, it)
                    }
                vista.textSize = original * factorTexto
                vista.setTextColor(
                    if (vista.tag == "acento") acento
                    else if (oscuro) contexto.resources.getColor(R.color.texto_claro, contexto.theme)
                    else vista.textColors.defaultColor
                )
            }
            is ProgressBar -> {
                vista.indeterminateDrawable?.mutate()?.setColorFilter(acento, PorterDuff.Mode.SRC_IN)
                vista.progressDrawable?.mutate()?.setColorFilter(acento, PorterDuff.Mode.SRC_IN)
            }
        }

        if (oscuro && vista !is Button && vista.background != null) {
            vista.background?.mutate()?.setColorFilter(
                contexto.resources.getColor(R.color.tarjeta_oscura, contexto.theme),
                PorterDuff.Mode.SRC_IN
            )
        }

        if (compacto(contexto)) {
            val original = (vista.getTag(R.id.ajuste_padding_original) as? Int)
                ?: (vista.paddingStart shl 24) or (vista.paddingTop shl 16) or (vista.paddingEnd shl 8) or vista.paddingBottom
            vista.setTag(R.id.ajuste_padding_original, original)
            val factor = 0.65f
            vista.setPadding(
                ((original shr 24) and 0xFF).times(factor).toInt(),
                ((original shr 16) and 0xFF).times(factor).toInt(),
                ((original shr 8) and 0xFF).times(factor).toInt(),
                (original and 0xFF).times(factor).toInt()
            )
        }

        if (vista is ViewGroup) {
            for (indice in 0 until vista.childCount) aplicarVista(vista.getChildAt(indice))
        }
    }

    private fun oscurecer(color: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[2] = (hsv[2] * 0.78f).coerceIn(0f, 1f)
        return Color.HSVToColor(hsv)
    }
}
