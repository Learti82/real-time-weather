package com.realtimeweather.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.realtimeweather.app.core.weather.WeatherIcon
import kotlinx.coroutines.delay

/** True when the background is pale (snow/fog by day) so cards need a darker tint. */
val LocalPaleBackground = compositionLocalOf { false }

fun cardTint(pale: Boolean): Color = if (pale) Color(0x2E1E2B40) else Color(0x24FFFFFF)

val TextSecondary = Color(0xCCFFFFFF)
val TextTertiary = Color(0x99FFFFFF)

/** Frosted, translucent card used for every section on the main screen. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    titleIcon: Int? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pale = LocalPaleBackground.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(cardTint(pale))
            .padding(contentPadding),
    ) {
        if (title != null) {
            SectionTitle(title, titleIcon)
            Spacer(Modifier.size(10.dp))
        }
        content()
    }
}

@Composable
fun SectionTitle(text: String, icon: Int? = null, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = TextTertiary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = TextTertiary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun WeatherIconImage(icon: WeatherIcon, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null) {
    Image(
        painter = painterResource(icon.resId),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
    )
}

@Composable
fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    if (count <= 1) return
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { index ->
            val active = index == current
            Spacer(
                Modifier
                    .size(width = if (active) 12.dp else 5.dp, height = 5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (active) Color.White else Color(0x66FFFFFF)),
            )
        }
    }
}

/** Wall clock that ticks every [intervalMs]; drives "Updated X min ago". */
@Composable
fun rememberTicker(intervalMs: Long = 30_000L): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(intervalMs)
            value = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
fun FullWidthColumn(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth(), content = content)
