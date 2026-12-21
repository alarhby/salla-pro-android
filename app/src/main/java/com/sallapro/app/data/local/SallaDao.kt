package com.sallapro.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sallapro.app.data.model.ActivityLogEntity
import com.sallapro.app.data.model.ListInvitationEntity
import com.sallapro.app.data.model.ListMemberEntity
import com.sallapro.app.data.model.PantryItemEntity
import com.sallapro.app.data.model.ShoppingItemEntity
import com.sallapro.app.data.model.ShoppingListEntity
import com.sallapro.app.data.model.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SallaDao {

    // --- Users ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users ORDER BY createdAt ASC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    // --- Shopping Lists ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: ShoppingListEntity)

    @Update
    suspend fun updateList(list: ShoppingListEntity)

    @Query("DELETE FROM shopping_lists WHERE id = :listId")
    suspend fun deleteList(listId: String)

    @Query("SELECT * FROM shopping_lists WHERE id = :listId LIMIT 1")
    suspend fun getListById(listId: String): ShoppingListEntity?

    @Query("SELECT * FROM shopping_lists WHERE UPPER(inviteCode) = UPPER(:code) LIMIT 1")
    suspend fun getListByInviteCode(code: String): ShoppingListEntity?

    @Query(
        """
        SELECT l.* FROM shopping_lists l
        INNER JOIN list_members m ON l.id = m.listId
        WHERE LOWER(m.userEmail) = LOWER(:userEmail)
        ORDER BY l.updatedAt DESC
        """
    )
    fun observeListsForUser(userEmail: String): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists WHERE id = :listId LIMIT 1")
    fun observeListById(listId: String): Flow<ShoppingListEntity?>

    // --- List Members ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: ListMemberEntity)

    @Query("DELETE FROM list_members WHERE listId = :listId AND LOWER(userEmail) = LOWER(:userEmail)")
    suspend fun removeMember(listId: String, userEmail: String)

    @Query("UPDATE list_members SET role = :role WHERE listId = :listId AND LOWER(userEmail) = LOWER(:userEmail)")
    suspend fun updateMemberRole(listId: String, userEmail: String, role: String)

    @Query("SELECT * FROM list_members WHERE listId = :listId ORDER BY joinedAt ASC")
    fun observeMembersForList(listId: String): Flow<List<ListMemberEntity>>

    @Query("SELECT * FROM list_members")
    fun observeAllMembers(): Flow<List<ListMemberEntity>>

    @Query("SELECT * FROM list_members WHERE listId = :listId AND LOWER(userEmail) = LOWER(:userEmail) LIMIT 1")
    suspend fun getMember(listId: String, userEmail: String): ListMemberEntity?

    // --- Invitations ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvitation(invitation: ListInvitationEntity)

    @Query("UPDATE list_invitations SET status = :status WHERE id = :invitationId")
    suspend fun updateInvitationStatus(invitationId: String, status: String)

    @Query("SELECT * FROM list_invitations WHERE LOWER(inviteeEmail) = LOWER(:email) AND status = 'PENDING' ORDER BY createdAt DESC")
    fun observePendingInvitations(email: String): Flow<List<ListInvitationEntity>>

    @Query("SELECT * FROM list_invitations WHERE listId = :listId ORDER BY createdAt DESC")
    fun observeInvitationsForList(listId: String): Flow<List<ListInvitationEntity>>

    @Query("SELECT * FROM list_invitations WHERE id = :invitationId LIMIT 1")
    suspend fun getInvitationById(invitationId: String): ListInvitationEntity?

    // --- Shopping Items ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ShoppingItemEntity)

    @Update
    suspend fun updateItem(item: ShoppingItemEntity)

    @Query("DELETE FROM shopping_items WHERE id = :itemId")
    suspend fun deleteItem(itemId: String)

    @Query("DELETE FROM shopping_items WHERE listId = :listId AND isPurchased = 1")
    suspend fun clearPurchasedItems(listId: String)

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY isPurchased ASC, category ASC, createdAt DESC")
    fun observeItemsForList(listId: String): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items")
    fun observeAllItems(): Flow<List<ShoppingItemEntity>>

    // --- Pantry / In-Stock ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPantryItem(item: PantryItemEntity)

    @Update
    suspend fun updatePantryItem(item: PantryItemEntity)

    @Query("DELETE FROM pantry_items WHERE id = :itemId")
    suspend fun deletePantryItem(itemId: String)

    @Query("SELECT * FROM pantry_items WHERE LOWER(ownerEmail) = LOWER(:email) ORDER BY stockStatus DESC, updatedAt DESC")
    fun observePantryForUser(email: String): Flow<List<PantryItemEntity>>

    // --- Activity Logs ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(log: ActivityLogEntity)

    @Query("SELECT * FROM activity_logs WHERE listId = :listId ORDER BY createdAt DESC LIMIT 30")
    fun observeActivitiesForList(listId: String): Flow<List<ActivityLogEntity>>
}
