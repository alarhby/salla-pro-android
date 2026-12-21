package com.sallapro.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sallapro.app.SallaProApplication
import com.sallapro.app.data.model.ActivityLogEntity
import com.sallapro.app.data.model.ListInvitationEntity
import com.sallapro.app.data.model.ListMemberEntity
import com.sallapro.app.data.model.MemberRole
import com.sallapro.app.data.model.PantryItemEntity
import com.sallapro.app.data.model.ShoppingItemEntity
import com.sallapro.app.data.model.ShoppingListEntity
import com.sallapro.app.data.model.StockStatus
import com.sallapro.app.data.model.UserEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShoppingListSummary(
    val list: ShoppingListEntity,
    val totalItems: Int,
    val purchasedItems: Int,
    val estimatedTotal: Double,
    val members: List<ListMemberEntity>
)

@OptIn(ExperimentalCoroutinesApi::class)
class SallaViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as SallaProApplication).repository
    private val themePrefs = application.getSharedPreferences("sallapro_ui_prefs", android.content.Context.MODE_PRIVATE)

    private val _isDarkTheme = MutableStateFlow(
        if (themePrefs.contains("dark_mode")) themePrefs.getBoolean("dark_mode", false) else null
    )
    val isDarkTheme: StateFlow<Boolean?> = _isDarkTheme.asStateFlow()

    fun toggleDarkTheme(currentlyDark: Boolean) {
        val next = !currentlyDark
        _isDarkTheme.value = next
        themePrefs.edit().putBoolean("dark_mode", next).apply()
    }

    val currentUser: StateFlow<UserEntity?> = repo.currentUser
    val isCloudEnabled: Boolean get() = repo.isCloudEnabled

    val allUsers: StateFlow<List<UserEntity>> = repo.observeAllUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val shoppingLists: StateFlow<List<ShoppingListSummary>> = currentUser
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(emptyList())
            } else {
                combine(
                    repo.observeListsForCurrentUser(user.email),
                    repo.observeAllItems(),
                    repo.observeAllMembers()
                ) { lists, items, members ->
                    val itemsByList = items.groupBy { it.listId }
                    val membersByList = members.groupBy { it.listId }
                    lists.map { list ->
                        val listItems = itemsByList[list.id].orEmpty()
                        ShoppingListSummary(
                            list = list,
                            totalItems = listItems.size,
                            purchasedItems = listItems.count { it.isPurchased },
                            estimatedTotal = listItems.sumOf { it.estimatedPrice },
                            members = membersByList[list.id].orEmpty()
                        )
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingInvitations: StateFlow<List<ListInvitationEntity>> = currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(emptyList()) else repo.observePendingInvitations(user.email)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pantryItems: StateFlow<List<PantryItemEntity>> = currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(emptyList()) else repo.observePantry(user.email)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repo.restoreSession()
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    private fun showMessage(msg: String) {
        _message.value = msg
    }

    // --- Auth ---
    fun register(name: String, email: String, password: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val res = repo.register(name, email, password)
            _isLoading.value = false
            res.onSuccess { showMessage("أهلاً بك يا ${it.displayName}!") }
                .onFailure { showMessage(it.message ?: "تعذر إنشاء الحساب") }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val res = repo.login(email, password)
            _isLoading.value = false
            res.onSuccess { showMessage("مرحباً بعودتك، ${it.displayName}") }
                .onFailure { showMessage(it.message ?: "تعذر تسجيل الدخول") }
        }
    }

    fun resetPassword(email: String) {
        viewModelScope.launch {
            val res = repo.resetPassword(email)
            res.onSuccess { showMessage(it) }
                .onFailure { showMessage(it.message ?: "تعذر إرسال رابط الاستعادة") }
        }
    }

    fun switchUser(email: String) {
        viewModelScope.launch {
            repo.switchToUser(email)
            showMessage("تم التبديل إلى الحساب: $email")
        }
    }

    fun logout() {
        repo.logout()
        showMessage("تم تسجيل الخروج")
    }

    // --- Lists ---
    fun observeList(listId: String): Flow<ShoppingListEntity?> = repo.observeList(listId)
    fun observeItems(listId: String): Flow<List<ShoppingItemEntity>> = repo.observeItems(listId)
    fun observeMembers(listId: String): Flow<List<ListMemberEntity>> = repo.observeMembers(listId)
    fun observeInvitationsForList(listId: String): Flow<List<ListInvitationEntity>> =
        repo.observeInvitationsForList(listId)
    fun observeActivities(listId: String): Flow<List<ActivityLogEntity>> = repo.observeActivities(listId)

    fun createList(
        name: String,
        storeName: String,
        storeEmoji: String,
        storePhotoUri: String?,
        colorHex: Long,
        budgetLimit: Double
    ) {
        viewModelScope.launch {
            repo.createList(name, storeName, storeEmoji, storePhotoUri, colorHex, budgetLimit)
                .onSuccess { showMessage("تم إنشاء قائمة (${it.name})") }
                .onFailure { showMessage(it.message ?: "تعذر إنشاء القائمة") }
        }
    }

    fun deleteList(listId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repo.deleteList(listId)
                .onSuccess {
                    showMessage("تم حذف القائمة")
                    onDeleted()
                }
                .onFailure { showMessage(it.message ?: "تعذر حذف القائمة") }
        }
    }

    // --- Items ---
    fun addItem(
        listId: String,
        name: String,
        category: String?,
        quantity: Double,
        unit: String,
        estimatedPrice: Double,
        photoUri: String?,
        emoji: String?,
        notes: String
    ) {
        viewModelScope.launch {
            repo.addItem(listId, name, category, quantity, unit, estimatedPrice, photoUri, emoji, notes)
                .onFailure { showMessage(it.message ?: "تعذر إضافة المنتج") }
        }
    }

    fun toggleItemPurchased(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repo.toggleItemPurchased(item)
        }
    }

    fun updateItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repo.updateItem(item)
                .onSuccess { showMessage("تم تحديث المنتج") }
                .onFailure { showMessage(it.message ?: "تعذر التحديث") }
        }
    }

    fun deleteItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repo.deleteItem(item)
                .onFailure { showMessage(it.message ?: "تعذر الحذف") }
        }
    }

    fun clearPurchased(listId: String) {
        viewModelScope.launch {
            repo.clearPurchased(listId)
            showMessage("تم تفريغ المشتريات المكتملة")
        }
    }

    // --- Sharing & Invitations ---
    fun inviteByEmail(listId: String, email: String, role: MemberRole) {
        viewModelScope.launch {
            repo.inviteByEmail(listId, email, role)
                .onSuccess { showMessage("تم إرسال الدعوة إلى ${it.inviteeEmail}") }
                .onFailure { showMessage(it.message ?: "تعذر إرسال الدعوة") }
        }
    }

    fun acceptInvitation(invitationId: String) {
        viewModelScope.launch {
            repo.acceptInvitation(invitationId)
                .onSuccess { showMessage("تم قبول الدعوة والانضمام للقائمة!") }
                .onFailure { showMessage(it.message ?: "تعذر قبول الدعوة") }
        }
    }

    fun declineInvitation(invitationId: String) {
        viewModelScope.launch {
            repo.declineInvitation(invitationId)
            showMessage("تم رفض الدعوة")
        }
    }

    fun joinByInviteCode(code: String) {
        viewModelScope.launch {
            repo.joinByInviteCode(code)
                .onSuccess { showMessage("انضممت بنجاح إلى قائمة (${it.name})!") }
                .onFailure { showMessage(it.message ?: "تعذر الانضمام") }
        }
    }

    fun updateMemberRole(listId: String, targetEmail: String, newRole: MemberRole) {
        viewModelScope.launch {
            repo.updateMemberRole(listId, targetEmail, newRole)
                .onSuccess { showMessage("تم تحديث صلاحية العضو") }
                .onFailure { showMessage(it.message ?: "تعذر تحديث الصلاحية") }
        }
    }

    fun removeMember(listId: String, targetEmail: String) {
        viewModelScope.launch {
            repo.removeMember(listId, targetEmail)
                .onSuccess { showMessage("تمت إزالة العضو من القائمة") }
                .onFailure { showMessage(it.message ?: "تعذر إزالة العضو") }
        }
    }

    // --- Pantry ---
    fun addPantryItem(
        name: String,
        category: String?,
        quantity: Double,
        unit: String,
        status: StockStatus,
        photoUri: String?,
        notes: String
    ) {
        viewModelScope.launch {
            repo.addPantryItem(name, category, quantity, unit, status, photoUri, notes)
                .onSuccess { showMessage("تمت إضافة (${it.name}) للمخزون") }
                .onFailure { showMessage(it.message ?: "تعذر الإضافة") }
        }
    }

    fun updatePantryStatus(item: PantryItemEntity, newStatus: StockStatus) {
        viewModelScope.launch {
            repo.updatePantryStatus(item, newStatus)
        }
    }

    fun deletePantryItem(itemId: String) {
        viewModelScope.launch {
            repo.deletePantryItem(itemId)
        }
    }

    fun movePantryToList(pantryItem: PantryItemEntity, targetListId: String) {
        viewModelScope.launch {
            repo.movePantryItemToList(pantryItem, targetListId)
                .onSuccess { showMessage("تم نقل (${pantryItem.name}) إلى قائمة التسوق") }
                .onFailure { showMessage(it.message ?: "تعذر النقل") }
        }
    }
}
