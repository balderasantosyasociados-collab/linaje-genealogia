package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.LinajeDatabase
import com.example.data.repository.GenealogyRepository
import com.example.data.repository.PlaceholderAiRepository
import com.example.ui.LinajeApp
import com.example.ui.LinajeViewModel
import com.example.ui.theme.LinajeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = LinajeDatabase.getInstance(applicationContext)
        val repository = GenealogyRepository(database.genealogyDao(), applicationContext)
        val aiRepository = PlaceholderAiRepository()

        setContent {
            LinajeTheme {
                val linajeViewModel: LinajeViewModel = viewModel(
                    factory = LinajeViewModel.provideFactory(repository, aiRepository)
                )
                LinajeApp(viewModel = linajeViewModel)
            }
        }
    }
}
