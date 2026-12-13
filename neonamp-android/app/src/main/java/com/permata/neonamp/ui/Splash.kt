package com.permata.neonamp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.permata.neonamp.R
import kotlinx.coroutines.delay

/** Layar pembuka: logo F&F Grooves muncul membesar & berdenyut, lalu masuk ke aplikasi. */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val enter = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        delay(750)
        onDone()
    }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.6f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "p"
    )
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Neon.BgTop, Neon.Bg, Neon.Bg))),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(
                painterResource(R.drawable.ffg_logo), "F&F Grooves",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .scale(enter.value)
                    .size(220.dp)
                    .shadow((30 * pulse).dp, HudShape(36.dp), ambientColor = Neon.Cyan, spotColor = Neon.Magenta)
                    .clip(HudShape(36.dp))
                    .border(2.dp, Neon.accent, HudShape(36.dp)),
            )
            Spacer(Modifier.height(22.dp))
            Text(
                "F&F GROOVES",
                style = TextStyle(brush = Neon.accent, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp),
                modifier = Modifier.graphicsLayer { alpha = ((enter.value - 0.6f) / 0.4f).coerceIn(0f, 1f) },
            )
            Spacer(Modifier.height(6.dp))
            Text("by Rps", color = Neon.Text.copy(alpha = 0.8f), fontSize = 14.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(18.dp))
            SpectrumBars(true, Modifier.width(160.dp).height(28.dp), bars = 16)
        }
    }
}
