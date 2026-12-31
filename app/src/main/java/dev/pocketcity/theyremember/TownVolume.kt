package dev.pocketcity.theyremember

import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.pocketcity.core.GuideStep
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialPointerEvent
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import dev.pocketcity.core.GodAction
import dev.pocketcity.core.ResidentId
import dev.pocketcity.core.Simulation
import dev.pocketcity.core.World
import dev.pocketcity.core.WorldEvent
import kotlin.random.Random

const val TAG = "TheyRemember"

// Must match the default container size in AndroidManifest.xml.
private val VOLUME_W = 4600.dp
private val VOLUME_H = 1300.dp
private val VOLUME_D = 3200.dp

private fun clockText(world: World): String {
    val minutes = ((world.hour % 1f) * 6).toInt() * 10
    return "Day %d  %02d:%02d".format(world.day, world.hour.toInt(), minutes)
}

/** The count beside the clock, once anyone is talking. */
private fun rumourText(scared: Int, amazed: Int) =
    if (scared + amazed == 0) "" else "  \u00b7  $scared scared, $amazed amazed"

@Composable
fun TownVolume() {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val converter = LocalPhysicalLengthConverter.current
    val width = converter.dpToLength(VOLUME_W, LengthUnit.Meters)
    val height = converter.dpToLength(VOLUME_H, LengthUnit.Meters)
    val depth = converter.dpToLength(VOLUME_D, LengthUnit.Meters)
    val rootScale = minOf(width / 4.20f, height / 0.85f, depth / 3.20f)
    // Room underneath for the model's base.
    val groundY = -height / 2 + 0.14f * rootScale
    // The city grows backwards from the square, so its middle is not the middle of the volume.
    val cityZ = -(CITY_FRONT + CITY_BACK) / 2 * rootScale

    val sfx = remember { Sfx() }
    val scene = remember { TownScene(context, sfx) }
    val bubbles = remember { Bubbles(context).also { scene.onSlam = it::hush } }
    val store = remember { SaveStore(context) }
    val newspaper = remember { Newspaper(context) }
    val orders = remember { Orders(context, sfx).also { board ->
        scene.citizens.gazette.onNote = { board.on(it); scene.monument.on(it) }
    } }
    val folded = remember { mutableStateOf(false) }
    val menuOpen = remember { mutableStateOf(true) }
    var sim by remember {
        mutableStateOf(Simulation(Random(System.nanoTime())).also { town -> store.load()?.let(town::restore) })
    }
    val guide = remember { mutableStateOf(sim.world.guide.step) }
    val page = remember { mutableStateOf<Newspaper.Page?>(null) }
    val confirming = remember { mutableStateOf(false) }
    val queued = remember { mutableListOf<GodAction>() }
    val paper = remember { PaperView() }
    val hand = remember { GodHand() }
    val clock = remember { mutableStateOf(clockText(sim.world)) }
    // The pointer moves in volume metres; the town is drawn at rootScale.
    hand.townPerDp = converter.dpToLength(1000.dp, LengthUnit.Meters) / 1000f / rootScale

    /** The one way the town changes, then everything that shows or sounds it. */
    fun step(dt: Float, actions: List<GodAction>, quiet: Boolean = false) {
        for (action in actions) {
            if (action is GodAction.Tap || action is GodAction.TapRoof) sfx.play(Sound.POP)
            if (action is GodAction.Grab) sfx.play(Sound.LIFT)
            if (action == GodAction.TapPaper) {
                // Tap to read, tap again to fold it.
                val news = sim.world.paper
                if (paper.open) paper.close() else if (news != null) {
                    paper.open()
                    page.value = newspaper.page(news, scene.citizens.gazette.yesterday())
                    sfx.play(Sound.RUSTLE)
                    Log.i(TAG, "paper read: ${page.value?.lead}")
                }
            }
        }
        sim.step(dt, actions).forEach { event ->
            if (event !is WorldEvent.Say) Log.i(TAG, "event $event")
            if (!quiet) {
                scene.onEvent(event, sim.world)
                bubbles.onEvent(event)
                if (event is WorldEvent.PaperDelivered) {
                    paper.deliver()
                    sfx.play(Sound.RUSTLE)
                }
            }
        }
    }

    /** Keeps the town when the app is put away. */
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, sim) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) store.save(sim.snapshot())
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    DisposableEffect(sim) {
        val stopDevTools = startDevTools(context, sim) { actions, quiet -> step(if (quiet) 0.1f else 0f, actions, quiet) }
        onDispose { stopDevTools() }
    }
    DisposableEffect(Unit) {
        onDispose {
            store.save(sim.snapshot())
            scene.root.destroy()
            sfx.release()
        }
    }
    LaunchedEffect(sim) {
        var last = withFrameNanos { it }
        var loggedDay = 0
        var savedDay = sim.world.day
        var sinceSave = 0f
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceAtMost(0.1f)
                last = now
                hand.sunX = scene.sunX(sim.world)
                hand.cakeOnStand = sim.world.cakeOnStand
                step(dt, hand.take() + queued.toList().also { queued.clear() })
                hand.takeTouches().forEach(scene::touch)
                guide.value = sim.world.guide.step
                paper.update(sim.world, dt)
                if (!paper.open) page.value = null
                // Bex keeps waving while she waits for her dive.
                if (guide.value == GuideStep.BEX) scene.beckon(ResidentId.BEX)
                scene.showGuide(guide.value == GuideStep.DROP_GUS)
                scene.draw(sim.world, dt, hand.cakeGhost)
                bubbles.update(sim.world, dt, if (scene.comedy.cards.any { it != null }) 0.25f else 0f)
                clock.value = clockText(sim.world) + rumourText(scene.citizens.scared(), scene.citizens.amazed())
                if (sim.world.day != loggedDay) {
                    if (loggedDay != 0) {
                        scene.citizens.gazette.newDay()
                        orders.newDay()
                        scene.monument.night(scene.citizens.scared(), scene.citizens.amazed())
                        scene.citizens.sleepOnIt()
                        scene.emergencies.expect(orders.wantsFire)
                    }
                    loggedDay = sim.world.day
                    Log.i(TAG, "day $loggedDay began")
                }
                // Saved every morning at six, and every few seconds in case the app is simply killed.
                sinceSave += dt
                if (sim.world.day != savedDay || sinceSave >= 15f) {
                    sinceSave = 0f
                    savedDay = sim.world.day
                    store.save(sim.snapshot())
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
            scene.onPost = {
                // Click once to print, again to fold it away.
                if (paper.open) paper.close() else {
                    paper.open()
                    page.value = newspaper.extra(sim.world.day, scene.citizens.gazette.today())
                    sfx.play(Sound.RUSTLE)
                    Log.i(TAG, "extra edition: ${page.value?.lead}")
                }
            }
            Log.i(TAG, "town added rootScale=$rootScale")
            scene.root.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(0f, groundY, cityZ))
                setScaleVector(Vector3(rootScale, rootScale, rootScale))
            }
            content.addEntity(scene.root)
            attachments.entity("hud")?.let { panel ->
                panel.at(0f, groundY + 0.028f * rootScale, cityZ + 0.45f * rootScale)
                content.addEntity(panel)
            }
            attachments.entity("orders")?.let { panel ->
                panel.at(-0.58f * rootScale, groundY + 0.50f * rootScale, cityZ + 0.20f * rootScale)
                content.addEntity(panel)
            }
            attachments.entity("summon")?.let { panel ->
                panel.at(0.68f * rootScale, groundY + 0.66f * rootScale, cityZ + 0.20f * rootScale)
                content.addEntity(panel)
            }
            attachments.entity("chain")?.let { panel ->
                panel.at(0f, groundY + 0.42f * rootScale, cityZ + 0.30f * rootScale)
                content.addEntity(panel)
            }
            scene.root.addChild(paper.root)
            attachments.entity("paper")?.let { panel ->
                panel.enabled = false
                scene.root.addChild(panel)
                paper.panel = panel
            }
            scene.addTouchables(paper.root)
            attachments.entity("plaque")?.let { panel ->
                scene.root.addChild(panel)
                scene.monument.panel = panel
            }
            for (i in 0..2) {
                attachments.entity("card:$i")?.let { panel ->
                    panel.enabled = false
                    scene.root.addChild(panel)
                    scene.comedy.panels[i] = panel
                }
            }
            for (i in 0 until Citizens.SLOTS) {
                attachments.entity("citizen:$i")?.let { panel ->
                    panel.enabled = false
                    scene.root.addChild(panel)
                    scene.citizens.panels[i] = panel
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
            AttachmentPanel(id = "hud") {
                FrontPanel(
                    clock.value, guideText(guide.value), guide.value != GuideStep.TOWN, confirming.value,
                    onSkip = { queued.add(GodAction.SkipGuide) },
                    onRestart = {
                        confirming.value = false
                        store.delete()
                        bubbles.clear()
                        scene.citizens.forget()
                        scene.builders.reset()
                        scene.emergencies.reset()
                        scene.summons.reset()
                        orders.reset()
                        scene.monument.reset()
                        paper.reset()
                        page.value = null
                        sim = Simulation(Random(System.nanoTime()))
                        Log.i(TAG, "new town")
                    },
                    onConfirm = { confirming.value = it })
            }
            AttachmentPanel(id = "orders") {
                OrdersBoard(orders.list, orders.stamps.value, scene.emergencies.alert.value, folded.value) {
                    folded.value = !folded.value
                }
            }
            AttachmentPanel(id = "summon") {
                SummonMenu(scene.summons.note.value, menuOpen.value, { menuOpen.value = !menuOpen.value }, scene.summons::summon)
            }
            AttachmentPanel(id = "chain") {
                ChainBanner(scene.chain.banner.value)
            }
            AttachmentPanel(id = "paper") {
                page.value?.let { PaperPanel(it) { queued.add(GodAction.TapPaper) } }
            }
            AttachmentPanel(id = "plaque") { Card(scene.monument.plaque.value, 24) }
            for (i in 0..2) {
                AttachmentPanel(id = "card:$i") { scene.comedy.cards[i]?.let { Card(it, 72) } }
            }
            for (i in 0 until Citizens.SLOTS) {
                AttachmentPanel(id = "citizen:$i") { scene.citizens.text[i]?.let { Card(it, 34) } }
            }
            ResidentId.entries.forEach { id ->
                AttachmentPanel(id = "bubble:${id.name}") {
                    bubbles.text[id]?.let { Card(it, 42) }
                }
            }
        },
    )
}
