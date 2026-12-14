package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.repository.ZabalduRepository
import com.example.ui.ZabalduApp
import com.example.ui.screens.GuestZabalduApp
import com.example.ui.theme.ZabalduTheme
import com.example.ui.viewmodel.ZabalduViewModel
import com.example.util.QrCodeUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    private var pendingDeepLinkCampaignId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)
        setContent {
            ZabalduTheme {
                AppContent(
                    pendingCampaignId = pendingDeepLinkCampaignId,
                    onSetPendingCampaignId = { pendingDeepLinkCampaignId = it },
                    onConsumePendingCampaignId = { pendingDeepLinkCampaignId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val dataString = intent?.dataString ?: return
        val extracted = QrCodeUtils.extractCampaignIdFromQr(dataString)
        if (extracted != null) {
            pendingDeepLinkCampaignId = extracted
        }
    }
}

@Composable
fun AppContent(
    pendingCampaignId: String? = null,
    onSetPendingCampaignId: (String) -> Unit = {},
    onConsumePendingCampaignId: () -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        GuestZabalduApp(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onPendingDeepLinkCampaign = onSetPendingCampaignId
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Persona solidaria"
        key(uid) {
            val viewModel: ZabalduViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        ZabalduViewModel(
                            repository = ZabalduRepository(db),
                            currentUserId = uid,
                            currentUserName = displayName
                        )
                    }
                }
            )
            ZabalduApp(
                viewModel = viewModel,
                initialCampaignId = pendingCampaignId,
                onConsumeInitialCampaignId = onConsumePendingCampaignId
            )
        }
    }
}
