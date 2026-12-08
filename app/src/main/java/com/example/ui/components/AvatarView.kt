package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.MintAccent
import com.example.util.ImageEncodingUtil
import kotlin.math.abs

@Composable
fun AvatarView(
    name: String,
    avatarIndex: Long = 0L,
    avatarData: String? = null,
    isGroup: Boolean = false,
    isSelfChat: Boolean = false,
    isOnline: Boolean = false,
    size: Dp = 50.dp,
    modifier: Modifier = Modifier,
) {
    val imageBitmap = remember(avatarData) { ImageEncodingUtil.decodeBase64ToImageBitmap(avatarData) }
    val colorIdx = remember(name, avatarIndex) {
        if (avatarIndex > 0L) (avatarIndex.toInt() % AvatarPalette.size)
        else (abs(name.hashCode()) % AvatarPalette.size)
    }
    val baseColor = AvatarPalette[colorIdx]
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "AK"
        }
    }

    Box(modifier = modifier.size(size)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(baseColor, baseColor.copy(alpha = 0.78f))
                    )
                )
        ) {
            when {
                imageBitmap != null -> {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Foto profil $name",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                isSelfChat -> {
                    Icon(
                        imageVector = Icons.Rounded.Bookmark,
                        contentDescription = "Catatan Saya",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.48f)
                    )
                }
                isGroup -> {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = "Grup $name",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.52f)
                    )
                }
                else -> {
                    Text(
                        text = initials,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.36f).sp
                    )
                }
            }
        }

        if (isOnline && !isGroup && !isSelfChat) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(1.dp)
                    .size(size * 0.28f)
                    .clip(CircleShape)
                    .background(MintAccent)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}
