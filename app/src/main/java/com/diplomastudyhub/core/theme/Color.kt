package com.diplomastudyhub.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Full 50–950 Shade System
object IndigoScale {
    val S50 = Color(0xFFEEF2FF)
    val S100 = Color(0xFFE0E7FF)
    val S200 = Color(0xFFC7D2FE)
    val S300 = Color(0xFFA5B4FC)
    val S400 = Color(0xFF818CF8)
    val S500 = Color(0xFF6366F1)
    val S600 = Color(0xFF4F46E5)
    val S700 = Color(0xFF4338CA)
    val S800 = Color(0xFF3730A3)
    val S900 = Color(0xFF312E81)
    val S950 = Color(0xFF111135)
}

object VioletScale {
    val S50 = Color(0xFFF5F3FF)
    val S100 = Color(0xFFEDE9FE)
    val S200 = Color(0xFFDDD6FE)
    val S300 = Color(0xFFC4B5FD)
    val S400 = Color(0xFFA78BFA)
    val S500 = Color(0xFF8B5CF6)
    val S600 = Color(0xFF7C3AED)
    val S700 = Color(0xFF6D28D9)
    val S800 = Color(0xFF5B21B6)
    val S900 = Color(0xFF4C1D95)
    val S950 = Color(0xFF2E1065)
}

object CyanScale {
    val S50 = Color(0xFFECFEFF)
    val S100 = Color(0xFFCFFAFE)
    val S200 = Color(0xFFA5F3FC)
    val S300 = Color(0xFF67E8F9)
    val S400 = Color(0xFF22D3EE)
    val S500 = Color(0xFF06B6D4)
    val S600 = Color(0xFF0891B2)
    val S700 = Color(0xFF0E7490)
    val S800 = Color(0xFF155E75)
    val S900 = Color(0xFF164E63)
    val S950 = Color(0xFF083344)
}

object EmeraldScale {
    val S50 = Color(0xFFECFDF5)
    val S100 = Color(0xFFD1FAE5)
    val S200 = Color(0xFFA7F3D0)
    val S300 = Color(0xFF6EE7B7)
    val S400 = Color(0xFF34D399)
    val S500 = Color(0xFF10B981)
    val S600 = Color(0xFF059669)
    val S700 = Color(0xFF047857)
    val S800 = Color(0xFF065F46)
    val S900 = Color(0xFF064E3B)
    val S950 = Color(0xFF022C22)
}

object AmberScale {
    val S50 = Color(0xFFFFFBEB)
    val S100 = Color(0xFFFEF3C7)
    val S200 = Color(0xFFFDE68A)
    val S300 = Color(0xFFFCD34D)
    val S400 = Color(0xFFFBBF24)
    val S500 = Color(0xFFF59E0B)
    val S600 = Color(0xFFD97706)
    val S700 = Color(0xFFB45309)
    val S800 = Color(0xFF92400E)
    val S900 = Color(0xFF78350F)
    val S950 = Color(0xFF451A03)
}

object RoseScale {
    val S50 = Color(0xFFFFF1F2)
    val S100 = Color(0xFFFFE4E6)
    val S200 = Color(0xFFFECDD3)
    val S300 = Color(0xFFFDA4AF)
    val S400 = Color(0xFFFB7185)
    val S500 = Color(0xFFF43F5E)
    val S600 = Color(0xFFE11D48)
    val S700 = Color(0xFFBE123C)
    val S800 = Color(0xFF9F1239)
    val S900 = Color(0xFF881337)
    val S950 = Color(0xFF4C0519)
}

object SlateScale {
    val S50 = Color(0xFFF8FAFC)
    val S100 = Color(0xFFF1F5F9)
    val S200 = Color(0xFFE2E8F0)
    val S300 = Color(0xFFCBD5E1)
    val S400 = Color(0xFF94A3B8)
    val S500 = Color(0xFF64748B)
    val S600 = Color(0xFF475569)
    val S700 = Color(0xFF334155)
    val S800 = Color(0xFF1E293B)
    val S900 = Color(0xFF0F172A)
    val S950 = Color(0xFF070B1A)
}

// Legacy alias scales preserved for compatibility
val BrandLogoCanvas = IndigoScale.S950
val StatusApproved = EmeraldScale.S600
val StatusPending = AmberScale.S600
val StatusRejected = RoseScale.S600
val StatusArchived = SlateScale.S500

enum class AccentPalette(
    val displayName: String,
    val previewStart: Color,
    val previewEnd: Color,
) {
    AURORA("Aurora", IndigoScale.S600, VioletScale.S500),
    OCEAN("Ocean", CyanScale.S600, IndigoScale.S500),
    SUNSET("Sunset", RoseScale.S500, AmberScale.S500),
    EMERALD("Emerald", EmeraldScale.S600, CyanScale.S500);

    companion object {
        fun fromRaw(raw: String?): AccentPalette =
            entries.firstOrNull { it.name == raw } ?: AURORA
    }
}

@Immutable
data class DesignGradients(
    val hero: Brush,
    val primaryButton: Brush,
    val splash: Brush,
    val surfaceGlow: Brush,
    val cardBorder: Brush,
    val glassSurface: Color,
    val bentoNotes: List<Color>,
    val bentoPapers: List<Color>,
    val bentoLabs: List<Color>,
    val bentoSyllabus: List<Color>,
    val branchAccents: List<List<Color>>,
)

fun buildDesignGradients(palette: AccentPalette, darkTheme: Boolean): DesignGradients {
    val heroColors = when (palette) {
        AccentPalette.AURORA -> if (darkTheme) {
            listOf(Color(0xFF312E81), Color(0xFF5B21B6), Color(0xFF0E7490))
        } else {
            listOf(IndigoScale.S600, VioletScale.S600, CyanScale.S600)
        }

        AccentPalette.OCEAN -> if (darkTheme) {
            listOf(Color(0xFF0F3D5E), Color(0xFF0E7490), Color(0xFF1D4ED8))
        } else {
            listOf(CyanScale.S600, Color(0xFF2563EB), IndigoScale.S600)
        }

        AccentPalette.SUNSET -> if (darkTheme) {
            listOf(Color(0xFF881337), Color(0xFF9D174D), Color(0xFFB45309))
        } else {
            listOf(RoseScale.S500, Color(0xFFEC4899), AmberScale.S500)
        }

        AccentPalette.EMERALD -> if (darkTheme) {
            listOf(Color(0xFF064E3B), Color(0xFF047857), Color(0xFF0E7490))
        } else {
            listOf(EmeraldScale.S600, Color(0xFF0D9488), CyanScale.S600)
        }
    }

    val buttonColors = when (palette) {
        AccentPalette.AURORA -> listOf(IndigoScale.S600, VioletScale.S600)
        AccentPalette.OCEAN -> listOf(CyanScale.S600, IndigoScale.S600)
        AccentPalette.SUNSET -> listOf(RoseScale.S600, AmberScale.S600)
        AccentPalette.EMERALD -> listOf(EmeraldScale.S600, CyanScale.S600)
    }

    val borderColors = if (darkTheme) {
        listOf(
            heroColors.first().copy(alpha = 0.55f),
            heroColors.last().copy(alpha = 0.35f),
        )
    } else {
        listOf(
            heroColors.first().copy(alpha = 0.28f),
            heroColors.last().copy(alpha = 0.16f),
        )
    }

    return DesignGradients(
        hero = Brush.linearGradient(heroColors),
        primaryButton = Brush.horizontalGradient(buttonColors),
        splash = Brush.verticalGradient(
            listOf(
                Color(0xFF090A1F),
                BrandLogoCanvas,
                Color(0xFF1E1B4B),
            )
        ),
        surfaceGlow = if (darkTheme) {
            Brush.verticalGradient(
                listOf(
                    heroColors.first().copy(alpha = 0.22f),
                    Color.Transparent,
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    heroColors.first().copy(alpha = 0.08f),
                    Color.Transparent,
                )
            )
        },
        cardBorder = Brush.linearGradient(borderColors),
        glassSurface = if (darkTheme) Color(0xCC121A33) else Color(0xEBFFFFFF),
        bentoNotes = if (darkTheme) listOf(Color(0xFF3730A3), Color(0xFF5B21B6)) else listOf(IndigoScale.S500, VioletScale.S600),
        bentoPapers = if (darkTheme) listOf(Color(0xFF9F1239), Color(0xFFB45309)) else listOf(RoseScale.S500, AmberScale.S500),
        bentoLabs = if (darkTheme) listOf(Color(0xFF0E7490), Color(0xFF1D4ED8)) else listOf(CyanScale.S500, Color(0xFF3B82F6)),
        bentoSyllabus = if (darkTheme) listOf(Color(0xFF065F46), Color(0xFF0E7490)) else listOf(EmeraldScale.S500, CyanScale.S600),
        branchAccents = listOf(
            listOf(IndigoScale.S500, VioletScale.S500),
            listOf(CyanScale.S500, Color(0xFF2563EB)),
            listOf(RoseScale.S500, AmberScale.S500),
            listOf(EmeraldScale.S500, CyanScale.S500),
            listOf(VioletScale.S500, Color(0xFFEC4899)),
            listOf(AmberScale.S500, Color(0xFFEA580C)),
        ),
    )
}
