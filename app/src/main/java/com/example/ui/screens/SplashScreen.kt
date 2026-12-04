package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val NeonOrangeCore = Color(0xFFFF6D00)
private val NeonOrangeGlow = Color(0xFFFF9100)
private val NeonAmberHighlight = Color(0xFFFFC400)

private data class SplashParticle(
  val xFraction: Float,
  val baseYFraction: Float,
  val radiusDp: Float,
  val speedFactor: Float,
  val alpha: Float,
  val driftAmplitude: Float,
)

@Composable
fun RtxSplashScreen(
  onSplashFinished: () -> Unit,
  durationMillis: Long = 2400L,
) {
  val logoScale = remember { Animatable(0.68f) }
  val logoAlpha = remember { Animatable(0f) }
  val textAlpha = remember { Animatable(0f) }
  val loadingProgress = remember { Animatable(0f) }

  val particles = remember {
    listOf(
      SplashParticle(0.10f, 0.85f, 2.5f, 1.0f, 0.55f, 0.018f),
      SplashParticle(0.18f, 0.42f, 1.8f, 0.8f, 0.40f, 0.012f),
      SplashParticle(0.24f, 0.92f, 3.0f, 1.2f, 0.65f, 0.022f),
      SplashParticle(0.32f, 0.65f, 2.2f, 0.9f, 0.48f, 0.015f),
      SplashParticle(0.41f, 0.78f, 1.6f, 1.3f, 0.35f, 0.010f),
      SplashParticle(0.48f, 0.25f, 2.4f, 0.7f, 0.45f, 0.014f),
      SplashParticle(0.55f, 0.88f, 2.8f, 1.1f, 0.60f, 0.020f),
      SplashParticle(0.63f, 0.52f, 1.9f, 0.85f, 0.42f, 0.016f),
      SplashParticle(0.71f, 0.95f, 3.2f, 1.25f, 0.70f, 0.024f),
      SplashParticle(0.79f, 0.38f, 2.0f, 0.75f, 0.38f, 0.012f),
      SplashParticle(0.86f, 0.74f, 2.6f, 1.05f, 0.52f, 0.018f),
      SplashParticle(0.92f, 0.60f, 1.7f, 0.95f, 0.36f, 0.014f),
      SplashParticle(0.14f, 0.20f, 2.1f, 0.65f, 0.32f, 0.010f),
      SplashParticle(0.37f, 0.14f, 2.3f, 0.88f, 0.44f, 0.013f),
      SplashParticle(0.66f, 0.18f, 2.0f, 0.92f, 0.40f, 0.011f),
      SplashParticle(0.83f, 0.22f, 2.7f, 1.15f, 0.50f, 0.019f),
    )
  }

  val infiniteTransition = rememberInfiniteTransition(label = "splash_loop")
  val particlePhase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 3600, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "particle_phase",
    )
  val glowPulse by
    infiniteTransition.animateFloat(
      initialValue = 0.65f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "glow_pulse",
    )

  LaunchedEffect(Unit) {
    launch {
      logoScale.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
      )
    }
    launch {
      logoAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
      )
    }
    launch {
      delay(350L)
      textAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
      )
    }
    launch {
      loadingProgress.animateTo(
        targetValue = 1f,
        animationSpec =
          tween(durationMillis = (durationMillis - 250L).coerceAtLeast(1000L).toInt(), easing = LinearEasing),
      )
    }
    delay(durationMillis)
    onSplashFinished()
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black)
        .testTag("rtx_splash_screen"),
    contentAlignment = Alignment.Center,
  ) {
    // Lightweight single-pass Canvas for orange background particles and neon aura
    Canvas(modifier = Modifier.fillMaxSize()) {
      val centerX = size.width / 2f
      val centerY = size.height * 0.44f
      val auraRadius = size.minDimension * (0.34f + 0.04f * glowPulse)

      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                NeonOrangeCore.copy(alpha = 0.32f * glowPulse * logoAlpha.value),
                NeonOrangeGlow.copy(alpha = 0.14f * glowPulse * logoAlpha.value),
                Color.Transparent,
              ),
            center = Offset(centerX, centerY),
            radius = auraRadius,
          ),
        radius = auraRadius,
        center = Offset(centerX, centerY),
      )

      particles.forEach { p ->
        val progressY = (p.baseYFraction - particlePhase * p.speedFactor).let { raw ->
          var v = raw % 1f
          if (v < 0f) v += 1f
          v
        }
        val wave = kotlin.math.sin((progressY * 6.28318f).toDouble()).toFloat()
        val x = (p.xFraction + wave * p.driftAmplitude) * size.width
        val y = progressY * size.height
        val radiusPx = p.radiusDp * density
        val fade = p.alpha * (0.7f + 0.3f * glowPulse)

        drawCircle(
          color = NeonOrangeGlow.copy(alpha = fade),
          radius = radiusPx,
          center = Offset(x, y),
        )
        drawCircle(
          color = NeonAmberHighlight.copy(alpha = fade * 0.65f),
          radius = radiusPx * 0.45f,
          center = Offset(x, y),
        )
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      // Centered emblem with smooth zoom, fade-in, and neon orange halo
      Box(
        modifier =
          Modifier.size(144.dp)
            .scale(logoScale.value)
            .alpha(logoAlpha.value)
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                listOf(
                  NeonOrangeCore.copy(alpha = 0.45f * glowPulse),
                  Color(0xFF140900),
                )
              )
            )
            .border(
              width = 2.5.dp,
              brush =
                Brush.linearGradient(
                  listOf(
                    NeonAmberHighlight.copy(alpha = 0.9f),
                    NeonOrangeCore,
                    NeonOrangeGlow.copy(alpha = 0.9f),
                  )
                ),
              shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_rtx_emblem),
          contentDescription = "RTXBATTLE logo",
          modifier = Modifier.size(126.dp).clip(CircleShape),
          contentScale = ContentScale.Crop,
        )
      }

      Spacer(modifier = Modifier.height(26.dp))

      Text(
        text = "RTXBATTLE",
        style =
          MaterialTheme.typography.displaySmall.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 4.sp,
            shadow =
              Shadow(
                color = NeonOrangeCore.copy(alpha = 0.85f * glowPulse),
                offset = Offset.Zero,
                blurRadius = 24f * glowPulse,
              ),
          ),
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = Modifier.alpha(textAlpha.value),
      )

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = "TOURNAMENTS • COMPETE • WIN",
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
          ),
        color = NeonOrangeGlow.copy(alpha = 0.92f),
        textAlign = TextAlign.Center,
        modifier = Modifier.alpha(textAlpha.value),
      )

      Spacer(modifier = Modifier.height(38.dp))

      // Modern gaming neon progress bar
      Column(
        modifier = Modifier.width(220.dp).alpha(textAlpha.value),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Canvas(
          modifier =
            Modifier.fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(50)),
        ) {
          drawRoundRect(
            color = Color(0xFF1F1610),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
          )
          val fillWidth = (size.width * loadingProgress.value).coerceAtLeast(8f)
          drawRoundRect(
            brush = Brush.horizontalGradient(listOf(NeonOrangeCore, NeonAmberHighlight)),
            size = Size(fillWidth, size.height),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = "INITIALIZING ARENA...",
          style =
            MaterialTheme.typography.labelSmall.copy(
              letterSpacing = 1.6.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          color = Color(0xFFBDBDBD),
        )
      }
    }
  }
}
