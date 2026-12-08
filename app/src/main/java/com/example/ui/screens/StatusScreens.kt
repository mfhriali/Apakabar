package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.ui.components.AvatarView
import com.example.ui.theme.LocalApakabarColors
import com.example.ui.theme.MintAccent
import com.example.ui.theme.StatusColorOptions
import com.example.ui.viewmodel.ApakabarViewModel
import com.example.util.ImageEncodingUtil
import com.example.util.TimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun UpdatesTabContent(
    currentUid: String,
    currentUser: UserPublic,
    statusesState: UiState<List<StatusUpdate>>,
    directoryMap: Map<String, UserPublic>,
    onCreateStatus: () -> Unit,
    onViewStatusGroup: (String) -> Unit,
    onDeleteStatus: (String) -> Unit,
) {
    val apakabarColors = LocalApakabarColors.current

    when (statusesState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            ErrorStateBanner(statusesState.message)
        }
        is UiState.Success -> {
            val allStatuses = statusesState.data
            val myStatuses = remember(allStatuses, currentUid) {
                allStatuses.filter { it.userId == currentUid }
            }
            val peerGroups = remember(allStatuses, currentUid) {
                allStatuses.filter { it.userId != currentUid }.groupBy { it.userId }
            }
            val unseenGroups = peerGroups.filter { (_, list) ->
                list.any { currentUid !in it.viewedBy }
            }
            val seenGroups = peerGroups.filter { (_, list) ->
                list.all { currentUid in it.viewedBy }
            }

            LazyColumn(
                contentPadding = PaddingValues(bottom = 88.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(
                        text = "Status",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (myStatuses.isNotEmpty()) {
                                    onViewStatusGroup(currentUid)
                                } else {
                                    onCreateStatus()
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("my_status_row")
                    ) {
                        Box {
                            AvatarView(
                                name = currentUser.displayName,
                                avatarIndex = currentUser.avatarIndex,
                                avatarData = currentUser.avatarData,
                                size = 54.dp,
                                modifier = if (myStatuses.isNotEmpty()) {
                                    Modifier.border(2.5.dp, MintAccent, CircleShape).padding(3.dp)
                                } else Modifier
                            )
                            if (myStatuses.isEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(22.dp)
                                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                ) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = "Tambah status",
                                        tint = Color.White,
                                        modifier = Modifier.padding(2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Status Saya",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (myStatuses.isEmpty()) {
                                    "Ketuk untuk menambahkan pembaruan status"
                                } else {
                                    "${myStatuses.size} pembaruan aktif • ${TimeFormatter.formatChatListTime(myStatuses.first().createdAt)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = apakabarColors.mutedText
                            )
                        }
                        if (myStatuses.isNotEmpty()) {
                            IconButton(onClick = { onDeleteStatus(myStatuses.first().id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus status terbaru",
                                    tint = apakabarColors.mutedText
                                )
                            }
                        }
                    }
                }

                if (unseenGroups.isNotEmpty()) {
                    item {
                        Text(
                            text = "Pembaruan terkini",
                            style = MaterialTheme.typography.labelLarge,
                            color = apakabarColors.mutedText,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    items(unseenGroups.entries.toList(), key = { "unseen_${it.key}" }) { (authorUid, list) ->
                        StatusGroupRow(
                            author = directoryMap[authorUid],
                            latest = list.first(),
                            count = list.size,
                            hasUnseen = true,
                            onClick = { onViewStatusGroup(authorUid) }
                        )
                    }
                }

                if (seenGroups.isNotEmpty()) {
                    item {
                        Text(
                            text = "Pembaruan yang dilihat",
                            style = MaterialTheme.typography.labelLarge,
                            color = apakabarColors.mutedText,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    items(seenGroups.entries.toList(), key = { "seen_${it.key}" }) { (authorUid, list) ->
                        StatusGroupRow(
                            author = directoryMap[authorUid],
                            latest = list.first(),
                            count = list.size,
                            hasUnseen = false,
                            onClick = { onViewStatusGroup(authorUid) }
                        )
                    }
                }

                if (peerGroups.isEmpty() && myStatuses.isEmpty()) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 40.dp)
                        ) {
                            Text(
                                text = "Bagikan momen harian Anda",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Status teks berwarna atau foto akan tampil selama 24 jam untuk kontak Anda.",
                                style = MaterialTheme.typography.bodySmall,
                                color = apakabarColors.mutedText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusGroupRow(
    author: UserPublic?,
    latest: StatusUpdate,
    count: Int,
    hasUnseen: Boolean,
    onClick: () -> Unit,
) {
    val ringColor = if (hasUnseen) MintAccent else LocalApakabarColors.current.mutedText.copy(alpha = 0.5f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        AvatarView(
            name = author?.displayName ?: latest.authorName,
            avatarIndex = author?.avatarIndex ?: latest.authorAvatarIndex,
            avatarData = author?.avatarData,
            size = 52.dp,
            modifier = Modifier
                .border(2.5.dp, ringColor, CircleShape)
                .padding(3.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = author?.displayName ?: latest.authorName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${TimeFormatter.formatChatListTime(latest.createdAt)} • $count status",
                style = MaterialTheme.typography.bodySmall,
                color = LocalApakabarColors.current.mutedText
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateStatusScreen(viewModel: ApakabarViewModel) {
    BackHandler { viewModel.popBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var caption by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(0) }
    var mediaBase64 by remember { mutableStateOf<String?>(null) }

    val bgColor = remember(colorIndex) {
        Color(android.graphics.Color.parseColor(StatusColorOptions[colorIndex]))
    }
    val photoBitmap = remember(mediaBase64) { ImageEncodingUtil.decodeBase64ToImageBitmap(mediaBase64) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                mediaBase64 = ImageEncodingUtil.compressUriToBase64(context, uri, maxDimension = 720, maxBytes = 90_000)
            }
        }
    }

    Scaffold(
        containerColor = bgColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = { viewModel.popBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = {},
                actions = {
                    IconButton(onClick = { colorIndex = (colorIndex + 1) % StatusColorOptions.size }) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Ganti warna latar")
                    }
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pilih foto status")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.postStatus(
                        caption = caption,
                        backgroundHex = StatusColorOptions[colorIndex],
                        mediaData = mediaBase64
                    )
                },
                containerColor = MintAccent,
                contentColor = Color.White,
                modifier = Modifier.testTag("publish_status_fab")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Bagikan status")
            }
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = "Pratinjau foto status",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    placeholder = {
                        Text(
                            text = "Ketik status Anda...",
                            color = Color.White.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        color = Color.White,
                        textAlign = TextAlign.Center
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = Color.White
                    ),
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_caption_input")
                )
            }
        }
    }
}

@Composable
fun StatusViewerScreen(
    authorUid: String,
    viewModel: ApakabarViewModel,
) {
    BackHandler { viewModel.popBack() }

    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val stories = remember(statusesState, authorUid) {
        (statusesState as? UiState.Success)?.data
            ?.filter { it.userId == authorUid }
            ?.sortedBy { it.createdAt?.seconds ?: 0L }
            .orEmpty()
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var progress by remember { mutableStateOf(0f) }

    if (stories.isEmpty()) {
        LaunchedEffect(Unit) { viewModel.popBack() }
        return
    }

    val safeIndex = currentIndex.coerceIn(0, stories.lastIndex)
    val currentStory = stories[safeIndex]
    val bgColor = remember(currentStory.backgroundHex) {
        try {
            Color(android.graphics.Color.parseColor(currentStory.backgroundHex))
        } catch (_: Exception) {
            Color(0xFF075E54)
        }
    }
    val mediaBitmap = remember(currentStory.mediaData) {
        ImageEncodingUtil.decodeBase64ToImageBitmap(currentStory.mediaData)
    }

    LaunchedEffect(currentStory.id) {
        viewModel.markStatusViewed(currentStory)
        progress = 0f
        val steps = 50
        for (step in 1..steps) {
            delay(100)
            progress = step / steps.toFloat()
        }
        if (safeIndex < stories.lastIndex) {
            currentIndex = safeIndex + 1
        } else {
            viewModel.popBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .safeDrawingPadding()
    ) {
        if (mediaBitmap != null) {
            Image(
                bitmap = mediaBitmap,
                contentDescription = currentStory.caption,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Tap left/right zones for story navigation
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable {
                        if (safeIndex > 0) currentIndex = safeIndex - 1
                    }
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable {
                        if (safeIndex < stories.lastIndex) currentIndex = safeIndex + 1
                        else viewModel.popBack()
                    }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                stories.forEachIndexed { idx, _ ->
                    val barProgress = when {
                        idx < safeIndex -> 1f
                        idx == safeIndex -> progress
                        else -> 0f
                    }
                    LinearProgressIndicator(
                        progress = { barProgress },
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AvatarView(
                    name = currentStory.authorName,
                    avatarIndex = currentStory.authorAvatarIndex,
                    size = 40.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentStory.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = TimeFormatter.formatChatListTime(currentStory.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
                IconButton(onClick = { viewModel.popBack() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(32.dp)
        ) {
            if (mediaBitmap == null) {
                Text(
                    text = currentStory.caption,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.35f))
                .padding(16.dp)
        ) {
            if (mediaBitmap != null && currentStory.caption.isNotBlank()) {
                Text(
                    text = currentStory.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Visibility,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Dilihat oleh ${currentStory.viewedBy.size} orang",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
        }
    }
}
