package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.media.ChatgramMediaHelper
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Date

class ChatgramRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val ADMIN_EMAIL = "divaratha702@gmail.com"

        fun sha256(raw: String): String {
            if (raw.isEmpty()) return ""
            val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun ensureUserProvisioned(): Result<UserAccount> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val isAdmin = isCurrentUserAdmin()
        val userDocRef = db.collection("users").document(uid)
        val requestDocRef = db.collection("access_requests").document(uid)

        return try {
            val snapshot = userDocRef.get().await()
            val rawName = user.displayName?.take(45)?.trim().orEmpty()
                .ifBlank { user.email?.substringBefore("@")?.take(30).orEmpty() }
                .ifBlank { "Chato User" }

            if (snapshot.exists()) {
                val existing = snapshot.toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserAccount(userId = uid)

                val needsAdminUpgrade = isAdmin && (
                    snapshot.getString("role") != "admin" ||
                    snapshot.getString("approvalStatus") != "approved"
                )
                // Backfill any newly introduced account fields or upgrade owner admin account
                if (snapshot.getString("approvalStatus") == null || snapshot.getString("role") == null || needsAdminUpgrade) {
                    userDocRef.set(
                        mapOf(
                            "userId" to uid,
                            "email" to (user.email ?: existing.email).take(150),
                            "displayName" to existing.displayName.ifBlank { rawName },
                            "handle" to existing.handle.ifBlank { "user_${uid.lowercase().take(8)}" },
                            "role" to if (isAdmin) "admin" else existing.role.ifBlank { "member" },
                            "approvalStatus" to if (isAdmin) "approved" else existing.approvalStatus.ifBlank { "pending" },
                            "notificationsEnabled" to existing.notificationsEnabled,
                            "darkThemeEnabled" to existing.darkThemeEnabled,
                            "themeColorIndex" to existing.themeColorIndex.coerceIn(0L, 9L),
                            "appLockEnabled" to existing.appLockEnabled,
                            "appLockPinHash" to existing.appLockPinHash,
                            "lockOnBackground" to existing.lockOnBackground,
                            "biometricEnabled" to existing.biometricEnabled,
                            "accountPrivacy" to existing.accountPrivacy.ifBlank { "public" },
                            "createdAt" to (existing.createdAt ?: FieldValue.serverTimestamp()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                val handle = existing.handle.ifBlank { "user_${uid.lowercase().take(8)}" }
                val cleanDisplayName = existing.displayName.ifBlank { rawName }
                val cleanPrivacy = existing.accountPrivacy.ifBlank { "public" }
                val handleRef = db.collection("handles").document(handle)
                val handleSnap = handleRef.get().await()
                val existingPublic = if (handleSnap.exists()) {
                    handleSnap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
                if (!handleSnap.exists()) {
                    handleRef.set(
                        buildPublicProfilePayload(
                            userId = uid,
                            handle = handle,
                            displayName = cleanDisplayName,
                            bio = "Hey there! I'm on Chato.",
                            statusText = "Available",
                            avatarEmoji = if (isAdmin) "👑" else "💬",
                            accentIndex = 0L,
                            presenceStatus = "online",
                            accountPrivacy = cleanPrivacy
                        )
                    ).await()
                } else {
                    handleRef.update(
                        mapOf(
                            "presenceStatus" to "online",
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                val profileDocRef = db.collection("profiles").document(uid)
                val profileDocSnap = profileDocRef.get().await()
                if (!profileDocSnap.exists()) {
                    profileDocRef.set(
                        buildPublicProfilePayload(
                            userId = uid,
                            handle = handle,
                            displayName = existingPublic?.displayName?.ifBlank { null } ?: cleanDisplayName,
                            bio = existingPublic?.bio?.ifBlank { null } ?: "Hey there! I'm on Chato.",
                            statusText = existingPublic?.statusText?.ifBlank { null } ?: "Available",
                            avatarEmoji = existingPublic?.avatarEmoji?.ifBlank { null } ?: if (isAdmin) "👑" else "💬",
                            avatarImageBase64 = existingPublic?.avatarImageBase64.orEmpty(),
                            accentIndex = existingPublic?.accentIndex ?: 0L,
                            presenceStatus = "online",
                            accountPrivacy = cleanPrivacy
                        )
                    ).await()
                } else {
                    profileDocRef.update(
                        mapOf(
                            "handle" to handle,
                            "displayName" to cleanDisplayName,
                            "presenceStatus" to "online",
                            "accountPrivacy" to cleanPrivacy,
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                val reqSnap = requestDocRef.get().await()
                if (!reqSnap.exists()) {
                    requestDocRef.set(
                        mapOf(
                            "userId" to uid,
                            "email" to (user.email ?: existing.email).take(150),
                            "displayName" to existing.displayName.ifBlank { rawName },
                            "handle" to handle,
                            "passcodeHash" to "",
                            "note" to if (isAdmin) "Bootstrapped Owner Admin" else "New member access request",
                            "status" to if (isAdmin) "approved" else "pending",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else if (isAdmin && reqSnap.getString("status") != "approved") {
                    requestDocRef.update(
                        mapOf(
                            "status" to "approved",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                val refreshed = userDocRef.get().await().toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: existing
                Result.success(refreshed)
            } else {
                val baseHandle = sanitizeHandle(user.email?.substringBefore("@") ?: rawName)
                val suffix = uid.lowercase().replace(Regex("[^a-z0-9]"), "").take(4).ifBlank { "101" }
                val candidate = (baseHandle.take(18) + "_" + suffix).take(24)
                val chosenHandle = if (isHandleAvailable(candidate)) candidate else "user_${uid.lowercase().take(8)}"

                val accountPayload = mapOf(
                    "userId" to uid,
                    "email" to (user.email ?: "").take(150),
                    "displayName" to rawName,
                    "handle" to chosenHandle,
                    "role" to if (isAdmin) "admin" else "member",
                    "approvalStatus" to if (isAdmin) "approved" else "pending",
                    "notificationsEnabled" to true,
                    "darkThemeEnabled" to true,
                    "themeColorIndex" to 0L,
                    "appLockEnabled" to false,
                    "appLockPinHash" to "",
                    "lockOnBackground" to true,
                    "biometricEnabled" to false,
                    "accountPrivacy" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDocRef.set(accountPayload).await()

                val requestPayload = mapOf(
                    "userId" to uid,
                    "email" to (user.email ?: "").take(150),
                    "displayName" to rawName,
                    "handle" to chosenHandle,
                    "passcodeHash" to "",
                    "note" to if (isAdmin) "Bootstrapped Owner Admin" else "Awaiting Admin approval",
                    "status" to if (isAdmin) "approved" else "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                requestDocRef.set(requestPayload).await()

                val profilePayload = buildPublicProfilePayload(
                    userId = uid,
                    handle = chosenHandle,
                    displayName = rawName,
                    bio = "Hey there! I'm on Chato.",
                    statusText = "Active on Chato",
                    avatarEmoji = if (isAdmin) "👑" else "💬",
                    accentIndex = (uid.hashCode().let { if (it < 0) -it else it } % 8).toLong(),
                    presenceStatus = "online",
                    accountPrivacy = "public"
                )
                db.collection("handles").document(chosenHandle).set(profilePayload).await()
                db.collection("profiles").document(uid).set(profilePayload).await()

                if (isAdmin) {
                    ensureSavedNotesChat(uid, rawName, chosenHandle)
                }

                val created = userDocRef.get().await().toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserAccount(
                    userId = uid,
                    email = user.email ?: "",
                    displayName = rawName,
                    handle = chosenHandle,
                    role = if (isAdmin) "admin" else "member",
                    approvalStatus = if (isAdmin) "approved" else "pending"
                )
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitAccessProfile(
        currentHandle: String,
        displayName: String,
        rawHandle: String,
        passcode: String,
        note: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = displayName.trim().take(50)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        }
        val newHandle = rawHandle.trim().removePrefix("@").lowercase()
        if (!newHandle.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            return Result.failure(IllegalArgumentException("Username ID must be 3–24 lowercase letters, numbers, or underscores."))
        }
        val trimmedPasscode = passcode.trim()
        if (trimmedPasscode.length < 4) {
            return Result.failure(IllegalArgumentException("Passcode must be at least 4 characters."))
        }
        val passHash = sha256(trimmedPasscode)
        val cleanNote = note.trim().take(200)

        return try {
            if (newHandle != currentHandle) {
                val targetSnap = db.collection("handles").document(newHandle).get().await()
                if (targetSnap.exists() && targetSnap.getString("userId") != uid) {
                    return Result.failure(IllegalStateException("@$newHandle is already taken."))
                }
                db.collection("handles").document(newHandle).set(
                    buildPublicProfilePayload(
                        userId = uid,
                        handle = newHandle,
                        displayName = cleanName,
                        bio = "Hey there! I'm on Chato.",
                        statusText = "Active on Chato",
                        avatarEmoji = "💬",
                        accentIndex = 0L,
                        presenceStatus = "online"
                    )
                ).await()
                if (currentHandle.isNotBlank()) {
                    val oldSnap = db.collection("handles").document(currentHandle).get().await()
                    if (oldSnap.exists() && oldSnap.getString("userId") == uid) {
                        db.collection("handles").document(currentHandle).delete().await()
                    }
                }
            } else {
                db.collection("handles").document(newHandle).update(
                    mapOf(
                        "displayName" to cleanName,
                        "presenceStatus" to "online",
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to newHandle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val profileDocRef = db.collection("profiles").document(uid)
            if (profileDocRef.get().await().exists()) {
                profileDocRef.update(
                    mapOf(
                        "handle" to newHandle,
                        "displayName" to cleanName,
                        "presenceStatus" to "online",
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                profileDocRef.set(
                    buildPublicProfilePayload(
                        userId = uid,
                        handle = newHandle,
                        displayName = cleanName,
                        bio = "Hey there! I'm on Chato.",
                        statusText = "Active on Chato",
                        avatarEmoji = "💬",
                        accentIndex = 0L,
                        presenceStatus = "online"
                    )
                ).await()
            }

            val reqRef = db.collection("access_requests").document(uid)
            if (reqRef.get().await().exists()) {
                reqRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "handle" to newHandle,
                        "passcodeHash" to passHash,
                        "note" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                reqRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to (auth.currentUser?.email ?: "").take(150),
                        "displayName" to cleanName,
                        "handle" to newHandle,
                        "passcodeHash" to passHash,
                        "note" to cleanNote,
                        "status" to if (isCurrentUserAdmin()) "approved" else "pending",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "access_requests/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePresence(handle: String, online: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        if (uid.isBlank()) return
        val presencePayload = mapOf(
            "presenceStatus" to if (online) "online" else "offline",
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (handle.isNotBlank()) {
            val docRef = db.collection("handles").document(handle)
            try {
                val snap = docRef.get().await()
                if (snap.exists() && snap.getString("userId") == uid) {
                    docRef.update(presencePayload).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            }
        }
        val profileRef = db.collection("profiles").document(uid)
        try {
            val snap = profileRef.get().await()
            if (snap.exists() && snap.getString("userId") == uid) {
                profileRef.update(presencePayload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort mirror presence update
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        val uid = requireUserId()
        if (uid != userId) throw IllegalStateException("Mismatched user ID")
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserAccount::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllAccessRequests(): Flow<List<AccessRequest>> = flow {
        val uid = requireUserId()
        val path = "access_requests"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AccessRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun reviewAccessRequest(targetUserId: String, approve: Boolean): Result<Unit> {
        requireUserId()
        val status = if (approve) "approved" else "rejected"
        val reqRef = db.collection("access_requests").document(targetUserId)
        val userRef = db.collection("users").document(targetUserId)
        return try {
            reqRef.update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "approvalStatus" to status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccessRequest(targetUserId: String): Result<Unit> {
        requireUserId()
        if (!isCurrentUserAdmin()) {
            return Result.failure(IllegalStateException("Admin permission required"))
        }
        val reqRef = db.collection("access_requests").document(targetUserId)
        return try {
            reqRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, reqRef.path)
            Result.failure(e)
        }
    }

    fun observePublicProfile(handle: String): Flow<PublicProfile?> = flow {
        val uid = requireUserId()
        val clean = sanitizeHandle(handle)
        if (clean.length < 3) {
            emit(null)
            return@flow
        }
        val path = "handles/$clean"
        emitAll(
            db.collection("handles").document(clean)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PublicProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfileById(userId: String): Flow<PublicProfile?> = flow {
        val uid = requireUserId()
        val cleanId = userId.trim()
        if (cleanId.isBlank() || !cleanId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
            emit(null)
            return@flow
        }
        val path = "profiles/$cleanId"
        emitAll(
            db.collection("profiles").document(cleanId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PublicProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    fun observePeerProfile(userId: String, fallbackHandle: String = ""): Flow<PublicProfile?> {
        val cleanHandle = sanitizeHandleOrEmpty(fallbackHandle)
        val byUidFlow = if (userId.isNotBlank()) observeUserProfileById(userId) else flowOf(null)
        val byHandleFlow = if (cleanHandle.length >= 3) {
            observePublicProfile(cleanHandle).catch { emit(null) }
        } else {
            flowOf(null)
        }
        return combine(byUidFlow, byHandleFlow) { byUid, byHandle ->
            pickLatestPublicProfile(byUid, byHandle)
        }
    }

    suspend fun lookupPeerProfile(userId: String, fallbackHandle: String = ""): Result<PublicProfile?> {
        return try {
            requireUserId()
            var byUid: PublicProfile? = null
            if (userId.isNotBlank() && userId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                val snap = db.collection("profiles").document(userId).get().await()
                if (snap.exists()) {
                    byUid = snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            var byHandle: PublicProfile? = null
            val cleanHandle = sanitizeHandleOrEmpty(fallbackHandle)
            if (cleanHandle.length >= 3) {
                val snap = db.collection("handles").document(cleanHandle).get().await()
                if (snap.exists()) {
                    byHandle = snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            Result.success(pickLatestPublicProfile(byUid, byHandle))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun pickLatestPublicProfile(primary: PublicProfile?, secondary: PublicProfile?): PublicProfile? {
        if (primary == null) return secondary
        if (secondary == null) return primary
        val primaryMs = primary.updatedAt?.toDate()?.time ?: 0L
        val secondaryMs = secondary.updatedAt?.toDate()?.time ?: 0L
        return if (secondaryMs > primaryMs) secondary else primary
    }

    private fun sanitizeHandleOrEmpty(rawHandle: String): String {
        val clean = rawHandle.trim().removePrefix("@").lowercase()
        return if (clean.matches(Regex("^[a-z0-9_]{3,24}$"))) clean else ""
    }

    suspend fun lookupHandle(rawHandle: String): Result<PublicProfile?> {
        val clean = rawHandle.trim().removePrefix("@").lowercase()
        if (!clean.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            return Result.failure(IllegalArgumentException("IDs must be 3–24 lowercase letters, numbers, or underscores."))
        }
        val path = "handles/$clean"
        return try {
            requireUserId()
            val snap = db.collection("handles").document(clean).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun updateAppLockSettings(
        enabled: Boolean,
        newPinPlaintext: String?,
        lockOnBackground: Boolean,
        biometricEnabled: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val userRef = db.collection("users").document(uid)
        return try {
            val payload = mutableMapOf<String, Any>(
                "appLockEnabled" to enabled,
                "lockOnBackground" to lockOnBackground,
                "biometricEnabled" to biometricEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!newPinPlaintext.isNullOrBlank()) {
                val trimmed = newPinPlaintext.trim()
                if (trimmed.length < 4 || trimmed.length > 8) {
                    return Result.failure(IllegalArgumentException("PIN must be 4–8 characters."))
                }
                payload["appLockPinHash"] = sha256(trimmed)
            }
            userRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateDarkTheme(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val userRef = db.collection("users").document(uid)
        return try {
            userRef.update(
                mapOf(
                    "darkThemeEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateThemeAppearance(darkTheme: Boolean, themeColorIndex: Long): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val userRef = db.collection("users").document(uid)
        return try {
            userRef.update(
                mapOf(
                    "darkThemeEnabled" to darkTheme,
                    "themeColorIndex" to themeColorIndex.coerceIn(0L, 9L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    fun observeAllChatPreferences(userId: String): Flow<Map<String, ChatPreference>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/chat_prefs"
        emitAll(
            db.collection("users").document(userId).collection("chat_prefs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatPreference::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .associateBy { it.chatId.ifBlank { it.id } }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChatPreference(userId: String, chatId: String): Flow<ChatPreference?> = flow {
        val uid = requireUserId()
        val path = "users/$userId/chat_prefs/$chatId"
        emitAll(
            db.collection("users").document(userId).collection("chat_prefs").document(chatId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(ChatPreference::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateChatPreference(
        chatId: String,
        wallpaperId: String? = null,
        customWallpaperBase64: String? = null,
        wallpaperDimAlpha: Long? = null,
        pinned: Boolean? = null,
        muted: Boolean? = null,
        locked: Boolean? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val prefRef = db.collection("users").document(uid).collection("chat_prefs").document(chatId)
        return try {
            val snap = prefRef.get().await()
            val current = if (snap.exists()) {
                snap.toObject(ChatPreference::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            prefRef.set(
                mapOf(
                    "chatId" to chatId,
                    "wallpaperId" to (wallpaperId ?: current?.wallpaperId ?: "obsidian").take(40),
                    "customWallpaperBase64" to (customWallpaperBase64 ?: current?.customWallpaperBase64 ?: "").take(450_000),
                    "wallpaperDimAlpha" to (wallpaperDimAlpha ?: current?.wallpaperDimAlpha ?: 35L).coerceIn(0L, 85L),
                    "pinned" to (pinned ?: current?.pinned ?: false),
                    "muted" to (muted ?: current?.muted ?: false),
                    "locked" to (locked ?: current?.locked ?: false),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, prefRef.path)
            Result.failure(e)
        }
    }

    suspend fun setChatWallpaper(
        chatId: String,
        wallpaperId: String,
        wallpaperDimAlpha: Long = 0L
    ): Result<Unit> =
        updateChatPreference(
            chatId = chatId,
            wallpaperId = wallpaperId,
            customWallpaperBase64 = "",
            wallpaperDimAlpha = wallpaperDimAlpha
        )

    suspend fun setCustomChatWallpaper(
        chatId: String,
        wallpaperId: String,
        customWallpaperBase64: String,
        wallpaperDimAlpha: Long
    ): Result<Unit> =
        updateChatPreference(
            chatId = chatId,
            wallpaperId = wallpaperId,
            customWallpaperBase64 = customWallpaperBase64,
            wallpaperDimAlpha = wallpaperDimAlpha
        )

    suspend fun setAccountPrivacy(currentHandle: String, isPrivate: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val privacy = if (isPrivate) "private" else "public"
        val userRef = db.collection("users").document(uid)
        return try {
            userRef.update(
                mapOf(
                    "accountPrivacy" to privacy,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (currentHandle.isNotBlank()) {
                val handleRef = db.collection("handles").document(currentHandle)
                val snap = handleRef.get().await()
                if (snap.exists() && snap.getString("userId") == uid) {
                    handleRef.update(
                        mapOf(
                            "accountPrivacy" to privacy,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val profileRef = db.collection("profiles").document(uid)
            val profileSnap = profileRef.get().await()
            if (profileSnap.exists() && profileSnap.getString("userId") == uid) {
                profileRef.update(
                    mapOf(
                        "accountPrivacy" to privacy,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun setUserBlocked(targetUserId: String, blocked: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (targetUserId.isBlank() || targetUserId == uid) {
            return Result.failure(IllegalArgumentException("Invalid target user"))
        }
        val userRef = db.collection("users").document(uid)
        return try {
            val snap = userRef.get().await()
            val currentList = snap.toObject(UserAccount::class.java)?.blockedUserIds.orEmpty()
            val nextList = if (blocked) {
                (currentList + targetUserId).distinct().take(100)
            } else {
                currentList.filterNot { it == targetUserId }
            }
            userRef.update(
                mapOf(
                    "blockedUserIds" to nextList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        currentHandle: String,
        newHandleRaw: String,
        displayName: String,
        bio: String,
        statusText: String,
        avatarEmoji: String,
        avatarImageBase64: String,
        accentIndex: Long,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = displayName.trim().take(50)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        }
        val newHandle = newHandleRaw.trim().removePrefix("@").lowercase()
        if (!newHandle.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            return Result.failure(IllegalArgumentException("Handle must be 3–24 lowercase letters, numbers, or underscores."))
        }
        val cleanBio = bio.trim().take(160)
        val cleanStatus = statusText.trim().take(80)
        val cleanEmoji = avatarEmoji.trim().ifBlank { "💬" }.take(12)
        val cleanPhoto = avatarImageBase64.take(180_000)
        val clampedAccent = accentIndex.coerceIn(0L, 7L)

        return try {
            val currentPrivacy = db.collection("users").document(uid).get().await()
                .getString("accountPrivacy")
                ?.takeIf { it == "private" || it == "public" }
                ?: "public"
            if (newHandle != currentHandle) {
                val targetSnap = db.collection("handles").document(newHandle).get().await()
                if (targetSnap.exists() && targetSnap.getString("userId") != uid) {
                    return Result.failure(IllegalStateException("@$newHandle is already taken."))
                }
                db.collection("handles").document(newHandle).set(
                    buildPublicProfilePayload(
                        userId = uid,
                        handle = newHandle,
                        displayName = cleanName,
                        bio = cleanBio,
                        statusText = cleanStatus,
                        avatarEmoji = cleanEmoji,
                        avatarImageBase64 = cleanPhoto,
                        accentIndex = clampedAccent,
                        presenceStatus = "online",
                        accountPrivacy = currentPrivacy
                    )
                ).await()

                db.collection("users").document(uid).update(
                    mapOf(
                        "displayName" to cleanName,
                        "handle" to newHandle,
                        "notificationsEnabled" to notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                if (currentHandle.isNotBlank() && currentHandle != newHandle) {
                    val oldSnap = db.collection("handles").document(currentHandle).get().await()
                    if (oldSnap.exists() && oldSnap.getString("userId") == uid) {
                        db.collection("handles").document(currentHandle).delete().await()
                    }
                }
            } else {
                db.collection("users").document(uid).update(
                    mapOf(
                        "displayName" to cleanName,
                        "notificationsEnabled" to notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                val handleRef = db.collection("handles").document(currentHandle)
                if (handleRef.get().await().exists()) {
                    handleRef.update(
                        mapOf(
                            "displayName" to cleanName,
                            "bio" to cleanBio,
                            "statusText" to cleanStatus,
                            "avatarEmoji" to cleanEmoji,
                            "avatarImageBase64" to cleanPhoto,
                            "accentIndex" to clampedAccent,
                            "presenceStatus" to "online",
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    handleRef.set(
                        buildPublicProfilePayload(
                            userId = uid,
                            handle = currentHandle,
                            displayName = cleanName,
                            bio = cleanBio,
                            statusText = cleanStatus,
                            avatarEmoji = cleanEmoji,
                            avatarImageBase64 = cleanPhoto,
                            accentIndex = clampedAccent,
                            presenceStatus = "online",
                            accountPrivacy = currentPrivacy
                        )
                    ).await()
                }
            }

            val profileDocRef = db.collection("profiles").document(uid)
            if (profileDocRef.get().await().exists()) {
                profileDocRef.update(
                    mapOf(
                        "handle" to newHandle,
                        "displayName" to cleanName,
                        "bio" to cleanBio,
                        "statusText" to cleanStatus,
                        "avatarEmoji" to cleanEmoji,
                        "avatarImageBase64" to cleanPhoto,
                        "accentIndex" to clampedAccent,
                        "accountPrivacy" to currentPrivacy,
                        "presenceStatus" to "online",
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                profileDocRef.set(
                    buildPublicProfilePayload(
                        userId = uid,
                        handle = newHandle,
                        displayName = cleanName,
                        bio = cleanBio,
                        statusText = cleanStatus,
                        avatarEmoji = cleanEmoji,
                        avatarImageBase64 = cleanPhoto,
                        accentIndex = clampedAccent,
                        presenceStatus = "online",
                        accountPrivacy = currentPrivacy
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observeChats(userId: String): Flow<List<ChatRoom>> = flow {
        val uid = requireUserId()
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snapshot ->
                    val fromCache = snapshot.metadata.isFromCache
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(
                                isPendingSync = doc.metadata.hasPendingWrites(),
                                isFromCache = fromCache
                            )
                    }.sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChatRoom(chatId: String): Flow<ChatRoom?> = flow {
        val uid = requireUserId()
        val path = "chats/$chatId"
        emitAll(
            db.collection("chats").document(chatId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun startDirectChatByHandle(
        currentUser: UserAccount,
        rawHandle: String
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val profileResult = lookupHandle(rawHandle)
        val target = profileResult.getOrElse { return Result.failure(it) }
            ?: return Result.failure(IllegalStateException("No Chato ID found for @$rawHandle"))

        if (target.userId == uid) {
            return createSelfNotesChat(currentUser)
        }

        val sortedIds = listOf(uid, target.userId).sorted()
        val chatId = "dm_${sortedIds[0]}_${sortedIds[1]}"
        val chatRef = db.collection("chats").document(chatId)

        return try {
            val existing = chatRef.get().await()
            if (!existing.exists()) {
                val myName = currentUser.displayName.ifBlank { "You" }.take(50)
                val targetName = target.displayName.ifBlank { target.handle }.take(50)
                val isPrivateTarget = target.accountPrivacy == "private"
                chatRef.set(
                    mapOf(
                        "title" to targetName,
                        "roomType" to "direct",
                        "createdBy" to uid,
                        "participantIds" to sortedIds,
                        "participantNames" to mapOf(
                            uid to myName,
                            target.userId to targetName
                        ),
                        "participantHandles" to mapOf(
                            uid to currentUser.handle,
                            target.userId to target.handle
                        ),
                        "joinableByCode" to false,
                        "inviteCode" to "",
                        "subtitle" to "@${target.handle}",
                        "lastMessageText" to if (isPrivateTarget) {
                            "Message request from @${currentUser.handle.ifBlank { "member" }}"
                        } else {
                            "Started a direct chat"
                        },
                        "lastMessageSenderName" to myName,
                        "lastMessageSenderId" to uid,
                        "unreadCounts" to if (isPrivateTarget) {
                            mapOf(uid to 0L, target.userId to 1L)
                        } else {
                            emptyMap<String, Long>()
                        },
                        "requestStatus" to if (isPrivateTarget) "pending" else "accepted",
                        "requestSenderId" to uid,
                        "requestRecipientId" to target.userId,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun respondToChatRequest(room: ChatRoom, accept: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.requestRecipientId != uid) {
            return Result.failure(IllegalStateException("Only the recipient can respond to this request"))
        }
        return if (accept) {
            val chatRef = db.collection("chats").document(room.id)
            try {
                val myName = room.participantNames[uid]?.ifBlank { "Chato" } ?: "Chato"
                chatRef.update(
                    mapOf(
                        "requestStatus" to "accepted",
                        "lastMessageText" to "Message request accepted",
                        "lastMessageSenderName" to myName,
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to mapOf(uid to 0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, chatRef.path)
                Result.failure(e)
            }
        } else {
            deleteSingleChat(room)
        }
    }

    suspend fun createSelfNotesChat(currentUser: UserAccount): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val myName = currentUser.displayName.ifBlank { "You" }.take(50)
        return ensureSavedNotesChat(uid, myName, currentUser.handle)
    }

    private suspend fun ensureSavedNotesChat(uid: String, myName: String, myHandle: String): Result<String> {
        val chatId = "notes_$uid"
        val chatRef = db.collection("chats").document(chatId)
        return try {
            if (!chatRef.get().await().exists()) {
                chatRef.set(
                    mapOf(
                        "title" to "Saved Notes",
                        "roomType" to "direct",
                        "createdBy" to uid,
                        "participantIds" to listOf(uid),
                        "participantNames" to mapOf(uid to myName),
                        "participantHandles" to mapOf(uid to myHandle),
                        "joinableByCode" to false,
                        "inviteCode" to "",
                        "subtitle" to "Personal cloud scratchpad",
                        "lastMessageText" to "Save links, reminders, and drafts here.",
                        "lastMessageSenderName" to "Chato",
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        currentUser: UserAccount,
        title: String,
        subtitle: String,
        joinableByCode: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanTitle = title.trim().take(60)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Group name cannot be empty."))
        }
        val cleanSubtitle = subtitle.trim().take(80)
        val roomCode = generateRoomCode()
        val chatRef = db.collection("chats").document(roomCode)
        val myName = currentUser.displayName.ifBlank { "Creator" }.take(50)

        return try {
            chatRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "roomType" to "group",
                    "createdBy" to uid,
                    "participantIds" to listOf(uid),
                    "participantNames" to mapOf(uid to myName),
                    "participantHandles" to mapOf(uid to currentUser.handle),
                    "joinableByCode" to joinableByCode,
                    "inviteCode" to if (joinableByCode) roomCode else "",
                    "subtitle" to cleanSubtitle,
                    "lastMessageText" to "$myName created $cleanTitle",
                    "lastMessageSenderName" to myName,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinGroupByCode(
        currentUser: UserAccount,
        rawCode: String
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanCode = rawCode.trim()
        if (!cleanCode.matches(Regex("^[a-zA-Z0-9_\\-]{3,128}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid group room code."))
        }
        val chatRef = db.collection("chats").document(cleanCode)
        return try {
            val snap = chatRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("No group room found for code '$cleanCode'."))
            }
            val room = snap.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Could not load room."))
            if (uid in room.participantIds) {
                return Result.success(cleanCode)
            }
            if (room.roomType != "group" || !room.joinableByCode) {
                return Result.failure(IllegalStateException("This room is private and cannot be joined by code."))
            }
            val updatedParticipants = (room.participantIds + uid).distinct().take(50)
            val updatedNames = room.participantNames.toMutableMap().apply {
                put(uid, currentUser.displayName.ifBlank { "Member" }.take(50))
            }
            val updatedHandles = room.participantHandles.toMutableMap().apply {
                put(uid, currentUser.handle)
            }
            chatRef.update(
                mapOf(
                    "participantIds" to updatedParticipants,
                    "participantNames" to updatedNames,
                    "participantHandles" to updatedHandles,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(cleanCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearChatMessages(room: ChatRoom): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val chatPath = "chats/${room.id}"
        return try {
            val msgSnapshots = db.collection("chats").document(room.id).collection("messages")
                .whereArrayContains("participantIds", uid)
                .get()
                .await()
            msgSnapshots.documents.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            db.collection("chats").document(room.id).update(
                mapOf(
                    "lastMessageText" to "Messages cleared",
                    "lastMessageSenderName" to "",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, chatPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSingleChat(room: ChatRoom): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val chatRef = db.collection("chats").document(room.id)
        return try {
            if (room.roomType == "group" && room.createdBy != uid && room.participantIds.size > 1) {
                val updatedIds = room.participantIds.filterNot { it == uid }
                val updatedNames = room.participantNames.filterKeys { it != uid }
                val updatedHandles = room.participantHandles.filterKeys { it != uid }
                chatRef.update(
                    mapOf(
                        "participantIds" to updatedIds,
                        "participantNames" to updatedNames,
                        "participantHandles" to updatedHandles,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val msgSnapshots = chatRef.collection("messages")
                    .whereArrayContains("participantIds", uid)
                    .get()
                    .await()
                msgSnapshots.documents.chunked(200).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit().await()
                }
                chatRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllChats(rooms: List<ChatRoom>): Result<Unit> {
        for (room in rooms) {
            val res = deleteSingleChat(room)
            if (res.isFailure) return res
        }
        return Result.success(Unit)
    }

    fun observeMessages(chatId: String, currentUserId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantIds", currentUserId)
                .snapshots()
                .map { snapshot ->
                    val nowMs = System.currentTimeMillis()
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(isPendingSync = doc.metadata.hasPendingWrites())
                    }.filter { msg ->
                        val notExpired = msg.expiresAt == null || msg.expiresAt.toDate().time > nowMs
                        val notHidden = currentUserId !in msg.hiddenBy
                        val visibleSchedule = msg.scheduledAt == null ||
                            msg.senderId == currentUserId ||
                            msg.scheduledAt.toDate().time <= nowMs
                        notExpired && notHidden && visibleSchedule
                    }.sortedBy { it.scheduledAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addGroupMemberByHandle(room: ChatRoom, rawHandle: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.roomType != "group" || room.createdBy != uid) {
            return Result.failure(IllegalStateException("Only the group creator can add members."))
        }
        val target = lookupHandle(rawHandle).getOrElse { return Result.failure(it) }
            ?: return Result.failure(IllegalStateException("No Chato ID found for @$rawHandle"))
        if (target.userId in room.participantIds) {
            return Result.failure(IllegalStateException("@${target.handle} is already in this group."))
        }
        val chatRef = db.collection("chats").document(room.id)
        return try {
            val nextIds = (room.participantIds + target.userId).distinct().take(50)
            val nextNames = room.participantNames.toMutableMap().apply {
                put(target.userId, target.displayName.ifBlank { target.handle }.take(50))
            }
            val nextHandles = room.participantHandles.toMutableMap().apply {
                put(target.userId, target.handle)
            }
            chatRef.update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames" to nextNames,
                    "participantHandles" to nextHandles,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun removeGroupMember(room: ChatRoom, targetUserId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.roomType != "group" || room.createdBy != uid) {
            return Result.failure(IllegalStateException("Only the group creator can remove members."))
        }
        if (targetUserId == uid) {
            return Result.failure(IllegalArgumentException("Creator cannot remove themselves here."))
        }
        val chatRef = db.collection("chats").document(room.id)
        return try {
            val nextIds = room.participantIds.filterNot { it == targetUserId }
            val nextNames = room.participantNames.filterKeys { it != targetUserId }
            val nextHandles = room.participantHandles.filterKeys { it != targetUserId }
            chatRef.update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames" to nextNames,
                    "participantHandles" to nextHandles,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun setTypingStatus(chatId: String, displayName: String, typing: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        if (chatId.isBlank()) return
        val chatRef = db.collection("chats").document(chatId)
        try {
            val value: Any = if (typing) "${displayName.take(30)}|${System.currentTimeMillis()}" else FieldValue.delete()
            chatRef.update(
                mapOf(
                    "typingMap.$uid" to value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-critical live typing indicator
        }
    }

    suspend fun markChatAsDelivered(chatId: String) {
        val uid = auth.currentUser?.uid ?: return
        if (chatId.isBlank()) return
        val chatRef = db.collection("chats").document(chatId)
        try {
            chatRef.update(
                mapOf(
                    "lastDeliveredAtByUser.$uid" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort delivery receipt
        }
    }

    suspend fun markChatAsRead(chatId: String) {
        val uid = auth.currentUser?.uid ?: return
        if (chatId.isBlank()) return
        val chatRef = db.collection("chats").document(chatId)
        try {
            chatRef.update(
                mapOf(
                    "lastDeliveredAtByUser.$uid" to FieldValue.serverTimestamp(),
                    "lastReadAtByUser.$uid" to FieldValue.serverTimestamp(),
                    "unreadCounts.$uid" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort read receipt
        }
    }

    suspend fun setDisappearingTimer(chatId: String, hours: Long): Result<Unit> {
        requireUserId()
        val safeHours = when (hours) {
            24L, 168L -> hours
            else -> 0L
        }
        val chatRef = db.collection("chats").document(chatId)
        return try {
            chatRef.update(
                mapOf(
                    "disappearingHours" to safeHours,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun sendMessage(
        room: ChatRoom,
        senderName: String,
        senderEmoji: String,
        text: String,
        replyTo: ChatMessage? = null,
        messageType: String = "text",
        mediaBase64: String = "",
        fileName: String = "",
        mimeType: String = "",
        mediaDurationSec: Long = 0L,
        pollOptions: List<String> = emptyList(),
        forwarded: Boolean = false,
        viewOnce: Boolean = false,
        scheduledAt: Timestamp? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanText = text.trim().take(1000)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty."))
        }
        val cleanSender = senderName.trim().ifBlank { "Member" }.take(50)
        val cleanEmoji = senderEmoji.trim().ifBlank { "💬" }.take(12)
        val msgRef = db.collection("chats").document(room.id).collection("messages").document()
        val participants = (room.participantIds + uid).distinct().take(50)
        val isFutureScheduled = scheduledAt != null && scheduledAt.toDate().time > System.currentTimeMillis()

        return try {
            val payload = mutableMapOf<String, Any>(
                "chatId" to room.id,
                "senderId" to uid,
                "senderName" to cleanSender,
                "senderEmoji" to cleanEmoji,
                "text" to cleanText,
                "messageType" to messageType.take(16),
                "forwarded" to forwarded,
                "edited" to false,
                "reactions" to emptyMap<String, String>(),
                "starredBy" to emptyList<String>(),
                "hiddenBy" to emptyList<String>(),
                "participantIds" to participants,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (viewOnce && messageType == "image") {
                payload["viewOnce"] = true
                payload["viewedBy"] = emptyList<String>()
            }
            if (isFutureScheduled && scheduledAt != null) {
                payload["scheduledAt"] = scheduledAt
            }
            if (room.disappearingHours > 0L) {
                val expireMs = System.currentTimeMillis() + (room.disappearingHours * 3_600_000L)
                payload["expiresAt"] = Timestamp(Date(expireMs))
            }
            if (messageType == "poll" && pollOptions.size >= 2) {
                payload["pollOptions"] = pollOptions.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(6)
                payload["pollVotes"] = emptyMap<String, Long>()
            }
            if (mediaBase64.isNotBlank()) {
                payload["mediaBase64"] = mediaBase64.take(550_000)
            }
            if (fileName.isNotBlank()) {
                payload["fileName"] = fileName.take(120)
            }
            if (mimeType.isNotBlank()) {
                payload["mimeType"] = mimeType.take(80)
            }
            if (mediaDurationSec > 0L) {
                payload["mediaDurationSec"] = mediaDurationSec.coerceIn(0L, 86400L)
            }
            if (replyTo != null && replyTo.id.isNotBlank()) {
                payload["replyToId"] = replyTo.id.take(128)
                payload["replyToPreview"] = replyTo.text.take(120)
                payload["replyToSender"] = replyTo.senderName.take(50)
            }
            msgRef.set(payload).await()

            if (!isFutureScheduled) {
                val nextUnread = room.unreadCounts.toMutableMap()
                participants.forEach { memberId ->
                    if (memberId == uid) {
                        nextUnread[memberId] = 0L
                    } else {
                        nextUnread[memberId] = ((nextUnread[memberId] ?: 0L) + 1L).coerceAtMost(999L)
                    }
                }

                val previewText = when {
                    viewOnce && messageType == "image" -> "1️⃣ View Once Photo"
                    messageType == "image" -> if (cleanText == "Photo") "📷 Photo" else "📷 $cleanText"
                    messageType == "video" -> if (mediaDurationSec > 0L) "🎬 Video (${mediaDurationSec}s)" else "🎬 Video"
                    messageType == "audio" -> "🎤 Voice note (${mediaDurationSec}s)"
                    messageType == "file" -> "📎 ${fileName.ifBlank { cleanText }}"
                    messageType == "poll" -> "📊 Poll: $cleanText"
                    else -> cleanText
                }.take(300)

                db.collection("chats").document(room.id).update(
                    mapOf(
                        "lastMessageText" to previewText,
                        "lastMessageSenderName" to cleanSender,
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "lastDeliveredAtByUser.$uid" to FieldValue.serverTimestamp(),
                        "lastReadAtByUser.$uid" to FieldValue.serverTimestamp(),
                        "unreadCounts" to nextUnread,
                        "typingMap.$uid" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendChunkedMediaMessage(
        context: Context,
        room: ChatRoom,
        senderName: String,
        senderEmoji: String,
        uri: Uri,
        messageType: String,
        fileName: String,
        mimeType: String,
        caption: String,
        durationSec: Long,
        totalKnownBytes: Long,
        thumbnailBase64: String,
        replyTo: ChatMessage? = null,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanSender = senderName.trim().ifBlank { "Member" }.take(50)
        val cleanEmoji = senderEmoji.trim().ifBlank { "💬" }.take(12)
        val safeFileName = fileName.trim().ifBlank {
            if (messageType == "video") "video.mp4" else "attachment"
        }.take(120)
        val safeMime = mimeType.trim().ifBlank {
            if (messageType == "video") "video/mp4" else "application/octet-stream"
        }.take(80)
        val cleanText = caption.trim().ifBlank {
            if (messageType == "video") "Video" else safeFileName
        }.take(1000)

        val msgRef = db.collection("chats").document(room.id).collection("messages").document()
        val participants = (room.participantIds + uid).distinct().take(50)
        val chunkRawSize = 360_000 // ~480 KB base64, safely under Firestore 1 MiB doc limit

        return try {
            var chunkIndex = 0
            var totalUploaded = 0L
            var inlineBase64 = ""

            withContext(Dispatchers.IO) {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Could not open selected file.")
                inputStream.use { stream ->
                    val buffer = ByteArray(chunkRawSize)
                    var firstRead = stream.read(buffer)
                    if (firstRead <= 0) {
                        throw IllegalArgumentException("Selected file is empty.")
                    }
                    // Read full first chunk up to chunkRawSize
                    while (firstRead < chunkRawSize) {
                        val extra = stream.read(buffer, firstRead, chunkRawSize - firstRead)
                        if (extra <= 0) break
                        firstRead += extra
                    }

                    // Peek if there are more bytes to decide inline vs chunked
                    val secondBuf = ByteArray(chunkRawSize)
                    var secondRead = stream.read(secondBuf)
                    if (secondRead <= 0 && messageType != "video") {
                        // Small non-video file fits inline in a single message doc
                        inlineBase64 = Base64.encodeToString(buffer, 0, firstRead, Base64.NO_WRAP)
                        totalUploaded = firstRead.toLong()
                        onProgress(totalUploaded, totalUploaded)
                    } else {
                        // Stream first chunk
                        val b64First = Base64.encodeToString(buffer, 0, firstRead, Base64.NO_WRAP)
                        msgRef.collection("chunks").document("c_%05d".format(chunkIndex)).set(
                            mapOf(
                                "index" to chunkIndex,
                                "data" to b64First,
                                "senderId" to uid,
                                "participantIds" to participants,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        chunkIndex += 1
                        totalUploaded += firstRead.toLong()
                        onProgress(totalUploaded, maxOf(totalKnownBytes, totalUploaded))

                        // Stream remaining chunks
                        var currentRead = secondRead
                        while (currentRead > 0) {
                            while (currentRead < chunkRawSize) {
                                val extra = stream.read(secondBuf, currentRead, chunkRawSize - currentRead)
                                if (extra <= 0) break
                                currentRead += extra
                            }
                            val b64 = Base64.encodeToString(secondBuf, 0, currentRead, Base64.NO_WRAP)
                            msgRef.collection("chunks").document("c_%05d".format(chunkIndex)).set(
                                mapOf(
                                    "index" to chunkIndex,
                                    "data" to b64,
                                    "senderId" to uid,
                                    "participantIds" to participants,
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                            chunkIndex += 1
                            totalUploaded += currentRead.toLong()
                            onProgress(totalUploaded, maxOf(totalKnownBytes, totalUploaded))
                            currentRead = stream.read(secondBuf)
                        }
                    }
                }
            }

            val finalPayload = mutableMapOf<String, Any>(
                "chatId" to room.id,
                "senderId" to uid,
                "senderName" to cleanSender,
                "senderEmoji" to cleanEmoji,
                "text" to cleanText,
                "messageType" to messageType.take(16),
                "fileName" to safeFileName,
                "mimeType" to safeMime,
                "fileSizeBytes" to totalUploaded,
                "mediaChunkCount" to chunkIndex.toLong(),
                "forwarded" to false,
                "edited" to false,
                "reactions" to emptyMap<String, String>(),
                "starredBy" to emptyList<String>(),
                "hiddenBy" to emptyList<String>(),
                "participantIds" to participants,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (inlineBase64.isNotBlank()) {
                finalPayload["mediaBase64"] = inlineBase64.take(550_000)
            } else if (messageType == "video" && thumbnailBase64.isNotBlank()) {
                finalPayload["mediaBase64"] = thumbnailBase64.take(150_000)
            }
            if (durationSec > 0L) {
                finalPayload["mediaDurationSec"] = durationSec.coerceIn(0L, 86400L)
            }
            if (room.disappearingHours > 0L) {
                val expireMs = System.currentTimeMillis() + (room.disappearingHours * 3_600_000L)
                finalPayload["expiresAt"] = Timestamp(Date(expireMs))
            }
            if (replyTo != null && replyTo.id.isNotBlank()) {
                finalPayload["replyToId"] = replyTo.id.take(128)
                finalPayload["replyToPreview"] = replyTo.text.take(120)
                finalPayload["replyToSender"] = replyTo.senderName.take(50)
            }
            msgRef.set(finalPayload).await()

            val nextUnread = room.unreadCounts.toMutableMap()
            participants.forEach { memberId ->
                if (memberId == uid) nextUnread[memberId] = 0L
                else nextUnread[memberId] = ((nextUnread[memberId] ?: 0L) + 1L).coerceAtMost(999L)
            }
            val previewText = when (messageType) {
                "video" -> if (durationSec > 0L) "🎬 Video (${durationSec}s)" else "🎬 Video"
                else -> "📎 $safeFileName"
            }.take(300)

            db.collection("chats").document(room.id).update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageSenderName" to cleanSender,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "lastDeliveredAtByUser.$uid" to FieldValue.serverTimestamp(),
                    "lastReadAtByUser.$uid" to FieldValue.serverTimestamp(),
                    "unreadCounts" to nextUnread,
                    "typingMap.$uid" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun downloadChunkedMediaToFile(
        context: Context,
        chatId: String,
        message: ChatMessage,
        onProgress: (downloadedChunks: Int, totalChunks: Int) -> Unit = { _, _ -> }
    ): Result<File> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val resolvedMime = ChatgramMediaHelper.resolveMimeType(message.fileName, message.mimeType)
        val safeName = ChatgramMediaHelper.ensureFileNameWithExtension(
            fileName = message.fileName,
            mimeType = resolvedMime,
            fallbackBase = if (message.messageType == "video") "video" else "attachment"
        )
        val outDir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
        val outFile = File(outDir, "${message.id}_$safeName")
        if (outFile.exists() && outFile.length() > 0L && (message.fileSizeBytes <= 0L || outFile.length() == message.fileSizeBytes)) {
            return Result.success(outFile)
        }

        return try {
            withContext(Dispatchers.IO) {
                if (message.mediaChunkCount <= 0L && message.mediaBase64.isNotBlank() && message.messageType != "video") {
                    val bytes = Base64.decode(message.mediaBase64, Base64.DEFAULT)
                    if (bytes.isEmpty()) {
                        return@withContext Result.failure(IllegalStateException("Attachment data is empty."))
                    }
                    outFile.writeBytes(bytes)
                    return@withContext Result.success(outFile)
                }

                val snap = db.collection("chats").document(chatId)
                    .collection("messages").document(message.id)
                    .collection("chunks")
                    .whereArrayContains("participantIds", uid)
                    .get()
                    .await()
                val sortedDocs = snap.documents.sortedBy { it.getLong("index") ?: 0L }
                if (sortedDocs.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("Attachment data not found."))
                }
                if (message.mediaChunkCount > 0L && sortedDocs.size.toLong() < message.mediaChunkCount) {
                    return@withContext Result.failure(
                        IllegalStateException("File transfer incomplete (${sortedDocs.size}/${message.mediaChunkCount} parts). Try again.")
                    )
                }
                val total = sortedDocs.size
                val tempFile = File(outDir, "${message.id}_$safeName.part")
                FileOutputStream(tempFile).use { fos ->
                    sortedDocs.forEachIndexed { idx, doc ->
                        val b64 = doc.getString("data").orEmpty()
                        if (b64.isNotEmpty()) {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            fos.write(bytes)
                        }
                        onProgress(idx + 1, total)
                    }
                    fos.flush()
                }
                if (!tempFile.exists() || tempFile.length() <= 0L) {
                    tempFile.delete()
                    return@withContext Result.failure(IllegalStateException("Downloaded file is empty."))
                }
                if (outFile.exists()) outFile.delete()
                if (!tempFile.renameTo(outFile)) {
                    tempFile.copyTo(outFile, overwrite = true)
                    tempFile.delete()
                }
                if (!outFile.exists() || outFile.length() <= 0L) {
                    return@withContext Result.failure(IllegalStateException("Could not save downloaded file."))
                }
                Result.success(outFile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun forwardChunkedMessage(
        sourceChatId: String,
        targetRoom: ChatRoom,
        source: ChatMessage,
        senderName: String,
        senderEmoji: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanSender = senderName.trim().ifBlank { "Member" }.take(50)
        val cleanEmoji = senderEmoji.trim().ifBlank { "💬" }.take(12)
        val targetMsgRef = db.collection("chats").document(targetRoom.id).collection("messages").document()
        val participants = (targetRoom.participantIds + uid).distinct().take(50)

        return try {
            val chunksSnap = db.collection("chats").document(sourceChatId)
                .collection("messages").document(source.id)
                .collection("chunks")
                .whereArrayContains("participantIds", uid)
                .get()
                .await()
            val sortedChunks = chunksSnap.documents.sortedBy { it.getLong("index") ?: 0L }
            sortedChunks.forEachIndexed { idx, chunkDoc ->
                val data = chunkDoc.getString("data").orEmpty()
                if (data.isNotBlank()) {
                    targetMsgRef.collection("chunks").document("c_%05d".format(idx)).set(
                        mapOf(
                            "index" to idx,
                            "data" to data,
                            "senderId" to uid,
                            "participantIds" to participants,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val payload = mutableMapOf<String, Any>(
                "chatId" to targetRoom.id,
                "senderId" to uid,
                "senderName" to cleanSender,
                "senderEmoji" to cleanEmoji,
                "text" to source.text.take(1000),
                "messageType" to source.messageType.take(16),
                "fileName" to source.fileName.take(120),
                "mimeType" to source.mimeType.take(80),
                "fileSizeBytes" to source.fileSizeBytes,
                "mediaChunkCount" to sortedChunks.size.toLong(),
                "mediaBase64" to source.mediaBase64.take(550_000),
                "mediaDurationSec" to source.mediaDurationSec,
                "forwarded" to true,
                "edited" to false,
                "reactions" to emptyMap<String, String>(),
                "starredBy" to emptyList<String>(),
                "hiddenBy" to emptyList<String>(),
                "participantIds" to participants,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            targetMsgRef.set(payload).await()

            val nextUnread = targetRoom.unreadCounts.toMutableMap()
            participants.forEach { memberId ->
                if (memberId == uid) nextUnread[memberId] = 0L
                else nextUnread[memberId] = ((nextUnread[memberId] ?: 0L) + 1L).coerceAtMost(999L)
            }
            val preview = when (source.messageType) {
                "video" -> "🎬 Video"
                "file" -> "📎 ${source.fileName.ifBlank { "File" }}"
                else -> source.text
            }.take(300)
            db.collection("chats").document(targetRoom.id).update(
                mapOf(
                    "lastMessageText" to preview,
                    "lastMessageSenderName" to cleanSender,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "lastDeliveredAtByUser.$uid" to FieldValue.serverTimestamp(),
                    "lastReadAtByUser.$uid" to FieldValue.serverTimestamp(),
                    "unreadCounts" to nextUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, targetMsgRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendScheduledMessageNow(room: ChatRoom, message: ChatMessage): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val msgRef = db.collection("chats").document(room.id).collection("messages").document(message.id)
        return try {
            msgRef.update(
                mapOf(
                    "scheduledAt" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val nextUnread = room.unreadCounts.toMutableMap()
            room.participantIds.forEach { memberId ->
                if (memberId == uid) nextUnread[memberId] = 0L
                else nextUnread[memberId] = ((nextUnread[memberId] ?: 0L) + 1L).coerceAtMost(999L)
            }
            db.collection("chats").document(room.id).update(
                mapOf(
                    "lastMessageText" to message.text.take(300),
                    "lastMessageSenderName" to message.senderName.take(50),
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to nextUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun markViewOnceViewed(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid in message.viewedBy) return Result.success(Unit)
        val msgRef = db.collection("chats").document(chatId).collection("messages").document(message.id)
        return try {
            val nextViewed = (message.viewedBy + uid).distinct().take(50)
            msgRef.update(
                mapOf(
                    "viewedBy" to nextViewed,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun hideMessageForMe(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val msgRef = db.collection("chats").document(chatId).collection("messages").document(message.id)
        return try {
            val nextHidden = (message.hiddenBy + uid).distinct().take(50)
            msgRef.update(
                mapOf(
                    "hiddenBy" to nextHidden,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun votePoll(chatId: String, message: ChatMessage, optionIndex: Long): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val msgRef = db.collection("chats").document(chatId).collection("messages").document(message.id)
        return try {
            val nextVotes = message.pollVotes.toMutableMap()
            if (nextVotes[uid] == optionIndex) {
                nextVotes.remove(uid)
            } else {
                nextVotes[uid] = optionIndex
            }
            msgRef.update(
                mapOf(
                    "pollVotes" to nextVotes,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val msgRef = db.collection("chats").document(chatId).collection("messages").document(message.id)
        return try {
            val nextStarred = if (uid in message.starredBy) {
                message.starredBy.filterNot { it == uid }
            } else {
                (message.starredBy + uid).distinct().take(50)
            }
            msgRef.update(
                mapOf(
                    "starredBy" to nextStarred,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun editMessage(
        room: ChatRoom,
        message: ChatMessage,
        newText: String,
        isLatestMessage: Boolean
    ): Result<Unit> {
        requireUserId()
        val cleanText = newText.trim().take(1000)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Edited message cannot be empty."))
        }
        val msgRef = db.collection("chats").document(room.id).collection("messages").document(message.id)
        return try {
            msgRef.update(
                mapOf(
                    "text" to cleanText,
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (isLatestMessage) {
                db.collection("chats").document(room.id).update(
                    mapOf(
                        "lastMessageText" to cleanText.take(300),
                        "lastMessageSenderName" to message.senderName.take(50),
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleMessageReaction(
        chatId: String,
        message: ChatMessage,
        emoji: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val msgRef = db.collection("chats").document(chatId).collection("messages").document(message.id)
        return try {
            val nextReactions = message.reactions.toMutableMap()
            if (nextReactions[uid] == emoji) {
                nextReactions.remove(uid)
            } else {
                nextReactions[uid] = emoji
            }
            msgRef.update(
                mapOf(
                    "reactions" to nextReactions,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun deleteMessage(chatId: String, messageId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val msgRef = db.collection("chats").document(chatId).collection("messages").document(messageId)
        return try {
            require(uid.isNotBlank() && messageId.isNotBlank())
            runCatching {
                val chunkSnap = msgRef.collection("chunks")
                    .whereArrayContains("participantIds", uid)
                    .get()
                    .await()
                chunkSnap.documents.forEach { it.reference.delete().await() }
            }
            msgRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, msgRef.path)
            Result.failure(e)
        }
    }

    fun observeMoments(userId: String): Flow<List<MomentPost>> = flow {
        val uid = requireUserId()
        val path = "moments"
        emitAll(
            db.collection(path)
                .whereArrayContains("viewerIds", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MomentPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun postMoment(
        author: UserAccount,
        authorEmoji: String,
        caption: String,
        moodTag: String,
        gradientIndex: Long,
        contactIds: List<String>,
        photoBase64: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanCaption = caption.trim().take(280)
        if (cleanCaption.isEmpty()) {
            return Result.failure(IllegalArgumentException("Moment caption cannot be empty."))
        }
        val cleanMood = moodTag.trim().ifBlank { "Vibe" }.take(30)
        val cleanHandle = author.handle.ifBlank { "user_${uid.take(6).lowercase()}" }
        val viewerIds = (listOf(uid) + contactIds).distinct().take(50)
        val docRef = db.collection("moments").document()

        return try {
            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to author.displayName.ifBlank { "Chato User" }.take(50),
                "authorHandle" to cleanHandle,
                "authorEmoji" to authorEmoji.ifBlank { "✨" }.take(12),
                "caption" to cleanCaption,
                "moodTag" to cleanMood,
                "gradientIndex" to gradientIndex.coerceIn(0L, 7L),
                "viewerIds" to viewerIds,
                "likedBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoBase64.isNotBlank()) {
                payload["photoBase64"] = photoBase64.take(550_000)
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleMomentLike(moment: MomentPost): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("moments").document(moment.id)
        return try {
            val updatedLikes = if (uid in moment.likedBy) {
                moment.likedBy.filterNot { it == uid }
            } else {
                (moment.likedBy + uid).distinct().take(50)
            }
            docRef.update(
                mapOf(
                    "likedBy" to updatedLikes,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun deleteMoment(momentId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("moments").document(momentId)
        return try {
            require(uid.isNotBlank() && momentId.isNotBlank())
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeCalls(userId: String): Flow<List<CallSession>> = flow {
        val uid = requireUserId()
        val path = "calls"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun startCallSession(
        room: ChatRoom,
        caller: UserAccount,
        calleeId: String,
        calleeName: String,
        callType: String
    ): Result<CallSession> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("calls").document()
        val safeType = if (callType == "video") "video" else "audio"
        val cleanCaller = caller.displayName.ifBlank { "Member" }.take(50)
        val cleanCallee = calleeName.ifBlank { "Friend" }.take(50)
        val cleanHandle = caller.handle.take(24)

        return try {
            docRef.set(
                mapOf(
                    "chatId" to room.id,
                    "callerId" to uid,
                    "callerName" to cleanCaller,
                    "callerHandle" to cleanHandle,
                    "calleeId" to calleeId,
                    "calleeName" to cleanCallee,
                    "callType" to safeType,
                    "status" to "ringing",
                    "participantIds" to listOf(uid, calleeId),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val snap = docRef.get().await()
            val created = snap.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: CallSession(
                    id = docRef.id,
                    chatId = room.id,
                    callerId = uid,
                    callerName = cleanCaller,
                    callerHandle = cleanHandle,
                    calleeId = calleeId,
                    calleeName = cleanCallee,
                    callType = safeType,
                    status = "ringing",
                    participantIds = listOf(uid, calleeId)
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(callId: String, newStatus: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("calls").document(callId)
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == "active") {
                updates["startedAt"] = FieldValue.serverTimestamp()
            } else if (newStatus == "ended" || newStatus == "declined" || newStatus == "missed") {
                updates["endedAt"] = FieldValue.serverTimestamp()
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveCallOffer(callId: String, offerSdp: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("calls").document(callId)
        return try {
            docRef.update(
                mapOf(
                    "offerSdp" to offerSdp.take(19500),
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun saveCallAnswer(callId: String, answerSdp: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("calls").document(callId)
        return try {
            docRef.update(
                mapOf(
                    "answerSdp" to answerSdp.take(19500),
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun addIceCandidate(
        callId: String,
        participantIds: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (participantIds.size != 2 || uid !in participantIds) {
            return Result.failure(IllegalArgumentException("Invalid call participants"))
        }
        val candRef = db.collection("calls").document(callId).collection("candidates").document()
        return try {
            candRef.set(
                mapOf(
                    "senderId" to uid,
                    "sdpMid" to sdpMid.take(64),
                    "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32),
                    "candidate" to candidate.take(1950),
                    "participantIds" to participantIds,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, candRef.path)
            Result.failure(e)
        }
    }

    fun observeIceCandidates(callId: String, currentUserId: String): Flow<List<IceCandidateRecord>> = flow {
        val uid = requireUserId()
        val path = "calls/$callId/candidates"
        emitAll(
            db.collection("calls").document(callId).collection("candidates")
                .whereArrayContains("participantIds", currentUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(IceCandidateRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun deleteCallRecord(callId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val callRef = db.collection("calls").document(callId)
        return try {
            val cands = callRef.collection("candidates")
                .whereArrayContains("participantIds", uid)
                .get()
                .await()
            for (cand in cands.documents) {
                cand.reference.delete().await()
            }
            callRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, callRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCallRecords(callIds: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            for (callId in callIds.filter { it.isNotBlank() }) {
                val callRef = db.collection("calls").document(callId)
                val cands = callRef.collection("candidates")
                    .whereArrayContains("participantIds", uid)
                    .get()
                    .await()
                for (cand in cands.documents) {
                    cand.reference.delete().await()
                }
                callRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "calls")
            Result.failure(e)
        }
    }

    fun observeAnnouncements(): Flow<List<BroadcastAnnouncement>> = flow {
        val uid = requireUserId()
        val path = "announcements"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BroadcastAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun publishAnnouncement(
        author: UserAccount,
        title: String,
        body: String,
        urgent: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isCurrentUserAdmin()) {
            return Result.failure(IllegalStateException("Admin permission required"))
        }
        val cleanTitle = title.trim().take(80)
        val cleanBody = body.trim().take(500)
        if (cleanTitle.isEmpty() || cleanBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and message cannot be empty."))
        }
        val docRef = db.collection("announcements").document()
        return try {
            docRef.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to author.displayName.ifBlank { "Admin" }.take(50),
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "priority" to if (urgent) "urgent" else "normal",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        requireUserId()
        if (!isCurrentUserAdmin()) {
            return Result.failure(IllegalStateException("Admin permission required"))
        }
        val docRef = db.collection("announcements").document(announcementId)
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

    private suspend fun isHandleAvailable(handle: String): Boolean {
        return try {
            !db.collection("handles").document(handle).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    private fun sanitizeHandle(raw: String): String {
        val cleaned = raw.lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        return cleaned.ifBlank { "chatgram" }.padEnd(3, '0').take(24)
    }

    private fun generateRoomCode(): String {
        val chars = "abcdefghjkmnpqrstuvwxyz23456789"
        val suffix = (1..6).map { chars.random() }.joinToString("")
        return "cg-$suffix"
    }

    private fun buildPublicProfilePayload(
        userId: String,
        handle: String,
        displayName: String,
        bio: String,
        statusText: String,
        avatarEmoji: String,
        avatarImageBase64: String = "",
        accentIndex: Long,
        presenceStatus: String,
        accountPrivacy: String = "public"
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId,
            "handle" to handle,
            "displayName" to displayName,
            "bio" to bio,
            "statusText" to statusText,
            "avatarEmoji" to avatarEmoji,
            "accentIndex" to accentIndex,
            "presenceStatus" to presenceStatus,
            "accountPrivacy" to accountPrivacy,
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (avatarImageBase64.isNotBlank()) {
            map["avatarImageBase64"] = avatarImageBase64
        }
        return map
    }
}
