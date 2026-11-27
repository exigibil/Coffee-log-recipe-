package com.example.ui.dialogs

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.WaterPpmInputSection
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.WaterPpmHelper

const val SNAP_MANUAL_URL: String = "https://oddlyspecific.coffee/qr-manual"

data class BrewGuidePreset(
    val methodName: String,
    val brewMethod: String,
    val dose: String,
    val targetWaterMl: String,
    val yieldMl: String,
    val timeSec: Int,
    val grindSetting: String,
    val waterTemp: String,
    val waterPpm: String = "",
    val notes: String = "",
    val stages: List<BrewPourStageRecord>
)

data class BrewRatioItem(
    val name: String,
    val ratio: String,
    val desc: String
)

data class BrewRecipeGuide(
    val method: String,
    val badge: String,
    val iconEmoji: String,
    val ratio: String,
    val dose: String,
    val water: String,
    val time: String,
    val temp: String,
    val grindSize: String,
    val targetYield: String,
    val steps: List<String>,
    val proTips: String,
    val intro: String = "",
    val sourceName: String = "",
    val manualUrl: String = "",
    val preset: BrewGuidePreset? = null,
    val ratioGuide: List<BrewRatioItem> = emptyList(),
    val goldenRules: List<String> = emptyList(),
    val useSnapLogo: Boolean = false
)

fun isAllowedManualHttpUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "http" && scheme != "https") return false
    return !uri.host.isNullOrBlank()
}

fun buildDefaultBrewGuides(): List<BrewRecipeGuide> = listOf(
    BrewRecipeGuide(
        method = "ESPRESSO",
        badge = "PRESSURE EXTRACTION (9 BAR)",
        iconEmoji = "☕",
        ratio = "1 : 2.0 (Normale Standard)",
        dose = "18.0g freshly ground coffee",
        water = "Filtered soft water (~93.0°C / 200°F)",
        time = "27 – 29 seconds",
        temp = "93°C (92°C for dark, 94°C for light)",
        grindSize = "Fine (clumps together lightly when pinched)",
        targetYield = "36.0g liquid espresso in cup",
        steps = listOf(
            "Flush group head briefly and wipe portafilter basket dry with a clean cloth.",
            "Grind 18.0g into basket. Use a WDT needle tool to break clumps and evenly fluff the grounds.",
            "Level the surface gently. Tamp firmly and level with 15–20 kg pressure until grounds are fully compressed.",
            "Insert and lock portafilter. Place preheated cup and scale under spouts, tare to 0.0g.",
            "Start pump and timer immediately. If pre-infusion is available, soak grounds for 3–5 seconds at 3 bar.",
            "Watch flow: First viscous drops should appear around 5–7 seconds, coalescing into a steady honey-like stream.",
            "Stop extraction promptly when scale reads 36.0g (between 27–29 seconds).",
            "Stir espresso with a small spoon before sipping to blend crema oils with sweet dense body."
        ),
        proTips = "Dial-in rules: If shot finishes in <25s (sour/thin), grind finer. If shot finishes in >32s (bitter/dry), grind coarser. Change only one variable at a time!",
        ratioGuide = listOf(
            BrewRatioItem("Ristretto", "1 : 1 — 1 : 1.5", "Rich, heavy body, reduced acidity"),
            BrewRatioItem("Espresso Normale", "1 : 2 — 1 : 2.5", "Standard espresso, balanced sweet & sour"),
            BrewRatioItem("Lungo", "1 : 3 — 1 : 4", "High extraction, lighter body, tea-like")
        ),
        goldenRules = listOf(
            "Lock Dose First: Keep dry grounds consistent (e.g. 18.0g) while dialing in.",
            "Taste Sour / Salty? Increase yield or grind slightly finer to extract more sweetness.",
            "Taste Bitter / Dry / Astringent? Decrease yield or coarsen grind to extract less.",
            "Water Temp: 92°C–94°C for dark/medium roasts, 94°C–96°C for light roasts."
        )
    ),
    BrewRecipeGuide(
        method = "V60",
        badge = "PERCOLATION FILTER",
        iconEmoji = "⏳",
        ratio = "1 : 16.6 (60g coffee per 1 Liter)",
        dose = "30.0g medium-fine coffee",
        water = "500.0g filtered water at 94°C",
        time = "3:00 – 3:30 minutes total drawdown",
        temp = "94°C (201°F)",
        grindSize = "Medium-Fine (like kosher sea salt)",
        targetYield = "~430g liquid brew (grounds retain ~2x weight)",
        steps = listOf(
            "Fold cone paper filter along seam, place in Hario V60 dripper, rinse thoroughly with hot water to eliminate paper taste and preheat server. Discard rinse water.",
            "Add 30.0g ground coffee into filter. Make a shallow central well with finger, tare scale to 0.0g.",
            "Phase 1 - The Bloom (0:00 – 0:45): Pour 60g water (2x coffee weight) in spiral circles, ensuring all dry grounds are saturated. Give cone one gentle swirl. Wait 45s to allow CO2 degassing.",
            "Phase 2 - First Pour (0:45 – 1:30): Pour in steady, slow concentric spirals from center outward (avoiding direct stream onto filter paper) up to 250g.",
            "Phase 3 - Second Pour (1:30 – 2:15): Continue spiral pouring smoothly until reaching the final target of 500.0g.",
            "Phase 4 - Drawdown (2:15 – 3:30): Give cone one gentle swirl to wash down clinging grounds and settle a flat coffee bed. Allow liquid to drain completely by 3:00–3:30.",
            "Swirl carafe to aerate and equalize temperature before pouring into cup."
        ),
        proTips = "If drawdown stalls past 3:45 (muddy/bitter), coarsen grind or check grinder fines. If water drains too fast under 2:30 (sour/weak), grind finer.",
        ratioGuide = listOf(
            BrewRatioItem("Filter / V60 Standard", "1 : 16.6 (60g/L)", "Bright clarity, sparkling fruit acidity"),
            BrewRatioItem("Balanced Daily", "1 : 16 (62.5g/L)", "Sweet, balanced body and clean finish"),
            BrewRatioItem("Richer Cup", "1 : 15 (66g/L)", "Higher sweetness and fuller mouthfeel")
        ),
        goldenRules = listOf(
            "Lock Dose & Pour Water First: Keep 30g coffee to 500g water steady while tuning grind.",
            "Taste Sour / Thin (<2:30 drawdown)? Grind slightly finer or raise water temp to extract more.",
            "Taste Bitter / Muddy (>3:45 drawdown)? Coarsen grind and pour gently near the center.",
            "Water Temp: 92°C–94°C for medium roasts, 94°C–96°C for dense light roasts."
        )
    ),
    BrewRecipeGuide(
        method = "SNAP (Oddly Specific)",
        badge = "ACTIVE POUR-OVER (ROMANIA)",
        iconEmoji = "",
        useSnapLogo = true,
        intro = "An active pour-over brewer, patented and designed in Romania for extraction control.",
        ratio = "1 : 17.2 – 17.6",
        dose = "14.5g medium-fine coffee",
        water = "250ml pour (up to 255ml target) at 93°C",
        time = "2:10 – 2:40 total brew time",
        temp = "93°C",
        grindSize = "Medium-Fine",
        targetYield = "1.2 – 1.5% TDS (~225ml)",
        steps = listOf(
            "Rinse a paper filter with hot water, preheat the brewer, discard the rinse water, and weigh in 14.5g of medium-fine coffee.",
            "Bloom (60ml, 25 sec): Pour 60ml evenly to saturate the grounds. Once the 25-second bloom finishes, trigger 4 snaps, then pause for a 10-second wait.",
            "Pour 2 (up to 120ml): Add 60ml in calm concentric circles to hit 120ml on the scale, then take a 10-second wait before the next pour.",
            "Pour 3 (up to 200ml): Pour another 80ml steadily to bring total water to 200ml, followed by a 10-second wait.",
            "Final Pour (250ml / 255ml target): Pour the remaining 50ml up to 250ml (max 255ml target), and fire 4 snaps at the end of the pour.",
            "Drawdown (2:10 – 2:40): Let the coffee drain completely between 2:10 and 2:40 for 1.2–1.5% TDS (~225ml), swirl gently, and serve."
        ),
        proTips = "Hold a steady 10-second wait between pours so the 4 post-bloom snaps and 4 final snaps keep extraction balanced inside 1.2–1.5% TDS; adjust grind slightly to stay within 2:10–2:40.",
        sourceName = "Oddly Specific",
        manualUrl = SNAP_MANUAL_URL,
        preset = BrewGuidePreset(
            methodName = "SNAP (Oddly Specific)",
            brewMethod = "Snap",
            dose = "14.5",
            targetWaterMl = "255",
            yieldMl = "225",
            timeSec = 150,
            grindSetting = "Medium-Fine",
            waterTemp = "93",
            notes = "Target: 1.2-1.5% TDS (10s wait between pours). Manual: $SNAP_MANUAL_URL",
            stages = listOf(
                BrewPourStageRecord(stepNumber = 1, label = "Bloom", waterMl = "60", timeSec = 25, snaps = 4),
                BrewPourStageRecord(stepNumber = 2, label = "Pour 2", waterMl = "60", timeSec = 35, snaps = null),
                BrewPourStageRecord(stepNumber = 3, label = "Pour 3", waterMl = "80", timeSec = 40, snaps = null),
                BrewPourStageRecord(stepNumber = 4, label = "Pour 4", waterMl = "50", timeSec = 50, snaps = 4)
            )
        ),
        ratioGuide = listOf(
            BrewRatioItem("Snap Standard", "1 : 17.2 — 1 : 17.6", "Target 1.2–1.5% TDS (~225ml yield)"),
            BrewRatioItem("Higher Strength", "1 : 16 (15.5g / 250ml)", "Richer body while keeping 4+4 snap cadence")
        ),
        goldenRules = listOf(
            "Lock Dose & 10s Waits: Keep 14.5g dose and 10-second pauses fixed between pours.",
            "Taste Sour / Fast (<2:10 drawdown)? Grind slightly finer or pour up to the full 255ml.",
            "Taste Bitter / Slow (>2:40 drawdown)? Coarsen grind slightly so post-snap drawdown finishes on time.",
            "Water Temp: 93°C baseline (94°C–95°C for high-altitude light roasts)."
        )
    ),
    BrewRecipeGuide(
        method = "AEROPRESS",
        badge = "GENTLE PRESSURE IMMERSION",
        iconEmoji = "🧪",
        ratio = "1 : 18.2 (55g coffee per 1 Liter)",
        dose = "11.0g fine-medium coffee",
        water = "200.0g filtered water at 93°C",
        time = "2:30 minutes total brew time",
        temp = "93°C (90°C for dark, 95°C for light)",
        grindSize = "Medium-Fine (slightly finer than V60)",
        targetYield = "~180g clean, sweet full-bodied cup",
        steps = listOf(
            "Place paper filter inside cap and screw onto AeroPress barrel (standard upright method — no pre-rinse needed).",
            "Add 11.0g ground coffee into chamber, shake gently to level, and tare scale to 0.0g.",
            "Pour 200.0g water at 93°C smoothly to wet all grounds evenly, then immediately insert plunger ~1cm to create a vacuum seal.",
            "Steep undisturbed until 2:00 minutes.",
            "At 2:00 minutes: Hold barrel and plunger together and give one gentle swirl to knock grounds off the walls.",
            "Wait 30 seconds (until 2:30) so coffee grounds settle cleanly to the bottom.",
            "Press steadily and gently for ~30 seconds until you hear a soft hiss, then stop pressing."
        ),
        proTips = "Stop pressing as soon as it hisses to keep harsh dry compounds out. If the cup tastes hollow or sour, grind slightly finer; if bitter, lower water temp to 90°C or coarsen grind.",
        ratioGuide = listOf(
            BrewRatioItem("Hoffmann Upright", "1 : 18.2 (55g/L)", "Clean clarity, sweet balanced cup"),
            BrewRatioItem("Classic AeroPress", "1 : 15 — 1 : 16", "Full body, punchier sweetness")
        ),
        goldenRules = listOf(
            "Lock Dose & Time First: Keep 11g / 200g and 2:30 total steep time steady.",
            "Taste Hollow / Sour? Grind finer or raise water temperature toward 95°C.",
            "Taste Bitter / Dry? Stop pressing right at the hiss, coarsen grind, or lower temp to 90°C.",
            "Water Temp: 90°C–92°C for dark/medium roasts, 93°C–95°C for light roasts."
        )
    ),
    BrewRecipeGuide(
        method = "COLD BREW",
        badge = "SLOW COLD IMMERSION",
        iconEmoji = "🧊",
        ratio = "1 : 8.0 (Rich Concentrate) or 1 : 12 (Ready to drink)",
        dose = "100.0g coarsely ground coffee",
        water = "800.0g cool filtered water",
        time = "16 – 20 hrs (room temp) or 20 – 24 hrs (refrigerated)",
        temp = "Room temp (20°C) or Chilled (4°C)",
        grindSize = "Coarse (like coarse sea salt or breadcrumbs)",
        targetYield = "~650g rich cold brew concentrate",
        steps = listOf(
            "Coarsely grind fresh coffee. Avoid fine dust to keep brew crystal-clear and sweet.",
            "Place grounds in a large brewing jar or French press. Add 800g cool filtered water.",
            "Stir gently for 30 seconds with a bamboo paddle or spoon to ensure all coffee grounds are fully wetted.",
            "Seal with airtight lid. Place in refrigerator for 20–24 hours (or cool dark cupboard for 16–18 hours).",
            "Primary Filtration: Decant liquid through a fine stainless steel mesh strainer to remove coarse grounds.",
            "Secondary Clarification: Pass concentrate through a rinsed V60 paper filter or cloth to capture micro-fines and oils.",
            "Transfer clean concentrate into an airtight glass bottle and store in refrigerator (fresh for 10–14 days)."
        ),
        proTips = "Serving: Dilute 1:1 with ice water, tonic water, whole milk, or oat milk. Cold extraction minimizes chlorogenic acid breakdown, yielding natural chocolate sweetness with zero bitterness.",
        ratioGuide = listOf(
            BrewRatioItem("Cold Concentrate", "1 : 8", "Rich base — dilute 1:1 with water or milk"),
            BrewRatioItem("Ready to Drink", "1 : 12", "Smooth, sweet straight over ice")
        ),
        goldenRules = listOf(
            "Lock Ratio First: Pick 1:8 for concentrate or 1:12 for ready-to-drink before adjusting time.",
            "Taste Weak / Under-extracted? Steep up to 24 hours in the fridge or step grind slightly finer.",
            "Taste Woody / Bitter / Silty? Use a coarser grind, shorten steep to 16–18h, and clarify through paper.",
            "Water Temp: Cold or cool filtered water (4°C–20°C) keeps acidity low and sweetness smooth."
        )
    ),
    BrewRecipeGuide(
        method = "FRENCH PRESS",
        badge = "FULL IMMERSION CLEAN METHOD",
        iconEmoji = "🫖",
        ratio = "1 : 13.3 (75g coffee per 1 Liter for robust body)",
        dose = "30.0g coarsely ground coffee",
        water = "400.0g water at 95°C",
        time = "9:00 – 10:00 minutes (Hoffmann Cupping Method)",
        temp = "95°C (directly off the boil)",
        grindSize = "Medium-Coarse",
        targetYield = "~340g silky, sweet, silt-free coffee",
        steps = listOf(
            "Preheat French press with hot water, then discard. Place 30.0g ground coffee inside, tare scale.",
            "Pour 400g water rapidly and vigorously directly off the boil to agitate and wet all grounds.",
            "Rest plunger lid on top of carafe to trap heat, but DO NOT press down. Leave untouched for 4:00 minutes.",
            "At 4:00 minutes: Remove lid. Use a spoon to gently stir the top crust 2–3 times. The crust will break and grounds will sink.",
            "Use two spoons to skim off the floating foam, white bubbles, and remaining surface grounds and discard. This eliminates bitter astringent fines.",
            "Replace plunger lid with mesh screen resting just below the liquid surface. DO NOT PLUNGE TO BOTTOM.",
            "Wait an additional 5:00 minutes (total 9:00–10:00). Micro-fines naturally settle to the bottom undisturbed.",
            "Decant slowly into your cup without depressing the plunger. Enjoy rich, heavy body without powdery sludge!"
        ),
        proTips = "Why avoid plunging? Forcing the plunger through the coffee bed creates turbulence, kicking fine sediment back into suspension. Gravity settling yields a cup as clean as pour-over with the heavy sweetness of immersion.",
        ratioGuide = listOf(
            BrewRatioItem("Full Body Immersion", "1 : 13.3 (75g/L)", "Rich, velvety mouthfeel and sweetness"),
            BrewRatioItem("Lighter Immersion", "1 : 15 — 1 : 16.6", "Cleaner aromatics, lighter texture")
        ),
        goldenRules = listOf(
            "Lock Ratio & Never Plunge: Let gravity settle fines for 5 minutes after skimming at 4:00.",
            "Taste Sour / Flat? Grind slightly finer (medium) or stir gently when breaking the crust.",
            "Taste Bitter / Muddy? Do not press the plunger to the bottom and always skim surface foam.",
            "Water Temp: 93°C–95°C directly off the boil for complete immersion extraction."
        )
    )
)

@Composable
internal fun BrewGuideCard(
    guide: BrewRecipeGuide,
    index: Int,
    onUsePreset: (BrewGuidePreset) -> Unit
) {
    val context = LocalContext.current

    fun openSafeUrl(rawUrl: String) {
        if (!isAllowedManualHttpUrl(rawUrl)) {
            Toast.makeText(context, "Only http/https manual links are allowed", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl.trim()))
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open manual link", Toast.LENGTH_SHORT).show()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("brew_guide_card_$index"),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (guide.useSnapLogo) {
                        Snap029LogoBadge(
                            width = 36.dp,
                            height = 26.dp,
                            numberFontSize = 10.sp,
                            modifier = Modifier.testTag("snap_029_badge_card")
                        )
                    } else {
                        Text(text = guide.iconEmoji, fontSize = 20.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = guide.method,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CoffeeText
                    )
                }

                Box(
                    modifier = Modifier
                        .background(CoffeePrimary.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = guide.badge,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
            }

            if (guide.intro.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = guide.intro,
                    fontSize = 11.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            BrewGuideParamsBox(guide = guide)

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Step-by-Step Procedure:",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            guide.steps.forEachIndexed { idx, step ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .background(CoffeeSurfaceVariant, CircleShape)
                            .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${idx + 1}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = step,
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeePrimary.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                    .border(1.dp, CoffeePrimary.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                    .padding(8.dp)
            ) {
                Text(
                    text = "💡 Pro Tip: ${guide.proTips}",
                    fontSize = 11.sp,
                    color = CoffeePrimary,
                    lineHeight = 15.sp
                )
            }

            if (guide.sourceName.isNotBlank() || guide.manualUrl.isNotBlank() || guide.preset != null) {
                Spacer(modifier = Modifier.height(10.dp))
                BrewGuideFooterActions(
                    guide = guide,
                    index = index,
                    onOpenManual = { openSafeUrl(guide.manualUrl) },
                    onUsePreset = { guide.preset?.let(onUsePreset) }
                )
            }
        }
    }
}

@Composable
private fun BrewGuideParamsBox(guide: BrewRecipeGuide) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        GuideParamRow(label = "⚖️ Brew Ratio", value = guide.ratio, isBold = true)
        GuideParamRow(label = "☕ Coffee Dose", value = guide.dose)
        GuideParamRow(label = "💧 Brew Water", value = guide.water)
        GuideParamRow(label = "⏱️ Brew Time", value = guide.time)
        GuideParamRow(label = "🌡️ Temperature", value = guide.temp)
        GuideParamRow(label = "⚙️ Grind Size", value = guide.grindSize)
        GuideParamRow(label = "🎯 Target Output", value = guide.targetYield)
    }
}

@Composable
private fun GuideParamRow(label: String, value: String, isBold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 11.sp, color = CoffeeTextMuted)
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
            color = if (isBold) CoffeePrimary else CoffeeText
        )
    }
}

@Composable
private fun BrewGuideFooterActions(
    guide: BrewRecipeGuide,
    index: Int,
    onOpenManual: () -> Unit,
    onUsePreset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (guide.sourceName.isNotBlank()) {
            Text(
                text = "Source: ${guide.sourceName}",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeText
            )
        }
        if (guide.manualUrl.isNotBlank()) {
            Text(
                text = guide.manualUrl,
                fontSize = 11.sp,
                color = CoffeePrimary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clickable(enabled = isAllowedManualHttpUrl(guide.manualUrl), onClick = onOpenManual)
                    .padding(vertical = 2.dp)
                    .testTag("link_brew_guide_manual_$index")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (guide.manualUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = onOpenManual,
                    enabled = isAllowedManualHttpUrl(guide.manualUrl),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_brew_manual_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInBrowser,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Open manual",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 1
                    )
                }
            }
            if (guide.preset != null) {
                Button(
                    onClick = onUsePreset,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_use_brew_guide_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = null,
                        tint = CoffeeOnPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Use this recipe",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeOnPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun UseBrewGuideRecipeDialog(
    preset: BrewGuidePreset,
    allCoffees: List<CoffeeWithRecipes>,
    initialCoffeeId: String? = null,
    preferredGrinder: String = "",
    onDismiss: () -> Unit,
    onConfirmSave: (
        targetCoffeeId: String?,
        newCoffeeName: String,
        newCoffeeRoaster: String,
        filledPreset: BrewGuidePreset,
        grinder: String
    ) -> Unit
) {
    var selectedCoffee by remember(allCoffees, initialCoffeeId) {
        mutableStateOf(
            allCoffees.find { it.coffee.id == initialCoffeeId } ?: allCoffees.firstOrNull()
        )
    }
    var useNewCoffee by remember(allCoffees) { mutableStateOf(allCoffees.isEmpty()) }
    var coffeeMenuExpanded by remember { mutableStateOf(false) }

    var newCoffeeName by remember { mutableStateOf("") }
    var newCoffeeRoaster by remember { mutableStateOf("") }
    var grinder by remember(preferredGrinder) { mutableStateOf(preferredGrinder) }
    var dose by remember(preset) { mutableStateOf(preset.dose) }
    var targetWaterMl by remember(preset) { mutableStateOf(preset.targetWaterMl) }
    var yieldMl by remember(preset) { mutableStateOf(preset.yieldMl) }
    var grindSetting by remember(preset) { mutableStateOf(preset.grindSetting) }
    var waterTemp by remember(preset) { mutableStateOf(preset.waterTemp) }
    var waterPpm by remember(preset) { mutableStateOf(preset.waterPpm) }
    var notes by remember(preset) { mutableStateOf(preset.notes) }

    val canSave = if (useNewCoffee) newCoffeeName.isNotBlank() else selectedCoffee != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_use_brew_guide_recipe"),
        title = {
            Text(
                text = "New ${preset.brewMethod} Brew Recipe",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (allCoffees.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GuideTargetToggleChip(
                            label = "Existing Coffee",
                            selected = !useNewCoffee,
                            onClick = { useNewCoffee = false },
                            modifier = Modifier.weight(1f)
                        )
                        GuideTargetToggleChip(
                            label = "New Coffee",
                            selected = useNewCoffee,
                            onClick = { useNewCoffee = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!useNewCoffee && allCoffees.isNotEmpty()) {
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                .clickable { coffeeMenuExpanded = true }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("dropdown_brew_guide_coffee"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedCoffee?.let { "${it.coffee.roaster} – ${it.coffee.name}" }
                                    ?: "Choose coffee…",
                                fontSize = 12.sp,
                                color = CoffeeText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeeTextSecondary)
                        }
                        DropdownMenu(
                            expanded = coffeeMenuExpanded,
                            onDismissRequest = { coffeeMenuExpanded = false },
                            modifier = Modifier.background(CoffeeSurfaceVariant)
                        ) {
                            allCoffees.take(30).forEach { cwr ->
                                DropdownMenuItem(
                                    text = { Text("${cwr.coffee.roaster} – ${cwr.coffee.name}", fontSize = 12.sp, color = CoffeeText) },
                                    onClick = {
                                        selectedCoffee = cwr
                                        coffeeMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    GuideFormField("Coffee Name *", newCoffeeName, { newCoffeeName = it }, "input_guide_new_coffee_name")
                    GuideFormField("Roaster", newCoffeeRoaster, { newCoffeeRoaster = it }, "input_guide_new_coffee_roaster")
                }

                GuideFormField("Grinder", grinder, { grinder = it }, "input_guide_grinder")

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideFormField("Dose (g)", dose, { dose = it }, "input_guide_dose", Modifier.weight(1f))
                    GuideFormField("Water (ml)", targetWaterMl, { targetWaterMl = it }, "input_guide_water", Modifier.weight(1f))
                    GuideFormField("Yield (ml)", yieldMl, { yieldMl = it }, "input_guide_yield", Modifier.weight(1f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideFormField("Grind", grindSetting, { grindSetting = it }, "input_guide_grind", Modifier.weight(1f))
                    GuideFormField("Temp (°C)", waterTemp, { waterTemp = it }, "input_guide_temp", Modifier.weight(1f))
                }

                WaterPpmInputSection(
                    waterPpm = waterPpm,
                    isEspresso = false,
                    onValueChange = { waterPpm = it },
                    fieldTestTag = "input_guide_water_ppm",
                    hintTestTag = "hint_guide_water_ppm",
                    infoTestTag = "info_guide_water_ppm"
                )

                GuideFormField("Notes", notes, { notes = it }, "input_guide_notes")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updatedPreset = preset.copy(
                        dose = dose.trim(),
                        targetWaterMl = targetWaterMl.trim(),
                        yieldMl = yieldMl.trim(),
                        grindSetting = grindSetting.trim(),
                        waterTemp = waterTemp.trim(),
                        waterPpm = WaterPpmHelper.normalizeForStorage(waterPpm),
                        notes = notes.trim().take(200)
                    )
                    onConfirmSave(
                        if (useNewCoffee) null else selectedCoffee?.coffee?.id,
                        newCoffeeName.trim(),
                        newCoffeeRoaster.trim(),
                        updatedPreset,
                        grinder.trim()
                    )
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_use_brew_guide")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = CoffeeOnPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Save Recipe", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}

@Composable
private fun GuideTargetToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .background(
                color = if (selected) CoffeePrimary.copy(alpha = 0.18f) else CoffeeSurfaceVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) CoffeePrimary else CoffeeTextSecondary
        )
    }
}

@Composable
private fun GuideFormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(text = label, fontSize = 10.sp, color = CoffeeTextMuted, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(2.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText,
                cursorColor = CoffeePrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag)
        )
    }
}

private data class BrewMethodTabMeta(
    val label: String,
    val tag: String
)

private val brewMethodTabs = listOf(
    BrewMethodTabMeta(label = "Espresso", tag = "brew_method_tab_espresso"),
    BrewMethodTabMeta(label = "V60", tag = "brew_method_tab_v60"),
    BrewMethodTabMeta(label = "Snap", tag = "brew_method_tab_snap"),
    BrewMethodTabMeta(label = "AeroPress", tag = "brew_method_tab_aeropress"),
    BrewMethodTabMeta(label = "Cold Brew", tag = "brew_method_tab_cold_brew"),
    BrewMethodTabMeta(label = "French Press", tag = "brew_method_tab_french_press")
)

@Composable
fun BrewScienceGuidesContent(
    onUsePreset: (BrewGuidePreset) -> Unit
) {
    val brewGuides = remember { buildDefaultBrewGuides() }
    var selectedGuideIndex by remember { mutableIntStateOf(0) }
    val safeIndex = selectedGuideIndex.coerceIn(0, brewGuides.lastIndex.coerceAtLeast(0))

    Column(modifier = Modifier.fillMaxSize()) {
        BrewMethodTabsBar(
            guides = brewGuides,
            selectedIndex = safeIndex,
            onSelectIndex = { selectedGuideIndex = it }
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("knowledge_brew_guides_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activeGuide = brewGuides[safeIndex]

            item(key = "guide_$safeIndex") {
                BrewGuideCard(
                    guide = activeGuide,
                    index = safeIndex,
                    onUsePreset = onUsePreset
                )
            }

            if (activeGuide.ratioGuide.isNotEmpty() || activeGuide.goldenRules.isNotEmpty()) {
                item(key = "ratios_rules_$safeIndex") {
                    RecipeRatiosAndGoldenRulesSection(
                        guide = activeGuide,
                        index = safeIndex
                    )
                }
            }

            item(key = "extraction_science") {
                ExtractionScienceOverviewCard()
            }
        }
    }
}

@Composable
private fun RecipeRatiosAndGoldenRulesSection(
    guide: BrewRecipeGuide,
    index: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (guide.ratioGuide.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_recipe_brew_ratios_$index"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                border = BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "☕ Standard Brew Ratios",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = CoffeeText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    guide.ratioGuide.forEachIndexed { idx, item ->
                        if (idx > 0) Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = item.name, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CoffeeText)
                                Text(text = item.desc, fontSize = 10.sp, color = CoffeeTextMuted)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.ratio,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = CoffeePrimary
                            )
                        }
                    }
                }
            }
        }

        if (guide.goldenRules.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_recipe_golden_rules_$index"),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                border = BorderStroke(1.dp, CoffeeBorder.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🎛️ Dial-in Golden Rules",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = CoffeeText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    guide.goldenRules.forEach { rule ->
                        Text(
                            text = "• $rule",
                            fontSize = 11.sp,
                            color = CoffeeTextSecondary,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrewMethodTabsBar(
    guides: List<BrewRecipeGuide>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("brew_method_tab_bar"),
        shape = RoundedCornerShape(10.dp),
        color = CoffeeSurface,
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            brewMethodTabs.chunked(3).forEachIndexed { rowIndex, rowTabs ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    rowTabs.forEachIndexed { colIndex, tab ->
                        val tabIndex = rowIndex * 3 + colIndex
                        val isSelected = selectedIndex == tabIndex
                        val guide = guides.getOrNull(tabIndex)
                        val emoji = guide?.iconEmoji.orEmpty()
                        val useSnapLogo = guide?.useSnapLogo == true
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) CoffeePrimary.copy(alpha = 0.18f) else CoffeeSurfaceVariant.copy(alpha = 0.55f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) CoffeePrimary.copy(alpha = 0.7f) else CoffeeBorder.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectIndex(tabIndex) }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag(tab.tag),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (useSnapLogo) {
                                    Snap029LogoBadge(
                                        width = 26.dp,
                                        height = 19.dp,
                                        numberFontSize = 7.5.sp,
                                        modifier = Modifier.testTag("snap_029_badge_tab")
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                } else if (emoji.isNotEmpty()) {
                                    Text(text = emoji, fontSize = 11.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) CoffeePrimary else CoffeeTextSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractionScienceOverviewCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "🔬 The Science of Coffee Extraction",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Only ~30% of a coffee bean can dissolve in water (the other ~70% is woody fiber). Extraction % is how much of the grounds dissolved into your cup — aim for 18%–22% for sweetness before harsh bitterness comes out.",
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 15.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExtractionPill(
                    title = "<18% Under-extracted",
                    desc = "Pulled too little flavor — sour, salty, thin.\nFix: Grind finer or brew longer.",
                    color = Color(0xFFEF5350),
                    modifier = Modifier.weight(1f)
                )
                ExtractionPill(
                    title = "18%–22% Sweet Spot",
                    desc = "Balanced extraction — sweet fruit, smooth body.\nTarget: Keep grind & time here.",
                    color = CoffeePrimary,
                    modifier = Modifier.weight(1f)
                )
                ExtractionPill(
                    title = ">22% Over-extracted",
                    desc = "Pulled too much — bitter, dry, woody finish.\nFix: Grind coarser or brew shorter.",
                    color = Color(0xFFAB47BC),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "💧 Water Guide: Aim for 120–150 ppm total minerals (TDS) — 50–70 ppm hardness (minerals that pull out flavor & sweetness) and 40–50 ppm alkalinity (buffers sharp sourness).",
                fontSize = 10.5.sp,
                color = CoffeeTextMuted,
                lineHeight = 14.5.sp
            )
        }
    }
}

@Composable
private fun ExtractionPill(
    title: String,
    desc: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .padding(6.dp)
    ) {
        Text(text = title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = desc, fontSize = 9.sp, color = CoffeeTextSecondary, lineHeight = 12.sp)
    }
}

@Composable
private fun Snap029LogoBadge(
    width: Dp,
    height: Dp,
    numberFontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val stripeColors = remember {
        listOf(
            Color(0xFF4A1822), // Burgundy (outermost)
            Color(0xFFC2282B), // Crimson red
            Color(0xFFE0641B), // Burnt orange
            Color(0xFFF0B41C)  // Golden yellow (innermost)
        )
    }
    val innerBandPadding = height * 0.32f
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFF3EFE6))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
            .semantics { contentDescription = "SNAP 029 logo" }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stripeWidth = size.minDimension * 0.08f
            val baseRadius = size.minDimension * 0.34f
            stripeColors.forEachIndexed { idx, color ->
                val offset = (idx + 0.5f) * stripeWidth
                val cornerR = (baseRadius - offset).coerceAtLeast(stripeWidth * 0.5f)
                val path = Path().apply {
                    moveTo(offset, -1f)
                    lineTo(offset, size.height - offset - cornerR)
                    quadraticTo(offset, size.height - offset, offset + cornerR, size.height - offset)
                    lineTo(size.width + 1f, size.height - offset)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = stripeWidth + 0.5f, cap = StrokeCap.Butt)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = innerBandPadding, bottom = innerBandPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "029",
                fontSize = numberFontSize,
                lineHeight = numberFontSize,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF1F1A18),
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

