package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.ui.auth.performSignOut
import com.example.ui.components.AvatarView
import com.example.ui.theme.LocalApakabarColors
import com.example.ui.viewmodel.ApakabarViewModel
import com.example.util.ImageEncodingUtil
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(
    viewModel: ApakabarViewModel,
    onSignedOut: () -> Unit,
) {
    BackHandler { viewModel.popBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val apakabarColors = LocalApakabarColors.current

    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val privateState by viewModel.privateProfileState.collectAsStateWithLifecycle()

    val currentPublic = remember(directoryState, viewModel.currentUserId) {
        (directoryState as? UiState.Success)?.data
            ?.firstOrNull { it.userId == viewModel.currentUserId }
            ?: viewModel.currentUserPublic()
    }
    val privateProfile = (privateState as? UiState.Success)?.data

    var nameDraft by remember(currentPublic.displayName) { mutableStateOf(currentPublic.displayName) }
    var aboutDraft by remember(currentPublic.about) { mutableStateOf(currentPublic.about) }
    var avatarDataDraft by remember(currentPublic.avatarData) { mutableStateOf(currentPublic.avatarData) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = ImageEncodingUtil.compressUriToBase64(context, uri, maxDimension = 256, maxBytes = 50_000)
                if (encoded != null) {
                    avatarDataDraft = encoded
                    viewModel.updateProfile(nameDraft, aboutDraft, currentPublic.avatarIndex, encoded)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = apakabarColors.topBarContainer,
                    titleContentColor = apakabarColors.topBarContent,
                    navigationIconContentColor = apakabarColors.topBarContent
                ),
                navigationIcon = {
                    IconButton(onClick = { viewModel.popBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = { Text("Setelan & Profil", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box {
                        AvatarView(
                            name = nameDraft,
                            avatarIndex = currentPublic.avatarIndex,
                            avatarData = avatarDataDraft,
                            size = 96.dp
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(34.dp)
                                .clickable {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = "Ubah foto profil",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (privateProfile != null && privateProfile.email.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = privateProfile.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = apakabarColors.mutedText,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Nama Tampilan") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = aboutDraft,
                    onValueChange = { aboutDraft = it },
                    label = { Text("Info / Bio") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        viewModel.updateProfile(
                            displayName = nameDraft,
                            about = aboutDraft,
                            avatarIndex = currentPublic.avatarIndex,
                            avatarData = avatarDataDraft
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_profile_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simpan Profil")
                }

                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider(color = apakabarColors.divider)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Preferensi Chat & Privasi",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                val darkMode = privateProfile?.darkModeEnabled ?: false
                val readReceipts = privateProfile?.readReceiptsEnabled ?: true
                val notifications = privateProfile?.notificationsEnabled ?: true

                ListItem(
                    headlineContent = { Text("Mode Gelap") },
                    supportingContent = { Text("Tema gelap khas Apakabar") },
                    leadingContent = { Icon(Icons.Rounded.DarkMode, contentDescription = null) },
                    trailingContent = {
                        Switch(
                            checked = darkMode,
                            onCheckedChange = {
                                viewModel.updatePreferences(it, readReceipts, notifications)
                            }
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Laporan Dibaca (Centang Biru)") },
                    supportingContent = { Text("Tampilkan tanda centang biru saat pesan dibaca") },
                    leadingContent = { Icon(Icons.Rounded.DoneAll, contentDescription = null) },
                    trailingContent = {
                        Switch(
                            checked = readReceipts,
                            onCheckedChange = {
                                viewModel.updatePreferences(darkMode, it, notifications)
                            }
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Notifikasi Pesan") },
                    supportingContent = { Text("Tampilkan penanda obrolan baru") },
                    leadingContent = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                    trailingContent = {
                        Switch(
                            checked = notifications,
                            onCheckedChange = {
                                viewModel.updatePreferences(darkMode, readReceipts, it)
                            }
                        )
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedButton(
                    onClick = {
                        performSignOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            beforeFirebaseSignOut = { viewModel.setOfflineBeforeSignOut() },
                            onSignOutComplete = onSignedOut
                        )
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar dari Akun")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(
    chatId: String,
    viewModel: ApakabarViewModel,
) {
    BackHandler { viewModel.popBack() }

    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val apakabarColors = LocalApakabarColors.current

    val chat = remember(chatsState, chatId) {
        (chatsState as? UiState.Success)?.data?.firstOrNull { it.id == chatId }
            ?: ChatThread(id = chatId, chatType = "group")
    }
    val directoryMap = remember(directoryState) {
        (directoryState as? UiState.Success)?.data?.associateBy { it.userId }.orEmpty()
    }

    var titleDraft by remember(chat.title) { mutableStateOf(chat.title) }
    var aboutDraft by remember(chat.groupAbout) { mutableStateOf(chat.groupAbout) }

    LaunchedEffect(chat.id, chat.title, chat.groupAbout) {
        if (titleDraft.isEmpty()) titleDraft = chat.title
        if (aboutDraft.isEmpty()) aboutDraft = chat.groupAbout
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = apakabarColors.topBarContainer,
                    titleContentColor = apakabarColors.topBarContent,
                    navigationIconContentColor = apakabarColors.topBarContent
                ),
                navigationIcon = {
                    IconButton(onClick = { viewModel.popBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = { Text("Info Grup", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AvatarView(name = chat.title, isGroup = true, size = 84.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Grup • ${chat.memberUids.size} anggota",
                        style = MaterialTheme.typography.bodySmall,
                        color = apakabarColors.mutedText
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text("Nama Grup") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = aboutDraft,
                    onValueChange = { aboutDraft = it },
                    label = { Text("Deskripsi Grup") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.updateGroupInfo(chat, titleDraft, aboutDraft) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Perbarui Info Grup")
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val isPinned = viewModel.currentUserId in chat.pinnedBy
                    val isMuted = viewModel.currentUserId in chat.mutedBy
                    OutlinedButton(
                        onClick = { viewModel.togglePinChat(chat) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPinned) "Lepas Sematan" else "Sematkan")
                    }
                    OutlinedButton(
                        onClick = { viewModel.toggleMuteChat(chat) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isMuted) "Bunyikan" else "Bisukan")
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                HorizontalDivider(color = apakabarColors.divider)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "${chat.memberUids.size} Peserta",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                chat.memberUids.forEach { uid ->
                    val member = directoryMap[uid]
                    val memberName = member?.displayName ?: chat.memberNames[uid] ?: "Anggota"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        AvatarView(
                            name = memberName,
                            avatarIndex = member?.avatarIndex ?: 0L,
                            avatarData = member?.avatarData,
                            isOnline = member?.onlineStatus == "online",
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uid == viewModel.currentUserId) "$memberName (Anda)" else memberName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = member?.about ?: "Ada di Apakabar",
                                style = MaterialTheme.typography.bodySmall,
                                color = apakabarColors.mutedText
                            )
                        }
                        if (uid == chat.createdBy) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Admin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
