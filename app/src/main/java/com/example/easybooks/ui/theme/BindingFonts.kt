package com.example.easybooks.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.isSpecified
import androidx.core.content.res.ResourcesCompat
import com.example.easybooks.R
import com.example.easybooks.data.BindingFont
import java.util.EnumMap

/**
 * Die sechs Schriften des Buchbinders (issue #58): für die Prägung auf dem Deckel und für den Titel
 * des Buchs in der App. Fünf liegen der App bei, die Schreibmaschine bringt Android mit.
 */
internal object BindingFonts {

    /** Schrift für Texte der Oberfläche. */
    fun family(font: BindingFont): FontFamily = when (font) {
        BindingFont.FELL_SC -> FellEnglishSc
        BindingFont.ALEGREYA -> Alegreya
        BindingFont.TYPEWRITER -> typewriter
        BindingFont.TANGERINE -> Tangerine
        BindingFont.PINYON -> PinyonScript
        BindingFont.GREAT_VIBES -> GreatVibes
    }

    private val typewriter: FontFamily by lazy { FontFamily(Typeface.create("serif-monospace", Typeface.NORMAL)) }

    /**
     * Ausgleich für die optische Größe: Die Schreibschriften wirken bei gleicher Schriftgröße viel
     * kleiner, die Schreibmaschine breiter.
     */
    fun scale(font: BindingFont): Float = when (font) {
        BindingFont.TANGERINE -> 1.5f
        BindingFont.PINYON -> 1.25f
        BindingFont.GREAT_VIBES -> 1.35f
        BindingFont.TYPEWRITER -> 0.9f
        else -> 1f
    }

    /** Schrift zum Malen (Prägung auf dem Deckel). */
    fun typeface(context: Context, font: BindingFont): Typeface = synchronized(faces) {
        faces.getOrPut(font) {
            when (font) {
                BindingFont.FELL_SC -> ResourcesCompat.getFont(context, R.font.im_fell_english_sc)
                BindingFont.ALEGREYA -> ResourcesCompat.getFont(context, R.font.alegreya)?.let {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) Typeface.create(it, 600, false) else it
                }
                BindingFont.TANGERINE -> ResourcesCompat.getFont(context, R.font.tangerine_bold)
                BindingFont.PINYON -> ResourcesCompat.getFont(context, R.font.pinyon_script)
                BindingFont.GREAT_VIBES -> ResourcesCompat.getFont(context, R.font.great_vibes)
                BindingFont.TYPEWRITER -> Typeface.create("serif-monospace", Typeface.NORMAL)
            } ?: Typeface.SERIF
        }
    }

    private val faces = EnumMap<BindingFont, Typeface>(BindingFont::class.java)

    /** Name der Schrift im Buchbinder. */
    fun label(font: BindingFont): Int = when (font) {
        BindingFont.FELL_SC -> R.string.font_fell_sc
        BindingFont.ALEGREYA -> R.string.font_alegreya
        BindingFont.TYPEWRITER -> R.string.font_typewriter
        BindingFont.TANGERINE -> R.string.font_tangerine
        BindingFont.PINYON -> R.string.font_pinyon
        BindingFont.GREAT_VIBES -> R.string.font_great_vibes
    }
}

/**
 * [this] in der Buchschrift [font], optisch so groß wie vorher. Die Zeilenhöhe bleibt, damit die
 * Karten in der Bibliothek gleich hoch sind.
 */
internal fun TextStyle.inBookFont(font: BindingFont): TextStyle {
    val scale = BindingFonts.scale(font)
    return copy(fontFamily = BindingFonts.family(font), fontSize = if (fontSize.isSpecified) fontSize * scale else fontSize)
}
