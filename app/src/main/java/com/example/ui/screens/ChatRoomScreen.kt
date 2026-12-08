package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.ui.components.AvatarView
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.DateSeparatorPill
import com.example.ui.theme.LocalApakabarColors
import com.example.ui.viewmodel.ApakabarViewModel
import com.example.ui.viewmodel.AppScreen
import com.example.util.ImageEncodingUtil
import com.example.util.TimeFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    chatId: String,
    viewModel: ApakabarViewModel,
    snackbarHostState: SnackbarHostState,
) {
    BackHandler { viewModel.popBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val apakabarColors = LocalApakabarColors.current

    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val privateProfileState by viewModel.privateProfileState.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()

    val chat = remember(chatsState, chatId) {
        (chatsState as? UiState.Success)?.data?.firstOrNull { it.id == chatId }
            ?: ChatThread(id = chatId, memberUids = listOf(viewModel.currentUserId))
    }
    val directoryMap = remember(directoryState) {
        (directoryState as? UiState.Success)?.data?.associateBy { it.userId }.orEmpty()
    }
    val peerUid = remember(chat, viewModel.currentUserId) { chat.resolvePeerUid(viewModel.currentUserId) }
    val peer = peerUid?.let { directoryMap[it] }
    val title = peer?.displayName?.takeIf { it.isNotBlank() } ?: chat.resolveDisplayTitle(viewModel.currentUserId)
    val subtitle = when (chat.chatType) {
        "self" -> "Pesan tersimpan pribadi Anda"
        "group" -> "${chat.memberUids.size} peserta"
        else -> if (peer != null) TimeFormatter.formatLastSeen(peer.lastSeenAt, peer.onlineStatus) else "Terhubung di Apakabar"
    }
    val readReceiptsEnabled = (privateProfileState as? UiState.Success)?.data?.readReceiptsEnabled ?: true

    var draftText by remember { mutableStateOf("") }
    var showEmojiTray by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var selectedMessageForActions by remember { mutableStateOf<ChatMessage?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val base64 = ImageEncodingUtil.compressUriToBase64(context, uri, maxDimension = 640, maxBytes = 85_000)
                if (base64 != null) {
                    viewModel.sendMessage(
                        chat = chat,
                        text = draftText.trim(),
                        messageType = "image",
                        mediaData = base64
                    )
                    draftText = ""
                } else {
                    snackbarHostState.showSnackbar("Gagal memproses gambar")
                }
            }
        }
    }

    LaunchedEffect(messagesState, chat.id) {
        val list = (messagesState as? UiState.Success)?.data.orEmpty()
        if (list.isNotEmpty()) {
            listState.animateScrollToItem(list.lastIndex)
            viewModel.markChatRead(chat, list)
        } else if (chat.unreadCountFor(viewModel.currentUserId) > 0) {
            viewModel.markChatRead(chat, emptyList())
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = apakabarColors.topBarContainer,
                    titleContentColor = apakabarColors.topBarContent,
                    navigationIconContentColor = apakabarColors.topBarContent,
                    actionIconContentColor = apakabarColors.topBarContent
                ),
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.popBack() },
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = chat.chatType == "group") {
                                viewModel.navigateTo(AppScreen.GroupInfo(chat.id))
                            }
                    ) {
                        AvatarView(
                            name = title,
                            avatarIndex = peer?.avatarIndex ?: 0L,
                            avatarData = peer?.avatarData,
                            isGroup = chat.chatType == "group",
                            isSelfChat = chat.chatType == "self",
                            isOnline = peer?.onlineStatus == "online",
                            size = 38.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = apakabarColors.topBarContent.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    if (peer != null) {
                        IconButton(
                            onClick = { viewModel.startCall(peer, "video") },
                            modifier = Modifier.testTag("chat_video_call")
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = "Panggilan video")
                        }
                        IconButton(
                            onClick = { viewModel.startCall(peer, "voice") },
                            modifier = Modifier.testTag("chat_voice_call")
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = "Panggilan suara")
                        }
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi obrolan")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            if (chat.chatType == "group") {
                                DropdownMenuItem(
                                    text = { Text("Info grup") },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.navigateTo(AppScreen.GroupInfo(chat.id))
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(if (viewModel.currentUserId in chat.pinnedBy) "Lepas sematan" else "Sematkan obrolan")
                                },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.togglePinChat(chat)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (viewModel.currentUserId in chat.mutedBy) "Bunyikan notifikasi" else "Bisukan notifikasi")
                                },
                                onClick = {
                                    menuExpanded = false
                                    viewModel.toggleMuteChat(chat)
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(apakabarColors.chatCanvas)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_chat_wallpaper),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (apakabarColors.isDark) 0.08f else 0.55f)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (val state = messagesState) {
                        is UiState.Loading -> {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                        is UiState.Error -> {
                            ErrorStateBanner(message = state.message)
                        }
                        is UiState.Success -> {
                            val messages = state.data
                            if (messages.isEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(24.dp)
                                        .widthIn(max = 320.dp)
                                ) {
                                    Text(
                                        text = "Pesan di obrolan ini tersinkron real-time melalui Apakabar. Mulai percakapan sekarang!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    modifier = Modifier
                                        .widthIn(max = 780.dp)
                                        .fillMaxSize()
                                ) {
                                    itemsIndexed(
                                        items = messages,
                                        key = { _, item -> item.id }
                                    ) { index, msg ->
                                        val prevDate = if (index > 0) {
                                            TimeFormatter.formatDateDivider(messages[index - 1].createdAt)
                                        } else null
                                        val currentDate = TimeFormatter.formatDateDivider(msg.createdAt)
                                        if (prevDate != currentDate) {
                                            DateSeparatorPill(label = currentDate)
                                        }
                                        ChatMessageBubble(
                                            message = msg,
                                            isOutgoing = msg.senderId == viewModel.currentUserId,
                                            isGroupChat = chat.chatType == "group",
                                            currentUserId = viewModel.currentUserId,
                                            readReceiptsEnabled = readReceiptsEnabled,
                                            onLongPress = { selectedMessageForActions = it }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Reply preview strip
                AnimatedVisibility(visible = replyingTo != null) {
                    val replyMsg = replyingTo
                    if (replyMsg != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Membalas ${replyMsg.senderName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = replyMsg.text.ifBlank { "Lampiran media" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = apakabarColors.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { viewModel.setReplyingTo(null) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Batal balas")
                                }
                            }
                        }
                    }
                }

                // Quick emoji tray
                AnimatedVisibility(visible = showEmojiTray) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .fillMaxWidth()
                    ) {
                        val emojis = listOf("😀", "😂", "❤️", "👍", "🙏", "🎉", "🔥", "😮", "😢", "🤝")
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            emojis.forEach { emoji ->
                                Text(
                                    text = emoji,
                                    fontSize = 22.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { draftText += emoji }
                                        .padding(6.dp)
                                )
                            }
                        }
                    }
                }

                // Composer bar
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            IconButton(onClick = { showEmojiTray = !showEmojiTray }) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEmotions,
                                    contentDescription = "Emoji",
                                    tint = apakabarColors.mutedText
                                )
                            }
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 10.dp)
                            ) {
                                if (draftText.isEmpty()) {
                                    Text(
                                        text = "Ketik pesan...",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = apakabarColors.mutedText
                                    )
                                }
                                BasicTextField(
                                    value = draftText,
                                    onValueChange = { draftText = it },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    maxLines = 5,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("message_input")
                                )
                            }
                            IconButton(
                                onClick = { showAttachSheet = true },
                                modifier = Modifier.testTag("attach_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = "Lampirkan media",
                                    tint = apakabarColors.mutedText
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val hasText = draftText.isNotBlank()
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (hasText) {
                                    viewModel.sendMessage(chat, draftText)
                                    draftText = ""
                                    showEmojiTray = false
                                } else {
                                    viewModel.sendMessage(
                                        chat = chat,
                                        text = "Pesan suara",
                                        messageType = "voice",
                                        mediaData = "0:06"
                                    )
                                }
                            }
                            .testTag("send_message_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (hasText) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                                contentDescription = if (hasText) "Kirim pesan" else "Kirim pesan suara",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Lampirkan ke Obrolan",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Foto dari Galeri") },
                    supportingContent = { Text("Pilih foto tanpa izin penyimpanan") },
                    leadingContent = {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier.clickable {
                        showAttachSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                ListItem(
                    headlineContent = { Text("Bagikan Lokasi Saat Ini") },
                    supportingContent = { Text("Kirim pin lokasi teks cepat") },
                    leadingContent = {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier.clickable {
                        showAttachSheet = false
                        viewModel.sendMessage(
                            chat = chat,
                            text = "Lokasi saya saat ini",
                            messageType = "location"
                        )
                    }
                )
            }
        }
    }

    selectedMessageForActions?.let { msg ->
        ModalBottomSheet(onDismissRequest = { selectedMessageForActions = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                if (!msg.deletedFlag) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        viewModel.toggleReaction(chat.id, msg, emoji)
                                        selectedMessageForActions = null
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 20.sp)
                                }
                            }
                        }
                    }

                    ListItem(
                        headlineContent = { Text("Balas pesan") },
                        leadingContent = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
                        modifier = Modifier.clickable {
                            viewModel.setReplyingTo(msg)
                            selectedMessageForActions = null
                        }
                    )
                    if (msg.text.isNotBlank()) {
                        ListItem(
                            headlineContent = { Text("Salin teks") },
                            leadingContent = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            modifier = Modifier.clickable {
                                clipboard.setText(AnnotatedString(msg.text))
                                selectedMessageForActions = null
                                scope.launch { snackbarHostState.showSnackbar("Teks disalin") }
                            }
                        )
                    }
                    if (msg.senderId == viewModel.currentUserId) {
                        ListItem(
                            headlineContent = {
                                Text("Hapus untuk semua orang", color = MaterialTheme.colorScheme.error)
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            modifier = Modifier.clickable {
                                viewModel.deleteMessage(chat, msg)
                                selectedMessageForActions = null
                            }
                        )
                    }
                }
            }
        }
    }
}
