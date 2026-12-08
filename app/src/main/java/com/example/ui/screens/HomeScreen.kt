package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AddIcCall
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallLog
import com.example.data.model.ChatThread
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.ui.components.AvatarView
import com.example.ui.theme.LocalApakabarColors
import com.example.ui.viewmodel.ApakabarViewModel
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.ChatFilter
import com.example.ui.viewmodel.HomeTab
import com.example.util.TimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ApakabarViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val chatFilter by viewModel.chatFilter.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()

    val apakabarColors = LocalApakabarColors.current
    var isSearchOpen by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    val directoryMap = remember(directoryState) {
        (directoryState as? UiState.Success)?.data?.associateBy { it.userId }.orEmpty()
    }
    val totalUnread = remember(chatsState, viewModel.currentUserId) {
        (chatsState as? UiState.Success)?.data
            ?.count { it.unreadCountFor(viewModel.currentUserId) > 0 } ?: 0
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = apakabarColors.topBarContainer,
                        titleContentColor = apakabarColors.topBarContent,
                        actionIconContentColor = apakabarColors.topBarContent
                    ),
                    title = {
                        if (isSearchOpen) {
                            TextField(
                                value = searchQuery,
                                onValueChange = viewModel::updateSearchQuery,
                                placeholder = {
                                    Text(
                                        text = "Cari obrolan atau kontak...",
                                        color = apakabarColors.topBarContent.copy(alpha = 0.7f)
                                    )
                                },
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedTextColor = apakabarColors.topBarContent,
                                    unfocusedTextColor = apakabarColors.topBarContent,
                                    cursorColor = apakabarColors.topBarContent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_search_input")
                            )
                        } else {
                            Text(
                                text = when (selectedTab) {
                                    HomeTab.CHATS -> "Apakabar"
                                    HomeTab.UPDATES -> "Pembaruan"
                                    HomeTab.CALLS -> "Panggilan"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (isSearchOpen) {
                                    isSearchOpen = false
                                    viewModel.updateSearchQuery("")
                                } else {
                                    isSearchOpen = true
                                }
                            },
                            modifier = Modifier.testTag("home_search_button")
                        ) {
                            Icon(
                                imageVector = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (isSearchOpen) "Tutup pencarian" else "Cari"
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("home_more_menu")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Menu lainnya"
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Grup baru") },
                                    leadingIcon = { Icon(Icons.Rounded.GroupAdd, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.navigateTo(AppScreen.NewGroup)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Catatan Saya") },
                                    leadingIcon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.openSelfChat()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Setelan") },
                                    leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.navigateTo(AppScreen.Settings)
                                    }
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        HomeTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface
                                ),
                                icon = {
                                    TabIcon(tab = tab, selected = selected, unreadCount = totalUnread)
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            HomeTab.CHATS -> viewModel.navigateTo(AppScreen.NewChat)
                            HomeTab.UPDATES -> viewModel.navigateTo(AppScreen.CreateStatus)
                            HomeTab.CALLS -> viewModel.navigateTo(AppScreen.NewChat)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("home_fab")
                ) {
                    Icon(
                        imageVector = when (selectedTab) {
                            HomeTab.CHATS -> Icons.Rounded.Chat
                            HomeTab.UPDATES -> Icons.Rounded.AddAPhoto
                            HomeTab.CALLS -> Icons.Rounded.AddIcCall
                        },
                        contentDescription = when (selectedTab) {
                            HomeTab.CHATS -> "Chat baru"
                            HomeTab.UPDATES -> "Buat status"
                            HomeTab.CALLS -> "Panggilan baru"
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HomeTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    TabIcon(tab = tab, selected = selected, unreadCount = totalUnread)
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize()
                    ) {
                        when (selectedTab) {
                            HomeTab.CHATS -> ChatsTabContent(
                                currentUid = viewModel.currentUserId,
                                chatsState = chatsState,
                                directoryMap = directoryMap,
                                searchQuery = searchQuery,
                                activeFilter = chatFilter,
                                onFilterSelected = viewModel::selectChatFilter,
                                onOpenChat = { chat -> viewModel.navigateTo(AppScreen.ChatRoom(chat.id)) },
                                onTogglePin = viewModel::togglePinChat,
                                onToggleMute = viewModel::toggleMuteChat,
                                onNewChatClick = { viewModel.navigateTo(AppScreen.NewChat) }
                            )
                            HomeTab.UPDATES -> UpdatesTabContent(
                                currentUid = viewModel.currentUserId,
                                currentUser = viewModel.currentUserPublic(),
                                statusesState = statusesState,
                                directoryMap = directoryMap,
                                onCreateStatus = { viewModel.navigateTo(AppScreen.CreateStatus) },
                                onViewStatusGroup = { authorUid ->
                                    viewModel.navigateTo(AppScreen.StatusViewer(authorUid))
                                },
                                onDeleteStatus = viewModel::deleteStatus
                            )
                            HomeTab.CALLS -> CallsTabContent(
                                currentUid = viewModel.currentUserId,
                                callsState = callsState,
                                directoryMap = directoryMap,
                                onStartCall = { peer, type -> viewModel.startCall(peer, type) },
                                onNewCallClick = { viewModel.navigateTo(AppScreen.NewChat) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: HomeTab, selected: Boolean, unreadCount: Int) {
    val icon = when (tab) {
        HomeTab.CHATS -> if (selected) Icons.Rounded.Chat else Icons.Outlined.Chat
        HomeTab.UPDATES -> if (selected) Icons.Rounded.DonutLarge else Icons.Outlined.DonutLarge
        HomeTab.CALLS -> if (selected) Icons.Rounded.Call else Icons.Outlined.Call
    }
    if (tab == HomeTab.CHATS && unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}

@Composable
private fun ChatsTabContent(
    currentUid: String,
    chatsState: UiState<List<ChatThread>>,
    directoryMap: Map<String, UserPublic>,
    searchQuery: String,
    activeFilter: ChatFilter,
    onFilterSelected: (ChatFilter) -> Unit,
    onOpenChat: (ChatThread) -> Unit,
    onTogglePin: (ChatThread) -> Unit,
    onToggleMute: (ChatThread) -> Unit,
    onNewChatClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            ChatFilter.entries.forEach { filter ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(filter.label) },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        when (chatsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                ErrorStateBanner(message = chatsState.message)
            }
            is UiState.Success -> {
                val filtered = remember(chatsState.data, searchQuery, activeFilter, currentUid) {
                    chatsState.data.filter { chat ->
                        val title = chat.resolveDisplayTitle(currentUid)
                        val matchesQuery = searchQuery.isBlank() ||
                            title.contains(searchQuery, ignoreCase = true) ||
                            chat.lastMessageText.contains(searchQuery, ignoreCase = true)
                        val matchesFilter = when (activeFilter) {
                            ChatFilter.ALL -> true
                            ChatFilter.UNREAD -> chat.unreadCountFor(currentUid) > 0
                            ChatFilter.GROUPS -> chat.chatType == "group"
                        }
                        matchesQuery && matchesFilter
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.Chat,
                        title = "Belum ada obrolan cocok",
                        subtitle = "Ketuk tombol chat di bawah untuk menghubungi teman atau membuat grup baru.",
                        actionLabel = "Mulai Obrolan",
                        onAction = onNewChatClick
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 88.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { chat ->
                            val peerUid = chat.resolvePeerUid(currentUid)
                            val peer = peerUid?.let { directoryMap[it] }
                            ChatListRow(
                                chat = chat,
                                currentUid = currentUid,
                                peer = peer,
                                onClick = { onOpenChat(chat) },
                                onTogglePin = { onTogglePin(chat) },
                                onToggleMute = { onToggleMute(chat) }
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = LocalApakabarColors.current.divider,
                                modifier = Modifier.padding(start = 78.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatListRow(
    chat: ChatThread,
    currentUid: String,
    peer: UserPublic?,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
) {
    val apakabarColors = LocalApakabarColors.current
    val title = peer?.displayName?.takeIf { it.isNotBlank() } ?: chat.resolveDisplayTitle(currentUid)
    val unread = chat.unreadCountFor(currentUid)
    val isPinned = currentUid in chat.pinnedBy
    val isMuted = currentUid in chat.mutedBy
    val isSentByMe = chat.lastMessageSenderId == currentUid && chat.lastMessageText.isNotBlank()
    var showContextMenu by remember { mutableStateOf(false) }

    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { showContextMenu = true }
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("chat_row_${chat.id}")
        ) {
            AvatarView(
                name = title,
                avatarIndex = peer?.avatarIndex ?: 0L,
                avatarData = peer?.avatarData,
                isGroup = chat.chatType == "group",
                isSelfChat = chat.chatType == "self",
                isOnline = peer?.onlineStatus == "online",
                size = 52.dp
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = TimeFormatter.formatChatListTime(chat.lastMessageAt ?: chat.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unread > 0) MaterialTheme.colorScheme.primary else apakabarColors.mutedText,
                        fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Normal
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isSentByMe) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = apakabarColors.readTickBlue,
                            modifier = Modifier
                                .size(16.dp)
                                .padding(end = 4.dp)
                        )
                    }
                    val preview = when {
                        chat.lastMessageText.isBlank() -> "Belum ada pesan"
                        chat.chatType == "group" && chat.lastMessageSenderName.isNotBlank() ->
                            "${chat.lastMessageSenderName}: ${chat.lastMessageText}"
                        else -> chat.lastMessageText
                    }
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = apakabarColors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        if (isMuted) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = "Dibisukan",
                                tint = apakabarColors.mutedText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Disematkan",
                                tint = apakabarColors.mutedText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (unread > 0) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = unread.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text(if (isPinned) "Lepas sematan" else "Sematkan obrolan") },
                onClick = {
                    showContextMenu = false
                    onTogglePin()
                }
            )
            DropdownMenuItem(
                text = { Text(if (isMuted) "Bunyikan notifikasi" else "Bisukan notifikasi") },
                onClick = {
                    showContextMenu = false
                    onToggleMute()
                }
            )
        }
    }
}

@Composable
fun ErrorStateBanner(message: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Composable
fun EmptyStateView(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            androidx.compose.material3.FilledTonalButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
