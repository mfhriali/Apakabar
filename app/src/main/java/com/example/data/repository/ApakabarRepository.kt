package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CallLog
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.StatusUpdate
import com.example.data.model.UserPrivate
import com.example.data.model.UserPublic
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class ApakabarRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        opType: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, opType, path)
        }
        throw error
    }

    suspend fun ensureUserProfiles(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        if (uid.isBlank()) return Result.failure(IllegalStateException("UID kosong"))
        return try {
            val cleanName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Pengguna Apakabar").take(60)
            val cleanEmail = (user.email?.takeIf { it.isNotBlank() } ?: "$uid@apakabar.local").take(200)
            val cleanHandle = cleanEmail.substringBefore("@").lowercase().take(60).ifBlank { "user" }

            val privateRef = db.collection("users").document(uid)
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to cleanEmail,
                    "displayName" to cleanName,
                    "darkModeEnabled" to false,
                    "readReceiptsEnabled" to true,
                    "notificationsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                privateRef.set(payload).await()
            }

            val publicRef = db.collection("users_public").document(uid)
            val publicSnap = publicRef.get().await()
            if (!publicSnap.exists()) {
                val avatarIdx = (abs(uid.hashCode()) % 8).toLong()
                val publicPayload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "about" to "Ada di Apakabar",
                    "avatarIndex" to avatarIdx,
                    "onlineStatus" to "online",
                    "discoverable" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                publicRef.set(publicPayload).await()
            } else {
                publicRef.update(
                    mapOf(
                        "onlineStatus" to "online",
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // Ensure personal "Catatan Saya" (Message Yourself) chat thread exists
            val selfChatId = "self_$uid"
            val selfChatRef = db.collection("chats").document(selfChatId)
            val selfChatSnap = selfChatRef.get().await()
            if (!selfChatSnap.exists()) {
                val selfChatPayload = mapOf(
                    "chatType" to "self",
                    "title" to "Catatan Saya (Anda)",
                    "groupAbout" to "Ruang catatan pribadi dan pesan tersimpan Anda.",
                    "createdBy" to uid,
                    "memberUids" to listOf(uid),
                    "memberNames" to mapOf(uid to cleanName),
                    "lastMessageText" to "Ketuk untuk menulis catatan atau simpan pesan penting.",
                    "lastMessageSenderId" to uid,
                    "lastMessageSenderName" to cleanName,
                    "lastMessageType" to "text",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to mapOf(uid to 0L),
                    "pinnedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                selfChatRef.set(selfChatPayload).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observePrivateProfile(uid: String): Flow<UserPrivate?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observePublicDirectory(uid: String): Flow<List<UserPublic>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "users_public"
        emitAll(
            db.collection(path)
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserPublic::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeChats(uid: String): Flow<List<ChatThread>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<ChatThread> { uid in it.pinnedBy }
                                .thenByDescending { (it.lastMessageAt ?: it.createdAt ?: Timestamp(0, 0)).seconds }
                                .thenByDescending { (it.lastMessageAt ?: it.createdAt ?: Timestamp(0, 0)).nanoseconds }
                        )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(chatId: String, uid: String): Flow<List<ChatMessage>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ChatMessage> { (it.createdAt ?: Timestamp(0, 0)).seconds }
                                .thenBy { (it.createdAt ?: Timestamp(0, 0)).nanoseconds }
                        )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeStatuses(uid: String): Flow<List<StatusUpdate>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "statuses"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).seconds }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeCalls(uid: String): Flow<List<CallLog>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "calls"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).seconds }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun updateOnlinePresence(uid: String, status: String): Result<Unit> {
        val path = "users_public/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val cleanStatus = if (status == "online") "online" else "offline"
            db.collection("users_public").document(uid).update(
                mapOf(
                    "onlineStatus" to cleanStatus,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        uid: String,
        displayName: String,
        about: String,
        avatarIndex: Long,
        avatarData: String?,
    ): Result<Unit> {
        val path = "users_public/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Nama tampilan tidak boleh kosong" }
            val cleanAbout = about.trim().take(140)
            val cleanIndex = avatarIndex.coerceIn(0L, 20L)

            val publicUpdate = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "about" to cleanAbout,
                "avatarIndex" to cleanIndex,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (avatarData != null && avatarData.length <= 120_000) {
                publicUpdate["avatarData"] = avatarData
            }

            db.runBatch { batch ->
                batch.update(db.collection("users_public").document(uid), publicUpdate)
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "displayName" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        uid: String,
        darkModeEnabled: Boolean,
        readReceiptsEnabled: Boolean,
        notificationsEnabled: Boolean,
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "darkModeEnabled" to darkModeEnabled,
                    "readReceiptsEnabled" to readReceiptsEnabled,
                    "notificationsEnabled" to notificationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun getOrCreateDirectChat(currentUser: UserPublic, otherUser: UserPublic): Result<String> {
        val uid = requireUserId()
        val chatId = if (otherUser.userId == uid) {
            "self_$uid"
        } else {
            val sorted = listOf(uid, otherUser.userId).sorted()
            "dm_${sorted[0]}_${sorted[1]}".take(128)
        }
        val path = "chats/$chatId"
        return try {
            val ref = db.collection("chats").document(chatId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val isSelf = otherUser.userId == uid
                val memberUids = if (isSelf) listOf(uid) else listOf(uid, otherUser.userId)
                val memberNames = if (isSelf) {
                    mapOf(uid to currentUser.displayName.take(60))
                } else {
                    mapOf(
                        uid to currentUser.displayName.take(60),
                        otherUser.userId to otherUser.displayName.take(60)
                    )
                }
                val unreadCounts = memberUids.associateWith { 0L }
                val payload = mapOf(
                    "chatType" to if (isSelf) "self" else "direct",
                    "title" to if (isSelf) "Catatan Saya (Anda)" else "",
                    "groupAbout" to "",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "memberNames" to memberNames,
                    "lastMessageText" to "",
                    "lastMessageSenderId" to "",
                    "lastMessageSenderName" to "",
                    "lastMessageType" to "text",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to unreadCounts,
                    "pinnedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        currentUser: UserPublic,
        title: String,
        groupAbout: String,
        selectedMembers: List<UserPublic>,
    ): Result<String> {
        val uid = requireUserId()
        val cleanTitle = title.trim().take(60)
        require(cleanTitle.isNotEmpty()) { "Nama grup wajib diisi" }
        val cleanAbout = groupAbout.trim().take(200)
        val chatDoc = db.collection("chats").document()
        val chatId = "grp_${chatDoc.id}".take(128)
        val path = "chats/$chatId"
        return try {
            val allUsers = (listOf(currentUser) + selectedMembers)
                .distinctBy { it.userId }
                .take(50)
            val memberUids = allUsers.map { it.userId }
            val memberNames = allUsers.associate { it.userId to it.displayName.take(60) }
            val unreadCounts = memberUids.associateWith { 0L }

            val payload = mapOf(
                "chatType" to "group",
                "title" to cleanTitle,
                "groupAbout" to cleanAbout,
                "createdBy" to uid,
                "memberUids" to memberUids,
                "memberNames" to memberNames,
                "lastMessageText" to "${currentUser.displayName.take(30)} membuat grup \"$cleanTitle\"",
                "lastMessageSenderId" to uid,
                "lastMessageSenderName" to currentUser.displayName.take(60),
                "lastMessageType" to "text",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unreadCounts,
                "pinnedBy" to emptyList<String>(),
                "mutedBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("chats").document(chatId).set(payload).await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chat: ChatThread,
        sender: UserPublic,
        rawText: String,
        messageType: String = "text",
        mediaData: String? = null,
        replyTo: ChatMessage? = null,
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanText = rawText.trim().take(2000)
        if (cleanText.isEmpty() && mediaData.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Pesan tidak boleh kosong"))
        }
        val safeType = if (messageType in listOf("text", "image", "voice", "location")) messageType else "text"
        val msgRef = db.collection("chats").document(chat.id).collection("messages").document()
        val chatRef = db.collection("chats").document(chat.id)
        val path = msgRef.path

        return try {
            val memberUids = chat.memberUids.ifEmpty { listOf(uid) }.take(50)
            val senderName = sender.displayName.take(60).ifBlank { "Saya" }
            val msgPayload = mutableMapOf<String, Any?>(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to senderName,
                "memberUids" to memberUids,
                "text" to cleanText,
                "messageType" to safeType,
                "mediaData" to mediaData?.take(120_000),
                "replyToMessageId" to replyTo?.id?.take(128),
                "replyToSenderName" to replyTo?.senderName?.take(60),
                "replyToText" to replyTo?.text?.take(200),
                "readBy" to listOf(uid),
                "reactions" to emptyMap<String, String>(),
                "deletedFlag" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>

            val previewText = when {
                safeType == "image" && cleanText.isBlank() -> "📷 Foto"
                safeType == "image" -> "📷 $cleanText"
                safeType == "voice" -> "🎤 Pesan suara (${mediaData ?: "0:05"})"
                safeType == "location" -> "📍 $cleanText"
                else -> cleanText
            }.take(500)

            val updatedUnread = chat.unreadCounts.toMutableMap()
            for (memberUid in memberUids) {
                updatedUnread[memberUid] = if (memberUid == uid) {
                    0L
                } else {
                    (updatedUnread[memberUid] ?: 0L) + 1L
                }
            }
            val updatedMemberNames = chat.memberNames.toMutableMap().apply {
                put(uid, senderName)
            }

            db.runBatch { batch ->
                batch.set(msgRef, msgPayload)
                batch.update(
                    chatRef,
                    mapOf(
                        "lastMessageText" to previewText,
                        "lastMessageSenderId" to uid,
                        "lastMessageSenderName" to senderName,
                        "lastMessageType" to safeType,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to updatedUnread,
                        "memberNames" to updatedMemberNames,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markChatAndMessagesRead(
        chat: ChatThread,
        uid: String,
        messages: List<ChatMessage>,
    ): Result<Unit> {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val chatRef = db.collection("chats").document(chat.id)
        return try {
            val unreadMessages = messages.filter { it.senderId != uid && uid !in it.readBy }
            val needsChatReset = chat.unreadCountFor(uid) > 0
            if (unreadMessages.isEmpty() && !needsChatReset) return Result.success(Unit)

            db.runBatch { batch ->
                if (needsChatReset) {
                    val newUnread = chat.unreadCounts.toMutableMap().apply { put(uid, 0L) }
                    batch.update(
                        chatRef,
                        mapOf(
                            "unreadCounts" to newUnread,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                unreadMessages.take(40).forEach { msg ->
                    val newReadBy = (msg.readBy + uid).distinct().take(50)
                    batch.update(
                        chatRef.collection("messages").document(msg.id),
                        mapOf(
                            "readBy" to newReadBy,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        chatId: String,
        message: ChatMessage,
        uid: String,
        emoji: String,
    ): Result<Unit> {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val msgRef = db.collection("chats").document(chatId).collection("messages").document(message.id)
        return try {
            val updated = message.reactions.toMutableMap()
            if (updated[uid] == emoji) {
                updated.remove(uid)
            } else {
                updated[uid] = emoji
            }
            msgRef.update(
                mapOf(
                    "reactions" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun softDeleteMessage(
        chat: ChatThread,
        message: ChatMessage,
        uid: String,
    ): Result<Unit> {
        val activeUid = requireUserId()
        check(activeUid == uid && message.senderId == uid)
        val chatRef = db.collection("chats").document(chat.id)
        val msgRef = chatRef.collection("messages").document(message.id)
        return try {
            db.runBatch { batch ->
                batch.update(
                    msgRef,
                    mapOf(
                        "deletedFlag" to true,
                        "text" to "Pesan ini telah dihapus",
                        "mediaData" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (chat.lastMessageText == message.text && chat.lastMessageSenderId == uid) {
                    batch.update(
                        chatRef,
                        mapOf(
                            "lastMessageText" to "🚫 Pesan ini telah dihapus",
                            "lastMessageType" to "text",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun togglePinChat(chat: ChatThread, uid: String): Result<Unit> {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val chatRef = db.collection("chats").document(chat.id)
        return try {
            val updated = if (uid in chat.pinnedBy) chat.pinnedBy - uid else (chat.pinnedBy + uid).distinct().take(50)
            chatRef.update(
                mapOf(
                    "pinnedBy" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleMuteChat(chat: ChatThread, uid: String): Result<Unit> {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val chatRef = db.collection("chats").document(chat.id)
        return try {
            val updated = if (uid in chat.mutedBy) chat.mutedBy - uid else (chat.mutedBy + uid).distinct().take(50)
            chatRef.update(
                mapOf(
                    "mutedBy" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupInfo(chat: ChatThread, title: String, groupAbout: String): Result<Unit> {
        requireUserId()
        val cleanTitle = title.trim().take(60)
        require(cleanTitle.isNotEmpty()) { "Nama grup tidak boleh kosong" }
        val chatRef = db.collection("chats").document(chat.id)
        return try {
            chatRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "groupAbout" to groupAbout.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun postStatus(
        author: UserPublic,
        caption: String,
        backgroundHex: String,
        mediaData: String? = null,
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanCaption = caption.trim().take(300).ifBlank { "Pembaruan Status" }
        val docRef = db.collection("statuses").document()
        return try {
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "authorName" to author.displayName.take(60).ifBlank { "Saya" },
                "authorAvatarIndex" to author.avatarIndex.coerceIn(0L, 20L),
                "caption" to cleanCaption,
                "backgroundHex" to backgroundHex.take(12),
                "mediaData" to mediaData?.take(120_000),
                "viewedBy" to listOf(uid),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(status: StatusUpdate, uid: String): Result<Unit> {
        val activeUid = requireUserId()
        check(activeUid == uid)
        if (uid in status.viewedBy) return Result.success(Unit)
        val docRef = db.collection("statuses").document(status.id)
        return try {
            val updated = (status.viewedBy + uid).distinct().take(200)
            docRef.update(
                mapOf(
                    "viewedBy" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String, uid: String): Result<Unit> {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val docRef = db.collection("statuses").document(statusId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun startCall(
        caller: UserPublic,
        callee: UserPublic,
        callType: String,
    ): Result<String> {
        val uid = requireUserId()
        val safeType = if (callType == "video") "video" else "voice"
        val docRef = db.collection("calls").document()
        return try {
            val participants = if (callee.userId == uid) listOf(uid) else listOf(uid, callee.userId)
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to caller.displayName.take(60).ifBlank { "Saya" },
                "calleeId" to callee.userId,
                "calleeName" to callee.displayName.take(60).ifBlank { "Kontak" },
                "participantUids" to participants,
                "callType" to safeType,
                "callState" to "connected",
                "durationSeconds" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun endCall(callId: String, durationSeconds: Long): Result<Unit> {
        requireUserId()
        val docRef = db.collection("calls").document(callId)
        return try {
            docRef.update(
                mapOf(
                    "callState" to "ended",
                    "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }
}
