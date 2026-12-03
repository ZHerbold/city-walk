package edu.citywalk

import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sceneview.*
import io.github.sceneview.math.Position
import kotlin.math.*

@Composable
fun CityScene(stop: Stop?, modifier: Modifier = Modifier) {
    val engine = rememberEngine()
    val loader = rememberModelLoader(engine)
    val model = rememberModelInstance(loader, "city.glb")
    val camera = rememberCameraNode(engine) { far = 1800f }
    val eye = stop?.eye ?: Point(160f, 178f, 245f)
    val target = stop?.target ?: Point(0f, 2f, 0f)
    var yaw by remember(stop) { mutableFloatStateOf(0f) }
    var pitch by remember(stop) { mutableFloatStateOf(0f) }
    var zoom by remember(stop) { mutableFloatStateOf(1f) }
    val dx = eye.x - target.x
    val dz = eye.z - target.z
    val dy = eye.y - target.y
    val radius = sqrt(dx*dx + dy*dy + dz*dz) * zoom
    val bearing = atan2(dx, dz) + yaw
    val elevation = (atan2(dy, hypot(dx, dz)) + pitch).coerceIn(-1.35f, 1.5f)
    val x by animateFloatAsState(target.x + radius * cos(elevation) * sin(bearing), tween(400), label = "eye east")
    val y by animateFloatAsState(target.y + radius * sin(elevation), tween(400), label = "eye up")
    val z by animateFloatAsState(target.z + radius * cos(elevation) * cos(bearing), tween(400), label = "eye south")
    val tx by animateFloatAsState(target.x, tween(400), label = "target east")
    val ty by animateFloatAsState(target.y, tween(400), label = "target up")
    val tz by animateFloatAsState(target.z, tween(400), label = "target south")
    Box(modifier.semantics { contentDescription = "3D city view, " + (stop?.title ?: "whole route") }) {
        SceneView(Modifier.fillMaxSize(), engine = engine, modelLoader = loader, cameraNode = camera,
            surfaceType=SurfaceType.TextureSurface, isOpaque=false, renderQuality=RenderQuality.Performance,
            cameraManipulator = null, autoCenterContent = false, onFrame = {
                camera.worldPosition = Position(x, y, z)
                camera.lookAt(Position(tx, ty, tz))
            }) {
            model?.let { ModelNode(it, autoAnimate = false) }
        }
        Box(Modifier.fillMaxSize().pointerInput(stop) {
            detectTransformGestures { _, pan, scale, _ ->
                yaw -= pan.x * .006f
                pitch += pan.y * .004f
                zoom = (zoom / scale).coerceIn(.35f, 3f)
            }
        })
        if (model == null) CircularProgressIndicator(Modifier.align(Alignment.Center).size(32.dp))
    }
}
