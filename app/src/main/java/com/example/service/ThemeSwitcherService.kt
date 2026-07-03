package com.example.service

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.viewmodel.PremiumTheme

/**
 * A highly responsive Theme Switcher Service mimicking dynamic CSS variable systems in Compose.
 * Enables switching between 'Sophisticated Dark' and 'Clean Light' themes instantly without page/screen reloads.
 */
class ThemeSwitcherService {
    var isDarkModeActive by mutableStateOf(true)
    var currentPremiumTheme by mutableStateOf(PremiumTheme.SOPHISTICATED_DARK)

    // Dynamic colors representing custom CSS variables
    val background: Color
        get() = if (isDarkModeActive) {
            when (currentPremiumTheme) {
                PremiumTheme.SOPHISTICATED_DARK -> Color(0xFF0B2545)
                PremiumTheme.EMERALD_VELVET -> Color(0xFF072216)
                PremiumTheme.COSMIC_CHARCOAL -> Color(0xFF121212)
                PremiumTheme.ROYAL_AMETHYST -> Color(0xFF120B1E)
            }
        } else {
            Color(0xFFF5F7FA) // Clean Light Background
        }

    val surface: Color
        get() = if (isDarkModeActive) {
            when (currentPremiumTheme) {
                PremiumTheme.SOPHISTICATED_DARK -> Color(0xFF134074)
                PremiumTheme.EMERALD_VELVET -> Color(0xFF0E3A24)
                PremiumTheme.COSMIC_CHARCOAL -> Color(0xFF1E1E1E)
                PremiumTheme.ROYAL_AMETHYST -> Color(0xFF1D112E)
            }
        } else {
            Color(0xFFFFFFFF) // Clean Light Surface
        }

    val textPrimary: Color
        get() = if (isDarkModeActive) Color(0xFFFFFFFF) else Color(0xFF1A2233)

    val textMuted: Color
        get() = if (isDarkModeActive) Color(0x99FFFFFF) else Color(0xFF6B7280)

    val primaryAccent: Color
        get() = if (isDarkModeActive) {
            when (currentPremiumTheme) {
                PremiumTheme.ROYAL_AMETHYST -> Color(0xFFDFB5FF)
                else -> Color(0xFFD4A017) // Gold
            }
        } else {
            Color(0xFF0B2545) // Deep Navy for light primary
        }

    // Dynamic shadow and border dimensions mimicking CSS shadows
    val cardShadowElevation: Dp
        get() = if (isDarkModeActive) 2.dp else 6.dp

    val cardBorderWidth: Dp
        get() = if (isDarkModeActive) 1.dp else 0.dp

    val cardBorderColor: Color
        get() = if (isDarkModeActive) {
            Color(0x1AFFFFFF) // subtle light border for dark cards
        } else {
            Color.Transparent
        }

    val glowColor: Color
        get() = if (isDarkModeActive) {
            when (currentPremiumTheme) {
                PremiumTheme.EMERALD_VELVET -> Color(0x331E8E5A)
                PremiumTheme.ROYAL_AMETHYST -> Color(0x33DFB5FF)
                else -> Color(0x33D4A017)
            }
        } else {
            Color(0x1A000000)
        }

    /**
     * Instantly toggle between Sophisticated Dark and Clean Light.
     */
    fun toggleTheme() {
        isDarkModeActive = !isDarkModeActive
    }

    /**
     * Set specific dark premium theme.
     */
    fun selectPremiumTheme(theme: PremiumTheme) {
        currentPremiumTheme = theme
        isDarkModeActive = true
    }
}

// CompositionLocal to easily access the Theme Switcher Service down the UI tree
val LocalThemeSwitcher = staticCompositionLocalOf { ThemeSwitcherService() }
