package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.TaktikHzApp
import com.example.ui.TaktikHzViewModel
import com.example.ui.theme.TaktikHzTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TaktikHzViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.attachActivity(this)

        setContent {
            TaktikHzTheme {
                TaktikHzApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onHostResume()
    }

    override fun onPause() {
        viewModel.onHostPause()
        super.onPause()
    }
}
