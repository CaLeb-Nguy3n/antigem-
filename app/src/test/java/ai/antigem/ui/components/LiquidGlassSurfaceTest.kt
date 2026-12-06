package ai.antigem.ui.components

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassSurfaceTest {

    @Test
    fun baseAlphaTiersIncreaseOnOlderApisAndWallpaper() {
        val api33 = liquidGlassBaseAlpha(isDark = true, hasWallpaper = false, apiLevel = 33)
        val api31 = liquidGlassBaseAlpha(isDark = true, hasWallpaper = false, apiLevel = 31)
        val api24 = liquidGlassBaseAlpha(isDark = true, hasWallpaper = false, apiLevel = 24)
        assertTrue("API 24-30 fallback should be more opaque than API 33+", api24 > api33)
        assertTrue("API 31-32 should sit between API 33+ and API 24-30", api31 in api33..api24)

        val withWallpaper = liquidGlassBaseAlpha(isDark = false, hasWallpaper = true, apiLevel = 33)
        val withoutWallpaper = liquidGlassBaseAlpha(isDark = false, hasWallpaper = false, apiLevel = 33)
        assertTrue("Wallpaper mode should raise opacity floor for legibility", withWallpaper > withoutWallpaper)
        assertTrue("Opacity stays bounded", withWallpaper <= 0.96f)

        val realBlurAlpha = liquidGlassBackdropTintAlpha(isDark = true, hasWallpaper = false, hasRealBlur = true, apiLevel = 34)
        val fallbackAlpha = liquidGlassBackdropTintAlpha(isDark = true, hasWallpaper = false, hasRealBlur = false, apiLevel = 29)
        assertTrue("Real backdrop blur tint should be more translucent than opaque fallback", realBlurAlpha < fallbackAlpha)
        assertTrue("Real backdrop blur tint should remain readable (>= 0.50f)", realBlurAlpha >= 0.50f)
    }

    @Test
    fun glassContrastGuardMeetsWcagAa() {
        val darkCard = Color(0xFF1F1E1D)
        val whiteText = Color(0xFFF5F4F0)
        val brightWallpaper = Color(0xFFE8F1FA)
        val safeAlpha = ensureGlassContrastAlpha(
            baseTint = darkCard,
            desiredAlpha = 0.65f,
            contentColor = whiteText,
            backdropColor = brightWallpaper,
            minContrast = 4.5f
        )
        val composited = darkCard.copy(alpha = safeAlpha).compositeOver(brightWallpaper)
        val ratio = wcagContrastRatio(whiteText, composited)
        assertTrue("Expected WCAG AA >= 4.5 contrast, got $ratio", ratio >= 4.5f)
    }

    @Test
    fun motionSpecsRespectReducedMotion() {
        assertTrue(LiquidGlassMotion.panelSpec<Float>(reducedMotion = true) is SnapSpec)
        assertTrue(LiquidGlassMotion.pillSpec<Float>(reducedMotion = true) is SnapSpec)
        assertTrue(LiquidGlassMotion.screenSpec(reducedMotion = true) is SnapSpec)
        assertTrue(LiquidGlassMotion.sizeSpec(reducedMotion = true) is SnapSpec)

        assertTrue(LiquidGlassMotion.panelSpec<Float>(reducedMotion = false) is SpringSpec)
        assertTrue(LiquidGlassMotion.pillSpec<Float>(reducedMotion = false) is SpringSpec)
        assertTrue(LiquidGlassMotion.screenSpec(reducedMotion = false) is SpringSpec)
        assertTrue(LiquidGlassMotion.sizeSpec(reducedMotion = false) is SpringSpec)
    }
}
