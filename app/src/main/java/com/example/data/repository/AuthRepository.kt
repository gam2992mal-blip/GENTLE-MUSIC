package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.PublicProfile
import com.example.data.model.UserAccount
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun currentUser(): FirebaseUser? = auth.currentUser

    suspend fun attemptAutoSignIn(context: Context): Boolean {
        if (auth.currentUser != null) return true
        val activity = context.findActivity() ?: return false
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return false
        }
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credentialManager = CredentialManager.create(activity)
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                ensureUserRecords()
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun signInWithGoogleInteractive(context: Context): Result<Unit> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("لا يمكن فتح تسجيل الدخول بدون سياق Activity"))
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return Result.failure(IllegalStateException("إعداد default_web_client_id مفقود في المشروع"))
        }
        val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credentialManager = CredentialManager.create(activity)
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                ensureUserRecords()
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("نوع بيانات الاعتماد غير مدعوم"))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context.applicationContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    suspend fun ensureUserRecords(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return try {
            val privateRef = db.collection("users").document(uid)
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                val privateData = mapOf(
                    "userId" to uid,
                    "email" to (user.email ?: ""),
                    "role" to "user",
                    "premiumActive" to false,
                    "premiumPlan" to "free",
                    "suspended" to false,
                    "preferredLanguage" to "ar",
                    "darkMode" to true,
                    "themePreset" to "royal_violet",
                    "audioQuality" to "high",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                privateRef.set(privateData).await()
            }
            val publicRef = db.collection("public_profiles").document(uid)
            val publicSnap = publicRef.get().await()
            if (!publicSnap.exists()) {
                val baseName = user.displayName?.takeIf { it.isNotBlank() } ?: "Gentle Listener"
                val handle = (user.email?.substringBefore("@") ?: "gentle_${uid.take(5)}")
                    .lowercase().replace(Regex("[^a-z0-9_]"), "_").take(24)
                val publicData = mapOf(
                    "userId" to uid,
                    "displayName" to baseName.take(80),
                    "username" to handle.ifBlank { "user_${uid.take(5)}" },
                    "bio" to "عضو في GENTLE MUSIC",
                    "avatarUrl" to (user.photoUrl?.toString() ?: ""),
                    "accountType" to "user",
                    "verified" to false,
                    "premiumBadge" to false,
                    "allowMessagesFrom" to "everyone",
                    "showOnlineStatus" to true,
                    "showActivity" to true,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                publicRef.set(publicData).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Checks admin/owner status strictly through Firebase Security Rules (server-side)
     * so no admin email or secret is ever hardcoded inside the APK.
     */
    suspend fun verifyServerAdminAccess(uid: String): Boolean {
        val current = auth.currentUser ?: return false
        if (current.uid != uid) return false
        return try {
            // 1. Direct owner-readable check against /admins/{uid}
            val adminDoc = db.collection("admins").document(uid).get().await()
            if (adminDoc.exists()) return true

            // 2. Server-side check against admin-only /admin_stats/summary (evaluates isBootstrappedOwner())
            db.collection("admin_stats").document("summary").get().await()

            // If Firestore allowed the read, promote backend role records safely
            try {
                db.collection("admins").document(uid).set(
                    mapOf(
                        "uid" to uid,
                        "role" to "owner",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                db.collection("users").document(uid).update(
                    mapOf(
                        "role" to "owner",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } catch (_: Exception) {
                // Keep session admin flag true even if profile backfill is deferred
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseFirestoreException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun observeAccount(uid: String): Flow<UserAccount?> =
        db.collection("users").document(uid).snapshots()
            .map { it.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fe ?: error, OperationType.GET, "users/$uid")
                }
                throw error
            }

    fun observePublicProfile(uid: String): Flow<PublicProfile?> =
        db.collection("public_profiles").document(uid).snapshots()
            .map { it.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fe ?: error, OperationType.GET, "public_profiles/$uid")
                }
                throw error
            }

    suspend fun updatePreferences(
        uid: String,
        language: String,
        darkMode: Boolean,
        themePreset: String,
        audioQuality: String,
    ): Result<Unit> = try {
        db.collection("users").document(uid).update(
            mapOf(
                "preferredLanguage" to language,
                "darkMode" to darkMode,
                "themePreset" to themePreset,
                "audioQuality" to audioQuality,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        Result.failure(e)
    }

    suspend fun updatePublicProfile(
        uid: String,
        displayName: String,
        username: String,
        bio: String,
        avatarUrl: String,
        accountType: String,
        allowMessagesFrom: String,
        showOnlineStatus: Boolean,
        showActivity: Boolean,
    ): Result<Unit> = try {
        require(displayName.isNotBlank()) { "Display name required" }
        require(username.length >= 2) { "Username too short" }
        db.collection("public_profiles").document(uid).update(
            mapOf(
                "displayName" to displayName.trim().take(80),
                "username" to username.trim().lowercase().take(40),
                "bio" to bio.trim().take(300),
                "avatarUrl" to avatarUrl.trim().take(600),
                "accountType" to if (accountType == "artist") "artist" else "user",
                "allowMessagesFrom" to allowMessagesFrom,
                "showOnlineStatus" to showOnlineStatus,
                "showActivity" to showActivity,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$uid")
        Result.failure(e)
    }

    suspend fun deleteAccount(context: Context): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return try {
            db.collection("public_profiles").document(uid).delete().await()
            db.collection("users").document(uid).delete().await()
            user.delete().await()
            signOut(context)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
