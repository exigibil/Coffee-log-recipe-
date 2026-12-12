package com.example.ui.dialogs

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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.StorageLocation
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.google.firebase.auth.FirebaseUser

@Composable
fun StorageSettingsDialog(
    currentLocation: StorageLocation,
    currentUser: FirebaseUser?,
    onSwitchStorageRequested: () -> Unit,
    onSignOutRequested: () -> Unit,
    onDismiss: () -> Unit
) {
    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Storage,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Storage & Sync",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = CoffeeText
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Active Storage Location:",
                    fontSize = 12.sp,
                    color = CoffeeTextMuted,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Current Active Mode Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = CoffeeSurfaceVariant
                    ),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (currentLocation == StorageLocation.FIREBASE) CoffeeSuccess.copy(alpha = 0.5f) else CoffeeBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (currentLocation == StorageLocation.FIREBASE)
                                        CoffeeSuccess.copy(alpha = 0.2f)
                                    else CoffeePrimary.copy(alpha = 0.2f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (currentLocation == StorageLocation.FIREBASE)
                                    Icons.Default.CloudDone
                                else Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                tint = if (currentLocation == StorageLocation.FIREBASE)
                                    CoffeeSuccess
                                else CoffeePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (currentLocation == StorageLocation.FIREBASE)
                                    "Firebase Cloud Firestore"
                                else "Local SQLite (Room)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = CoffeeText
                            )
                            Text(
                                text = if (currentLocation == StorageLocation.FIREBASE)
                                    (currentUser?.email ?: "Cloud Synced")
                                else "Private & Offline on this device",
                                fontSize = 11.sp,
                                color = CoffeeTextSecondary
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Active",
                            tint = CoffeeSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (currentLocation == StorageLocation.FIREBASE)
                        "Your brew entries are synced to Google Cloud Firestore in real time."
                    else "Your data stays offline on your device. You can switch to Firebase Cloud Sync anytime to access your brews on other devices.",
                    fontSize = 12.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Action to Switch Storage Location
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSwitchStorageRequested()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("btn_switch_storage_mode"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = CoffeeText
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Choose Another Storage Mode",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (currentLocation == StorageLocation.FIREBASE && currentUser != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(
                        onClick = {
                            onDismiss()
                            onSignOutRequested()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_dialog_sign_out")
                    ) {
                        Text(
                            text = "Sign out from Google Account",
                            color = CoffeeDanger,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_storage_dialog")
            ) {
                Text("Close", color = CoffeePrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
