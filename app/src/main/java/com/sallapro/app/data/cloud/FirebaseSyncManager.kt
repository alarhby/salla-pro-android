package com.sallapro.app.data.cloud

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.sallapro.app.data.local.SallaDao
import com.sallapro.app.data.model.ActivityLogEntity
import com.sallapro.app.data.model.ListInvitationEntity
import com.sallapro.app.data.model.ListMemberEntity
import com.sallapro.app.data.model.PantryItemEntity
import com.sallapro.app.data.model.ShoppingItemEntity
import com.sallapro.app.data.model.ShoppingListEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Manages optional Firebase Authentication (Email/Password) and Cloud Firestore real-time sync.
 * Automatically activates when google-services.json is bundled with the app, and gracefully
 * falls back to local Room Offline-First mode when running without Firebase config.
 */
class FirebaseSyncManager(
    private val context: Context,
    private val dao: SallaDao
) {
    private val scope = CoroutineScope(Dispatchers.IO)
    private val listeners = mutableListOf<ListenerRegistration>()

    val isCloudEnabled: Boolean
        get() = try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Throwable) {
            false
        }

    private val auth: FirebaseAuth?
        get() = if (isCloudEnabled) FirebaseAuth.getInstance() else null

    private val firestore: FirebaseFirestore?
        get() = if (isCloudEnabled) FirebaseFirestore.getInstance() else null

    suspend fun registerWithEmail(email: String, password: String, displayName: String): Result<String> {
        val firebaseAuth = auth ?: return Result.failure(IllegalStateException("Cloud disabled"))
        return try {
            val res = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            val user = res.user ?: return Result.failure(IllegalStateException("No user returned"))
            user.updateProfile(
                UserProfileChangeRequest.Builder().setDisplayName(displayName).build()
            ).await()
            firestore?.collection("users")?.document(user.uid)?.set(
                mapOf(
                    "uid" to user.uid,
                    "email" to email.lowercase(),
                    "displayName" to displayName,
                    "createdAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )?.await()
            Result.success(user.uid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<Pair<String, String>> {
        val firebaseAuth = auth ?: return Result.failure(IllegalStateException("Cloud disabled"))
        return try {
            val res = firebaseAuth.signInWithEmailAndPassword(email, password).await()
            val user = res.user ?: return Result.failure(IllegalStateException("No user returned"))
            val name = user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")
            Result.success(user.uid to name)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val firebaseAuth = auth ?: return Result.failure(IllegalStateException("Cloud disabled"))
        return try {
            firebaseAuth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        stopRealtimeSync()
        auth?.signOut()
    }

    fun startRealtimeSync(userEmail: String) {
        stopRealtimeSync()
        val db = firestore ?: return
        val normalizedEmail = userEmail.lowercase()

        // Listen to lists where the user is a member
        val listsReg = db.collection("lists")
            .whereArrayContains("memberEmails", normalizedEmail)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener
                scope.launch {
                    for (doc in snapshot.documents) {
                        val list = ShoppingListEntity(
                            id = doc.id,
                            name = doc.getString("name") ?: continue,
                            storeName = doc.getString("storeName") ?: "",
                            storeEmoji = doc.getString("storeEmoji") ?: "🛒",
                            storePhotoUri = doc.getString("storePhotoUri"),
                            colorHex = doc.getLong("colorHex") ?: 0xFF0F766E,
                            ownerId = doc.getString("ownerId") ?: "",
                            ownerName = doc.getString("ownerName") ?: "",
                            inviteCode = doc.getString("inviteCode") ?: "",
                            budgetLimit = doc.getDouble("budgetLimit") ?: 0.0,
                            currency = doc.getString("currency") ?: "ر.س",
                            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                            updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                        )
                        dao.insertList(list)
                    }
                }
            }
        listeners.add(listsReg)

        // Listen to pending invitations for this email
        val invitesReg = db.collection("invitations")
            .whereEqualTo("inviteeEmail", normalizedEmail)
            .whereEqualTo("status", "PENDING")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener
                scope.launch {
                    for (doc in snapshot.documents) {
                        val inv = ListInvitationEntity(
                            id = doc.id,
                            listId = doc.getString("listId") ?: continue,
                            listName = doc.getString("listName") ?: "",
                            storeName = doc.getString("storeName") ?: "",
                            inviterEmail = doc.getString("inviterEmail") ?: "",
                            inviterName = doc.getString("inviterName") ?: "",
                            inviteeEmail = doc.getString("inviteeEmail") ?: normalizedEmail,
                            role = doc.getString("role") ?: "EDITOR",
                            status = doc.getString("status") ?: "PENDING",
                            inviteCode = doc.getString("inviteCode") ?: "",
                            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                        )
                        dao.insertInvitation(inv)
                    }
                }
            }
        listeners.add(invitesReg)
    }

    fun stopRealtimeSync() {
        listeners.forEach { it.remove() }
        listeners.clear()
    }

    fun syncListUp(list: ShoppingListEntity, memberEmails: List<String>) {
        val db = firestore ?: return
        db.collection("lists").document(list.id).set(
            mapOf(
                "name" to list.name,
                "storeName" to list.storeName,
                "storeEmoji" to list.storeEmoji,
                "storePhotoUri" to list.storePhotoUri,
                "colorHex" to list.colorHex,
                "ownerId" to list.ownerId,
                "ownerName" to list.ownerName,
                "inviteCode" to list.inviteCode,
                "budgetLimit" to list.budgetLimit,
                "currency" to list.currency,
                "memberEmails" to memberEmails.map { it.lowercase() }.distinct(),
                "createdAt" to list.createdAt,
                "updatedAt" to list.updatedAt
            ),
            SetOptions.merge()
        )
    }

    fun syncMemberUp(member: ListMemberEntity) {
        val db = firestore ?: return
        db.collection("lists").document(member.listId)
            .collection("members").document(member.userEmail.lowercase())
            .set(
                mapOf(
                    "listId" to member.listId,
                    "userId" to member.userId,
                    "userEmail" to member.userEmail.lowercase(),
                    "userName" to member.userName,
                    "role" to member.role,
                    "joinedAt" to member.joinedAt
                ),
                SetOptions.merge()
            )
    }

    fun syncItemUp(item: ShoppingItemEntity) {
        val db = firestore ?: return
        db.collection("lists").document(item.listId)
            .collection("items").document(item.id)
            .set(
                mapOf(
                    "listId" to item.listId,
                    "name" to item.name,
                    "category" to item.category,
                    "quantity" to item.quantity,
                    "unit" to item.unit,
                    "estimatedPrice" to item.estimatedPrice,
                    "photoUri" to item.photoUri,
                    "emoji" to item.emoji,
                    "notes" to item.notes,
                    "isPurchased" to item.isPurchased,
                    "addedByEmail" to item.addedByEmail,
                    "addedByName" to item.addedByName,
                    "purchasedByName" to item.purchasedByName,
                    "createdAt" to item.createdAt,
                    "updatedAt" to item.updatedAt
                ),
                SetOptions.merge()
            )
    }

    fun deleteItemCloud(listId: String, itemId: String) {
        firestore?.collection("lists")?.document(listId)?.collection("items")?.document(itemId)?.delete()
    }

    fun deleteListCloud(listId: String) {
        firestore?.collection("lists")?.document(listId)?.delete()
    }

    fun syncInvitationUp(invitation: ListInvitationEntity) {
        val db = firestore ?: return
        db.collection("invitations").document(invitation.id).set(
            mapOf(
                "listId" to invitation.listId,
                "listName" to invitation.listName,
                "storeName" to invitation.storeName,
                "inviterEmail" to invitation.inviterEmail.lowercase(),
                "inviterName" to invitation.inviterName,
                "inviteeEmail" to invitation.inviteeEmail.lowercase(),
                "role" to invitation.role,
                "status" to invitation.status,
                "inviteCode" to invitation.inviteCode,
                "createdAt" to invitation.createdAt
            ),
            SetOptions.merge()
        )
    }

    fun syncPantryUp(item: PantryItemEntity) {
        val db = firestore ?: return
        val uid = auth?.currentUser?.uid ?: return
        db.collection("users").document(uid).collection("pantry").document(item.id).set(
            mapOf(
                "name" to item.name,
                "category" to item.category,
                "quantity" to item.quantity,
                "unit" to item.unit,
                "stockStatus" to item.stockStatus,
                "photoUri" to item.photoUri,
                "emoji" to item.emoji,
                "notes" to item.notes,
                "updatedAt" to item.updatedAt
            ),
            SetOptions.merge()
        )
    }

    fun syncActivityUp(log: ActivityLogEntity) {
        val db = firestore ?: return
        db.collection("lists").document(log.listId)
            .collection("activities").document(log.id)
            .set(
                mapOf(
                    "actorName" to log.actorName,
                    "actorEmail" to log.actorEmail,
                    "action" to log.action,
                    "itemName" to log.itemName,
                    "createdAt" to log.createdAt
                ),
                SetOptions.merge()
            )
    }
}
