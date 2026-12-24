package dev.pocketcity.theyremember

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.SpatialPointerInfo
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialPointerEvent
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.Material
import dev.pocketcity.core.Body
import dev.pocketcity.core.Gesture
import dev.pocketcity.core.TapOrDrag

const val TAG = "TheyRemember"

// Must match the default container size in AndroidManifest.xml.
private val VOLUME_W = 1600.dp
private val VOLUME_H = 1100.dp
private val VOLUME_D = 1200.dp

/** Holds the one resident's state and turns pointer samples into moves. */
private class Hand(val scene: TownScene, val sfx: Sfx) {
    val body = Body(-0.24f, 0.12f)
    private val gestures = TapOrDrag()
    private var pointer: Long? = null

    /** Metres of volume per town unit, and the pointer's pixel-to-metre factor. */
    var rootScale = 1f
    var metresPerDp = 0f

    fun onPointer(info: SpatialPointerInfo, density: Float) {
        val id = info.pointerId.toString().hashCode().toLong()
        if (pointer == null) {
            if (!info.pressed || info.targetedEntity == null) return
            pointer = id
            Log.i(TAG, "press x=${info.x} y=${info.y} on=${info.targetedEntity?.getName()}")
        }
        if (pointer != id) return
        val gesture = gestures.sample(info.x / density, info.y / density, info.pressed, SystemClock.uptimeMillis())
        apply(gesture)
        if (!info.pressed) {
            Log.i(TAG, "up x=${info.x} y=${info.y} z=${info.z}")
            pointer = null
        }
    }

    fun frame(dt: Float) {
        gestures.tick(SystemClock.uptimeMillis())?.let {
            apply(it)
            pointer = null
        }
        body.step(dt)
        scene.resident.at(body.x, body.y, body.z)
    }

    private fun apply(gesture: Gesture?) {
        when (gesture) {
            is Gesture.Tap -> {
                scene.toggleCoat()
                sfx.beep()
                Log.i(TAG, "tap")
            }
            is Gesture.Drag -> {
                if (!body.held) {
                    body.grab()
                    Log.i(TAG, "grab x=${body.x}")
                }
                val toTown = metresPerDp / rootScale
                body.carry(gesture.dx * toTown, -gesture.dy * toTown) // screen y is down, town y is up
            }
            is Gesture.Release -> {
                body.release()
                Log.i(TAG, "release x=${body.x} y=${body.y} cancelled=${gesture.cancelled}")
            }
            null -> Unit
        }
    }
}

@Composable
fun TownVolume() {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val converter = LocalPhysicalLengthConverter.current
    val width = converter.dpToLength(VOLUME_W, LengthUnit.Meters)
    val height = converter.dpToLength(VOLUME_H, LengthUnit.Meters)
    val depth = converter.dpToLength(VOLUME_D, LengthUnit.Meters)
    val rootScale = minOf(width / 1.30f, height / 0.80f, depth / 0.90f)
    val groundY = -height / 2 + 0.05f * height

    val sfx = remember { Sfx() }
    val scene = remember { TownScene() }
    val hand = remember { Hand(scene, sfx) }
    hand.rootScale = rootScale
    hand.metresPerDp = converter.dpToLength(1000.dp, LengthUnit.Meters) / 1000f

    DisposableEffect(Unit) {
        onDispose {
            scene.root.destroy()
            sfx.release()
        }
    }
    LaunchedEffect(hand) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                hand.frame(((now - last) / 1e9f).coerceAtMost(0.1f))
                last = now
            }
        }
    }

    SpatialView(
        modifier = Modifier.fillMaxSize().pointerInput(Unit) {
            detectSpatialPointerEvent(context, TargetEntity.any()) { pointers ->
                pointers.forEach { hand.onPointer(it, density) }
                true
            }
        },
        initial = { content, attachments ->
            Log.i(TAG, "volume m=${width}x${height}x$depth rootScale=$rootScale density=$density")
            scene.root.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(0f, groundY, 0f))
                setScaleVector(Vector3(rootScale, rootScale, rootScale))
            }
            content.addEntity(scene.root)
            attachments.entity("hello")?.let { panel ->
                panel.at(0.45f * rootScale, groundY + 0.06f * rootScale, 0.38f * rootScale)
                content.addEntity(panel)
            }
        },
        attachments = {
            AttachmentPanel(id = "hello") {
                Box(
                    Modifier.clip(RoundedCornerShape(24.dp))
                        .backgroundMaterial(enable = true, style = Material.Regular)
                        .padding(horizontal = 32.dp, vertical = 16.dp)
                ) {
                    Text("hello")
                }
            }
        },
    )
}
