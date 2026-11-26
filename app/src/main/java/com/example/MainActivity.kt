package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import bo.nuvora.app.NuvoraApplication
import bo.nuvora.app.presentation.MainViewModel
import bo.nuvora.app.presentation.navigation.NuvoraApp

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as NuvoraApplication).container
        setContent {
            val mainViewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(
                    repository = container.repository,
                    prefsRepo = container.preferencesRepository,
                    backupManager = container.backupManager
                )
            )
            NuvoraApp(viewModel = mainViewModel)
        }
    }
}
