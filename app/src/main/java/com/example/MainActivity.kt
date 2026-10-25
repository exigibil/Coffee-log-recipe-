package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.CoffeeApp
import com.example.ui.CoffeeViewModel
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.LoginScreen
import com.example.ui.theme.CoffeeLogTheme
import com.example.util.configureAppCheck

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check before rendering Compose UI or executing Firebase operations
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            CoffeeLogTheme {
                val authViewModel: AuthViewModel = viewModel()
                val coffeeViewModel: CoffeeViewModel = viewModel()
                val storageLocation by authViewModel.storageLocation.collectAsStateWithLifecycle()
                val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()

                val databaseId = try {
                    getString(R.string.firestore_database_id)
                } catch (e: Exception) {
                    ""
                }

                val authorName = currentUser?.displayName ?: currentUser?.email?.substringBefore("@") ?: "Coffee Barista"

                // If storage location has not been selected yet, present the Login & Storage selection screen
                if (storageLocation == null) {
                    LoginScreen(
                        authViewModel = authViewModel,
                        onStorageSelected = { location ->
                            coffeeViewModel.setStorageLocation(location, currentUser?.uid, databaseId, authorName)
                        }
                    )
                } else {
                    LaunchedEffect(storageLocation, currentUser?.uid) {
                        coffeeViewModel.setStorageLocation(storageLocation!!, currentUser?.uid, databaseId, authorName)
                    }
                    CoffeeApp(
                        viewModel = coffeeViewModel,
                        authViewModel = authViewModel
                    )
                }
            }
        }
    }
}
