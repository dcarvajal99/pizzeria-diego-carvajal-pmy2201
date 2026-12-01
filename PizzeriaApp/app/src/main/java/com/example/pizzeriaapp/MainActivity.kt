package com.example.pizzeriaapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.pizzeriaapp.ui.PantallaPrincipal
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

/**
 * Conecta la lógica (módulo :datos, a través del ViewModel del módulo :ui) con la pantalla Compose.
 * viewModels() conserva el ViewModel, y con él los datos registrados, aunque la pantalla rote.
 */
class MainActivity : ComponentActivity() {
    private val viewModel: PizzeriaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PizzeriaAppTheme {
                PantallaPrincipal(viewModel = viewModel)
            }
        }
    }
}
