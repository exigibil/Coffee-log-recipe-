package com.example.ui.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import com.example.ui.components.EquipmentQuickChipsRow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.SyncCheckState
import com.example.ui.SyncStatus
import com.example.ui.auth.StorageLocation
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsDialog(
    currentLocation: StorageLocation,
    currentUser: FirebaseUser?,
    syncStatus: SyncStatus,
    isAutoSyncEnabled: Boolean,
    lastSyncTime: Long?,
    pendingChangesCount: Int,
    syncFeedbackMessage: String?,
    totalCoffeesCount: Int,
    totalRecipesCount: Int,
    syncCheckState: SyncCheckState = SyncCheckState.Idle,
    isDarkMode: Boolean = true,
    onToggleDarkMode: (Boolean) -> Unit = {},
    onCheckSyncHealth: () -> Unit = {},
    onToggleAutoSync: (Boolean) -> Unit,
    onTriggerFullSync: () -> Unit,
    onSwitchStorageRequested: () -> Unit,
    onSignOutRequested: () -> Unit,
    onOpenExportImport: () -> Unit,
    onOpenShareSync: () -> Unit = {},
    onOpenNormalizationHistory: () -> Unit = {},
    onScanDuplicateCoffees: () -> Unit = {},
    onScanAutoNotesCleanup: () -> Unit = {},
    onResetDatabase: () -> Unit = {},
    preferredGrinder: String = "",
    preferredMachine: String = "",
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    onSavePreferredGrinder: (String) -> Unit = {},
    onSavePreferredMachine: (String) -> Unit = {},
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val scrollState = rememberScrollState()
    var showResetConfirm by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CoffeePrimary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Settings & Cloud Sync",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CoffeeText
                    )
                    Text(
                        text = "Database synchronization & preferences",
                        fontSize = 11.sp,
                        color = CoffeeTextMuted
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
            ) {
                // Section 1: Live Sync Status Card
                Text(
                    text = "DATABASE SYNC STATUS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        when (syncStatus) {
                            SyncStatus.SYNCED -> CoffeeSuccess.copy(alpha = 0.5f)
                            SyncStatus.PENDING_CHANGES -> CoffeeWarning.copy(alpha = 0.6f)
                            SyncStatus.SYNCING -> CoffeePrimary.copy(alpha = 0.6f)
                            SyncStatus.OFFLINE -> CoffeeBorder
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val (icon, tint, label, desc) = when (syncStatus) {
                                SyncStatus.SYNCED -> Quadruple(
                                    Icons.Default.CloudDone,
                                    CoffeeSuccess,
                                    "Synced with Firebase",
                                    "All recipes and roasters match cloud database"
                                )
                                SyncStatus.PENDING_CHANGES -> Quadruple(
                                    Icons.Default.CloudQueue,
                                    CoffeeWarning,
                                    if (pendingChangesCount > 0) "$pendingChangesCount Offline Changes Pending" else "Pending Sync",
                                    "Changes saved locally, ready for synchronization"
                                )
                                SyncStatus.SYNCING -> Quadruple(
                                    Icons.Default.CloudSync,
                                    CoffeePrimary,
                                    "Synchronizing with Firebase…",
                                    "Merging recipes and upserting data"
                                )
                                SyncStatus.OFFLINE -> Quadruple(
                                    Icons.Default.PhoneAndroid,
                                    CoffeeTextSecondary,
                                    "Local Storage (Offline)",
                                    "Data is stored strictly on this device"
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(tint.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = CoffeeText
                                )
                                Text(
                                    text = desc,
                                    fontSize = 11.sp,
                                    color = CoffeeTextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Stats & Last Sync timestamp row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeBackground.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$totalCoffeesCount coffees · $totalRecipesCount recipes",
                                fontSize = 11.sp,
                                color = CoffeeTextSecondary,
                                fontWeight = FontWeight.Medium
                            )

                            val timeText = if (lastSyncTime != null && lastSyncTime > 0) {
                                val fmt = SimpleDateFormat("h:mm a, MMM d", Locale.getDefault())
                                "Last sync: " + fmt.format(Date(lastSyncTime))
                            } else {
                                "Last sync: Not synced yet"
                            }
                            Text(
                                text = timeText,
                                fontSize = 10.sp,
                                color = CoffeeTextMuted
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Sync Health Verification Row
                        val checkBg = when (syncCheckState) {
                            is SyncCheckState.Healthy -> CoffeeSuccess.copy(alpha = 0.12f)
                            is SyncCheckState.AttentionNeeded -> CoffeeWarning.copy(alpha = 0.14f)
                            is SyncCheckState.Checking -> CoffeePrimary.copy(alpha = 0.12f)
                            SyncCheckState.Idle -> CoffeeBackground.copy(alpha = 0.45f)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(checkBg, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("sync_health_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                when (syncCheckState) {
                                    is SyncCheckState.Checking -> {
                                        CircularProgressIndicator(
                                            color = CoffeePrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    is SyncCheckState.Healthy -> {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Sync verified healthy",
                                            tint = CoffeeSuccess,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    is SyncCheckState.AttentionNeeded -> {
                                        Icon(
                                            imageVector = Icons.Default.WarningAmber,
                                            contentDescription = "Sync attention needed",
                                            tint = CoffeeWarning,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    SyncCheckState.Idle -> {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = "Sync check idle",
                                            tint = CoffeeTextMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = when (syncCheckState) {
                                            is SyncCheckState.Checking -> "Checking cloud sync…"
                                            is SyncCheckState.Healthy -> "Sync All Good (${syncCheckState.localCoffees} coffees · ${syncCheckState.localRecipes} recipes)"
                                            is SyncCheckState.AttentionNeeded -> syncCheckState.summary
                                            SyncCheckState.Idle -> "Sync check ready"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when (syncCheckState) {
                                            is SyncCheckState.Healthy -> CoffeeSuccess
                                            is SyncCheckState.AttentionNeeded -> CoffeeWarning
                                            else -> CoffeeText
                                        }
                                    )
                                    val subText = when (syncCheckState) {
                                        is SyncCheckState.Healthy -> "Cloud (${syncCheckState.remoteCoffees} coffees, ${syncCheckState.remoteRecipes} recipes) matches local database."
                                        is SyncCheckState.AttentionNeeded -> syncCheckState.detail
                                        is SyncCheckState.Checking -> "Comparing local Room records with Firestore…"
                                        SyncCheckState.Idle -> "Tap Check to verify local and cloud counts match."
                                    }
                                    Text(
                                        text = subText,
                                        fontSize = 10.sp,
                                        color = CoffeeTextSecondary,
                                        lineHeight = 13.sp
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onCheckSyncHealth,
                                enabled = syncCheckState !is SyncCheckState.Checking,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_check_sync_health"),
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Check sync status",
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Check", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CoffeeText)
                            }
                        }

                        if (!syncFeedbackMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CoffeePrimary.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = CoffeePrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = syncFeedbackMessage,
                                    fontSize = 11.sp,
                                    color = CoffeeText,
                                    lineHeight = 15.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeBackground.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("sync_status_legend")
                        ) {
                            Text(
                                text = "• Green (Sync All Good): Local database & Firebase IDs match with 0 pending edits.",
                                fontSize = 10.sp,
                                color = CoffeeTextSecondary,
                                lineHeight = 13.sp
                            )
                            Text(
                                text = "• Amber (Sync out of date): Unsynced local edits or unmerged cloud/duplicate records — tap Sync Now below to reconcile.",
                                fontSize = 10.sp,
                                color = CoffeeTextMuted,
                                lineHeight = 13.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Section 1B: Appearance / Dark Mode Toggle
                Text(
                    text = "APPEARANCE & DISPLAY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Dark Mode Theme",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = CoffeeText
                                )
                                Text(
                                    text = if (isDarkMode)
                                        "Low-light espresso palette active for dim brew bars."
                                    else
                                        "Daylight parchment theme active for bright environments.",
                                    fontSize = 11.sp,
                                    color = CoffeeTextSecondary,
                                    lineHeight = 15.sp
                                )
                            }
                        }

                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = onToggleDarkMode,
                            modifier = Modifier.testTag("switch_dark_mode"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CoffeeOnPrimary,
                                checkedTrackColor = CoffeePrimary,
                                uncheckedThumbColor = CoffeeTextMuted,
                                uncheckedTrackColor = CoffeeSurface
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                SettingsEquipmentDefaultsSection(
                    preferredGrinder = preferredGrinder,
                    preferredMachine = preferredMachine,
                    rememberedGrinders = rememberedGrinders,
                    rememberedMachines = rememberedMachines,
                    onSavePreferredGrinder = onSavePreferredGrinder,
                    onSavePreferredMachine = onSavePreferredMachine,
                    onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                    onRemoveRememberedMachine = onRemoveRememberedMachine
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Section 2: Automatic Background Sync Toggle
                Text(
                    text = "AUTOMATIC BACKGROUND SYNC",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Auto Sync with Firebase",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = CoffeeText
                            )
                            Text(
                                text = if (isAutoSyncEnabled)
                                    "Live sync enabled. Edits automatically sync to Firestore."
                                else
                                    "Auto-sync paused. Changes remain offline until manually synced.",
                                fontSize = 11.sp,
                                color = CoffeeTextSecondary,
                                lineHeight = 15.sp
                            )
                        }

                        Switch(
                            checked = isAutoSyncEnabled,
                            onCheckedChange = onToggleAutoSync,
                            modifier = Modifier.testTag("switch_auto_sync"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CoffeeBackground,
                                checkedTrackColor = CoffeePrimary,
                                uncheckedThumbColor = CoffeeTextMuted,
                                uncheckedTrackColor = CoffeeSurface
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Section 3: Manual Full Database Synchronization Button
                Text(
                    text = "MANUAL SYNCHRONIZATION",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onTriggerFullSync,
                    enabled = syncStatus != SyncStatus.SYNCING,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_trigger_full_sync"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoffeePrimary,
                        disabledContainerColor = CoffeePrimary.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (syncStatus == SyncStatus.SYNCING) {
                        CircularProgressIndicator(
                            color = CoffeeOnPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Synchronizing Full Database…",
                            color = CoffeeOnPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            tint = CoffeeOnPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sync Now (Full Database)",
                            color = CoffeeOnPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "Pushes local brews to Firebase and pulls remote updates, merging items with identical roaster, origin, variety, and name at the grinder recipe level.",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Section 4: Storage Mode & Account
                Text(
                    text = "STORAGE ACCOUNT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (currentLocation == StorageLocation.FIREBASE)
                                    Icons.Default.CloudDone
                                else Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                tint = if (currentLocation == StorageLocation.FIREBASE) CoffeeSuccess else CoffeePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (currentLocation == StorageLocation.FIREBASE)
                                        "Firebase Cloud Firestore"
                                    else "Local SQLite (Room Database)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CoffeeText
                                )
                                if (currentUser != null && currentLocation == StorageLocation.FIREBASE) {
                                    Text(
                                        text = currentUser.email ?: currentUser.displayName ?: "Logged in",
                                        fontSize = 11.sp,
                                        color = CoffeeTextSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onSwitchStorageRequested()
                                },
                                modifier = Modifier.weight(1f).testTag("btn_settings_switch_storage"),
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp), tint = CoffeePrimary)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Switch Mode", color = CoffeeText, fontSize = 12.sp)
                            }

                            if (currentUser != null && currentLocation == StorageLocation.FIREBASE) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onSignOutRequested()
                                    },
                                    modifier = Modifier.weight(1f).testTag("btn_settings_sign_out"),
                                    shape = RoundedCornerShape(8.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeDanger.copy(alpha = 0.5f))
                                ) {
                                    Text("Sign Out", color = CoffeeDanger, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Section 5: Sync, Share & Data Portability
                Text(
                    text = "DATA & SHARING",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenShareSync()
                        },
                        modifier = Modifier.weight(1f).testTag("btn_settings_share_sync"),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(15.dp), tint = CoffeePrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share & Sync", color = CoffeeText, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenExportImport()
                        },
                        modifier = Modifier.weight(1f).testTag("btn_settings_export_import"),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(15.dp), tint = CoffeePrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export / Import", color = CoffeeText, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenNormalizationHistory()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_settings_normalization_history"),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(15.dp), tint = CoffeePrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Field Cleanup & Undo Log", color = CoffeeText, fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onScanDuplicateCoffees()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_settings_merge_duplicate_coffees"),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(15.dp), tint = CoffeePrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Merge Duplicate Coffees…", color = CoffeeText, fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onScanAutoNotesCleanup()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_settings_clean_auto_notes"),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp), tint = CoffeePrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clean Auto-Generated Shot Notes…", color = CoffeeText, fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Section 6: Danger Zone - Reset / Delete Database
                Text(
                    text = "DANGER ZONE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeDanger,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                if (showResetConfirm) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = CoffeeDanger.copy(alpha = 0.12f)),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeDanger)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "⚠️ Are you sure you want to reset the database? All local coffees and custom roasters will be restored to seed defaults.",
                                fontSize = 12.sp,
                                color = CoffeeText,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onResetDatabase()
                                        showResetConfirm = false
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger),
                                    modifier = Modifier.weight(1f).testTag("btn_confirm_reset_database")
                                ) {
                                    Text("Yes, Reset", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                TextButton(
                                    onClick = { showResetConfirm = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel", color = CoffeeTextSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.fillMaxWidth().testTag("btn_reset_database_settings"),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeDanger.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp), tint = CoffeeDanger)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset / Delete Database to Seed", color = CoffeeDanger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Coffee Log v${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE})",
                    color = CoffeeTextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally).testTag("text_app_version")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_settings_dialog")
            ) {
                Text("Close", color = CoffeePrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun SettingsEquipmentDefaultsSection(
    preferredGrinder: String,
    preferredMachine: String,
    rememberedGrinders: List<String>,
    rememberedMachines: List<String>,
    onSavePreferredGrinder: (String) -> Unit,
    onSavePreferredMachine: (String) -> Unit,
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {}
) {
    var grinderDraft by remember(preferredGrinder) { mutableStateOf(preferredGrinder) }
    var machineDraft by remember(preferredMachine) { mutableStateOf(preferredMachine) }

    Text(
        text = "MY GRINDER & MACHINE",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeePrimary,
        letterSpacing = 0.8.sp
    )
    Spacer(modifier = Modifier.height(6.dp))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_settings_equipment"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Remembered gear pre-fills Stopwatch & Scan forms and appears as 1-tap picks on recipes. Tap × on any chip to remove a wrong suggestion.",
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                lineHeight = 14.sp
            )

            OutlinedTextField(
                value = grinderDraft,
                onValueChange = { grinderDraft = it },
                label = { Text("Default Grinder", fontSize = 11.sp) },
                placeholder = { Text("e.g. Comandante C40", fontSize = 12.sp, color = CoffeeTextMuted) },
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
                    .testTag("input_settings_preferred_grinder")
            )

            EquipmentQuickChipsRow(
                options = rememberedGrinders,
                selectedValue = grinderDraft,
                onSelect = { chosen ->
                    grinderDraft = chosen
                    onSavePreferredGrinder(chosen)
                },
                onRemove = { removed ->
                    if (grinderDraft.trim().equals(removed, ignoreCase = true)) {
                        grinderDraft = ""
                    }
                    onRemoveRememberedGrinder(removed)
                },
                chipTagPrefix = "chip_settings_grinder"
            )

            OutlinedTextField(
                value = machineDraft,
                onValueChange = { machineDraft = it },
                label = { Text("Default Machine / Brewer", fontSize = 11.sp) },
                placeholder = { Text("e.g. La Marzocco Linea Micra", fontSize = 12.sp, color = CoffeeTextMuted) },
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
                    .testTag("input_settings_preferred_machine")
            )

            EquipmentQuickChipsRow(
                options = rememberedMachines,
                selectedValue = machineDraft,
                onSelect = { chosen ->
                    machineDraft = chosen
                    onSavePreferredMachine(chosen)
                },
                onRemove = { removed ->
                    if (machineDraft.trim().equals(removed, ignoreCase = true)) {
                        machineDraft = ""
                    }
                    onRemoveRememberedMachine(removed)
                },
                chipTagPrefix = "chip_settings_machine"
            )

            Button(
                onClick = {
                    onSavePreferredGrinder(grinderDraft)
                    onSavePreferredMachine(machineDraft)
                },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_settings_equipment")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = CoffeeOnPrimary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Default Equipment", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
