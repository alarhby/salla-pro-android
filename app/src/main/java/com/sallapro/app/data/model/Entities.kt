package com.sallapro.app.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MemberRole(val labelAr: String, val labelEn: String) {
    OWNER("مالك", "Owner"),
    EDITOR("محرر", "Editor"),
    SHOPPER("متسوق", "Shopper")
}

enum class InvitationStatus {
    PENDING,
    ACCEPTED,
    DECLINED
}

enum class StockStatus(val labelAr: String, val labelEn: String) {
    IN_STOCK("متوفر", "In Stock"),
    LOW("قارب على النفاد", "Running Low"),
    OUT_OF_STOCK("نفد", "Out of Stock")
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val email: String,
    val displayName: String,
    val passwordHash: String,
    val avatarColorHex: Long = 0xFF0F766E,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "shopping_lists",
    indices = [Index(value = ["inviteCode"], unique = true)]
)
data class ShoppingListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val storeName: String,
    val storeEmoji: String = "🛒",
    val storePhotoUri: String? = null,
    val colorHex: Long = 0xFF0F766E,
    val ownerId: String,
    val ownerName: String,
    val inviteCode: String,
    val budgetLimit: Double = 0.0,
    val currency: String = "ر.س",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "list_members",
    primaryKeys = ["listId", "userEmail"]
)
data class ListMemberEntity(
    val listId: String,
    val userId: String,
    val userEmail: String,
    val userName: String,
    val role: String = MemberRole.EDITOR.name,
    val joinedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "list_invitations")
data class ListInvitationEntity(
    @PrimaryKey val id: String,
    val listId: String,
    val listName: String,
    val storeName: String,
    val inviterEmail: String,
    val inviterName: String,
    val inviteeEmail: String,
    val role: String = MemberRole.EDITOR.name,
    val status: String = InvitationStatus.PENDING.name,
    val inviteCode: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "shopping_items",
    indices = [Index(value = ["listId"])]
)
data class ShoppingItemEntity(
    @PrimaryKey val id: String,
    val listId: String,
    val name: String,
    val category: String,
    val quantity: Double = 1.0,
    val unit: String = "حبة",
    val estimatedPrice: Double = 0.0,
    val photoUri: String? = null,
    val emoji: String = "🛍️",
    val notes: String = "",
    val isPurchased: Boolean = false,
    val addedByEmail: String,
    val addedByName: String,
    val purchasedByName: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pantry_items",
    indices = [Index(value = ["ownerEmail"])]
)
data class PantryItemEntity(
    @PrimaryKey val id: String,
    val ownerEmail: String,
    val name: String,
    val category: String,
    val quantity: Double = 1.0,
    val unit: String = "حبة",
    val stockStatus: String = StockStatus.IN_STOCK.name,
    val photoUri: String? = null,
    val emoji: String = "📦",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "activity_logs",
    indices = [Index(value = ["listId"])]
)
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val listId: String,
    val actorName: String,
    val actorEmail: String,
    val action: String,
    val itemName: String,
    val createdAt: Long = System.currentTimeMillis()
)
