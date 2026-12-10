package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.repository.SocialRepository
import com.example.ui.AppTab
import com.example.ui.DispatchPayload
import com.example.ui.SocialFlowViewModel
import com.example.ui.UiEvent
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.components.AccountBadgePill
import com.example.ui.components.AccountMenuDialog
import com.example.ui.components.Brand3DEmblem
import com.example.ui.components.MultiNetworkDispatchSheet
import com.example.ui.components.QuotaLimitDialog
import com.example.ui.screens.BotsLinksScreen
import com.example.ui.screens.ComposerScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PlansScreen
import com.example.ui.theme.SocialFlowTheme
import com.example.util.ShareHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SocialFlowTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            AuthenticatedStudio(user = user)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedStudio(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isVerifiedAdmin = user.email.equals(SocialRepository.OWNER_ADMIN_EMAIL, ignoreCase = true) &&
        user.isEmailVerified
    val displayName = user.displayName?.takeIf { it.isNotBlank() }
        ?: user.email?.substringBefore("@")
        ?: "Creador"

    val viewModel: SocialFlowViewModel = viewModel(
        key = user.uid,
        factory = remember(user.uid) {
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(
                    modelClass: Class<T>,
                    extras: androidx.lifecycle.viewmodel.CreationExtras
                ): T {
                    val app = checkNotNull(extras[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    val repo = SocialRepository(db)
                    return SocialFlowViewModel(
                        repository = repo,
                        currentUserId = user.uid,
                        currentUserEmail = user.email ?: "",
                        currentUserDisplayName = displayName,
                        isVerifiedAdmin = isVerifiedAdmin
                    ) as T
                }
            }
        }
    )

    val session by viewModel.userSession.collectAsStateWithLifecycle()
    val composerState by viewModel.composerState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val botLinksState by viewModel.botLinksState.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val selectedCryptoAsset by viewModel.selectedCryptoAsset.collectAsStateWithLifecycle()
    val pendingInvoice by viewModel.pendingInvoice.collectAsStateWithLifecycle()
    val isProcessingPayment by viewModel.isProcessingPayment.collectAsStateWithLifecycle()
    val ownerTestCryptoCheckout by viewModel.ownerTestCryptoCheckout.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.PUBLISH) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showQuotaDialog by remember { mutableStateOf(false) }
    var multiDispatchPayload by remember { mutableStateOf<DispatchPayload?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler(enabled = currentTab != AppTab.PUBLISH) {
        currentTab = AppTab.PUBLISH
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.ShowQuotaLimitReached -> showQuotaDialog = true
                is UiEvent.ShowMultiDispatch -> multiDispatchPayload = event.payload
                is UiEvent.LaunchDirectShare -> {
                    ShareHelper.shareToNetwork(
                        context = context,
                        network = event.network,
                        formattedText = event.text,
                        imagePath = event.imagePath
                    ).onSuccess { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }.onFailure {
                        snackbarHostState.showSnackbar("No se pudo abrir el selector de compartir.")
                    }
                }
            }
        }
    }

    val activeBotLinks = (botLinksState as? com.example.ui.UiState.Success)?.data ?: emptyList()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Brand3DEmblem(size = 34.dp)
                            Text(
                                text = "SocialFlow",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    },
                    actions = {
                        AccountBadgePill(
                            session = session,
                            onClick = { showAccountMenu = true },
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(tonalElevation = 8.dp) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val (selectedIcon, unselectedIcon) = tabIcons(tab)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selectedIcon else unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val (selectedIcon, unselectedIcon) = tabIcons(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selectedIcon else unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name}")
                            )
                        }
                    }
                }

                when (currentTab) {
                    AppTab.PUBLISH -> {
                        ComposerScreen(
                            session = session,
                            composerState = composerState,
                            activeLinks = activeBotLinks,
                            onTitleChange = viewModel::updateTitle,
                            onCaptionChange = viewModel::updateCaption,
                            onHashtagsChange = viewModel::updateHashtags,
                            onAppendHashtag = viewModel::appendHashtag,
                            onToggleNetwork = viewModel::toggleNetwork,
                            onImagePicked = viewModel::setAttachedImagePath,
                            onSelectBotLink = viewModel::setAttachedLinkUrl,
                            onSaveDraft = viewModel::saveDraft,
                            onPublishNow = viewModel::publishNow,
                            onUpgradeClick = { currentTab = AppTab.PLANS },
                            onManageBotsClick = { currentTab = AppTab.BOTS }
                        )
                    }

                    AppTab.HISTORY -> {
                        HistoryScreen(
                            postsState = postsState,
                            activeFilter = historyFilter,
                            onFilterSelected = viewModel::setHistoryFilter,
                            onReuseOrEdit = { post, isDraft ->
                                viewModel.loadPostIntoComposer(post, isDraft)
                                currentTab = AppTab.PUBLISH
                            },
                            onQuickShare = { network, text, imagePath ->
                                ShareHelper.shareToNetwork(context, network, text, imagePath)
                                    .onSuccess { msg ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    }
                                    .onFailure {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("No se pudo abrir el selector de compartir.")
                                        }
                                    }
                            },
                            onDeletePost = viewModel::deletePost,
                            onCreateFirstClick = { currentTab = AppTab.PUBLISH }
                        )
                    }

                    AppTab.PLANS -> {
                        PlansScreen(
                            session = session,
                            isCryptoPayConfigured = viewModel.isCryptoPayConfigured,
                            selectedCryptoAsset = selectedCryptoAsset,
                            pendingInvoice = pendingInvoice,
                            isProcessingPayment = isProcessingPayment,
                            ownerTestCryptoCheckout = ownerTestCryptoCheckout,
                            onToggleOwnerTestCryptoCheckout = viewModel::toggleOwnerTestCryptoCheckout,
                            onTogglePublicPreview = viewModel::togglePublicPreviewMode,
                            onSelectCryptoAsset = viewModel::selectCryptoAsset,
                            onActivatePlan = viewModel::activatePlan,
                            onPurchasePack = viewModel::purchaseCreditPack,
                            onOpenInvoiceUrl = { url ->
                                ShareHelper.openExternalLink(context, url).onFailure {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("No se pudo abrir el enlace de @CryptoBot.")
                                    }
                                }
                            },
                            onVerifyInvoice = viewModel::verifyAndClaimPendingInvoice,
                            onDismissInvoice = viewModel::dismissPendingInvoice
                        )
                    }

                    AppTab.BOTS -> {
                        BotsLinksScreen(
                            session = session,
                            linksState = botLinksState,
                            onOpenLink = { url ->
                                ShareHelper.openExternalLink(context, url).onFailure {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("No se pudo abrir el enlace.")
                                    }
                                }
                            },
                            onAttachLinkToPost = { url ->
                                viewModel.setAttachedLinkUrl(url)
                                currentTab = AppTab.PUBLISH
                                scope.launch {
                                    snackbarHostState.showSnackbar("Enlace agregado a tu publicación.")
                                }
                            },
                            onSaveLink = viewModel::saveAppBotLink,
                            onToggleActive = viewModel::toggleLinkActive,
                            onToggleFeatured = viewModel::toggleLinkFeatured,
                            onDeleteLink = viewModel::deleteLink
                        )
                    }
                }
            }
        }
    }

    if (showAccountMenu) {
        AccountMenuDialog(
            currentSession = session,
            onTogglePublicPreview = viewModel::togglePublicPreviewMode,
            onSignOutClick = {
                signOut(credentialManager = credentialManager, scope = scope)
            },
            onDismiss = { showAccountMenu = false }
        )
    }

    if (showQuotaDialog) {
        QuotaLimitDialog(
            onGoToPlans = { currentTab = AppTab.PLANS },
            onDismiss = { showQuotaDialog = false }
        )
    }

    multiDispatchPayload?.let { payload ->
        MultiNetworkDispatchSheet(
            payload = payload,
            onDispatchNetwork = { network ->
                ShareHelper.shareToNetwork(
                    context = context,
                    network = network,
                    formattedText = payload.formattedText,
                    imagePath = payload.imagePath
                )
            },
            onDismiss = { multiDispatchPayload = null }
        )
    }
}

private fun tabIcons(tab: AppTab) = when (tab) {
    AppTab.PUBLISH -> Icons.Filled.EditNote to Icons.Outlined.EditNote
    AppTab.HISTORY -> Icons.Filled.History to Icons.Outlined.History
    AppTab.PLANS -> Icons.Filled.WorkspacePremium to Icons.Outlined.WorkspacePremium
    AppTab.BOTS -> Icons.Filled.SmartToy to Icons.Outlined.SmartToy
}
