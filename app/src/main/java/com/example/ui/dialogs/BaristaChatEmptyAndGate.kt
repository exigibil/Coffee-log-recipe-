package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import java.util.Locale

internal enum class GeminiAgentTab {
    CHAT,
    KNOWLEDGE_ROOM
}

private val DEFAULT_AGENT_PROMPTS = listOf(
    "Dial in my last espresso shot",
    "Suggest missing Espresso/Brew grind sizes (same grinder)",
    "Scan my beans & suggest a brew",
    "Explain the SNAP 029 pour & wait recipe"
)

@Composable
internal fun GoogleSignInAgentGate(
    isSigningIn: Boolean,
    authErrorMessage: String?,
    onSignInWithGoogle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_barista_google_signin_gate")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CoffeePrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_gemini_barista),
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Text(
                    text = "Sign in with Google for Gemini Agent",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )

                Text(
                    text = "Each Google account gets its own Knowledge Room (indexed from Coffee Log skills, brew guides, beans, recipes & shots), personal AI memory tied to your email, and its own daily token quota.",
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 17.sp
                )

                if (!authErrorMessage.isNullOrBlank()) {
                    Text(
                        text = authErrorMessage,
                        fontSize = 11.sp,
                        color = CoffeeDanger
                    )
                }

                Button(
                    onClick = onSignInWithGoogle,
                    enabled = !isSigningIn,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_barista_google_signin")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = CoffeeOnPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Signing in…", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Login,
                            contentDescription = null,
                            tint = CoffeeOnPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign in with Google",
                            color = CoffeeOnPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AgentModeTabsBar(
    activeTab: GeminiAgentTab,
    knowledgeCount: Int,
    onSelectTab: (GeminiAgentTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CoffeeSurface,
        border = BorderStroke(1.dp, CoffeeBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val chatSelected = activeTab == GeminiAgentTab.CHAT
            val roomSelected = activeTab == GeminiAgentTab.KNOWLEDGE_ROOM

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (chatSelected) CoffeePrimary.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelectTab(GeminiAgentTab.CHAT) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("tab_barista_chat"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Agent Chat",
                    fontSize = 12.sp,
                    fontWeight = if (chatSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (chatSelected) CoffeePrimary else CoffeeTextMuted
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (roomSelected) CoffeePrimary.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelectTab(GeminiAgentTab.KNOWLEDGE_ROOM) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("tab_barista_knowledge_room"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = if (roomSelected) CoffeePrimary else CoffeeTextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Knowledge Room ($knowledgeCount)",
                        fontSize = 12.sp,
                        fontWeight = if (roomSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (roomSelected) CoffeePrimary else CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun BaristaFocusCoffeeStrip(
    allCoffees: List<CoffeeWithRecipes>,
    focusedCoffeeId: String?,
    onSelectFocusedCoffee: (String?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val allSelected = focusedCoffeeId == null
        Box(
            modifier = Modifier
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (allSelected) CoffeePrimary else CoffeeSurface)
                .border(1.dp, if (allSelected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                .clickable { onSelectFocusedCoffee(null) }
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("chip_barista_focus_all"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "All Beans & Skills",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (allSelected) CoffeeOnPrimary else CoffeeText
            )
        }

        allCoffees.take(12).forEachIndexed { idx, cwr ->
            val selected = focusedCoffeeId == cwr.coffee.id
            val label = listOf(cwr.coffee.roaster, cwr.coffee.name)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
                .ifBlank { "Coffee #${idx + 1}" }
            Box(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) CoffeePrimary else CoffeeSurface)
                    .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                    .clickable { onSelectFocusedCoffee(cwr.coffee.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("chip_barista_focus_$idx"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) CoffeeOnPrimary else CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun BaristaChatEmptyState(
    userEmail: String,
    knowledgeCount: Int,
    equipment: EquipmentMemoryState,
    stopwatch: BrewStopwatchState,
    focusedCoffee: CoffeeWithRecipes?,
    onOpenKnowledgeRoom: () -> Unit,
    onSelectQuickPrompt: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CoffeeBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gemini_barista),
                            contentDescription = null,
                            tint = CoffeePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "App Knowledge Agent",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                    }
                    TextButton(
                        onClick = onOpenKnowledgeRoom,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = "Room ($knowledgeCount)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                    }
                }
                Text(
                    text = buildString {
                        append("Signed in as $userEmail. Ask anything about Coffee Log screens, Espresso Compass, brew guides, water TDS, or your saved beans—plus tell me preferences to learn.")
                        if (focusedCoffee != null) {
                            append("\nFocused on: ${focusedCoffee.coffee.roaster} — ${focusedCoffee.coffee.name}")
                        }
                        if (equipment.preferredGrinder.isNotBlank() || equipment.preferredMachine.isNotBlank()) {
                            val gear = listOf(equipment.preferredGrinder, equipment.preferredMachine)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            append("\nEquipment: $gear")
                        }
                        if (stopwatch.espressoShots.isNotEmpty()) {
                            val last = stopwatch.espressoShots.first()
                            append("\nLatest Timer Shot #${last.shotNumber}: ${last.doseGrams}g → ${last.yieldGrams}g in ${String.format(Locale.US, "%.1fs", last.totalMs / 1000.0)}")
                        }
                    },
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 17.sp
                )
            }
        }

        Text(
            text = "TRY AN APP SKILL PROMPT",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted
        )

        DEFAULT_AGENT_PROMPTS.forEachIndexed { idx, prompt ->
            Surface(
                onClick = { onSelectQuickPrompt(prompt) },
                shape = RoundedCornerShape(10.dp),
                color = CoffeeSurface,
                border = BorderStroke(1.dp, CoffeeBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("chip_barista_prompt_$idx")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = prompt,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoffeeText,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
