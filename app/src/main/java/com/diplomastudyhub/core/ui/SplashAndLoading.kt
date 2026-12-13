package com.diplomastudyhub.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.theme.AmberScale
import com.diplomastudyhub.core.theme.BrandLogoCanvas
import com.diplomastudyhub.core.theme.CyanScale
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.theme.VioletScale
import com.example.R
import kotlinx.coroutines.launch

@Composable
fun BrandLogoMark(
    size: Dp = 88.dp,
    cornerRadius: Dp = 24.dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = BrandLogoCanvas,
        shadowElevation = 10.dp,
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                listOf(CyanScale.S400, VioletScale.S400, AmberScale.S400)
            ),
        ),
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_study_emblem_1796833135290),
            contentDescription = "Diploma Study Hub Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius)),
        )
    }
}

@Composable
fun BrandedDotLoader(
    colors: List<Color> = listOf(CyanScale.S400, VioletScale.S400, AmberScale.S400),
    dotSize: Dp = 9.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "brand_dots")
    val offsets = listOf(0, 140, 280)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        offsets.forEachIndexed { index, delayMs ->
            val progress by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 520,
                        delayMillis = delayMs,
                        easing = FastOutSlowInEasing,
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot_$index",
            )
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .scale(0.75f + (progress * 0.35f))
                    .alpha(progress)
                    .clip(CircleShape)
                    .background(colors[index % colors.size]),
            )
        }
    }
}

@Composable
fun BrandedSplashScreen(
    welcomeName: String? = null,
    roleBadge: String? = null,
    modifier: Modifier = Modifier,
) {
    val gradients = LocalDesignGradients.current
    val logoScale = remember { Animatable(0.82f) }
    val contentAlpha = remember { Animatable(0f) }
    val cleanWelcomeName = welcomeName?.trim().orEmpty()
    val cleanRoleBadge = roleBadge?.trim().orEmpty()

    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        launch {
            contentAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(gradients.splash)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
            .testTag("branded_splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        // Ambient luminous orbs
        Box(
            modifier = Modifier
                .size(260.dp)
                .align(Alignment.TopEnd)
                .offset(x = 80.dp, y = (-60).dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(VioletScale.S500.copy(alpha = 0.28f), Color.Transparent)
                    )
                ),
        )
        Box(
            modifier = Modifier
                .size(240.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-70).dp, y = 70.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(CyanScale.S500.copy(alpha = 0.24f), Color.Transparent)
                    )
                ),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.alpha(contentAlpha.value),
        ) {
            BrandLogoMark(
                size = 112.dp,
                cornerRadius = 28.dp,
                modifier = Modifier.scale(logoScale.value),
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Diploma Study Hub",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Digital Study Library",
                style = MaterialTheme.typography.bodyMedium,
                color = CyanScale.S200.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            if (cleanWelcomeName.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = CyanScale.S200.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier.testTag("splash_welcome_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Welcome,",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyanScale.S200,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = cleanWelcomeName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("splash_welcome_name"),
                        )
                        if (cleanRoleBadge.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = AmberScale.S400.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, AmberScale.S400.copy(alpha = 0.45f)),
                                modifier = Modifier.padding(top = 4.dp),
                            ) {
                                Text(
                                    text = cleanRoleBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
            } else {
                Spacer(Modifier.height(6.dp))
            }
            BrandedDotLoader()
        }
    }
}

@Composable
fun BrandedLoadingView(
    label: String = "Loading...",
    modifier: Modifier = Modifier,
) {
    val pulseTransition = rememberInfiniteTransition(label = "brand_loading_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    Column(
        modifier = modifier.testTag("branded_loading_view"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrandLogoMark(
            size = 76.dp,
            cornerRadius = 20.dp,
            modifier = Modifier.scale(pulseScale),
        )
        BrandedDotLoader()
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
