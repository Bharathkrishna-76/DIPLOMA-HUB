package com.diplomastudyhub.core.theme

import androidx.compose.ui.graphics.Color

// Full 50–950 Shade System for Diploma Study Hub Design Library
object NavyScale {
    val S50 = Color(0xFFF0F5FC)
    val S100 = Color(0xFFD8E6F8)
    val S200 = Color(0xFFB3CFF1)
    val S300 = Color(0xFF83B1E7)
    val S400 = Color(0xFF4F8AD8)
    val S500 = Color(0xFF2866BC)
    val S600 = Color(0xFF1D4E89)
    val S700 = Color(0xFF133A68)
    val S800 = Color(0xFF0C2947)
    val S900 = Color(0xFF0B2545)
    val S950 = Color(0xFF061529)
}

object AmberScale {
    val S50 = Color(0xFFFFF8EC)
    val S100 = Color(0xFFFFEACC)
    val S200 = Color(0xFFFED496)
    val S300 = Color(0xFFF3B764)
    val S400 = Color(0xFFE59A38)
    val S500 = Color(0xFFC97A16)
    val S600 = Color(0xFFA8610E)
    val S700 = Color(0xFF834A0B)
    val S800 = Color(0xFF5E3905)
    val S900 = Color(0xFF3E2200)
    val S950 = Color(0xFF261400)
}

object TealScale {
    val S50 = Color(0xFFECFBF6)
    val S100 = Color(0xFFC9F2E7)
    val S200 = Color(0xFF9BE4D1)
    val S300 = Color(0xFF78D6BE)
    val S400 = Color(0xFF3EB699)
    val S500 = Color(0xFF1F8F76)
    val S600 = Color(0xFF1B6B5A)
    val S700 = Color(0xFF105446)
    val S800 = Color(0xFF005141)
    val S900 = Color(0xFF00382C)
    val S950 = Color(0xFF00211A)
}

object NeutralScale {
    val S50 = Color(0xFFFAF9F6)
    val S100 = Color(0xFFF6F4EE)
    val S200 = Color(0xFFF0EDE5)
    val S300 = Color(0xFFE7E3D9)
    val S400 = Color(0xFFD5D0C5)
    val S500 = Color(0xFF8C97A6)
    val S600 = Color(0xFF747D88)
    val S700 = Color(0xFF475261)
    val S800 = Color(0xFF2B3D54)
    val S900 = Color(0xFF131E2E)
    val S950 = Color(0xFF080E16)
}

object ErrorScale {
    val S50 = Color(0xFFFFF1F0)
    val S100 = Color(0xFFFFDAD6)
    val S200 = Color(0xFFFFB4AB)
    val S300 = Color(0xFFF28B82)
    val S400 = Color(0xFFE05A54)
    val S500 = Color(0xFFC43B3B)
    val S600 = Color(0xFFB82B2B)
    val S700 = Color(0xFF93000A)
    val S800 = Color(0xFF690005)
    val S900 = Color(0xFF410002)
    val S950 = Color(0xFF280001)
}

// Brand & Semantic Tokens
val BrandLogoCanvas = NavyScale.S800
val AcademicNavy = NavyScale.S900
val AcademicNavyLight = NavyScale.S600
val AcademicNavyContainer = NavyScale.S100
val OnAcademicNavyContainer = NavyScale.S950

val AcademicAmber = AmberScale.S500
val AcademicAmberBright = AmberScale.S400
val AcademicAmberContainer = AmberScale.S100
val OnAcademicAmberContainer = AmberScale.S900

val ScholarTeal = TealScale.S600
val ScholarTealContainer = TealScale.S100
val OnScholarTealContainer = TealScale.S950

val StatusApproved = Color(0xFF1B7A4B)
val StatusPending = AmberScale.S500
val StatusRejected = ErrorScale.S500
val StatusArchived = Color(0xFF5D6B7C)

// Light Surfaces
val LightBackground = NeutralScale.S100
val LightSurface = NeutralScale.S100
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = NeutralScale.S50
val LightSurfaceContainer = NeutralScale.S200
val LightSurfaceContainerHigh = NeutralScale.S300
val LightOutline = NeutralScale.S600
val LightOutlineVariant = NeutralScale.S400
val LightOnBackground = Color(0xFF131B26)
val LightOnSurfaceVariant = NeutralScale.S700

// Dark Surfaces
val DarkBackground = Color(0xFF0C141F)
val DarkSurface = Color(0xFF0C141F)
val DarkSurfaceContainerLowest = NeutralScale.S950
val DarkSurfaceContainerLow = NeutralScale.S900
val DarkSurfaceContainer = Color(0xFF18263A)
val DarkSurfaceContainerHigh = Color(0xFF21324B)
val DarkPrimary = Color(0xFF9AC5F8)
val DarkOnPrimary = Color(0xFF042244)
val DarkPrimaryContainer = NavyScale.S700
val DarkOnPrimaryContainer = NavyScale.S100
val DarkSecondary = AmberScale.S300
val DarkOnSecondary = Color(0xFF432700)
val DarkSecondaryContainer = AmberScale.S800
val DarkOnSecondaryContainer = AmberScale.S100
val DarkTertiary = TealScale.S300
val DarkOnTertiary = TealScale.S900
val DarkTertiaryContainer = TealScale.S800
val DarkOnTertiaryContainer = TealScale.S100
val DarkOutline = NeutralScale.S500
val DarkOutlineVariant = NeutralScale.S800
val DarkOnBackground = Color(0xFFEAECEF)
val DarkOnSurfaceVariant = Color(0xFFB5C0CE)

val ErrorLight = ErrorScale.S600
val ErrorContainerLight = ErrorScale.S100
val OnErrorContainerLight = ErrorScale.S900
val ErrorDark = ErrorScale.S200
val ErrorContainerDark = ErrorScale.S700
val OnErrorContainerDark = ErrorScale.S100
