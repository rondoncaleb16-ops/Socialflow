package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppBotLinkDoc
import com.example.data.model.CreditPack
import com.example.data.model.CryptoAsset
import com.example.data.model.LinkCategory
import com.example.data.model.PendingCryptoInvoice
import com.example.data.model.PlanTier
import com.example.data.model.PostStatus
import com.example.data.model.SocialNetwork
import com.example.data.model.SocialPostDoc
import com.example.data.model.UserAccountDoc
import com.example.data.model.UserSession
import com.example.data.remote.CryptoPayClient
import com.example.data.repository.SocialRepository
import com.example.util.ShareHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    PUBLISH("Publicar"),
    HISTORY("Historial"),
    PLANS("Planes"),
    BOTS("Apps y Bots")
}

enum class HistoryFilter(val label: String) {
    ALL("Todos"),
    PUBLISHED("Publicados"),
    DRAFT("Borradores")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ComposerUiState(
    val editingPostId: String? = null,
    val title: String = "",
    val caption: String = "",
    val hashtags: String = "",
    val selectedNetworks: Set<SocialNetwork> = setOf(SocialNetwork.INSTAGRAM),
    val attachedImagePath: String? = null,
    val attachedLinkUrl: String? = null,
    val isSubmitting: Boolean = false
)

data class DispatchPayload(
    val networks: List<SocialNetwork>,
    val formattedText: String,
    val imagePath: String?
)

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class LaunchDirectShare(val network: SocialNetwork, val text: String, val imagePath: String?) : UiEvent
    data class ShowMultiDispatch(val payload: DispatchPayload) : UiEvent
    data object ShowQuotaLimitReached : UiEvent
}

class SocialFlowViewModel(
    private val repository: SocialRepository,
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val currentUserDisplayName: String,
    private val isVerifiedAdmin: Boolean,
    private val cryptoPayClient: CryptoPayClient = CryptoPayClient()
) : ViewModel() {

    val isCryptoPayConfigured: Boolean
        get() = cryptoPayClient.isConfigured

    private val _selectedCryptoAsset = MutableStateFlow(CryptoAsset.USDT)
    val selectedCryptoAsset: StateFlow<CryptoAsset> = _selectedCryptoAsset.asStateFlow()

    private val _pendingInvoice = MutableStateFlow<PendingCryptoInvoice?>(null)
    val pendingInvoice: StateFlow<PendingCryptoInvoice?> = _pendingInvoice.asStateFlow()

    private val _isProcessingPayment = MutableStateFlow(false)
    val isProcessingPayment: StateFlow<Boolean> = _isProcessingPayment.asStateFlow()

    private val _isPreviewingPublic = MutableStateFlow(false)
    val isPreviewingPublic: StateFlow<Boolean> = _isPreviewingPublic.asStateFlow()

    private val _ownerTestCryptoCheckout = MutableStateFlow(false)
    val ownerTestCryptoCheckout: StateFlow<Boolean> = _ownerTestCryptoCheckout.asStateFlow()

    private val _previewPlanTier = MutableStateFlow(PlanTier.FREE)
    private val _previewUsedCount = MutableStateFlow(0)
    private val _previewBonusCredits = MutableStateFlow(0)

    private val accountDocState: StateFlow<UiState<UserAccountDoc?>> =
        repository.observeUserAccount(currentUserId)
            .map<UserAccountDoc?, UiState<UserAccountDoc?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user account", rootError)
                emit(UiState.Error(rootError.message ?: "Error al cargar la cuenta"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val userSession: StateFlow<UserSession> = combine(
        accountDocState,
        _isPreviewingPublic,
        _previewPlanTier,
        _previewUsedCount,
        _previewBonusCredits
    ) { docState, previewing, previewTier, previewUsed, previewBonus ->
        val doc = (docState as? UiState.Success)?.data
        val tier = if (previewing) {
            previewTier
        } else if (isVerifiedAdmin) {
            PlanTier.OWNER_UNLIMITED
        } else {
            PlanTier.fromId(doc?.planTier)
        }
        UserSession(
            uid = currentUserId,
            email = doc?.email ?: currentUserEmail,
            displayName = doc?.displayName?.takeIf { it.isNotBlank() } ?: currentUserDisplayName,
            isOwnerAdmin = isVerifiedAdmin,
            isPreviewingPublicMode = previewing,
            planTier = tier,
            postsUsedThisMonth = if (previewing) previewUsed else (doc?.postsUsedThisMonth ?: 0L).toInt(),
            bonusCredits = if (previewing) previewBonus else (doc?.bonusCredits ?: 0L).toInt()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UserSession(
            uid = currentUserId,
            email = currentUserEmail,
            displayName = currentUserDisplayName,
            isOwnerAdmin = isVerifiedAdmin,
            isPreviewingPublicMode = false,
            planTier = if (isVerifiedAdmin) PlanTier.OWNER_UNLIMITED else PlanTier.FREE,
            postsUsedThisMonth = 0,
            bonusCredits = 0
        )
    )

    val postsState: StateFlow<UiState<List<SocialPostDoc>>> =
        repository.observePosts(currentUserId)
            .map<List<SocialPostDoc>, UiState<List<SocialPostDoc>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing posts", rootError)
                emit(UiState.Error(rootError.message ?: "Error al cargar el historial"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val botLinksState: StateFlow<UiState<List<AppBotLinkDoc>>> =
        repository.observeAppBotLinks(isVerifiedAdmin)
            .map<List<AppBotLinkDoc>, UiState<List<AppBotLinkDoc>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing app/bot links", rootError)
                emit(UiState.Error(rootError.message ?: "Error al cargar apps y bots"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _composerState = MutableStateFlow(ComposerUiState())
    val composerState: StateFlow<ComposerUiState> = _composerState.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserAccountInitialized().onFailure { error ->
                Log.w(TAG, "Account initialization failed", error)
            }
        }
    }

    fun togglePublicPreviewMode() {
        if (!isVerifiedAdmin) return
        val next = !_isPreviewingPublic.value
        _isPreviewingPublic.value = next
        _composerState.update { state ->
            val maxAllowed = if (next) _previewPlanTier.value.maxNetworksPerPost else SocialNetwork.entries.size
            state.copy(selectedNetworks = state.selectedNetworks.take(maxAllowed).toSet())
        }
        viewModelScope.launch {
            _events.emit(
                UiEvent.ShowMessage(
                    if (next) "Vista previa de usuario público activada" else "Modo Propietario Ilimitado restaurado"
                )
            )
        }
    }

    fun toggleOwnerTestCryptoCheckout() {
        if (!isVerifiedAdmin) return
        val next = !_ownerTestCryptoCheckout.value
        _ownerTestCryptoCheckout.value = next
        viewModelScope.launch {
            _events.emit(
                UiEvent.ShowMessage(
                    if (next) {
                        "Modo prueba @CryptoBot activo: toca cualquier plan o paquete para generar una factura real."
                    } else {
                        "Modo prueba @CryptoBot desactivado."
                    }
                )
            )
        }
    }

    fun updateTitle(value: String) {
        _composerState.update { it.copy(title = value.take(80)) }
    }

    fun updateCaption(value: String) {
        _composerState.update { it.copy(caption = value.take(5000)) }
    }

    fun updateHashtags(value: String) {
        _composerState.update { it.copy(hashtags = value.take(500)) }
    }

    fun appendHashtag(tag: String) {
        _composerState.update { state ->
            val current = state.hashtags.trim()
            val updated = when {
                current.contains(tag, ignoreCase = true) -> current
                current.isEmpty() -> tag
                else -> "$current $tag"
            }
            state.copy(hashtags = updated.take(500))
        }
    }

    fun toggleNetwork(network: SocialNetwork) {
        val session = userSession.value
        val current = _composerState.value.selectedNetworks
        if (current.contains(network)) {
            if (current.size > 1) {
                _composerState.update { it.copy(selectedNetworks = current - network) }
            }
            return
        }
        val maxAllowed = session.maxNetworksAllowed
        if (current.size >= maxAllowed) {
            viewModelScope.launch {
                _events.emit(
                    UiEvent.ShowMessage(
                        "Tu plan actual permite hasta $maxAllowed redes por publicación. Mejora tu plan para seleccionar más."
                    )
                )
            }
            return
        }
        _composerState.update { it.copy(selectedNetworks = current + network) }
    }

    fun setAttachedImagePath(path: String?) {
        _composerState.update { it.copy(attachedImagePath = path) }
    }

    fun setAttachedLinkUrl(url: String?) {
        _composerState.update { it.copy(attachedLinkUrl = url) }
    }

    fun saveDraft() {
        val state = _composerState.value
        if (state.caption.isBlank() && state.attachedImagePath == null) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Escribe un texto o adjunta una imagen para guardar el borrador."))
            }
            return
        }
        viewModelScope.launch {
            _composerState.update { it.copy(isSubmitting = true) }
            val result = repository.savePost(
                userId = currentUserId,
                title = state.title.ifBlank { "Borrador sin título" },
                caption = state.caption,
                hashtags = state.hashtags,
                networks = state.selectedNetworks,
                attachedImagePath = state.attachedImagePath,
                attachedLinkUrl = state.attachedLinkUrl,
                status = PostStatus.DRAFT,
                existingId = state.editingPostId
            )
            result.onSuccess {
                _composerState.value = ComposerUiState()
                _events.emit(UiEvent.ShowMessage("Borrador guardado en la nube."))
            }.onFailure { err ->
                _composerState.update { it.copy(isSubmitting = false) }
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "No se pudo guardar el borrador."))
            }
        }
    }

    fun publishNow() {
        val session = userSession.value
        val state = _composerState.value
        if (state.caption.isBlank() && state.attachedImagePath == null) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Agrega texto o una imagen antes de publicar."))
            }
            return
        }
        if (!session.canPublish) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowQuotaLimitReached)
            }
            return
        }
        viewModelScope.launch {
            _composerState.update { it.copy(isSubmitting = true) }
            val saveResult = repository.savePost(
                userId = currentUserId,
                title = state.title.ifBlank {
                    state.caption.trim().take(36).ifBlank { "Publicación con imagen" }
                },
                caption = state.caption,
                hashtags = state.hashtags,
                networks = state.selectedNetworks,
                attachedImagePath = state.attachedImagePath,
                attachedLinkUrl = state.attachedLinkUrl,
                status = PostStatus.PUBLISHED,
                existingId = state.editingPostId
            )
            if (saveResult.isFailure) {
                _composerState.update { it.copy(isSubmitting = false) }
                _events.emit(
                    UiEvent.ShowMessage(
                        saveResult.exceptionOrNull()?.localizedMessage ?: "No se pudo guardar la publicación."
                    )
                )
                return@launch
            }

            if (session.isPreviewingPublicMode) {
                _previewUsedCount.update { it + 1 }
            } else if (!session.isEffectiveUnlimited) {
                repository.incrementUsageCount(currentUserId)
            }

            val formattedText = ShareHelper.buildFormattedPostText(
                caption = state.caption,
                hashtags = state.hashtags,
                attachedLinkUrl = state.attachedLinkUrl
            )
            val targets = state.selectedNetworks.toList()
            val imagePath = state.attachedImagePath
            _composerState.value = ComposerUiState()

            if (targets.size <= 1) {
                _events.emit(
                    UiEvent.LaunchDirectShare(
                        network = targets.firstOrNull() ?: SocialNetwork.SHARE_ALL,
                        text = formattedText,
                        imagePath = imagePath
                    )
                )
            } else {
                _events.emit(
                    UiEvent.ShowMultiDispatch(
                        DispatchPayload(
                            networks = targets,
                            formattedText = formattedText,
                            imagePath = imagePath
                        )
                    )
                )
            }
        }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun loadPostIntoComposer(post: SocialPostDoc, asDraftEdit: Boolean) {
        val networks = post.networks
            .mapNotNull { name -> SocialNetwork.entries.firstOrNull { it.name == name } }
            .toSet()
            .ifEmpty { setOf(SocialNetwork.INSTAGRAM) }
        val maxAllowed = userSession.value.maxNetworksAllowed
        _composerState.value = ComposerUiState(
            editingPostId = if (asDraftEdit) post.id else null,
            title = post.title,
            caption = post.caption,
            hashtags = post.hashtags,
            selectedNetworks = networks.take(maxAllowed).toSet(),
            attachedImagePath = post.attachedImagePath,
            attachedLinkUrl = post.attachedLinkUrl
        )
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(currentUserId, postId).onSuccess {
                _events.emit(UiEvent.ShowMessage("Publicación eliminada."))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "No se pudo eliminar."))
            }
        }
    }

    fun selectCryptoAsset(asset: CryptoAsset) {
        _selectedCryptoAsset.value = asset
    }

    fun activatePlan(tier: PlanTier) {
        val session = userSession.value
        if (session.isPreviewingPublicMode) {
            if (isVerifiedAdmin && _ownerTestCryptoCheckout.value && tier != PlanTier.FREE) {
                startCryptoPayCheckout(
                    itemId = tier.id,
                    itemTitle = tier.title,
                    isPlanUpgrade = true,
                    usdAmount = tier.usdAmount
                )
                return
            }
            _previewPlanTier.value = tier
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Vista previa actualizada a ${tier.title}."))
            }
            return
        }
        if (session.isEffectiveUnlimited) {
            if (_ownerTestCryptoCheckout.value) {
                if (tier == PlanTier.FREE) {
                    viewModelScope.launch {
                        _events.emit(
                            UiEvent.ShowMessage(
                                "En modo Propietario puedes generar facturas reales tocando Creador Pro, Agencia Pro o un paquete de créditos."
                            )
                        )
                    }
                } else {
                    startCryptoPayCheckout(
                        itemId = tier.id,
                        itemTitle = tier.title,
                        isPlanUpgrade = true,
                        usdAmount = tier.usdAmount
                    )
                }
            } else {
                viewModelScope.launch {
                    _events.emit(
                        UiEvent.ShowMessage(
                            "Tu cuenta Propietario es Ilimitada. Activa 'Probar cobros @CryptoBot' o 'Vista usuario público' arriba para probar."
                        )
                    )
                }
            }
            return
        }

        if (tier == PlanTier.FREE) {
            viewModelScope.launch {
                repository.activatePlan(currentUserId, tier).onSuccess {
                    _events.emit(UiEvent.ShowMessage("${tier.title} activado correctamente."))
                }.onFailure { err ->
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "No se pudo actualizar el plan."))
                }
            }
            return
        }

        startCryptoPayCheckout(
            itemId = tier.id,
            itemTitle = tier.title,
            isPlanUpgrade = true,
            usdAmount = tier.usdAmount
        )
    }

    fun purchaseCreditPack(pack: CreditPack) {
        val session = userSession.value
        if (session.isPreviewingPublicMode) {
            if (isVerifiedAdmin && _ownerTestCryptoCheckout.value) {
                startCryptoPayCheckout(
                    itemId = pack.id,
                    itemTitle = pack.title,
                    isPlanUpgrade = false,
                    usdAmount = pack.usdAmount
                )
                return
            }
            _previewBonusCredits.update { it + pack.extraPosts }
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Vista previa: +${pack.extraPosts} publicaciones agregadas."))
            }
            return
        }
        if (session.isEffectiveUnlimited) {
            if (_ownerTestCryptoCheckout.value) {
                startCryptoPayCheckout(
                    itemId = pack.id,
                    itemTitle = pack.title,
                    isPlanUpgrade = false,
                    usdAmount = pack.usdAmount
                )
            } else {
                viewModelScope.launch {
                    _events.emit(
                        UiEvent.ShowMessage(
                            "Tu cuenta Propietario es Ilimitada. Activa 'Probar cobros @CryptoBot' o 'Vista usuario público' arriba para probar."
                        )
                    )
                }
            }
            return
        }

        startCryptoPayCheckout(
            itemId = pack.id,
            itemTitle = pack.title,
            isPlanUpgrade = false,
            usdAmount = pack.usdAmount
        )
    }

    private fun startCryptoPayCheckout(
        itemId: String,
        itemTitle: String,
        isPlanUpgrade: Boolean,
        usdAmount: String
    ) {
        if (!cryptoPayClient.isConfigured) {
            viewModelScope.launch {
                _events.emit(
                    UiEvent.ShowMessage(
                        "Configura CRYPTO_PAY_BACKEND_URL (tu URL *.workers.dev) en el panel Secrets de AI Studio."
                    )
                )
            }
            return
        }
        if (_isProcessingPayment.value) return

        viewModelScope.launch {
            _isProcessingPayment.value = true
            try {
                cryptoPayClient.createInvoice(
                    itemId = itemId,
                    itemTitle = itemTitle,
                    isPlanUpgrade = isPlanUpgrade,
                    usdAmount = usdAmount,
                    preferredAsset = _selectedCryptoAsset.value
                ).onSuccess { invoice ->
                    _pendingInvoice.value = invoice
                }.onFailure { err ->
                    _events.emit(
                        UiEvent.ShowMessage(
                            err.localizedMessage ?: "No se pudo crear la factura en Crypto Pay."
                        )
                    )
                }
            } finally {
                _isProcessingPayment.value = false
            }
        }
    }

    fun verifyAndClaimPendingInvoice() {
        val pending = _pendingInvoice.value ?: return
        if (_isProcessingPayment.value) return

        viewModelScope.launch {
            _isProcessingPayment.value = true
            try {
                val checkResult = cryptoPayClient.checkInvoicePaid(pending.invoiceId)
                checkResult.onFailure { err ->
                    _events.emit(
                        UiEvent.ShowMessage(
                            err.localizedMessage ?: "No se pudo verificar el estado de la factura."
                        )
                    )
                }.onSuccess { invoiceDto ->
                    when (invoiceDto.status) {
                        "paid" -> {
                            val paidAsset = invoiceDto.paidAsset ?: pending.asset.code
                            val verifiedItemId = invoiceDto.itemId ?: pending.itemId
                            val verifiedIsPlanUpgrade = invoiceDto.isPlanUpgrade ?: pending.isPlanUpgrade
                            val verifiedAmount = invoiceDto.usdAmount ?: pending.usdAmount
                            repository.recordVerifiedCryptoPayment(
                                userId = currentUserId,
                                invoiceId = pending.invoiceId,
                                itemId = verifiedItemId,
                                isPlanUpgrade = verifiedIsPlanUpgrade,
                                asset = paidAsset,
                                amount = verifiedAmount,
                                preserveOwnerTier = isVerifiedAdmin
                            ).onSuccess {
                                if (isVerifiedAdmin && _isPreviewingPublic.value) {
                                    if (verifiedIsPlanUpgrade) {
                                        _previewPlanTier.value = PlanTier.fromId(verifiedItemId)
                                    } else {
                                        CreditPack.entries.firstOrNull { it.id == verifiedItemId }?.let { pack ->
                                            _previewBonusCredits.update { it + pack.extraPosts }
                                        }
                                    }
                                }
                                _pendingInvoice.value = null
                                val successText = if (isVerifiedAdmin && !_isPreviewingPublic.value) {
                                    "Pago de prueba confirmado ($verifiedAmount USD en $paidAsset). Tu cuenta sigue Ilimitada."
                                } else {
                                    "Pago confirmado ($verifiedAmount USD en $paidAsset). ¡${pending.itemTitle} activado!"
                                }
                                _events.emit(UiEvent.ShowMessage(successText))
                            }.onFailure { err ->
                                val msg = err.localizedMessage ?: "No se pudo acreditar el pago en Firestore."
                                if (msg.contains("anteriormente", ignoreCase = true)) {
                                    _pendingInvoice.value = null
                                }
                                _events.emit(UiEvent.ShowMessage(msg))
                            }
                        }

                        "expired" -> {
                            _pendingInvoice.value = null
                            _events.emit(
                                UiEvent.ShowMessage(
                                    "La factura #${pending.invoiceId} expiró. Genera una nueva para pagar."
                                )
                            )
                        }

                        else -> {
                            _events.emit(
                                UiEvent.ShowMessage(
                                    "El pago aún aparece pendiente en @CryptoBot. Completa el envío en Telegram y vuelve a verificar."
                                )
                            )
                        }
                    }
                }
            } finally {
                _isProcessingPayment.value = false
            }
        }
    }

    fun dismissPendingInvoice() {
        if (!_isProcessingPayment.value) {
            _pendingInvoice.value = null
        }
    }

    fun saveAppBotLink(
        name: String,
        description: String,
        url: String,
        category: LinkCategory,
        featured: Boolean,
        existingId: String? = null
    ) {
        if (!isVerifiedAdmin) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Solo el administrador puede gestionar los enlaces de apps y bots."))
            }
            return
        }
        viewModelScope.launch {
            repository.upsertAppBotLink(
                name = name,
                description = description,
                url = url,
                category = category,
                featured = featured,
                existingId = existingId
            ).onSuccess {
                _events.emit(
                    UiEvent.ShowMessage(
                        if (existingId != null) "Enlace actualizado." else "Enlace de ${category.label} agregado."
                    )
                )
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Error al guardar el enlace."))
            }
        }
    }

    fun toggleLinkActive(link: AppBotLinkDoc) {
        if (!isVerifiedAdmin) return
        viewModelScope.launch {
            repository.toggleLinkActive(link).onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "No se pudo cambiar la visibilidad."))
            }
        }
    }

    fun toggleLinkFeatured(link: AppBotLinkDoc) {
        if (!isVerifiedAdmin) return
        viewModelScope.launch {
            repository.toggleLinkFeatured(link).onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "No se pudo destacar el enlace."))
            }
        }
    }

    fun deleteLink(linkId: String) {
        if (!isVerifiedAdmin) return
        viewModelScope.launch {
            repository.deleteAppBotLink(linkId).onSuccess {
                _events.emit(UiEvent.ShowMessage("Enlace eliminado."))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "No se pudo eliminar el enlace."))
            }
        }
    }

    companion object {
        private const val TAG = "SocialFlowVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        fun factory(
            repository: SocialRepository,
            currentUserId: String,
            currentUserEmail: String,
            currentUserDisplayName: String,
            isVerifiedAdmin: Boolean
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SocialFlowViewModel(
                    repository = repository,
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserDisplayName = currentUserDisplayName,
                    isVerifiedAdmin = isVerifiedAdmin
                ) as T
            }
        }
    }
}
