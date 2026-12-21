package com.sallapro.app.data.repository

import android.content.Context
import com.sallapro.app.data.catalog.GroceryCatalog
import com.sallapro.app.data.cloud.FirebaseSyncManager
import com.sallapro.app.data.local.SallaDao
import com.sallapro.app.data.model.ActivityLogEntity
import com.sallapro.app.data.model.InvitationStatus
import com.sallapro.app.data.model.ListInvitationEntity
import com.sallapro.app.data.model.ListMemberEntity
import com.sallapro.app.data.model.MemberRole
import com.sallapro.app.data.model.PantryItemEntity
import com.sallapro.app.data.model.ShoppingItemEntity
import com.sallapro.app.data.model.ShoppingListEntity
import com.sallapro.app.data.model.StockStatus
import com.sallapro.app.data.model.UserEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.util.UUID

class SallaRepository(
    context: Context,
    private val dao: SallaDao,
    private val cloud: FirebaseSyncManager
) {
    private val prefs = context.getSharedPreferences("sallapro_session", Context.MODE_PRIVATE)

    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    val isCloudEnabled: Boolean get() = cloud.isCloudEnabled

    suspend fun restoreSession() {
        val savedEmail = prefs.getString("current_user_email", null) ?: return
        val user = dao.getUserByEmail(savedEmail)
        if (user != null) {
            _currentUser.value = user
            cloud.startRealtimeSync(user.email)
        }
    }

    suspend fun register(displayName: String, email: String, password: String): Result<UserEntity> {
        val cleanName = displayName.trim()
        val cleanEmail = email.trim().lowercase()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("يرجى إدخال الاسم (حرفين على الأقل)"))
        }
        if (!PasswordHasher.isValidEmail(cleanEmail)) {
            return Result.failure(IllegalArgumentException("صيغة البريد الإلكتروني غير صحيحة"))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("كلمة المرور يجب أن تكون 6 أحرف على الأقل"))
        }

        val existing = dao.getUserByEmail(cleanEmail)
        if (existing != null) {
            return Result.failure(IllegalArgumentException("هذا البريد الإلكتروني مسجل مسبقاً"))
        }

        val userId = if (cloud.isCloudEnabled) {
            val cloudRes = cloud.registerWithEmail(cleanEmail, password, cleanName)
            cloudRes.getOrElse { return Result.failure(it) }
        } else {
            UUID.randomUUID().toString()
        }

        val avatarColors = listOf(0xFF0F766E, 0xFF1D4ED8, 0xFF7E22CE, 0xFFB45309, 0xFFBE123C)
        val user = UserEntity(
            id = userId,
            email = cleanEmail,
            displayName = cleanName,
            passwordHash = PasswordHasher.hashPassword(password),
            avatarColorHex = avatarColors[(cleanEmail.hashCode() and 0x7FFFFFFF) % avatarColors.size]
        )
        dao.insertUser(user)
        saveSession(user)
        seedStarterDataIfEmpty(user)
        return Result.success(user)
    }

    suspend fun login(email: String, password: String): Result<UserEntity> {
        val cleanEmail = email.trim().lowercase()
        if (!PasswordHasher.isValidEmail(cleanEmail)) {
            return Result.failure(IllegalArgumentException("صيغة البريد الإلكتروني غير صحيحة"))
        }
        if (password.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال كلمة المرور"))
        }

        if (cloud.isCloudEnabled) {
            val cloudRes = cloud.signInWithEmail(cleanEmail, password)
            val (uid, name) = cloudRes.getOrElse {
                return Result.failure(IllegalArgumentException("بيانات الدخول غير صحيحة: ${it.localizedMessage}"))
            }
            val existing = dao.getUserByEmail(cleanEmail)
            val user = existing ?: UserEntity(
                id = uid,
                email = cleanEmail,
                displayName = name,
                passwordHash = PasswordHasher.hashPassword(password)
            ).also { dao.insertUser(it) }
            saveSession(user)
            return Result.success(user)
        }

        val localUser = dao.getUserByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("لا يوجد حساب مسجل بهذا البريد الإلكتروني"))
        if (!PasswordHasher.verifyPassword(password, localUser.passwordHash)) {
            return Result.failure(IllegalArgumentException("كلمة المرور غير صحيحة"))
        }
        saveSession(localUser)
        return Result.success(localUser)
    }

    suspend fun resetPassword(email: String): Result<String> {
        val cleanEmail = email.trim().lowercase()
        if (!PasswordHasher.isValidEmail(cleanEmail)) {
            return Result.failure(IllegalArgumentException("يرجى إدخال بريد إلكتروني صحيح"))
        }
        return if (cloud.isCloudEnabled) {
            cloud.sendPasswordReset(cleanEmail).map {
                "تم إرسال رابط استعادة كلمة المرور إلى $cleanEmail"
            }
        } else {
            val exists = dao.getUserByEmail(cleanEmail) != null
            if (exists) {
                Result.success("تم إرسال رمز استعادة كلمة المرور (وضع محلي) إلى $cleanEmail")
            } else {
                Result.failure(IllegalArgumentException("لا يوجد حساب مسجل بهذا البريد"))
            }
        }
    }

    suspend fun switchToUser(email: String) {
        val user = dao.getUserByEmail(email) ?: return
        saveSession(user)
    }

    fun logout() {
        cloud.signOut()
        prefs.edit().remove("current_user_email").apply()
        _currentUser.value = null
    }

    private fun saveSession(user: UserEntity) {
        prefs.edit().putString("current_user_email", user.email).apply()
        _currentUser.value = user
        cloud.startRealtimeSync(user.email)
    }

    fun observeAllUsers(): Flow<List<UserEntity>> = dao.observeAllUsers()

    // --- Shopping Lists ---
    fun observeListsForCurrentUser(email: String): Flow<List<ShoppingListEntity>> =
        dao.observeListsForUser(email)

    fun observeList(listId: String): Flow<ShoppingListEntity?> = dao.observeListById(listId)

    fun observeAllItems(): Flow<List<ShoppingItemEntity>> = dao.observeAllItems()

    fun observeAllMembers(): Flow<List<ListMemberEntity>> = dao.observeAllMembers()

    suspend fun createList(
        name: String,
        storeName: String,
        storeEmoji: String,
        storePhotoUri: String?,
        colorHex: Long,
        budgetLimit: Double
    ): Result<ShoppingListEntity> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("يرجى تسجيل الدخول"))
        if (name.isBlank()) return Result.failure(IllegalArgumentException("يرجى إدخال اسم القائمة"))

        val listId = UUID.randomUUID().toString()
        val list = ShoppingListEntity(
            id = listId,
            name = name.trim(),
            storeName = storeName.trim().ifBlank { name.trim() },
            storeEmoji = storeEmoji.ifBlank { "🛒" },
            storePhotoUri = storePhotoUri,
            colorHex = colorHex,
            ownerId = user.id,
            ownerName = user.displayName,
            inviteCode = PasswordHasher.generateInviteCode(),
            budgetLimit = budgetLimit.coerceAtLeast(0.0)
        )
        val ownerMember = ListMemberEntity(
            listId = listId,
            userId = user.id,
            userEmail = user.email,
            userName = user.displayName,
            role = MemberRole.OWNER.name
        )
        dao.insertList(list)
        dao.insertMember(ownerMember)
        cloud.syncListUp(list, listOf(user.email))
        cloud.syncMemberUp(ownerMember)
        logActivity(listId, user, "أنشأ القائمة", list.name)
        return Result.success(list)
    }

    suspend fun deleteList(listId: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        val member = dao.getMember(listId, user.email)
        if (member?.role != MemberRole.OWNER.name) {
            return Result.failure(IllegalArgumentException("فقط مالك القائمة يمكنه حذفها"))
        }
        dao.deleteList(listId)
        cloud.deleteListCloud(listId)
        return Result.success(Unit)
    }

    // --- Items ---
    fun observeItems(listId: String): Flow<List<ShoppingItemEntity>> = dao.observeItemsForList(listId)

    suspend fun addItem(
        listId: String,
        name: String,
        category: String?,
        quantity: Double,
        unit: String,
        estimatedPrice: Double,
        photoUri: String?,
        emoji: String?,
        notes: String
    ): Result<ShoppingItemEntity> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        if (name.isBlank()) return Result.failure(IllegalArgumentException("يرجى إدخال اسم المنتج"))

        val member = dao.getMember(listId, user.email)
        if (member?.role == MemberRole.SHOPPER.name) {
            return Result.failure(IllegalArgumentException("صلاحيتك (متسوق) تتيح الشطب فقط"))
        }

        val (detectedCat, detectedEmoji) = GroceryCatalog.detectCategoryAndEmoji(name)
        val item = ShoppingItemEntity(
            id = UUID.randomUUID().toString(),
            listId = listId,
            name = name.trim(),
            category = category?.takeIf { it.isNotBlank() } ?: detectedCat,
            quantity = quantity.coerceAtLeast(0.1),
            unit = unit.ifBlank { "حبة" },
            estimatedPrice = estimatedPrice.coerceAtLeast(0.0),
            photoUri = photoUri?.takeIf { it.isNotBlank() },
            emoji = emoji?.takeIf { it.isNotBlank() } ?: detectedEmoji,
            notes = notes.trim(),
            isPurchased = false,
            addedByEmail = user.email,
            addedByName = user.displayName
        )
        dao.insertItem(item)
        touchList(listId)
        cloud.syncItemUp(item)
        logActivity(listId, user, "أضاف", item.name)
        return Result.success(item)
    }

    suspend fun toggleItemPurchased(item: ShoppingItemEntity) {
        val user = _currentUser.value ?: return
        val newPurchased = !item.isPurchased
        val updated = item.copy(
            isPurchased = newPurchased,
            purchasedByName = if (newPurchased) user.displayName else null,
            updatedAt = System.currentTimeMillis()
        )
        dao.updateItem(updated)
        touchList(item.listId)
        cloud.syncItemUp(updated)
        logActivity(
            item.listId,
            user,
            if (newPurchased) "اشترى" else "أعاد للقائمة",
            item.name
        )
    }

    suspend fun updateItem(item: ShoppingItemEntity): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        val member = dao.getMember(item.listId, user.email)
        if (member?.role == MemberRole.SHOPPER.name) {
            return Result.failure(IllegalArgumentException("صلاحيتك (متسوق) لا تتيح تعديل المنتجات"))
        }
        val updated = item.copy(updatedAt = System.currentTimeMillis())
        dao.updateItem(updated)
        touchList(item.listId)
        cloud.syncItemUp(updated)
        logActivity(item.listId, user, "عدّل", item.name)
        return Result.success(Unit)
    }

    suspend fun deleteItem(item: ShoppingItemEntity): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        val member = dao.getMember(item.listId, user.email)
        if (member?.role == MemberRole.SHOPPER.name) {
            return Result.failure(IllegalArgumentException("صلاحيتك (متسوق) لا تتيح حذف المنتجات"))
        }
        dao.deleteItem(item.id)
        touchList(item.listId)
        cloud.deleteItemCloud(item.listId, item.id)
        logActivity(item.listId, user, "حذف", item.name)
        return Result.success(Unit)
    }

    suspend fun clearPurchased(listId: String) {
        val user = _currentUser.value ?: return
        dao.clearPurchasedItems(listId)
        touchList(listId)
        logActivity(listId, user, "أفرغ المشتريات المكتملة", "")
    }

    // --- Sharing, Members & Invitations ---
    fun observeMembers(listId: String): Flow<List<ListMemberEntity>> = dao.observeMembersForList(listId)

    fun observePendingInvitations(email: String): Flow<List<ListInvitationEntity>> =
        dao.observePendingInvitations(email)

    fun observeInvitationsForList(listId: String): Flow<List<ListInvitationEntity>> =
        dao.observeInvitationsForList(listId)

    suspend fun inviteByEmail(
        listId: String,
        inviteeEmail: String,
        role: MemberRole
    ): Result<ListInvitationEntity> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        val cleanEmail = inviteeEmail.trim().lowercase()
        if (!PasswordHasher.isValidEmail(cleanEmail)) {
            return Result.failure(IllegalArgumentException("يرجى إدخال بريد إلكتروني صحيح للشخص المدعو"))
        }
        if (cleanEmail == user.email.lowercase()) {
            return Result.failure(IllegalArgumentException("لا يمكنك دعوة نفسك"))
        }
        val list = dao.getListById(listId)
            ?: return Result.failure(IllegalArgumentException("القائمة غير موجودة"))
        val existingMember = dao.getMember(listId, cleanEmail)
        if (existingMember != null) {
            return Result.failure(IllegalArgumentException("هذا الشخص عضو بالفعل في القائمة"))
        }

        val invitation = ListInvitationEntity(
            id = UUID.randomUUID().toString(),
            listId = list.id,
            listName = list.name,
            storeName = list.storeName,
            inviterEmail = user.email,
            inviterName = user.displayName,
            inviteeEmail = cleanEmail,
            role = role.name,
            status = InvitationStatus.PENDING.name,
            inviteCode = list.inviteCode
        )
        dao.insertInvitation(invitation)
        cloud.syncInvitationUp(invitation)
        logActivity(listId, user, "أرسل دعوة إلى", cleanEmail)
        return Result.success(invitation)
    }

    suspend fun acceptInvitation(invitationId: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        val inv = dao.getInvitationById(invitationId)
            ?: return Result.failure(IllegalArgumentException("الدعوة غير موجودة"))

        dao.updateInvitationStatus(inv.id, InvitationStatus.ACCEPTED.name)
        val member = ListMemberEntity(
            listId = inv.listId,
            userId = user.id,
            userEmail = user.email,
            userName = user.displayName,
            role = inv.role
        )
        dao.insertMember(member)
        cloud.syncMemberUp(member)
        cloud.syncInvitationUp(inv.copy(status = InvitationStatus.ACCEPTED.name))

        val list = dao.getListById(inv.listId)
        if (list != null) {
            val allMembers = dao.observeMembersForList(inv.listId).first().map { it.userEmail }
            cloud.syncListUp(list, allMembers)
        }
        logActivity(inv.listId, user, "انضم للقائمة", "")
        return Result.success(Unit)
    }

    suspend fun declineInvitation(invitationId: String) {
        val inv = dao.getInvitationById(invitationId) ?: return
        dao.updateInvitationStatus(inv.id, InvitationStatus.DECLINED.name)
        cloud.syncInvitationUp(inv.copy(status = InvitationStatus.DECLINED.name))
    }

    suspend fun joinByInviteCode(code: String): Result<ShoppingListEntity> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        val cleanCode = code.trim().uppercase()
        if (cleanCode.length < 4) {
            return Result.failure(IllegalArgumentException("يرجى إدخال كود دعوة صحيح"))
        }
        val list = dao.getListByInviteCode(cleanCode)
            ?: return Result.failure(IllegalArgumentException("لم يتم العثور على قائمة بهذا الكود"))

        val existing = dao.getMember(list.id, user.email)
        if (existing != null) {
            return Result.failure(IllegalArgumentException("أنت عضو بالفعل في قائمة (${list.name})"))
        }
        val member = ListMemberEntity(
            listId = list.id,
            userId = user.id,
            userEmail = user.email,
            userName = user.displayName,
            role = MemberRole.EDITOR.name
        )
        dao.insertMember(member)
        cloud.syncMemberUp(member)
        val allMembers = dao.observeMembersForList(list.id).first().map { it.userEmail }
        cloud.syncListUp(list, allMembers)
        logActivity(list.id, user, "انضم عبر الكود", cleanCode)
        return Result.success(list)
    }

    suspend fun updateMemberRole(listId: String, targetEmail: String, newRole: MemberRole): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        val caller = dao.getMember(listId, user.email)
        if (caller?.role != MemberRole.OWNER.name) {
            return Result.failure(IllegalArgumentException("فقط مالك القائمة يمكنه تعديل الصلاحيات"))
        }
        dao.updateMemberRole(listId, targetEmail, newRole.name)
        dao.getMember(listId, targetEmail)?.let { cloud.syncMemberUp(it) }
        logActivity(listId, user, "غيّر صلاحية $targetEmail إلى", newRole.labelAr)
        return Result.success(Unit)
    }

    suspend fun removeMember(listId: String, targetEmail: String): Result<Unit> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        val caller = dao.getMember(listId, user.email)
        if (caller?.role != MemberRole.OWNER.name && user.email.lowercase() != targetEmail.lowercase()) {
            return Result.failure(IllegalArgumentException("لا تملك صلاحية إزالة هذا العضو"))
        }
        dao.removeMember(listId, targetEmail)
        logActivity(listId, user, "أزال العضو", targetEmail)
        return Result.success(Unit)
    }

    // --- Pantry (In-Stock Home Inventory) ---
    fun observePantry(email: String): Flow<List<PantryItemEntity>> = dao.observePantryForUser(email)

    suspend fun addPantryItem(
        name: String,
        category: String?,
        quantity: Double,
        unit: String,
        status: StockStatus,
        photoUri: String?,
        notes: String
    ): Result<PantryItemEntity> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("غير مسجل"))
        if (name.isBlank()) return Result.failure(IllegalArgumentException("يرجى إدخال اسم الصنف"))
        val (detectedCat, detectedEmoji) = GroceryCatalog.detectCategoryAndEmoji(name)
        val item = PantryItemEntity(
            id = UUID.randomUUID().toString(),
            ownerEmail = user.email,
            name = name.trim(),
            category = category?.takeIf { it.isNotBlank() } ?: detectedCat,
            quantity = quantity.coerceAtLeast(0.0),
            unit = unit.ifBlank { "حبة" },
            stockStatus = status.name,
            photoUri = photoUri,
            emoji = detectedEmoji,
            notes = notes.trim()
        )
        dao.insertPantryItem(item)
        cloud.syncPantryUp(item)
        return Result.success(item)
    }

    suspend fun updatePantryStatus(item: PantryItemEntity, newStatus: StockStatus) {
        val updated = item.copy(stockStatus = newStatus.name, updatedAt = System.currentTimeMillis())
        dao.updatePantryItem(updated)
        cloud.syncPantryUp(updated)
    }

    suspend fun deletePantryItem(itemId: String) {
        dao.deletePantryItem(itemId)
    }

    suspend fun movePantryItemToList(pantryItem: PantryItemEntity, targetListId: String): Result<ShoppingItemEntity> {
        return addItem(
            listId = targetListId,
            name = pantryItem.name,
            category = pantryItem.category,
            quantity = if (pantryItem.quantity > 0) pantryItem.quantity else 1.0,
            unit = pantryItem.unit,
            estimatedPrice = 0.0,
            photoUri = pantryItem.photoUri,
            emoji = pantryItem.emoji,
            notes = "من المخزون المنزلي"
        )
    }

    // --- Activity Logs ---
    fun observeActivities(listId: String): Flow<List<ActivityLogEntity>> =
        dao.observeActivitiesForList(listId)

    private suspend fun logActivity(listId: String, actor: UserEntity, action: String, itemName: String) {
        val log = ActivityLogEntity(
            id = UUID.randomUUID().toString(),
            listId = listId,
            actorName = actor.displayName,
            actorEmail = actor.email,
            action = action,
            itemName = itemName
        )
        dao.insertActivity(log)
        cloud.syncActivityUp(log)
    }

    private suspend fun touchList(listId: String) {
        val list = dao.getListById(listId) ?: return
        dao.updateList(list.copy(updatedAt = System.currentTimeMillis()))
    }

    private suspend fun seedStarterDataIfEmpty(user: UserEntity) {
        val existingLists = dao.observeListsForUser(user.email).first()
        if (existingLists.isNotEmpty()) return

        // Create a welcoming starter list for Panda Supermarket
        val listRes = createList(
            name = "مقاضي الأسبوع",
            storeName = "بنده",
            storeEmoji = "🐼",
            storePhotoUri = null,
            colorHex = 0xFF0F766E,
            budgetLimit = 350.0
        )
        val starterList = listRes.getOrNull() ?: return
        val starterItems = listOf(
            Triple("حليب طازج", 2.0 to "لتر", 15.0),
            Triple("طماطم", 2.0 to "كيلو", 14.0),
            Triple("خبز توست بر", 1.0 to "كيس", 6.5),
            Triple("صدور دجاج", 1.0 to "كيلو", 34.0),
            Triple("بيض بلدي", 1.0 to "كرتون", 22.0)
        )
        for ((name, qtyUnit, price) in starterItems) {
            addItem(
                listId = starterList.id,
                name = name,
                category = null,
                quantity = qtyUnit.first,
                unit = qtyUnit.second,
                estimatedPrice = price,
                photoUri = null,
                emoji = null,
                notes = ""
            )
        }

        // Seed home pantry items so In-Stock feature is immediately clear
        addPantryItem("أرز بسمتي", "المعلبات والحبوب", 1.0, "كيس", StockStatus.IN_STOCK, null, "متوفر 5 كيلو")
        addPantryItem("زيت زيتون بكر", "المعلبات والحبوب", 1.0, "عبوة", StockStatus.LOW, null, "بقي الربع فقط")
        addPantryItem("قهوة عربية", "المشروبات", 0.0, "كيس", StockStatus.OUT_OF_STOCK, null, "تحتاج شراء قريباً")
    }
}
