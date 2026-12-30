package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.firebase.CloudSyncRepository
import com.example.firebase.CloudSyncViewModel
import com.example.firebase.configureAppCheck
import com.example.ui.TaktikHzApp
import com.example.ui.TaktikHzViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.theme.TaktikHzTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private val viewModel: TaktikHzViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        viewModel.attachActivity(this)

        setContent {
            TaktikHzTheme {
                val auth = remember { Firebase.auth }
                val credentialManager = remember { CredentialManager.create(applicationContext) }
                val scope = rememberCoroutineScope()
                var currentUser by remember { mutableStateOf(auth.currentUser) }

                DisposableEffect(auth) {
                    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                        currentUser = firebaseAuth.currentUser
                    }
                    auth.addAuthStateListener(listener)
                    onDispose { auth.removeAuthStateListener(listener) }
                }

                val activeUser = currentUser
                if (activeUser == null) {
                    AuthScreen()
                } else {
                    val uid = activeUser.uid
                    key(uid) {
                        val cloudViewModel: CloudSyncViewModel = viewModel(
                            key = uid,
                            factory = viewModelFactory {
                                initializer {
                                    CloudSyncViewModel(
                                        repository = CloudSyncRepository(applicationContext),
                                        currentUserId = uid,
                                    )
                                }
                            },
                        )
                        TaktikHzApp(
                            viewModel = viewModel,
                            cloudViewModel = cloudViewModel,
                            currentUser = activeUser,
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onComplete = { currentUser = null },
                                )
                            },
                        )
                    }
                }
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
