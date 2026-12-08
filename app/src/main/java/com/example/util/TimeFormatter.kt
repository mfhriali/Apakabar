package com.example.util

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeFormatter {
    private val indonesiaLocale = Locale("id", "ID")

    fun formatChatListTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { time = date }

        return when {
            isSameDay(now, target) -> SimpleDateFormat("HH.mm", indonesiaLocale).format(date)
            isYesterday(now, target) -> "Kemarin"
            else -> SimpleDateFormat("dd/MM/yy", indonesiaLocale).format(date)
        }
    }

    fun formatMessageTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: Date()
        return SimpleDateFormat("HH.mm", indonesiaLocale).format(date)
    }

    fun formatDateDivider(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Hari Ini"
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { time = date }
        return when {
            isSameDay(now, target) -> "Hari Ini"
            isYesterday(now, target) -> "Kemarin"
            else -> SimpleDateFormat("d MMMM yyyy", indonesiaLocale).format(date)
        }
    }

    fun formatLastSeen(timestamp: Timestamp?, onlineStatus: String): String {
        if (onlineStatus == "online") return "online"
        val date = timestamp?.toDate() ?: return "terakhir dilihat baru saja"
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { time = date }
        val timeStr = SimpleDateFormat("HH.mm", indonesiaLocale).format(date)
        return when {
            isSameDay(now, target) -> "terakhir dilihat hari ini pukul $timeStr"
            isYesterday(now, target) -> "terakhir dilihat kemarin pukul $timeStr"
            else -> "terakhir dilihat ${SimpleDateFormat("d MMM", indonesiaLocale).format(date)} pukul $timeStr"
        }
    }

    fun formatCallDuration(seconds: Long): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    private fun isSameDay(c1: Calendar, c2: Calendar): Boolean {
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    private fun isYesterday(now: Calendar, target: Calendar): Boolean {
        val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        return isSameDay(yesterday, target)
    }
}
