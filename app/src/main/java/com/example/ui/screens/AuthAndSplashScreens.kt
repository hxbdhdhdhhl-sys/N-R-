package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CinzelFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
  val perfProfile = com.example.ui.theme.LocalPerformanceProfile.current
  val scale = remember { Animatable(0.84f) }
  val alpha = remember { Animatable(0f) }

  LaunchedEffect(Unit) {
    val durScale = perfProfile.motionDurationScale.coerceIn(0.25f, 1.0f)
    launch { alpha.animateTo(1f, animationSpec = tween((320 * durScale).toInt().coerceAtLeast(100), easing = FastOutSlowInEasing)) }
    launch { scale.animateTo(1f, animationSpec = tween((360 * durScale).toInt().coerceAtLeast(120), easing = FastOutSlowInEasing)) }
    delay((460 * durScale).toLong().coerceAtLeast(180L))
    onFinished()
  }

  Box(modifier = Modifier.fillMaxSize().background(Color(0xFF070B0A))) {
    Image(
      painter = painterResource(id = R.drawable.img_nur_splash_bg_1796319273956),
      contentDescription = null,
      modifier = Modifier.fillMaxSize(),
      contentScale = ContentScale.Crop,
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(
                Color(0x66070B0A),
                Color(0x33071A14),
                Color(0xCC070B0A),
              )
            )
          )
    )
    Column(
      modifier =
        Modifier.align(Alignment.Center)
          .padding(horizontal = 32.dp)
          .scale(scale.value)
          .alpha(alpha.value),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Surface(
        modifier = Modifier.size(116.dp),
        shape = CircleShape,
        color = Color(0xFF071A14),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        shadowElevation = 18.dp,
      ) {
        Image(
          painter = painterResource(id = R.drawable.nur_launcher_icon_1796319273882),
          contentDescription = "NŪR Emblem",
          modifier = Modifier.fillMaxSize().clip(CircleShape),
          contentScale = ContentScale.Crop,
        )
      }
      Text(
        text = "NŪR",
        style =
          MaterialTheme.typography.displayLarge.copy(
            fontFamily = CinzelFontFamily,
            fontSize = 44.sp,
            letterSpacing = 8.sp,
          ),
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "نُـور • المنصة الإسلامية العالمية",
        style = MaterialTheme.typography.titleMedium,
        color = Color(0xFFF5F1E6),
        textAlign = TextAlign.Center,
      )
    }
  }
}
