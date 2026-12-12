package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.local.entity.UserGrinderEntity
import com.example.ui.SyncCheckState
import com.example.ui.SyncStatus
import com.example.ui.auth.StorageLocation
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.google.firebase.auth.FirebaseUser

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
    onClearLocalDatabase: () -> Unit = {},
    onResetDatabase: () -> Unit = {},
    preferredGrinder: String = "",
    preferredMachine: String = "",
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    onSavePreferredGrinder: (String) -> Unit = {},
    onSavePreferredMachine: (String) -> Unit = {},
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {},
    learnedGrinderProfiles: Map<String, LearnedGrinderProfile> = emptyMap(),
    onResetGrinderLearning: (String) -> Unit = {},
    userGrinders: List<UserGrinderEntity> = emptyList(),
    onSaveGrinderWithWheel: ((String, Double, Int) -> Unit)? = null,
    onSaveGrinderSpec: ((String, Double, Int, Int, Double, Double, String) -> Unit)? = null,
    onSaveGrinderFullSpec: ((String, Double, Int, Int, Double, Double, String, String, String, Double) -> Unit)? = null,
    onDeleteUserGrinder: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val scrollState = rememberScrollState()
    var showEquipmentModal by remember { mutableStateOf(false) }

    val equipmentSummary = listOfNotNull(
        preferredGrinder.trim().takeIf { it.isNotBlank() },
        preferredMachine.trim().takeIf { it.isNotBlank() }
    ).joinToString(" · ")

    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("row_settings_header")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CoffeePrimary.copy(alpha = 0.15f))
                            .testTag("icon_settings_header"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Settings",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = CoffeeText
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                        contentDescription = if (isDarkMode) "Dark mode enabled" else "Light mode enabled",
                        tint = CoffeePrimary,
                        modifier = Modifier.size(18.dp)
                    )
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
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
            ) {
                SettingsFirebaseSyncMenu(
                    currentLocation = currentLocation,
                    currentUser = currentUser,
                    syncStatus = syncStatus,
                    isAutoSyncEnabled = isAutoSyncEnabled,
                    lastSyncTime = lastSyncTime,
                    pendingChangesCount = pendingChangesCount,
                    syncFeedbackMessage = syncFeedbackMessage,
                    totalCoffeesCount = totalCoffeesCount,
                    totalRecipesCount = totalRecipesCount,
                    syncCheckState = syncCheckState,
                    onCheckSyncHealth = onCheckSyncHealth,
                    onToggleAutoSync = onToggleAutoSync,
                    onTriggerFullSync = onTriggerFullSync,
                    onSwitchStorageRequested = onSwitchStorageRequested,
                    onSignOutRequested = onSignOutRequested,
                    onDismiss = onDismiss
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "TOOLS & BACKUP",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(4.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showEquipmentModal = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_settings_equipment"),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CoffeeBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = CoffeePrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "My Grinder & Machine",
                                    color = CoffeeText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (equipmentSummary.isNotBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = equipmentSummary,
                                    color = CoffeeTextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenExportImport()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_settings_export_import"),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CoffeeBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = CoffeePrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Export / Import",
                                color = CoffeeText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SettingsDangerZoneSection(
                    onClearLocalDatabase = onClearLocalDatabase,
                    onResetDatabase = onResetDatabase,
                    onDismiss = onDismiss
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Coffee Log v${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE})",
                    color = CoffeeTextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("text_app_version")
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

    if (showEquipmentModal) {
        DefaultEquipmentDialog(
            preferredGrinder = preferredGrinder,
            preferredMachine = preferredMachine,
            rememberedGrinders = rememberedGrinders,
            rememberedMachines = rememberedMachines,
            onSavePreferredGrinder = onSavePreferredGrinder,
            onSavePreferredMachine = onSavePreferredMachine,
            onRemoveRememberedGrinder = onRemoveRememberedGrinder,
            onRemoveRememberedMachine = onRemoveRememberedMachine,
            learnedGrinderProfiles = learnedGrinderProfiles,
            onResetGrinderLearning = onResetGrinderLearning,
            userGrinders = userGrinders,
            onSaveGrinderWithWheel = onSaveGrinderWithWheel,
            onSaveGrinderSpec = onSaveGrinderSpec,
            onSaveGrinderFullSpec = onSaveGrinderFullSpec,
            onDeleteUserGrinder = onDeleteUserGrinder,
            onDismiss = { showEquipmentModal = false }
        )
    }
}
