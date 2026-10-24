package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.CoffeeApp
import com.example.ui.CoffeeViewModel
import com.example.ui.theme.CoffeeLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CoffeeLogTheme {
                val viewModel: CoffeeViewModel = viewModel()
                CoffeeApp(viewModel = viewModel)
            }
        }
    }
}
