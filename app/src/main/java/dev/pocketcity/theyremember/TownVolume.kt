package dev.pocketcity.theyremember

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialPointerEvent
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.Material
import dev.pocketcity.core.GodAction
import dev.pocketcity.core.Simulation
import dev.pocketcity.core.World
import dev.pocketcity.core.WorldEvent
import kotlin.random.Random

const val TAG = "TheyRemember"

// Must match the default container size in AndroidManifest.xml.
private val VOLUME_W = 1600.dp
private val VOLUME_H = 1100.dp
private val VOLUME_D = 1200.dp

private fun clockText(world: World): String {
    val minutes = ((world.hour % 1f) * 6).toInt() * 10
    return "Day %d  %02d:%02d".format(world.day, world.hour.toInt(), minutes)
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
    val sim = remember { Simulation(Random(System.nanoTime())) }
    val hand = remember { GodHand() }
    val clock = remember { mutableStateOf(clockText(sim.world)) }
    // The pointer moves in volume metres; the town is drawn at rootScale.
    hand.townPerDp = converter.dpToLength(1000.dp, LengthUnit.Meters) / 1000f / rootScale

    DisposableEffect(Unit) {
        onDispose {
            scene.root.destroy()
            sfx.release()
        }
    }
    LaunchedEffect(sim) {
        var last = withFrameNanos { it }
        var loggedDay = 0
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceAtMost(0.1f)
                last = now
                val actions = hand.take()
                if (actions.any { it is GodAction.Tap }) sfx.beep() // placeholder until the M4 sounds
                sim.step(dt, actions).forEach { event ->
                    if (event !is WorldEvent.Say) Log.i(TAG, "event $event")
                }
                scene.draw(sim.world, dt)
                clock.value = clockText(sim.world)
                if (sim.world.day != loggedDay) {
                    loggedDay = sim.world.day
                    Log.i(TAG, "day $loggedDay began")
                }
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
            Log.i(TAG, "town added rootScale=$rootScale")
            scene.root.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(0f, groundY, 0f))
                setScaleVector(Vector3(rootScale, rootScale, rootScale))
            }
            content.addEntity(scene.root)
            attachments.entity("hud")?.let { panel ->
                panel.at(0f, groundY + 0.03f * rootScale, 0.43f * rootScale)
                content.addEntity(panel)
            }
        },
        attachments = {
            AttachmentPanel(id = "hud") {
                Box(
                    Modifier.clip(RoundedCornerShape(24.dp))
                        .backgroundMaterial(enable = true, style = Material.Regular)
                        .padding(horizontal = 32.dp, vertical = 16.dp)
                ) {
                    Text(clock.value)
                }
            }
        },
    )
}
