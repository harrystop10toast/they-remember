package dev.pocketcity.theyremember

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import dev.pocketcity.core.ResidentId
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
private fun Label(text: String, size: Int) {
    Box(
        Modifier.clip(RoundedCornerShape(32.dp))
            .backgroundMaterial(enable = true, style = Material.Regular)
            .padding(horizontal = 32.dp, vertical = 16.dp)
    ) {
        Text(text, fontSize = size.sp)
    }
}

/** Dark letters on cream, so that it can be read from where the player sits. */
@Composable
private fun Card(text: String, size: Int) {
    Box(
        Modifier.clip(RoundedCornerShape(36.dp))
            .background(Color(0xFFFFFAEC))
            .padding(horizontal = 36.dp, vertical = 18.dp)
    ) {
        Text(text, color = Color(0xFF2A1F33), fontSize = size.sp, fontWeight = FontWeight.Bold)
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
    val scene = remember { TownScene(sfx) }
    val bubbles = remember { Bubbles(context).also { scene.onSlam = it::hush } }
    val sim = remember { Simulation(Random(System.nanoTime())) }
    val hand = remember { GodHand() }
    val clock = remember { mutableStateOf(clockText(sim.world)) }
    // The pointer moves in volume metres; the town is drawn at rootScale.
    hand.townPerDp = converter.dpToLength(1000.dp, LengthUnit.Meters) / 1000f / rootScale

    /** The one way the town changes, then everything that shows or sounds it. */
    fun step(dt: Float, actions: List<GodAction>, quiet: Boolean = false) {
        for (action in actions) {
            if (action is GodAction.Tap || action is GodAction.TapRoof) sfx.play(Sound.POP)
            if (action is GodAction.Grab) sfx.play(Sound.LIFT)
        }
        sim.step(dt, actions).forEach { event ->
            if (event !is WorldEvent.Say) Log.i(TAG, "event $event")
            if (!quiet) {
                scene.onEvent(event, sim.world)
                bubbles.onEvent(event)
            }
        }
    }

    DisposableEffect(Unit) {
        val stopDevTools = startDevTools(context, sim) { actions, quiet -> step(if (quiet) 0.1f else 0f, actions, quiet) }
        onDispose {
            stopDevTools()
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
                hand.sunX = scene.sunX(sim.world)
                hand.cakeOnStand = sim.world.cakeOnStand
                step(dt, hand.take())
                scene.draw(sim.world, dt, hand.cakeGhost)
                bubbles.update(sim.world, dt, if (scene.comedy.cards.any { it != null }) 0.25f else 0f)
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
                panel.at(0f, groundY - 0.022f * rootScale, 0.43f * rootScale)
                content.addEntity(panel)
            }
            for (i in 0..2) {
                attachments.entity("card:$i")?.let { panel ->
                    panel.enabled = false
                    scene.root.addChild(panel)
                    scene.comedy.panels[i] = panel
                }
            }
            ResidentId.entries.forEach { id ->
                attachments.entity("bubble:${id.name}")?.let { panel ->
                    panel.enabled = false
                    scene.root.addChild(panel)
                    bubbles.panels[id] = panel
                }
            }
        },
        attachments = {
            AttachmentPanel(id = "hud") { Label(clock.value, 20) }
            for (i in 0..2) {
                AttachmentPanel(id = "card:$i") { scene.comedy.cards[i]?.let { Card(it, 72) } }
            }
            ResidentId.entries.forEach { id ->
                AttachmentPanel(id = "bubble:${id.name}") {
                    bubbles.text[id]?.let { Card(it, 42) }
                }
            }
        },
    )
}
