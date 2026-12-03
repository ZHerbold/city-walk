package edu.citywalk

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch

val Paper = Color(0xFFFAF6EC)
val MapPaper = Color(0xFFE8EBDD)
val Ink = Color(0xFF182D27)
val Green = Color(0xFF215F4D)
val Muted = Color(0xFF53675F)
val Rule = Color(0xFFD4D6C9)
val Orange = Color(0xFFA24825)
private val scheme = lightColorScheme(primary=Green, onPrimary=Color.White, surface=Paper, onSurface=Ink, background=Paper,
    onBackground=Ink, surfaceContainerLow=Paper)

class MainActivity : ComponentActivity() {
    private var foreground by mutableStateOf(false)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        val stops = loadStops(this)
        setContent { MaterialTheme(colorScheme=scheme) { TourApp(stops, foreground) } }
    }
    override fun onResume() { super.onResume(); foreground=true }
    override fun onPause() { foreground=false; super.onPause() }
}

private fun permitted(context: Context) =
    context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED ||
    context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED

@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, color: Color = Green) {
    Text(text, modifier, color=color, fontFamily=FontFamily.Monospace, fontSize=11.sp, letterSpacing=1.25.sp, fontWeight=FontWeight.Bold)
}

@Composable
fun Switcher(options: List<String>, selected: Int, onSelect: (Int)->Unit) {
    Row(Modifier.clip(RoundedCornerShape(10.dp)).background(MapPaper).padding(3.dp)) {
        options.forEachIndexed { i, label ->
            Box(Modifier.weight(1f).heightIn(min=44.dp).clip(RoundedCornerShape(8.dp)).background(if(i==selected) Green else Color.Transparent)
                .clickable { onSelect(i) }.semantics { this.selected = i==selected }, contentAlignment=Alignment.Center) {
                Text(label, color=if(i==selected) Color.White else Ink, fontWeight=FontWeight.SemiBold, fontSize=15.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourApp(stops: List<Stop>, foreground: Boolean) {
    val context=LocalContext.current
    val prefs=remember { context.getSharedPreferences("walk-progress",Context.MODE_PRIVATE) }
    var progress by remember { mutableIntStateOf(prefs.getInt("completed",0).coerceIn(0,stops.size)) }
    var walk by rememberSaveable { mutableStateOf(false) }
    var map by rememberSaveable { mutableStateOf(false) }
    var cameraIndex by rememberSaveable { mutableIntStateOf(-1) }
    var shown by rememberSaveable { mutableIntStateOf(-1) }
    var arrival by rememberSaveable { mutableStateOf(false) }
    var permission by remember { mutableStateOf(permitted(context)) }
    var fix by remember { mutableStateOf<Fix?>(null) }
    var gpsError by remember { mutableStateOf(false) }
    var newest by remember { mutableLongStateOf(-1L) }
    val narration=remember { Narration(context) }
    val scroll=rememberScrollState()
    val scope=rememberCoroutineScope()
    val next=stops.getOrNull(progress)
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permission=permitted(context) }
    fun request() { launcher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION)) }
    LaunchedEffect(foreground) {
        if (foreground) permission=permitted(context)
        else { narration.stop(); fix=null }
    }
    DisposableEffect(Unit) { onDispose { narration.close() } }
    fun share() {
        val message="City Walk · Brooklyn Heights & DUMBO\n\n"+stops.joinToString("\n") { "${it.order}. ${it.title} — ${it.address}" }
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,message),"Share this route"))
    }
    fun overview() { cameraIndex=-1; map=false; scope.launch { scroll.animateScrollTo(0) } }
    fun close(showOverview: Boolean = false) {
        val opened=shown
        if (opened<0) return
        shown=-1
        narration.stop()
        val completedRoute = arrival && opened==progress && opened==stops.lastIndex
        if (arrival && opened==progress) {
            progress++
            prefs.edit().putInt("completed",progress).apply()
        }
        arrival=false
        if (showOverview || completedRoute) overview()
    }
    fun preview(i: Int) { cameraIndex=i; shown=i; arrival=false; narration.stop() }
    LocationFeed(walk && foreground && permission && next!=null, onFix={ incoming ->
        if (incoming.timeNanos > newest) {
            newest=incoming.timeNanos
            gpsError=false
            fix=incoming
            if (next!=null && shown<0 && incoming.arrives(next,SystemClock.elapsedRealtimeNanos())) {
                cameraIndex=progress; arrival=true; shown=progress
            }
        }
    }, onError={ gpsError=true })
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtimeNanos()) }
    LaunchedEffect(walk, foreground) {
        while(walk && foreground) { now=SystemClock.elapsedRealtimeNanos(); kotlinx.coroutines.delay(1000) }
    }
    Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding().verticalScroll(scroll)) {
        Column(Modifier.fillMaxWidth().padding(start=20.dp,end=20.dp,top=18.dp,bottom=14.dp)) {
            Kicker("NEW YORK  /  BROOKLYN")
            Text("City Walk",fontFamily=FontFamily.Serif,fontSize=42.sp,lineHeight=48.sp,fontWeight=FontWeight.Bold,color=Ink)
            Text("Brooklyn Heights & DUMBO", color=Muted,fontSize=16.sp)
            Kicker("1.5 KM  /  20 MIN", Modifier.padding(top=4.dp), color=Muted)
            Spacer(Modifier.height(14.dp))
            Switcher(listOf("Explore","Walk"),if(walk)1 else 0) {
                val entering=it==1
                if (entering!=walk) {
                    walk=entering; permission=permitted(context); fix=null; gpsError=false
                    if (entering && progress<stops.size) cameraIndex=progress
                    if (!entering) cameraIndex=-1
                }
            }
        }
        if (walk) {
            Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp)) {
                Kicker(if(next==null) "WALK COMPLETE" else "NEXT  /  STOP "+next.order.toString().padStart(2,'0'))
                Text(next?.title ?: "All six stops visited",fontFamily=FontFamily.Serif,color=Ink,fontSize=24.sp,fontWeight=FontWeight.SemiBold)
                next?.let { Text(it.address,color=Muted,fontSize=14.sp) }
                if (next!=null && !permission) {
                    Text("Allow foreground location to open the next stop within 40 m.",color=Muted,fontSize=14.sp)
                    TextButton(onClick=::request) { Text("Enable location") }
                } else if (next!=null) {
                    val current=fix
                    val status=when {
                        gpsError -> "Location unavailable. Check device location settings."
                        current==null -> "Waiting for a location fix…"
                        !current.usable(now) -> "Waiting for a fresh fix accurate to 40 m."
                        else -> "${current.distance(next).toInt()} m to stop  ·  ±${current.accuracy.toInt()} m"
                    }
                    Text(status,color=Green,fontSize=14.sp,modifier=Modifier.padding(vertical=6.dp))
                } else {
                    Row { TextButton(onClick=::share) { Text("Share route") }
                        TextButton(onClick={ progress=0; prefs.edit().putInt("completed",0).apply(); cameraIndex=0; fix=null }) { Text("Walk again") } }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal=14.dp).clip(RoundedCornerShape(16.dp)).background(MapPaper)) {
            if (map) RouteMap(stops,cameraIndex,::preview)
            else CityScene(stops.getOrNull(cameraIndex),Modifier.fillMaxWidth().height(245.dp))
            if (!map) Kicker(if(cameraIndex<0) "CITY OVERVIEW" else "STOP "+(cameraIndex+1).toString().padStart(2,'0'),
                Modifier.align(Alignment.TopStart).padding(10.dp).background(Paper,RoundedCornerShape(4.dp)).padding(horizontal=8.dp,vertical=5.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(if(map) "Geographic stop map" else if(cameraIndex<0) "Drag to orbit · Pinch to zoom" else stops[cameraIndex].title,
                Modifier.weight(1f),color=Muted,fontSize=12.sp)
            TextButton(onClick={ map=!map }) { Text(if(map) "3D city" else "Route map") }
            if(cameraIndex>=0 && !map) TextButton(onClick=::overview) { Text("Overview") }
        }
        HorizontalDivider(color=Rule)
        Column(Modifier.padding(horizontal=20.dp,vertical=10.dp)) {
            Kicker(if(walk) "$progress OF ${stops.size} VISITED" else "WALKING ITINERARY")
            Text("The route",fontFamily=FontFamily.Serif,fontSize=29.sp,color=Ink,fontWeight=FontWeight.SemiBold)
            stops.forEachIndexed { i,s ->
                Row(Modifier.fillMaxWidth().clickable { preview(i) }.heightIn(min=66.dp).padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).background(if(i==cameraIndex) Green else MapPaper,CircleShape),contentAlignment=Alignment.Center) {
                        Text(s.order.toString().padStart(2,'0'),color=if(i==cameraIndex) Color.White else Green,fontFamily=FontFamily.Monospace,fontWeight=FontWeight.Bold,fontSize=13.sp)
                    }
                    Column(Modifier.weight(1f).padding(start=12.dp,end=4.dp)) {
                        Text(s.title,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
                        Text(s.address,color=Muted,fontSize=12.sp,lineHeight=16.sp)
                    }
                    Text(if(walk && i<progress) "Visited" else "›",color=Green,fontSize=if(walk && i<progress)12.sp else 26.sp)
                }
                HorizontalDivider(color=Rule)
            }
        }
    }
    stops.getOrNull(shown)?.let { stop ->
        ModalBottomSheet(onDismissRequest={ close() },containerColor=Paper,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start=24.dp,end=24.dp,bottom=20.dp)) {
                Kicker((if(arrival) "ARRIVED  /  " else "")+"STOP "+stop.order.toString().padStart(2,'0')+" OF 06",color=Orange)
                Text(stop.title,fontFamily=FontFamily.Serif,fontSize=33.sp,lineHeight=37.sp,color=Ink,fontWeight=FontWeight.Bold)
                Text(stop.address,color=Muted,fontSize=14.sp)
                Spacer(Modifier.height(12.dp))
                Text(stop.description,color=Ink,fontSize=16.sp,lineHeight=23.sp)
                TextButton(onClick={ narration.toggle(stop) }) { Text(if(narration.playing) "Stop narration" else "Listen to this stop") }
                narration.error?.let { Text(it,color=Muted,fontSize=13.sp) }
                if(stop==stops.last()) TextButton(onClick=::share) { Text("Share the six-stop route") }
                Button(onClick={ close(showOverview = stop == stops.last()); map=false; scope.launch { scroll.animateScrollTo(0) } },modifier=Modifier.fillMaxWidth()) {
                    Text(if(stop==stops.last()) "See whole route in 3D" else if(arrival) "Continue walk" else "View stop in 3D")
                }
            }
        }
    }
}
