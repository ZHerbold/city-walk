package edu.citywalk

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.*

@Composable
fun RouteMap(stops: List<Stop>, selected: Int, onSelect: (Int) -> Unit) {
    val meanLat = stops.map { it.lat }.average()
    val factor = cos(Math.toRadians(meanLat))
    val west = stops.minOf { it.lng }; val east = stops.maxOf { it.lng }
    val south = stops.minOf { it.lat }; val north = stops.maxOf { it.lat }
    BoxWithConstraints(Modifier.fillMaxWidth().height(245.dp).background(MapPaper)) {
        val width = maxWidth.value; val height = maxHeight.value
        val scale = min((width-70) / max(.00001,(east-west)*factor), (height-55)/max(.00001,north-south))
        val pts = stops.map {
            Offset((width/2 + (it.lng-(east+west)/2)*factor*scale).toFloat(),
                (height/2 - (it.lat-(north+south)/2)*scale).toFloat())
        }
        val density = LocalDensity.current.density
        Canvas(Modifier.fillMaxSize()) {
            for (i in 0..(size.width/28.dp.toPx()).toInt()) {
                val x = i*28.dp.toPx()
                drawLine(Color(0xFFD9DDD1), Offset(x,0f), Offset(x,size.height), 1.dp.toPx())
            }
            for (i in 0..(size.height/28.dp.toPx()).toInt()) {
                val y = i*28.dp.toPx()
                drawLine(Color(0xFFD9DDD1), Offset(0f,y), Offset(size.width,y), 1.dp.toPx())
            }
            pts.zipWithNext().forEach { (a,b) ->
                drawLine(Green, a*density,b*density, 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(),3.dp.toPx())))
            }
        }
        Text("↑ N", Modifier.align(Alignment.TopEnd).padding(12.dp), color=Green, fontSize=12.sp, fontWeight=FontWeight.Bold)
        pts.forEachIndexed { i, p ->
            Box(Modifier.offset((p.x-24).dp,(p.y-24).dp).size(48.dp), contentAlignment=Alignment.Center) {
                IconButton(onClick = { onSelect(i) }, modifier=Modifier.semantics { contentDescription="Stop "+stops[i].order+", "+stops[i].title }) {
                    Box(Modifier.size(if(i==selected) 32.dp else 27.dp).background(if(i==selected) Green else Ink,CircleShape),contentAlignment=Alignment.Center) {
                        Text(stops[i].order.toString(),color=Color.White,fontWeight=FontWeight.Bold,fontSize=13.sp)
                    }
                }
            }
        }
    }
}
