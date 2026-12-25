package dev.pocketcity.theyremember

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import dev.pocketcity.core.GuideStep

private val CREAM = Color(0xFFFFFAEC)
private val INK = Color(0xFF2A1F33)
private val PLUM = Color(0xFF6B4A8E)

/** Dark letters on cream, so that it can be read from where the player sits. */
@Composable
fun Card(text: String, size: Int) {
    Box(
        Modifier.clip(RoundedCornerShape(36.dp))
            .background(CREAM)
            .padding(horizontal = 36.dp, vertical = 18.dp)
    ) {
        Text(text, color = INK, fontSize = size.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Press(text: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(24.dp))
            .background(PLUM)
            .clickable(onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 8.dp)
    ) {
        Text(text, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

fun guideText(step: GuideStep) = when (step) {
    GuideStep.TAP -> "Tap someone to hear what they think."
    GuideStep.DROP_GUS -> "Pick up Gus. Drop him in the fountain."
    GuideStep.SUN -> "Drag the sun across the sky to end the day."
    GuideStep.MORNING -> "Good morning. Touch anyone."
    GuideStep.CAKE -> "They remember. Leave a cake to say sorry."
    GuideStep.BEX -> "Bex wants a turn. Try the fountain, from high up!"
    GuideStep.TOWN -> "The town is yours. Everyone has a secret wish."
    GuideStep.DONE -> null
}

/** 7.4: the guide's one line, above the day, the time and the restart button. */
@Composable
fun FrontPanel(
    clock: String, guide: String?, canSkip: Boolean, confirming: Boolean,
    onSkip: () -> Unit, onRestart: () -> Unit, onConfirm: (Boolean) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (guide != null) {
            Row(
                Modifier.clip(RoundedCornerShape(32.dp)).background(CREAM)
                    .padding(horizontal = 30.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Text(guide, color = INK, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (canSkip) Press("Skip", onSkip)
            }
        }
        Row(
            Modifier.clip(RoundedCornerShape(32.dp)).background(CREAM)
                .padding(horizontal = 24.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (confirming) {
                // "No" sits where "Restart" was, so that pressing twice does no harm.
                Press("Yes") { onRestart() }
                Text("Start a new town?", color = INK, fontSize = 22.sp)
                Press("No") { onConfirm(false) }
            } else {
                Text(clock, color = INK, fontSize = 26.sp)
                Press("Restart") { onConfirm(true) }
            }
        }
    }
}

/** 7.6: the unfolded paper. */
@Composable
fun PaperPanel(page: Newspaper.Page, onClose: () -> Unit) {
    Column(
        Modifier.width(720.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFFF7F1E1))
            .clickable(onClick = onClose).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("The Daily Crumb", color = INK, fontSize = 52.sp, fontWeight = FontWeight.Bold)
        Text("Day ${page.day}", color = INK, fontSize = 24.sp)
        Box(Modifier.padding(vertical = 12.dp).width(656.dp).height(4.dp).background(INK))
        Text(page.lead, color = INK, fontSize = 40.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        page.city?.let { city ->
            // In an extra edition the biggest story is already the headline.
            val items = if (city.lead == page.lead) city.others else listOf(city.lead) + city.others
            Box(Modifier.padding(vertical = 10.dp).width(656.dp).height(2.dp).background(INK))
            Text("AROUND THE CITY", color = INK, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            items.forEach { Text(it, color = INK, fontSize = 24.sp, textAlign = TextAlign.Center) }
            Text(city.quote, color = INK, fontSize = 22.sp, textAlign = TextAlign.Center)
        }
        page.second?.let {
            Box(Modifier.padding(vertical = 12.dp).width(300.dp).height(2.dp).background(INK))
            Text(it, color = INK, fontSize = 30.sp, textAlign = TextAlign.Center)
        }
        Box(Modifier.padding(vertical = 14.dp).width(656.dp).height(2.dp).background(INK))
        Text(page.footer, color = INK, fontSize = 22.sp, textAlign = TextAlign.Center)
    }
}

/** Today's three requests. Click to fold it away. */
@Composable
fun OrdersBoard(orders: List<Orders.Order>, stamps: Int, alert: String?, folded: Boolean, onFold: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(28.dp)).background(CREAM).clickable(onClick = onFold).padding(24.dp)) {
        Text("Today's orders    Stamps: $stamps", color = INK, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        alert?.let { Text(it, color = Color(0xFFB3261E), fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        if (!folded) orders.forEach {
            val count = if (it.goal > 1) "  (${it.done}/${it.goal})" else ""
            Text((if (it.finished) "✔  " else "○  ") + it.text + count, color = INK, fontSize = 28.sp)
        }
    }
}

/** The menu of things to call down on the city. */
@Composable
fun SummonMenu(note: String, open: Boolean, onToggle: () -> Unit, onSummon: (Summon) -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(28.dp)).background(CREAM).padding(20.dp).width(440.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(if (open) "Summon  (hide)" else "Summon  (show)", Modifier.clickable(onClick = onToggle),
            color = INK, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        if (!open) return@Column
        Summon.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach {
                    Box(
                        Modifier.width(136.dp).height(64.dp).clip(RoundedCornerShape(18.dp)).background(INK)
                            .clickable { onSummon(it) },
                        contentAlignment = Alignment.Center,
                    ) { Text(it.label, color = CREAM, fontSize = 20.sp, textAlign = TextAlign.Center) }
                }
            }
        }
        Text(note, color = INK, fontSize = 22.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun ChainBanner(text: String?) {
    if (text == null) return
    Box(Modifier.clip(RoundedCornerShape(28.dp)).background(Color(0xFFB3261E)).padding(horizontal = 28.dp, vertical = 12.dp)) {
        Text(text, color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
    }
}
