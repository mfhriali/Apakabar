package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CallLog
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.ui.components.AvatarView
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.LocalApakabarColors
import com.example.ui.theme.MintAccent
import com.example.ui.viewmodel.ApakabarViewModel
import com.example.util.TimeFormatter
import kotlinx.coroutines.delay

@Composable
fun CallsTabContent(
    currentUid: String,
    callsState: UiState<List<CallLog>>,
    directoryMap: Map<String, UserPublic>,
    onStartCall: (UserPublic, String) -> Unit,
    onNewCallClick: () -> Unit,
) {
    when (callsState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            ErrorStateBanner(callsState.message)
        }
        is UiState.Success -> {
            val calls = callsState.data
            if (calls.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.Call,
                    title = "Belum ada riwayat panggilan",
                    subtitle = "Buka obrolan dengan teman lalu ketuk ikon telepon atau video untuk memulai panggilan.",
                    actionLabel = "Pilih Kontak",
                    onAction = onNewCallClick
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Text(
                            text = "Terbaru",
                            style = MaterialTheme.typography.labelLarge,
                            color = LocalApakabarColors.current.mutedText,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                    items(calls, key = { it.id }) { call ->
                        val isOutgoing = call.callerId == currentUid
                        val peerId = if (isOutgoing) call.calleeId else call.callerId
                        val peerName = if (isOutgoing) call.calleeName else call.callerName
                        val peer = directoryMap[peerId] ?: UserPublic(userId = peerId, displayName = peerName)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onStartCall(peer, call.callType) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            AvatarView(
                                name = peer.displayName,
                                avatarIndex = peer.avatarIndex,
                                avatarData = peer.avatarData,
                                size = 48.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = peer.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isOutgoing) Icons.AutoMirrored.Rounded.CallMade else Icons.AutoMirrored.Rounded.CallReceived,
                                        contentDescription = null,
                                        tint = if (call.callState == "missed") MaterialTheme.colorScheme.error else MintAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val durationLabel = if (call.durationSeconds > 0L) {
                                        " • ${TimeFormatter.formatCallDuration(call.durationSeconds)}"
                                    } else ""
                                    Text(
                                        text = "${TimeFormatter.formatChatListTime(call.createdAt)}$durationLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LocalApakabarColors.current.mutedText
                                    )
                                }
                            }
                            IconButton(onClick = { onStartCall(peer, call.callType) }) {
                                Icon(
                                    imageVector = if (call.callType == "video") Icons.Rounded.Videocam else Icons.Rounded.Call,
                                    contentDescription = "Panggil ulang",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    callId: String,
    peerName: String,
    callType: String,
    viewModel: ApakabarViewModel,
) {
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(callType == "video") }
    var isCameraOn by remember { mutableStateOf(callType == "video") }

    BackHandler { viewModel.finishCall(callId, elapsedSeconds) }

    LaunchedEffect(callId) {
        while (true) {
            delay(1000L)
            elapsedSeconds += 1L
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(EmeraldDark, Color(0xFF0B141A))
                )
            )
            .safeDrawingPadding()
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 40.dp)
        ) {
            Text(
                text = if (callType == "video") "PANGGILAN VIDEO APAKABAR" else "PANGGILAN SUARA APAKABAR",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f)
            )
            Spacer(modifier = Modifier.height(24.dp))
            AvatarView(name = peerName, size = 112.dp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = peerName,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (elapsedSeconds < 2L) "Menghubungkan..." else TimeFormatter.formatCallDuration(elapsedSeconds),
                style = MaterialTheme.typography.titleMedium,
                color = MintAccent
            )
        }

        Surface(
            color = Color(0xFF1F2C34),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                CallControlCircle(
                    icon = Icons.Rounded.VolumeUp,
                    active = isSpeaker,
                    contentDescription = "Speaker",
                    onClick = { isSpeaker = !isSpeaker }
                )
                if (callType == "video") {
                    CallControlCircle(
                        icon = if (isCameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        active = isCameraOn,
                        contentDescription = "Kamera",
                        onClick = { isCameraOn = !isCameraOn }
                    )
                }
                CallControlCircle(
                    icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    active = isMuted,
                    contentDescription = "Bisukan mikrofon",
                    onClick = { isMuted = !isMuted }
                )
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFE53935),
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable { viewModel.finishCall(callId, elapsedSeconds) }
                        .testTag("end_call_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.CallEnd,
                            contentDescription = "Akhiri panggilan",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (active) Color.White else Color.White.copy(alpha = 0.14f),
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color.Black else Color.White
            )
        }
    }
}
