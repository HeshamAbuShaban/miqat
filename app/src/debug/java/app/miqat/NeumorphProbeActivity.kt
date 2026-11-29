package app.miqat

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.LightPhase
import app.miqat.ui.LocalLightPhase
import app.miqat.ui.MiqatTheme
import app.miqat.ui.Neo
import app.miqat.ui.neuSurface

/**
 * HIDDEN DEBUG PREVIEW v5 (app/src/debug only; never in a release build).
 * No Canvas, no matchParentSize. A 1dp MAGENTA border at exact disc bounds is
 * the verifier's ground truth. Green markers on the shadow side, red on the
 * highlight side, 4dp, at sampleDp (device px→dp). `tools/verify_neumorph.py`
 * finds magenta, computes disc bounds, samples raw RGB. No pass/fail here.
 */
class NeumorphProbeActivity : androidx.activity.ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ProbeRoot() }
    }
}

@Composable
fun ProbeRoot() {
    MiqatTheme(dark = true, reducedMaterial = false) {
        CompositionLocalProvider(LocalLightPhase provides LightPhase.MAGHRIB) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                ProbeContent()
            }
        }
    }
}

@Composable
fun ProbeContent() {
    val density = LocalDensity.current
    // device px → dp for sampling markers; CSS 4,8,12,16,20 ⇔ device 4,8,12,16,20 here
    val sampleDp: List<Dp> = listOf(4, 8, 12, 16, 20).map { with(density) { it.toDp() } }
    Box(Modifier.fillMaxSize().background(Neo.bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("PROBE v5", color = Color.Green, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(30.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(80.dp)) {
                ProbeDisc(raised = true, sampleDp = sampleDp)   // left = raised
                ProbeDisc(raised = false, sampleDp = sampleDp)  // right = recessed
            }
        }
    }
}

@Composable
private fun ProbeDisc(raised: Boolean, sampleDp: List<Dp>) {
    val discSize = 88.dp
    val shadowOnRight = raised            // +x+y light: raised shadow +dir(out), recessed shadow -dir(in)
    Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
        // 1dp magenta border at EXACT disc bounds — verifier ground truth
        Box(Modifier.size(discSize).border(1.dp, Color.Magenta, RoundedCornerShape(discSize / 2)))
        // actual disc, 1dp inside magenta; uses the REAL neuSurface (untouched)
        Box(Modifier.size(discSize - 2.dp).neuSurface(radius = (discSize - 2.dp) / 2, raised = raised))
        // green markers: shadow side; red markers: highlight side. physical x, absoluteOffset (RTL-safe)
        val greenX = if (shadowOnRight) discSize / 2 + 0.dp else -(discSize / 2 + 0.dp)
        sampleDp.forEach { d ->
            val gx = if (shadowOnRight) discSize / 2 + d else -(discSize / 2 + d)
            val hx = if (shadowOnRight) -(discSize / 2 + d) else discSize / 2 + d
            Box(Modifier.absoluteOffset(x = gx, y = 0.dp).size(4.dp).background(Color.Green))
            Box(Modifier.absoluteOffset(x = hx, y = 0.dp).size(4.dp).background(Color.Red))
        }
    }
}
