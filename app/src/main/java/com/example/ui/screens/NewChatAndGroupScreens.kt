package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.ui.components.AvatarView
import com.example.ui.theme.LocalApakabarColors
import com.example.ui.viewmodel.ApakabarViewModel
import com.example.ui.viewmodel.AppScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(viewModel: ApakabarViewModel) {
    BackHandler { viewModel.popBack() }

    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val apakabarColors = LocalApakabarColors.current
    var query by remember { mutableStateOf("") }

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
                title = {
                    Column {
                        Text("Pilih Kontak", style = MaterialTheme.typography.titleLarge)
                        val count = (directoryState as? UiState.Success)?.data
                            ?.count { it.userId != viewModel.currentUserId } ?: 0
                        Text(
                            text = "$count pengguna Apakabar tersedia",
                            style = MaterialTheme.typography.bodySmall,
                            color = apakabarColors.topBarContent.copy(alpha = 0.8f)
                        )
                    }
                }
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
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari nama atau handle pengguna...") },
                    leadingIcon = { Icon(Icons.Rounded.PersonSearch, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("contact_search_input")
                )

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        ActionTileRow(
                            icon = Icons.Rounded.GroupAdd,
                            title = "Grup baru",
                            subtitle = "Buat ruang obrolan bersama beberapa kontak",
                            onClick = { viewModel.navigateTo(AppScreen.NewGroup) }
                        )
                        ActionTileRow(
                            icon = Icons.Rounded.Bookmark,
                            title = "Catatan Saya (Anda)",
                            subtitle = "Kirim pesan & simpan catatan untuk diri sendiri",
                            onClick = { viewModel.openSelfChat() }
                        )
                        HorizontalDivider(
                            color = apakabarColors.divider,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                        Text(
                            text = "Kontak di Apakabar",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    when (val state = directoryState) {
                        is UiState.Loading -> {
                            item {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp)
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item { ErrorStateBanner(state.message) }
                        }
                        is UiState.Success -> {
                            val contacts = state.data.filter {
                                it.userId != viewModel.currentUserId &&
                                    (query.isBlank() ||
                                        it.displayName.contains(query, ignoreCase = true) ||
                                        it.handle.contains(query, ignoreCase = true))
                            }
                            if (contacts.isEmpty()) {
                                item {
                                    Text(
                                        text = "Belum ada pengguna lain yang cocok. Undang teman masuk dengan Google di Apakabar untuk langsung chatting, atau gunakan Catatan Saya!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = apakabarColors.mutedText,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                    )
                                }
                            } else {
                                items(contacts, key = { it.userId }) { user ->
                                    ContactRow(
                                        user = user,
                                        onClick = { viewModel.openDirectChatWith(user) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionTileRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LocalApakabarColors.current.mutedText
            )
        }
    }
}

@Composable
private fun ContactRow(user: UserPublic, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        AvatarView(
            name = user.displayName,
            avatarIndex = user.avatarIndex,
            avatarData = user.avatarData,
            isOnline = user.onlineStatus == "online",
            size = 48.dp
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user.displayName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = user.about.ifBlank { "@${user.handle}" },
                style = MaterialTheme.typography.bodySmall,
                color = LocalApakabarColors.current.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGroupScreen(viewModel: ApakabarViewModel) {
    BackHandler { viewModel.popBack() }

    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val apakabarColors = LocalApakabarColors.current
    var groupTitle by remember { mutableStateOf("") }
    var groupAbout by remember { mutableStateOf("") }
    var selectedUsers by remember { mutableStateOf<List<UserPublic>>(emptyList()) }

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
                title = { Text("Grup Baru", style = MaterialTheme.typography.titleLarge) }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.createGroup(groupTitle, groupAbout, selectedUsers) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_group_fab")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = "Buat grup")
            }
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
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                OutlinedTextField(
                    value = groupTitle,
                    onValueChange = { groupTitle = it },
                    label = { Text("Nama Grup") },
                    placeholder = { Text("Contoh: Keluarga Besar, Tim Proyek") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_title_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = groupAbout,
                    onValueChange = { groupAbout = it },
                    label = { Text("Deskripsi Grup (opsional)") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedUsers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selectedUsers, key = { it.userId }) { member ->
                            InputChip(
                                selected = true,
                                onClick = { selectedUsers = selectedUsers.filterNot { it.userId == member.userId } },
                                label = { Text(member.displayName) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Pilih Anggota (${selectedUsers.size} dipilih)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(8.dp))

                val contacts = (directoryState as? UiState.Success)?.data
                    ?.filter { it.userId != viewModel.currentUserId }
                    .orEmpty()

                if (contacts.isEmpty()) {
                    Text(
                        text = "Anda bisa langsung membuat grup pribadi terlebih dahulu dan mengundang kontak lain saat mereka bergabung.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = apakabarColors.mutedText,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 84.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(contacts, key = { it.userId }) { user ->
                            val isChecked = selectedUsers.any { it.userId == user.userId }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedUsers = if (isChecked) {
                                            selectedUsers.filterNot { it.userId == user.userId }
                                        } else {
                                            selectedUsers + user
                                        }
                                    }
                                    .padding(vertical = 8.dp)
                            ) {
                                AvatarView(
                                    name = user.displayName,
                                    avatarIndex = user.avatarIndex,
                                    avatarData = user.avatarData,
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = user.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
