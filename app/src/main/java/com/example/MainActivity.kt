package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.CoffeeApp
import com.example.ui.CoffeeViewModel
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.LoginScreen
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeLogTheme
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.CrashReporter
import com.example.util.configureAppCheck

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(this)
        try {
            // Configure App Check before rendering Compose UI or executing Firebase operations
            configureAppCheck(this, intent)
        } catch (t: Throwable) {
            android.util.Log.e("MainActivity", "App Check configuration failed during startup", t)
        }
        enableEdgeToEdge()
        setContent {
            val authViewModel: AuthViewModel = viewModel()
            val coffeeViewModel: CoffeeViewModel = viewModel()
            val isDarkMode by coffeeViewModel.isDarkMode.collectAsStateWithLifecycle()
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window
                    if (window != null) {
                        val insetsController = WindowCompat.getInsetsController(window, view)
                        insetsController.isAppearanceLightStatusBars = !isDarkMode
                        insetsController.isAppearanceLightNavigationBars = !isDarkMode
                    }
                }
            }

            CoffeeLogTheme(darkTheme = isDarkMode) {
                val activityContext = LocalContext.current
                var pendingCrashTrace by remember {
                    mutableStateOf(CrashReporter.getPendingCrashTrace(activityContext))
                }

                val storageLocation by authViewModel.storageLocation.collectAsStateWithLifecycle()
                val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
                val returnToSettings by authViewModel.returnToSettingsOnBack.collectAsStateWithLifecycle()
                val previousLocation by authViewModel.previousStorageLocation.collectAsStateWithLifecycle()

                val databaseId = try {
                    getString(R.string.firestore_database_id)
                } catch (e: Exception) {
                    ""
                }

                val authorName = currentUser?.displayName ?: currentUser?.email?.substringBefore("@") ?: "Coffee Barista"

                // If storage location has not been selected yet, present the Login & Storage selection screen
                val chosenLocation = storageLocation
                if (chosenLocation == null) {
                    LoginScreen(
                        authViewModel = authViewModel,
                        onStorageSelected = { location ->
                            coffeeViewModel.setStorageLocation(location, currentUser?.uid, databaseId, authorName)
                        },
                        onBackToSettings = if (returnToSettings && previousLocation != null) {
                            {
                                if (authViewModel.returnToPreviousStorage() != null) {
                                    coffeeViewModel.isSettingsOpen.value = true
                                }
                            }
                        } else {
                            null
                        }
                    )
                } else {
                    LaunchedEffect(chosenLocation, currentUser?.uid) {
                        coffeeViewModel.setStorageLocation(chosenLocation, currentUser?.uid, databaseId, authorName)
                    }
                    CoffeeApp(
                        viewModel = coffeeViewModel,
                        authViewModel = authViewModel
                    )
                }

                pendingCrashTrace?.let { trace ->
                    CrashReportDialog(
                        trace = trace,
                        onCopy = {
                            val clipboard = activityContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Crash Trace", trace))
                            Toast.makeText(activityContext, "Crash trace copied", Toast.LENGTH_SHORT).show()
                        },
                        onDismiss = {
                            CrashReporter.dismissPendingCrashTrace(activityContext)
                            pendingCrashTrace = null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CrashReportDialog(
    trace: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Text(
                text = "Previous Crash Detected",
                color = CoffeePrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "A crash trace was captured on the previous run:",
                    color = CoffeeTextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .background(CoffeeBackground, RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = trace,
                        color = CoffeeText,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.testTag("text_crash_trace")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onCopy,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier.testTag("btn_copy_crash_trace")
            ) {
                Text("Copy", color = CoffeeBackground, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_dismiss_crash_trace")
            ) {
                Text("Dismiss", color = CoffeeTextSecondary)
            }
        }
    )
}
