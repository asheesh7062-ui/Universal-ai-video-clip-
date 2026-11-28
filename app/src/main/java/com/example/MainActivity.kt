package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.example.core.di.AppContainer
import com.example.core.firebase.configureAppCheck
import com.example.core.util.EnglishStrings
import com.example.core.util.HindiStrings
import com.example.core.util.LocalAppStrings
import com.example.data.preferences.StudioSettings
import com.example.features.auth.AuthScreen
import com.example.ui.navigation.StudioAppShell
import com.example.ui.theme.UniversalClipMakerTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val appContainer = AppContainer(applicationContext)

        setContent {
            UniversalClipMakerRoot(container = appContainer)
        }
    }
}

@Composable
private fun UniversalClipMakerRoot(container: AppContainer) {
    val context = LocalContext.current
    val settings by container.preferencesRepository.settingsFlow
        .collectAsStateWithLifecycle(initialValue = StudioSettings())

    val strings = if (settings.languageCode == "hi") HindiStrings else EnglishStrings
    val isFirebaseReady = remember { FirebaseApp.getApps(context).isNotEmpty() }

    var currentUser by remember {
        mutableStateOf(if (isFirebaseReady) Firebase.auth.currentUser else null)
    }

    if (isFirebaseReady) {
        DisposableEffect(Unit) {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        UniversalClipMakerTheme(darkTheme = settings.darkThemeEnabled) {
            if (!isFirebaseReady) {
                key("local_device_user") {
                    StudioAppShell(
                        currentUserId = "local_device_user",
                        container = container,
                        onSignedOut = {}
                    )
                }
            } else {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    val uid = user.uid
                    key(uid) {
                        StudioAppShell(
                            currentUserId = uid,
                            container = container,
                            onSignedOut = {
                                currentUser = null
                            }
                        )
                    }
                }
            }
        }
    }
}
