package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.InvoiceRepository
import com.example.ui.EditorTab
import com.example.ui.InvoiceViewModel
import com.example.ui.components.UserProfilePill
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.IceBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Red500
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicrMainScreen(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String,
    widthSizeClass: WindowWidthSizeClass,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: InvoiceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                InvoiceViewModel(
                    repository = InvoiceRepository(db),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                )
            }
        },
    )

    val invoice by viewModel.currentInvoice.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val savedState by viewModel.savedInvoices.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var lastEventIsError by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            lastEventIsError = event.isError
            snackbarHostState.showSnackbar(event.message)
        }
    }

    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded

    // Back from secondary tabs returns to Business tab on compact/medium layouts
    if (!isExpanded && activeTab != EditorTab.BUSINESS) {
        BackHandler { viewModel.selectTab(EditorTab.BUSINESS) }
    }

    val handleSignOut: () -> Unit = {
        signOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = onSignedOut,
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = Slate50,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (lastEventIsError) Red500 else Slate900,
                    contentColor = PureWhite,
                    shape = RoundedCornerShape(10.dp),
                )
            }
        },
        topBar = {
            if (!isExpanded) {
                Surface(color = PureWhite) {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = PureWhite,
                                titleContentColor = DeepNavy,
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(IceBlue),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = RoyalBlue,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = DeepNavy,
                                        maxLines = 1,
                                    )
                                }
                            },
                            actions = {
                                UserProfilePill(
                                    bizName = profile.bizName,
                                    email = profile.email.ifBlank { userEmail },
                                    onSignOut = handleSignOut,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            },
                        )
                        HorizontalDivider(color = Slate200)
                    }
                }
            }
        },
        bottomBar = {
            if (!isExpanded) {
                Surface(color = PureWhite, shadowElevation = 4.dp) {
                    Column {
                        HorizontalDivider(color = Slate200)
                        EditorActionFooter(
                            isSaving = isSaving,
                            onDemoData = { viewModel.loadDemoData() },
                            onClear = { showResetDialog = true },
                            onSave = { viewModel.saveCurrentInvoice() },
                        )
                        HorizontalDivider(color = Slate200)
                        NavigationBar(
                            containerColor = PureWhite,
                            tonalElevation = 0.dp,
                        ) {
                            compactNavItems().forEach { item ->
                                val selected = activeTab == item.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = RoyalBlue,
                                        selectedTextColor = RoyalBlue,
                                        indicatorColor = IceBlue,
                                        unselectedIconColor = Slate500,
                                        unselectedTextColor = Slate500,
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${item.tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        if (isExpanded) {
            // Canonical side-by-side layout matching the original desktop Invoicr workspace
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                // Left Editor Sidebar
                Surface(
                    modifier = Modifier
                        .width(420.dp)
                        .fillMaxHeight(),
                    color = PureWhite,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(IceBlue),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = RoyalBlue,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = DeepNavy,
                                    )
                                }
                                UserProfilePill(
                                    bizName = profile.bizName,
                                    email = profile.email.ifBlank { userEmail },
                                    onSignOut = handleSignOut,
                                )
                            }
                            Text(
                                text = stringResource(R.string.app_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500,
                            )
                        }

                        val sidebarTabs = remember {
                            listOf(
                                NavItem(EditorTab.BUSINESS, "Business", Icons.Rounded.Work, Icons.Outlined.WorkOutline),
                                NavItem(EditorTab.CLIENT, "Client", Icons.Rounded.Person, Icons.Outlined.Person),
                                NavItem(EditorTab.ITEMS, "Items", Icons.Rounded.FormatListNumbered, Icons.Outlined.FormatListNumbered),
                                NavItem(EditorTab.SAVED, "Saved", Icons.Rounded.FolderOpen, Icons.Outlined.FolderOpen),
                            )
                        }
                        val selectedSidebarIndex = sidebarTabs.indexOfFirst { it.tab == activeTab }.coerceAtLeast(0)

                        TabRow(
                            selectedTabIndex = selectedSidebarIndex,
                            containerColor = Slate50,
                            contentColor = RoyalBlue,
                        ) {
                            sidebarTabs.forEach { item ->
                                val selected = activeTab == item.tab || (activeTab == EditorTab.PREVIEW && item.tab == EditorTab.BUSINESS)
                                Tab(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    text = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    selectedContentColor = RoyalBlue,
                                    unselectedContentColor = Slate500,
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            when (activeTab) {
                                EditorTab.CLIENT -> ClientTab(
                                    invoice = invoice,
                                    onUpdateInvoice = viewModel::updateInvoice,
                                )
                                EditorTab.ITEMS -> ItemsTab(
                                    invoice = invoice,
                                    onAddItem = viewModel::addItem,
                                    onRemoveItem = viewModel::removeItem,
                                    onClearAllItems = viewModel::clearAllItems,
                                    onUpdateInvoice = viewModel::updateInvoice,
                                )
                                EditorTab.SAVED -> SavedTab(
                                    state = savedState,
                                    onSelectInvoice = viewModel::loadInvoiceIntoEditor,
                                    onDeleteInvoice = viewModel::deleteSavedInvoice,
                                )
                                EditorTab.BUSINESS, EditorTab.PREVIEW -> BusinessTab(
                                    invoice = invoice,
                                    onUpdateInvoice = viewModel::updateInvoice,
                                    onShowMessage = viewModel::emitMessage,
                                )
                            }
                        }

                        HorizontalDivider(color = Slate200)
                        EditorActionFooter(
                            isSaving = isSaving,
                            onDemoData = { viewModel.loadDemoData() },
                            onClear = { showResetDialog = true },
                            onSave = { viewModel.saveCurrentInvoice() },
                        )
                    }
                }

                VerticalDivider(color = Slate200)

                // Right Live Preview Viewport
                InvoicePreviewPane(
                    invoice = invoice,
                    onShowMessage = viewModel::emitMessage,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            // Compact / Medium single-pane tabbed content
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(Slate50),
            ) {
                when (activeTab) {
                    EditorTab.BUSINESS -> BusinessTab(
                        invoice = invoice,
                        onUpdateInvoice = viewModel::updateInvoice,
                        onShowMessage = viewModel::emitMessage,
                    )
                    EditorTab.CLIENT -> ClientTab(
                        invoice = invoice,
                        onUpdateInvoice = viewModel::updateInvoice,
                    )
                    EditorTab.ITEMS -> ItemsTab(
                        invoice = invoice,
                        onAddItem = viewModel::addItem,
                        onRemoveItem = viewModel::removeItem,
                        onClearAllItems = viewModel::clearAllItems,
                        onUpdateInvoice = viewModel::updateInvoice,
                    )
                    EditorTab.PREVIEW -> InvoicePreviewPane(
                        invoice = invoice,
                        onShowMessage = viewModel::emitMessage,
                    )
                    EditorTab.SAVED -> SavedTab(
                        state = savedState,
                        onSelectInvoice = viewModel::loadInvoiceIntoEditor,
                        onDeleteInvoice = viewModel::deleteSavedInvoice,
                    )
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.dialog_reset_form_title)) },
            text = { Text(stringResource(R.string.dialog_reset_form_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetCurrentForm()
                    }
                ) {
                    Text(stringResource(R.string.action_clear), color = Red500)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun EditorActionFooter(
    isSaving: Boolean,
    onDemoData: () -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureWhite)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onDemoData,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Slate200),
            modifier = Modifier
                .height(48.dp)
                .testTag("demo_data_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = stringResource(R.string.action_demo_data),
                tint = Slate900,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = "Demo",
                color = Slate900,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }

        OutlinedButton(
            onClick = onClear,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Slate200),
            modifier = Modifier
                .height(48.dp)
                .testTag("reset_form_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.action_clear),
                tint = Slate900,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = stringResource(R.string.action_clear),
                color = Slate900,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }

        Button(
            onClick = onSave,
            enabled = !isSaving,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RoyalBlue,
                contentColor = PureWhite,
            ),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("save_invoice_button"),
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = PureWhite,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = "Save",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

private data class NavItem(
    val tab: EditorTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
private fun compactNavItems(): List<NavItem> = listOf(
    NavItem(EditorTab.BUSINESS, stringResource(R.string.tab_business), Icons.Rounded.Work, Icons.Outlined.WorkOutline),
    NavItem(EditorTab.CLIENT, stringResource(R.string.tab_client), Icons.Rounded.Person, Icons.Outlined.Person),
    NavItem(EditorTab.ITEMS, stringResource(R.string.tab_items), Icons.Rounded.FormatListNumbered, Icons.Outlined.FormatListNumbered),
    NavItem(EditorTab.PREVIEW, stringResource(R.string.tab_preview), Icons.Rounded.Description, Icons.Outlined.Description),
    NavItem(EditorTab.SAVED, stringResource(R.string.tab_saved), Icons.Rounded.FolderOpen, Icons.Outlined.FolderOpen),
)
