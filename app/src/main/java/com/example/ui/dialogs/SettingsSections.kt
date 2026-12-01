package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
internal fun SettingsFirebaseSyncMenu(
    currentLocation: StorageLocation,
    currentUser: FirebaseUser?,
    syncStatus: SyncStatus,
    isAutoSyncEnabled: Boolean,
    lastSyncTime: Long?,
    pendingChangesCount: Int,
    syncFeedbackMessage: String?,
    totalCoffeesCount: Int,
    totalRecipesCount: Int,
    syncCheckState: SyncCheckState,
    onCheckSyncHealth: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onTriggerFullSync: () -> Unit,
    onSwitchStorageRequested: () -> Unit,
    onSignOutRequested: () -> Unit,
    onDismiss: () -> Unit
) {
    Text(
        text = "FIREBASE SYNC",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeePrimary,
        letterSpacing = 0.8.sp
    )
    Spacer(modifier = Modifier.height(4.dp))

    val cardBorderColor = when (syncStatus) {
        SyncStatus.SYNCED -> CoffeeSuccess.copy(alpha = 0.45f)
        SyncStatus.PENDING_CHANGES -> CoffeeWarning.copy(alpha = 0.55f)
        SyncStatus.SYNCING -> CoffeePrimary.copy(alpha = 0.55f)
        SyncStatus.OFFLINE -> CoffeeBorder
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_firebase_sync_menu"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, cardBorderColor)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SyncStatusCompactRow(
                currentLocation = currentLocation,
                currentUser = currentUser,
                syncStatus = syncStatus,
                pendingChangesCount = pendingChangesCount,
                totalCoffeesCount = totalCoffeesCount,
                totalRecipesCount = totalRecipesCount,
                lastSyncTime = lastSyncTime,
                onSwitchStorageRequested = {
                    onDismiss()
                    onSwitchStorageRequested()
                },
                onSignOutRequested = {
                    onDismiss()
                    onSignOutRequested()
                }
            )

            SyncHealthCompactBanner(
                syncCheckState = syncCheckState,
                onCheckSyncHealth = onCheckSyncHealth
            )

            if (!syncFeedbackMessage.isNullOrBlank()) {
                Text(
                    text = syncFeedbackMessage,
                    fontSize = 10.sp,
                    color = CoffeePrimary,
                    lineHeight = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoffeePrimary.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Auto Sync",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = CoffeeText
                    )
                    Switch(
                        checked = isAutoSyncEnabled,
                        onCheckedChange = onToggleAutoSync,
                        modifier = Modifier
                            .scale(0.85f)
                            .testTag("switch_auto_sync"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CoffeeBackground,
                            checkedTrackColor = CoffeePrimary,
                            uncheckedThumbColor = CoffeeTextMuted,
                            uncheckedTrackColor = CoffeeSurface
                        )
                    )
                }

                Button(
                    onClick = onTriggerFullSync,
                    enabled = syncStatus != SyncStatus.SYNCING,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .testTag("btn_trigger_full_sync"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoffeePrimary,
                        disabledContainerColor = CoffeePrimary.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    if (syncStatus == SyncStatus.SYNCING) {
                        CircularProgressIndicator(
                            color = CoffeeOnPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Syncing…", color = CoffeeOnPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = CoffeeOnPrimary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Sync Now", color = CoffeeOnPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStatusCompactRow(
    currentLocation: StorageLocation,
    currentUser: FirebaseUser?,
    syncStatus: SyncStatus,
    pendingChangesCount: Int,
    totalCoffeesCount: Int,
    totalRecipesCount: Int,
    lastSyncTime: Long?,
    onSwitchStorageRequested: () -> Unit,
    onSignOutRequested: () -> Unit
) {
    val (icon, tint, label) = when (syncStatus) {
        SyncStatus.SYNCED -> Triple(Icons.Default.CloudDone, CoffeeSuccess, "Synced with Firebase")
        SyncStatus.PENDING_CHANGES -> Triple(
            Icons.Default.CloudQueue,
            CoffeeWarning,
            if (pendingChangesCount > 0) "$pendingChangesCount Pending" else "Pending Sync"
        )
        SyncStatus.SYNCING -> Triple(Icons.Default.CloudSync, CoffeePrimary, "Syncing…")
        SyncStatus.OFFLINE -> Triple(Icons.Default.PhoneAndroid, CoffeeTextSecondary, "Local (Offline)")
    }
    val timeText = if (lastSyncTime != null && lastSyncTime > 0) {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(lastSyncTime))
    } else {
        "Not synced"
    }
    val accountMeta = if (currentUser != null && currentLocation == StorageLocation.FIREBASE) {
        currentUser.email ?: currentUser.displayName ?: "Cloud"
    } else {
        "$totalCoffeesCount coffees · $totalRecipesCount recipes"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(text = label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = CoffeeText)
                Text(
                    text = "$accountMeta · $timeText",
                    fontSize = 10.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = onSwitchStorageRequested,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(32.dp)
                    .testTag("btn_settings_switch_storage"),
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(1.dp, CoffeeBorder),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(13.dp), tint = CoffeePrimary)
                Spacer(modifier = Modifier.width(3.dp))
                Text("Mode", color = CoffeeText, fontSize = 10.sp)
            }
            if (currentUser != null && currentLocation == StorageLocation.FIREBASE) {
                OutlinedButton(
                    onClick = onSignOutRequested,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .testTag("btn_settings_sign_out"),
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, CoffeeDanger.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Sign Out", color = CoffeeDanger, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun SyncHealthCompactBanner(
    syncCheckState: SyncCheckState,
    onCheckSyncHealth: () -> Unit
) {
    val checkBg = when (syncCheckState) {
        is SyncCheckState.Healthy -> CoffeeSuccess.copy(alpha = 0.12f)
        is SyncCheckState.AttentionNeeded -> CoffeeWarning.copy(alpha = 0.14f)
        is SyncCheckState.Checking -> CoffeePrimary.copy(alpha = 0.12f)
        SyncCheckState.Idle -> CoffeeBackground.copy(alpha = 0.45f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(checkBg, RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("sync_health_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 6.dp)
        ) {
            when (syncCheckState) {
                is SyncCheckState.Checking -> CircularProgressIndicator(
                    color = CoffeePrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
                is SyncCheckState.Healthy -> Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "Sync verified healthy",
                    tint = CoffeeSuccess,
                    modifier = Modifier.size(14.dp)
                )
                is SyncCheckState.AttentionNeeded -> Icon(
                    Icons.Default.WarningAmber,
                    contentDescription = "Sync attention needed",
                    tint = CoffeeWarning,
                    modifier = Modifier.size(14.dp)
                )
                SyncCheckState.Idle -> Icon(
                    Icons.Default.Info,
                    contentDescription = "Sync check idle",
                    tint = CoffeeTextMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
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
                if (syncCheckState is SyncCheckState.AttentionNeeded && syncCheckState.detail.isNotBlank()) {
                    Text(
                        text = syncCheckState.detail,
                        fontSize = 10.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 12.sp
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onCheckSyncHealth,
            enabled = syncCheckState !is SyncCheckState.Checking,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(32.dp)
                .testTag("btn_check_sync_health"),
            shape = RoundedCornerShape(7.dp),
            border = BorderStroke(1.dp, CoffeeBorder),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Check sync status",
                tint = CoffeePrimary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text("Check", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = CoffeeText)
        }
    }
}
