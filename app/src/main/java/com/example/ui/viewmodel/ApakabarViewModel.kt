package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CallLog
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserPrivate
import com.example.data.model.UserPublic
import com.example.data.repository.ApakabarRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) {
    CHATS("Chat"),
    UPDATES("Pembaruan"),
    CALLS("Panggilan")
}

enum class ChatFilter(val label: String) {
    ALL("Semua"),
    UNREAD("Belum Dibaca"),
    GROUPS("Grup")
}

sealed interface AppScreen {
    data object Home : AppScreen
    data class ChatRoom(val chatId: String) : AppScreen
    data object NewChat : AppScreen
    data object NewGroup : AppScreen
    data class StatusViewer(val authorUid: String) : AppScreen
    data object CreateStatus : AppScreen
    data class ActiveCall(val callId: String, val peerName: String, val callType: String) : AppScreen
    data object Settings : AppScreen
    data class GroupInfo(val chatId: String) : AppScreen
}

class ApakabarViewModel(
    private val repository: ApakabarRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _backStack = MutableStateFlow<List<AppScreen>>(listOf(AppScreen.Home))
    val backStack: StateFlow<List<AppScreen>> = _backStack.asStateFlow()

    val currentScreen: StateFlow<AppScreen> = _backStack
        .map { it.lastOrNull() ?: AppScreen.Home }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppScreen.Home)

    private val _selectedTab = MutableStateFlow(HomeTab.CHATS)
    val selectedTab: StateFlow<HomeTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _chatFilter = MutableStateFlow(ChatFilter.ALL)
    val chatFilter: StateFlow<ChatFilter> = _chatFilter.asStateFlow()

    private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
    val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null && user.uid == currentUserId) {
                repository.ensureUserProfiles(user)
                    .onFailure { err ->
                        _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyiapkan profil")
                    }
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tag", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat data"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val privateProfileState: StateFlow<UiState<UserPrivate?>> =
        repository.observePrivateProfile(currentUserId).toUiStateFlow("privateProfile")

    val directoryState: StateFlow<UiState<List<UserPublic>>> =
        repository.observePublicDirectory(currentUserId).toUiStateFlow("directory")

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        repository.observeChats(currentUserId).toUiStateFlow("chats")

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> =
        repository.observeStatuses(currentUserId).toUiStateFlow("statuses")

    val callsState: StateFlow<UiState<List<CallLog>>> =
        repository.observeCalls(currentUserId).toUiStateFlow("calls")

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatId
            .flatMapLatest { chatId ->
                if (chatId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeMessages(chatId, currentUserId)
                        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing messages", rootError)
                            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat pesan"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun selectTab(tab: HomeTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectChatFilter(filter: ChatFilter) {
        _chatFilter.value = filter
    }

    fun navigateTo(screen: AppScreen) {
        if (screen is AppScreen.ChatRoom) {
            _activeChatId.value = screen.chatId
            _replyingTo.value = null
        }
        _backStack.value = _backStack.value + screen
    }

    fun popBack() {
        val current = _backStack.value
        if (current.size > 1) {
            val next = current.dropLast(1)
            val top = next.lastOrNull()
            if (top is AppScreen.ChatRoom) {
                _activeChatId.value = top.chatId
            } else if (top is AppScreen.Home) {
                _activeChatId.value = null
                _replyingTo.value = null
            }
            _backStack.value = next
        }
    }

    fun popToHome() {
        _activeChatId.value = null
        _replyingTo.value = null
        _backStack.value = listOf(AppScreen.Home)
    }

    fun setReplyingTo(message: ChatMessage?) {
        _replyingTo.value = message
    }

    fun currentUserPublic(): UserPublic {
        val directory = (directoryState.value as? UiState.Success)?.data.orEmpty()
        directory.firstOrNull { it.userId == currentUserId }?.let { return it }
        val authUser = Firebase.auth.currentUser
        return UserPublic(
            userId = currentUserId,
            displayName = authUser?.displayName?.takeIf { it.isNotBlank() } ?: "Pengguna Apakabar",
            handle = authUser?.email?.substringBefore("@")?.lowercase() ?: "user",
            about = "Ada di Apakabar"
        )
    }

    fun openDirectChatWith(otherUser: UserPublic) {
        viewModelScope.launch {
            repository.getOrCreateDirectChat(currentUserPublic(), otherUser)
                .onSuccess { chatId ->
                    _activeChatId.value = chatId
                    _replyingTo.value = null
                    _backStack.value = listOf(AppScreen.Home, AppScreen.ChatRoom(chatId))
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal membuka obrolan")
                }
        }
    }

    fun openSelfChat() {
        openDirectChatWith(currentUserPublic())
    }

    fun createGroup(title: String, about: String, selectedMembers: List<UserPublic>) {
        if (title.isBlank()) {
            _snackbarEvents.tryEmit("Nama grup tidak boleh kosong")
            return
        }
        viewModelScope.launch {
            repository.createGroupChat(currentUserPublic(), title, about, selectedMembers)
                .onSuccess { chatId ->
                    _activeChatId.value = chatId
                    _replyingTo.value = null
                    _backStack.value = listOf(AppScreen.Home, AppScreen.ChatRoom(chatId))
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal membuat grup")
                }
        }
    }

    fun sendMessage(
        chat: ChatThread,
        text: String,
        messageType: String = "text",
        mediaData: String? = null,
    ) {
        val replyTarget = _replyingTo.value
        _replyingTo.value = null
        viewModelScope.launch {
            repository.sendMessage(
                chat = chat,
                sender = currentUserPublic(),
                rawText = text,
                messageType = messageType,
                mediaData = mediaData,
                replyTo = replyTarget
            ).onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengirim pesan")
            }
        }
    }

    fun markChatRead(chat: ChatThread, messages: List<ChatMessage>) {
        viewModelScope.launch {
            repository.markChatAndMessagesRead(chat, currentUserId, messages)
        }
    }

    fun toggleReaction(chatId: String, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(chatId, message, currentUserId, emoji)
                .onFailure { _snackbarEvents.tryEmit("Gagal memberi reaksi") }
        }
    }

    fun deleteMessage(chat: ChatThread, message: ChatMessage) {
        viewModelScope.launch {
            repository.softDeleteMessage(chat, message, currentUserId)
                .onFailure { _snackbarEvents.tryEmit("Gagal menghapus pesan") }
        }
    }

    fun togglePinChat(chat: ChatThread) {
        viewModelScope.launch {
            repository.togglePinChat(chat, currentUserId)
                .onFailure { _snackbarEvents.tryEmit("Gagal mengubah sematan") }
        }
    }

    fun toggleMuteChat(chat: ChatThread) {
        viewModelScope.launch {
            repository.toggleMuteChat(chat, currentUserId)
                .onFailure { _snackbarEvents.tryEmit("Gagal mengubah notifikasi obrolan") }
        }
    }

    fun updateGroupInfo(chat: ChatThread, title: String, about: String) {
        viewModelScope.launch {
            repository.updateGroupInfo(chat, title, about)
                .onSuccess { _snackbarEvents.tryEmit("Info grup diperbarui") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memperbarui grup") }
        }
    }

    fun updateProfile(displayName: String, about: String, avatarIndex: Long, avatarData: String?) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, displayName, about, avatarIndex, avatarData)
                .onSuccess { _snackbarEvents.tryEmit("Profil berhasil disimpan") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan profil") }
        }
    }

    fun updatePreferences(darkMode: Boolean, readReceipts: Boolean, notifications: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences(currentUserId, darkMode, readReceipts, notifications)
                .onFailure { _snackbarEvents.tryEmit("Gagal memperbarui setelan") }
        }
    }

    fun postStatus(caption: String, backgroundHex: String, mediaData: String? = null) {
        viewModelScope.launch {
            repository.postStatus(currentUserPublic(), caption, backgroundHex, mediaData)
                .onSuccess {
                    _snackbarEvents.tryEmit("Status berhasil dibagikan")
                    popBack()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal membagikan status")
                }
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        viewModelScope.launch {
            repository.markStatusViewed(status, currentUserId)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId, currentUserId)
                .onSuccess { _snackbarEvents.tryEmit("Status dihapus") }
        }
    }

    fun startCall(peer: UserPublic, callType: String) {
        viewModelScope.launch {
            repository.startCall(currentUserPublic(), peer, callType)
                .onSuccess { callId ->
                    navigateTo(AppScreen.ActiveCall(callId, peer.displayName, callType))
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memulai panggilan")
                }
        }
    }

    fun finishCall(callId: String, durationSeconds: Long) {
        viewModelScope.launch {
            repository.endCall(callId, durationSeconds)
            popBack()
        }
    }

    suspend fun setOfflineBeforeSignOut() {
        repository.updateOnlinePresence(currentUserId, "offline")
    }

    fun setPresence(online: Boolean) {
        viewModelScope.launch {
            repository.updateOnlinePresence(currentUserId, if (online) "online" else "offline")
        }
    }

    private companion object {
        const val TAG = "ApakabarVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
