package com.realtimeweather.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.realtimeweather.app.MainActivity
import com.realtimeweather.app.R
import com.realtimeweather.app.core.suspendRunCatching

private val White = ColorProvider(Color.White)
private val WhiteSoft = ColorProvider(Color(0xD9FFFFFF))

/** 4x2: city, temperature, condition, min/max and a 4-hour mini forecast. */
class WeatherWidgetLarge : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = suspendRunCatching { WidgetDataLoader.load(context) }.getOrNull()
        val noData = context.getString(R.string.widget_no_data)
        provideContent { LargeContent(snapshot, noData) }
    }
}

/** 2x2 compact: city, icon, temperature, condition, min/max. */
class WeatherWidgetSmall : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = suspendRunCatching { WidgetDataLoader.load(context) }.getOrNull()
        val noData = context.getString(R.string.widget_no_data)
        provideContent { SmallContent(snapshot, noData) }
    }
}

class WeatherWidgetLargeReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidgetLarge()
}

class WeatherWidgetSmallReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidgetSmall()
}

object WidgetUpdater {
    suspend fun updateAll(context: Context) {
        suspendRunCatching { WeatherWidgetLarge().updateAll(context) }
        suspendRunCatching { WeatherWidgetSmall().updateAll(context) }
    }
}

@Composable
private fun Container(background: Int, content: @Composable () -> Unit) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(background))
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) { content() }
}

@Composable
private fun EmptyContent(message: String) {
    Container(R.drawable.widget_bg_clear_night) {
        Column(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(R.drawable.ic_wx_partly_cloudy_day), contentDescription = null, modifier = GlanceModifier.size(36.dp))
            Text(message, style = TextStyle(color = White, fontSize = 13.sp))
        }
    }
}

@Composable
private fun CityLabel(snapshot: WidgetSnapshot, fontSize: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (snapshot.isCurrentLocation) {
            Image(ImageProvider(R.drawable.ic_pin), contentDescription = null, modifier = GlanceModifier.size(12.dp))
            Spacer(GlanceModifier.width(3.dp))
        }
        Text(
            snapshot.cityName,
            maxLines = 1,
            style = TextStyle(color = White, fontSize = fontSize.sp, fontWeight = FontWeight.Medium),
        )
    }
}

@Composable
private fun LargeContent(snapshot: WidgetSnapshot?, noData: String) {
    if (snapshot == null) return EmptyContent(noData)
    Container(snapshot.background) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    CityLabel(snapshot, 14)
                    Text(snapshot.temperature, style = TextStyle(color = White, fontSize = 40.sp, fontWeight = FontWeight.Normal))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Image(ImageProvider(snapshot.icon), contentDescription = snapshot.condition, modifier = GlanceModifier.size(44.dp))
                    Text(snapshot.condition, maxLines = 1, style = TextStyle(color = White, fontSize = 12.sp))
                    Text(snapshot.minMax, style = TextStyle(color = WhiteSoft, fontSize = 12.sp))
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                snapshot.hours.forEach { hour ->
                    Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(hour.label, style = TextStyle(color = WhiteSoft, fontSize = 11.sp))
                        Spacer(GlanceModifier.height(2.dp))
                        Image(ImageProvider(hour.icon), contentDescription = null, modifier = GlanceModifier.size(22.dp))
                        Spacer(GlanceModifier.height(2.dp))
                        Text(hour.temperature, style = TextStyle(color = White, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallContent(snapshot: WidgetSnapshot?, noData: String) {
    if (snapshot == null) return EmptyContent(noData)
    Container(snapshot.background) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            CityLabel(snapshot, 13)
            Spacer(GlanceModifier.defaultWeight())
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    snapshot.temperature,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color = White, fontSize = 34.sp),
                )
                Image(ImageProvider(snapshot.icon), contentDescription = snapshot.condition, modifier = GlanceModifier.size(38.dp))
            }
            Spacer(GlanceModifier.defaultWeight())
            Text(snapshot.condition, maxLines = 1, style = TextStyle(color = White, fontSize = 12.sp))
            Text(snapshot.minMax, style = TextStyle(color = WhiteSoft, fontSize = 12.sp))
        }
    }
}
