package com.sallapro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sallapro.app.ui.SallaViewModel
import com.sallapro.app.ui.screens.AuthScreen
import com.sallapro.app.ui.screens.InvitationsScreen
import com.sallapro.app.ui.screens.ListDetailScreen
import com.sallapro.app.ui.screens.ListsScreen
import com.sallapro.app.ui.screens.PantryScreen
import com.sallapro.app.ui.screens.ProfileScreen
import com.sallapro.app.ui.theme.SallaProTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: SallaViewModel = viewModel()
            val darkPref by viewModel.isDarkTheme.collectAsState()
            val effectiveDark = darkPref ?: isSystemInDarkTheme()
            SallaProTheme(darkTheme = effectiveDark) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SallaProApp(
                        viewModel = viewModel,
                        isDarkTheme = effectiveDark,
                        onToggleTheme = { viewModel.toggleDarkTheme(effectiveDark) }
                    )
                }
            }
        }
    }
}

@Composable
fun SallaProApp(
    viewModel: SallaViewModel = viewModel(),
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val allUsers by viewModel.allUsers.collectAsState()
    val shoppingLists by viewModel.shoppingLists.collectAsState()
    val pendingInvitations by viewModel.pendingInvitations.collectAsState()
    val pantryItems by viewModel.pantryItems.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val message by viewModel.message.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var openedListId by remember { mutableStateOf<String?>(null) }

    if (currentUser == null) {
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                AuthScreen(
                    isLoading = isLoading,
                    isCloudEnabled = viewModel.isCloudEnabled,
                    savedUsers = allUsers,
                    onRegister = viewModel::register,
                    onLogin = viewModel::login,
                    onResetPassword = viewModel::resetPassword,
                    onQuickSwitchUser = viewModel::switchUser
                )
            }
        }
        return
    }

    val user = currentUser!!

    if (openedListId != null) {
        val listId = openedListId!!
        val list by viewModel.observeList(listId).collectAsState(initial = null)
        val items by viewModel.observeItems(listId).collectAsState(initial = emptyList())
        val members by viewModel.observeMembers(listId).collectAsState(initial = emptyList())
        val listInvitations by viewModel.observeInvitationsForList(listId).collectAsState(initial = emptyList())
        val activities by viewModel.observeActivities(listId).collectAsState(initial = emptyList())

        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                ListDetailScreen(
                    list = list,
                    currentUserEmail = user.email,
                    items = items,
                    members = members,
                    invitations = listInvitations,
                    activities = activities,
                    onBack = { openedListId = null },
                    onAddItem = { name, cat, qty, unit, price, photo, emoji, notes ->
                        viewModel.addItem(listId, name, cat, qty, unit, price, photo, emoji, notes)
                    },
                    onToggleItem = viewModel::toggleItemPurchased,
                    onDeleteItem = viewModel::deleteItem,
                    onClearPurchased = { viewModel.clearPurchased(listId) },
                    onDeleteList = {
                        viewModel.deleteList(listId) { openedListId = null }
                    },
                    onInviteByEmail = { email, role -> viewModel.inviteByEmail(listId, email, role) },
                    onUpdateMemberRole = { email, role -> viewModel.updateMemberRole(listId, email, role) },
                    onRemoveMember = { email -> viewModel.removeMember(listId, email) }
                )
            }
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
        bottomBar = {
            androidx.compose.material3.Surface(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant
                ),
                shadowElevation = 6.dp
            ) {
                NavigationBar(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.ShoppingCart, contentDescription = null) },
                        label = { Text("القوائم") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Inventory2, contentDescription = null) },
                        label = { Text("المخزون") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (pendingInvitations.isNotEmpty()) {
                                        Badge { Text("${pendingInvitations.size}") }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Mail, contentDescription = null)
                            }
                        },
                        label = { Text("الدعوات") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.Person, contentDescription = null) },
                        label = { Text("حسابي") }
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> ListsScreen(
                    userName = user.displayName,
                    lists = shoppingLists,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onOpenList = { openedListId = it },
                    onCreateList = viewModel::createList,
                    onJoinByCode = viewModel::joinByInviteCode
                )
                1 -> PantryScreen(
                    pantryItems = pantryItems,
                    availableLists = shoppingLists,
                    onAddPantryItem = { name, cat, qty, unit, status, notes ->
                        viewModel.addPantryItem(name, cat, qty, unit, status, null, notes)
                    },
                    onUpdateStatus = viewModel::updatePantryStatus,
                    onDeleteItem = viewModel::deletePantryItem,
                    onMoveToList = viewModel::movePantryToList
                )
                2 -> InvitationsScreen(
                    invitations = pendingInvitations,
                    onAccept = viewModel::acceptInvitation,
                    onDecline = viewModel::declineInvitation,
                    onJoinByCode = viewModel::joinByInviteCode
                )
                3 -> ProfileScreen(
                    currentUser = user,
                    allUsers = allUsers,
                    isCloudEnabled = viewModel.isCloudEnabled,
                    onSwitchUser = {
                        openedListId = null
                        viewModel.switchUser(it)
                    },
                    onLogout = {
                        openedListId = null
                        viewModel.logout()
                    }
                )
            }
        }
    }
}
