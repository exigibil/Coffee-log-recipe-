package com.example.ui.dialogs

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

private const val BARISTA_HUSTLE_SOURCE_URL = "https://www.baristahustle.com/the-espresso-compass"

@Composable
fun EspressoCompassDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .testTag("espresso_compass_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeBackground,
            border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CoffeePrimary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "The Espresso Compass",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                            Text(
                                text = "Dial-in extraction & flavor guide",
                                fontSize = 11.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Scrollable Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState)
                ) {
                    // Full Resolution Espresso Compass Image
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.espresso_compass),
                            contentDescription = "The Espresso Compass by Barista Hustle",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.FillWidth
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Source Button
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BARISTA_HUSTLE_SOURCE_URL))
                                context.startActivity(intent)
                            } catch (_: Exception) {
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .testTag("btn_open_compass_source"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoffeeSurfaceVariant,
                            contentColor = CoffeePrimary
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Source: Barista Hustle (baristahustle.com)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quick Dial-in Reference Cards
                    Text(
                        text = "DIAL-IN KEY RULES",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    // Rule 1: Sweet Spot
                    DialInRuleCard(
                        title = "🟢 Sweet Spot (Balanced & Sweet)",
                        desc = "Rich, luscious, fruity, complex, with a transparent and lingering finish. Even extraction across the puck."
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    // Rule 2: Under-extracted
                    DialInRuleCard(
                        title = "🟡 Under-extracted (Sour / Salty)",
                        desc = "Improve extraction and/or extract more: Grind finer, distribute more evenly (WDT), or increase yield."
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    // Rule 3: Over-extracted
                    DialInRuleCard(
                        title = "🔴 Over-extracted (Bitter / Dry)",
                        desc = "Extract less and/or decrease yield: Grind coarser, decrease yield, or address channel cracks."
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    // Rule 4: Yield adjustment
                    DialInRuleCard(
                        title = "⚖️ Adjusting Yield",
                        desc = "When adjusting yield, do not change the dose! Time will change as a result. Only adjust grind if your shot time is too far off."
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DialInRuleCard(
    title: String,
    desc: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CoffeeSurface)
            .border(1.dp, CoffeeBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(10.dp)
    ) {
        Column {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 15.sp
            )
        }
    }
}
