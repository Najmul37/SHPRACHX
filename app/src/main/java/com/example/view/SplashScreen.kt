package com.example.view

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Dynamic Google Fonts configuration for premium typography
private val provider = GoogleFont.Provider(
    "com.google.android.gms.fonts",
    "com.google.android.gms",
    R.array.com_google_android_gms_fonts_certs
)

private val SoraFont = GoogleFont("Sora")
private val ManropeFont = GoogleFont("Manrope")

val SoraFontFamily = FontFamily(
    Font(googleFont = SoraFont, fontProvider = provider, weight = FontWeight.SemiBold)
)

val ManropeFontFamily = FontFamily(
    Font(googleFont = ManropeFont, fontProvider = provider, weight = FontWeight.Medium)
)

@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit
) {
    // 1. Splash auto-dismiss timer (4.0 seconds total, holds and smoothly navigates)
    LaunchedEffect(Unit) {
        delay(3900)
        onDismiss()
    }

    // 2. Continuous extremely slow ambient drifting (only 2-3 pixels range)
    val infiniteTransition = rememberInfiniteTransition(label = "CloudAmbientFloating")
    val floatOffsetOne by infiniteTransition.animateFloat(
        initialValue = -1.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FloatOffsetOne"
    )
    val floatOffsetTwo by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FloatOffsetTwo"
    )
    val floatOffsetThree by infiniteTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FloatOffsetThree"
    )

    // 3. Animation timelines according to exact specifications:
    // 0.0s: Background appears.
    // 0.4s: Clouds slowly enter.
    // 1.3s: Clouds settle (0.9s duration: 0.4s to 1.3s).
    // 1.5s: Transparent Sprachix symbol fades in and scales from 85% to 100% (EaseOutCubic, 450ms).
    // 2.0s: Sprachix title fades in and slides upward about 16dp (EaseOut, 400ms).
    // 2.4s: Learn German Smarter subtitle fades in and slides upward about 10dp (350ms).
    val introProgress = remember { Animatable(0f) }
    val symbolAlpha = remember { Animatable(0f) }
    val symbolScale = remember { Animatable(0.85f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffset = remember { Animatable(16f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val subtitleOffset = remember { Animatable(10f) }

    // Clouds slowly enter: starts at 0.4s, settles at 1.3s (900ms duration)
    LaunchedEffect(Unit) {
        delay(400)
        introProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = EaseOutCubic)
        )
    }

    // Transparent Sprachix symbol: starts at 1.5s, ends at 1.95s (450ms duration)
    LaunchedEffect(Unit) {
        delay(1500)
        launch {
            symbolAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 450, easing = EaseOutCubic)
            )
        }
        launch {
            symbolScale.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 450, easing = EaseOutCubic)
            )
        }
    }

    // Sprachix title: starts at 2.0s, ends at 2.4s (400ms duration)
    LaunchedEffect(Unit) {
        delay(2000)
        launch {
            titleAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 400, easing = EaseOutCubic)
            )
        }
        launch {
            titleOffset.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 400, easing = EaseOutCubic)
            )
        }
    }

    // Learn German Smarter subtitle: starts at 2.4s, ends at 2.75s (350ms duration)
    LaunchedEffect(Unit) {
        delay(2400)
        launch {
            subtitleAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 350, easing = EaseOutCubic)
            )
        }
        launch {
            subtitleOffset.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 350, easing = EaseOutCubic)
            )
        }
    }

    // Premium warm cream background matching the official logo background
    val creamBackground = Color(0xFFF6EFE3)
    val textDarkColor = Color(0xFF1F1F1F)
    val subtitleColor = Color(0xFF7A7368)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(creamBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val screenWidthVal = maxWidth.value
        val screenHeightVal = maxHeight.value
        val p = introProgress.value

        // ==========================================
        // 4. SOFT PAPER-CUT BACKGROUND CLOUDS (4-5)
        // ==========================================

        // Cloud 1: Top Left (Slides from Left/Top)
        val cx1 = -150f + (12f - (-150f)) * p
        val cy1 = -120f + (30f - (-120f)) * p + floatOffsetOne
        PaperCutCloud(
            modifier = Modifier
                .offset(x = cx1.dp, y = cy1.dp)
                .size(width = 112.dp, height = 64.dp),
            alpha = 0.55f
        )

        // Cloud 2: Top Right (Slides from Right/Top)
        val cx2 = (screenWidthVal + 80f) + ((screenWidthVal - 105f) - (screenWidthVal + 80f)) * p
        val cy2 = -100f + (70f - (-100f)) * p + floatOffsetTwo
        PaperCutCloud(
            modifier = Modifier
                .offset(x = cx2.dp, y = cy2.dp)
                .size(width = 120.dp, height = 68.dp),
            alpha = 0.50f
        )

        // Cloud 3: Bottom Left (Slides from Left/Bottom)
        val cx3 = -160f + ((-24f) - (-160f)) * p
        val cy3 = (screenHeightVal + 120f) + ((screenHeightVal - 176f) - (screenHeightVal + 120f)) * p + floatOffsetThree
        PaperCutCloud(
            modifier = Modifier
                .offset(x = cx3.dp, y = cy3.dp)
                .size(width = 144.dp, height = 80.dp),
            alpha = 0.60f
        )

        // Cloud 4: Bottom Right (Slides from Right/Bottom)
        val cx4 = (screenWidthVal + 140f) + ((screenWidthVal - 108f) - (screenWidthVal + 140f)) * p
        val cy4 = (screenHeightVal + 100f) + ((screenHeightVal - 136f) - (screenHeightVal + 100f)) * p + floatOffsetOne
        PaperCutCloud(
            modifier = Modifier
                .offset(x = cx4.dp, y = cy4.dp)
                .size(width = 120.dp, height = 68.dp),
            alpha = 0.55f
        )

        // Cloud 5: Bottom Center (Slides from Bottom)
        val cx5 = screenWidthVal / 2f - 72f
        val cy5 = (screenHeightVal + 140f) + ((screenHeightVal - 80f) - (screenHeightVal + 140f)) * p + floatOffsetTwo
        PaperCutCloud(
            modifier = Modifier
                .offset(x = cx5.dp, y = cy5.dp)
                .size(width = 144.dp, height = 80.dp),
            alpha = 0.45f
        )

        // ==========================================
        // 5. CENTER BRANDING BLOCK
        // ==========================================
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Standalone official transparent SprachX symbol (+20% size increase, perfectly sharp)
            Image(
                painter = painterResource(id = com.example.R.drawable.sprachix_symbol),
                contentDescription = "SprachX Symbol",
                modifier = Modifier
                    .size(192.dp)
                    .aspectRatio(1f)
                    .scale(symbolScale.value)
                    .alpha(symbolAlpha.value)
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Title: SprachX (fades in and slides upward about 16dp)
            Text(
                text = "SprachX",
                fontSize = 42.sp,
                fontWeight = FontWeight.SemiBold,
                color = textDarkColor,
                modifier = Modifier
                    .offset(y = titleOffset.value.dp)
                    .alpha(titleAlpha.value),
                letterSpacing = (-1.0).sp,
                fontFamily = SoraFontFamily,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Subtitle: Learn German Smarter (fades in and slides upward about 10dp)
            Text(
                text = "Learn German Smarter",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = subtitleColor,
                modifier = Modifier
                    .offset(y = subtitleOffset.value.dp)
                    .alpha(subtitleAlpha.value),
                letterSpacing = 0.2.sp,
                fontFamily = ManropeFontFamily,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PaperCutCloud(
    modifier: Modifier = Modifier,
    alpha: Float = 1f
) {
    Canvas(modifier = modifier.alpha(alpha)) {
        val shadowColor = Color(0x0A4E3F2E) // extremely soft warm beige-grey paper shadow
        val cloudColor = Color(0xFFFFFDF5)  // beautiful soft cream paper-white
        
        // 1. Draw soft drop shadow layer (offset down-right by 3dp)
        val shadowOffset = 3.dp.toPx()
        drawCloudShape(offsetX = shadowOffset, offsetY = shadowOffset, color = shadowColor)
        
        // 2. Draw main paper layer
        drawCloudShape(offsetX = 0f, offsetY = 0f, color = cloudColor)
    }
}

private fun DrawScope.drawCloudShape(offsetX: Float, offsetY: Float, color: Color) {
    val w = size.width
    val h = size.height
    
    // Balanced geometric proportions forming a premium, organic cloud contour
    val rLeft = h * 0.35f
    val rCenter = h * 0.50f
    val rRight = h * 0.38f
    
    val xLeft = w * 0.28f + offsetX
    val yLeft = h * 0.60f + offsetY
    
    val xCenter = w * 0.50f + offsetX
    val yCenter = h * 0.50f + offsetY
    
    val xRight = w * 0.72f + offsetX
    val yRight = h * 0.58f + offsetY
    
    // Draw left, center, and right circles
    drawCircle(color = color, radius = rLeft, center = Offset(xLeft, yLeft))
    drawCircle(color = color, radius = rCenter, center = Offset(xCenter, yCenter))
    drawCircle(color = color, radius = rRight, center = Offset(xRight, yRight))
    
    // Smooth container filler capsule for a clean unified bottom edge
    val rectLeft = xLeft
    val rectTop = h * 0.45f + offsetY
    val rectRight = xRight
    val rectBottom = h * 0.95f + offsetY
    
    drawRoundRect(
        color = color,
        topLeft = Offset(rectLeft, rectTop),
        size = androidx.compose.ui.geometry.Size(rectRight - rectLeft, rectBottom - rectTop),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(rLeft, rLeft)
    )
}
