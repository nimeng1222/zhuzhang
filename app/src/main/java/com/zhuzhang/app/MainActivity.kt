package com.zhuzhang.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhuzhang.app.data.local.AttachmentOwnerType
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentType
import com.zhuzhang.app.data.local.ThemeMode
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.domain.ProjectSummary
import com.zhuzhang.app.domain.VendorSummary
import com.zhuzhang.app.ui.components.ConvertWishlistDialog
import com.zhuzhang.app.ui.components.DepositRefundDialog
import com.zhuzhang.app.ui.components.ProjectEditorScreen
import com.zhuzhang.app.ui.components.QuickRecordScreen
import com.zhuzhang.app.ui.components.RecordScreenRequest
import com.zhuzhang.app.ui.components.UpdateDialog
import com.zhuzhang.app.ui.screens.AttachmentGalleryScreen
import com.zhuzhang.app.ui.screens.HomeScreen
import com.zhuzhang.app.ui.screens.LedgerScreen
import com.zhuzhang.app.ui.screens.ProjectDetailScreen
import com.zhuzhang.app.ui.screens.ProjectsScreen
import com.zhuzhang.app.ui.screens.SettingsScreen
import com.zhuzhang.app.ui.screens.ShareReportPreviewScreen
import com.zhuzhang.app.ui.screens.StatsScreen
import com.zhuzhang.app.ui.screens.VendorDetailScreen
import com.zhuzhang.app.ui.screens.VendorEditorScreen
import com.zhuzhang.app.ui.screens.WishlistEditorScreen
import com.zhuzhang.app.ui.screens.WishlistScreen
import com.zhuzhang.app.ui.state.MainViewModel
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ZhuZhangApp

        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.factory(app.repository))
            ZhuZhangRootApp(viewModel = viewModel)
        }
    }
}

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("总览", Icons.Rounded.Home),
    PROJECTS("项目", Icons.Rounded.FolderCopy),
    WISHLIST("待购", Icons.Rounded.ShoppingBag),
    LEDGER("明细", Icons.AutoMirrored.Rounded.ReceiptLong),
    STATS("统计", Icons.Rounded.BarChart)
}

@Composable
private fun ZhuZhangRootApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var projectsRequestedSubTab by remember { mutableIntStateOf(-1) }
    var openProjectId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openVendorName by rememberSaveable { mutableStateOf<String?>(null) }

    // Full-screen pages layered cleanly (no swipe-to-dismiss sheets!)
    var recordScreenRequest by remember { mutableStateOf<RecordScreenRequest?>(null) }
    var projectEditorTarget by remember { mutableStateOf<Pair<Boolean, ProjectSummary?>>(false to null) }
    var vendorEditorTarget by remember { mutableStateOf<Pair<Boolean, VendorSummary?>>(false to null) }
    var newlyCreatedProjectIdForRecord by remember { mutableStateOf<Long?>(null) }
    var showGallery by remember { mutableStateOf(false) }
    var showShareReport by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    // Full-screen Wishlist editor & lightweight conversion/refund dialogs
    var wishlistEditorTarget by remember { mutableStateOf<Pair<Boolean, WishlistItemEntity?>>(false to null) }
    var convertingWishlistItem by remember { mutableStateOf<WishlistItemEntity?>(null) }
    var refundingDeposit by remember { mutableStateOf<PaymentEntity?>(null) }

    val hasFullScreenEditorOpen =
        recordScreenRequest != null ||
            projectEditorTarget.first ||
            vendorEditorTarget.first ||
            wishlistEditorTarget.first ||
            showGallery ||
            showShareReport ||
            showSettings
    val hasDetailOpen = openProjectId != null || openVendorName != null

    BackHandler(enabled = hasDetailOpen && !hasFullScreenEditorOpen) {
        if (openProjectId != null) {
            openProjectId = null
        } else {
            openVendorName = null
        }
    }

    ZhuZhangTheme(themeMode = uiState.config.themeModeEnum()) {
        val p = ZhuZhangTheme.palette
        val attachmentManager = viewModel.repository.attachmentManager

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.canvas)
        ) {
            // Layer 0: Main 4-Tab Scaffold + Project Detail Screen
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .background(p.canvas),
                containerColor = p.canvas,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                floatingActionButton = {
                    if (!hasDetailOpen && !hasFullScreenEditorOpen) {
                        val isWishlistTab = currentTab == MainTab.WISHLIST
                        ExtendedFloatingActionButton(
                            onClick = {
                                if (isWishlistTab) {
                                    wishlistEditorTarget = true to null
                                } else {
                                    recordScreenRequest = RecordScreenRequest()
                                }
                            },
                            shape = CircleShape,
                            containerColor = p.terracotta,
                            contentColor = Color.White,
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text(if (isWishlistTab) "添待购" else "记一笔", fontWeight = FontWeight.Bold) }
                        )
                    }
                },
                bottomBar = {
                    if (!hasDetailOpen) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.navBg)
                                .navigationBarsPadding()
                        ) {
                            HorizontalDivider(color = p.border, thickness = 1.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { currentTab = tab }
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (selected) p.terracottaSoft else Color.Transparent)
                                                .padding(horizontal = 13.dp, vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.label,
                                                tint = if (selected) p.terracotta else p.textMuted,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (selected) p.terracotta else p.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    val detailId = openProjectId
                    val activeVendor = openVendorName
                    if (detailId != null) {
                        ProjectDetailScreen(
                            projectId = detailId,
                            uiState = uiState,
                            attachmentManager = attachmentManager,
                            onBack = { openProjectId = null },
                            onEditProject = {
                                projectEditorTarget = true to uiState.projectById(detailId)
                            },
                            onToggleSettled = { settled -> viewModel.setProjectSettled(detailId, settled) },
                            onDeleteProject = { deleteChildren ->
                                viewModel.deleteProject(detailId, deleteChildren) {
                                    openProjectId = null
                                }
                            },
                            onAddPayment = { type ->
                                recordScreenRequest = RecordScreenRequest(presetProjectId = detailId, presetType = type)
                            },
                            onEditPayment = { pay ->
                                recordScreenRequest = RecordScreenRequest(editingPayment = pay)
                            },
                            onDetachPayment = { payId -> viewModel.detachPaymentFromProject(payId) },
                            onSavePlan = { plan -> viewModel.savePaymentPlan(plan) },
                            onDeletePlan = { planId -> viewModel.deletePaymentPlan(planId) },
                            onConfirmPlan = { plan ->
                                recordScreenRequest = RecordScreenRequest(
                                    presetProjectId = plan.projectId,
                                    fulfillingPlan = plan
                                )
                            },
                            onPullLoosePayments = { ids, asAddon ->
                                viewModel.assignPaymentsToProject(ids, detailId, asAddon)
                            },
                            onAddProjectAttachments = { uris ->
                                viewModel.addAttachments(AttachmentOwnerType.PROJECT, detailId, uris)
                            },
                            onDeleteAttachment = { att -> viewModel.deleteAttachment(att) }
                        )
                    } else if (activeVendor != null) {
                        VendorDetailScreen(
                            vendorName = activeVendor,
                            uiState = uiState,
                            onBack = { openVendorName = null },
                            onEditVendor = { summary ->
                                vendorEditorTarget = true to summary
                            },
                            onDissolveVendor = {
                                viewModel.dissolveVendorGroup(activeVendor) {
                                    openVendorName = null
                                }
                            },
                            onAddLoosePaymentForVendor = { vName ->
                                recordScreenRequest = RecordScreenRequest(
                                    presetType = PaymentType.LOOSE,
                                    presetVendorName = vName
                                )
                            },
                            onPullPaymentsToVendor = { ids ->
                                viewModel.assignVendorToPayments(ids, activeVendor)
                            },
                            onEditPayment = { pay ->
                                recordScreenRequest = RecordScreenRequest(editingPayment = pay)
                            },
                            onClearVendorFromPayment = { payId ->
                                viewModel.clearVendorFromPayment(payId)
                            },
                            onOpenProject = { pid -> openProjectId = pid }
                        )
                    } else {
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                uiState = uiState,
                                hasUpdateAvailable = updateState.availableRelease != null,
                                onOpenSettings = { showSettings = true },
                                onOpenGallery = { showGallery = true },
                                onOpenShareReport = { showShareReport = true },
                                onToggleThemeQuick = {
                                    val next = if (p.isDark) ThemeMode.LIGHT else ThemeMode.DARK
                                    viewModel.setThemeMode(next)
                                },
                                onToggleIncludeWishlist = { viewModel.toggleIncludeWishlist() },
                                onOpenProject = { openProjectId = it },
                                onGoToProjectsTab = { sub ->
                                    projectsRequestedSubTab = sub
                                    currentTab = MainTab.PROJECTS
                                },
                                onGoToWishlistTab = { currentTab = MainTab.WISHLIST },
                                onGoToLedgerTab = { currentTab = MainTab.LEDGER },
                                onAddWishlist = { wishlistEditorTarget = true to null },
                                onConfirmPlan = { plan ->
                                    recordScreenRequest = RecordScreenRequest(
                                        presetProjectId = plan.projectId,
                                        fulfillingPlan = plan
                                    )
                                },
                                onRefundDeposit = { dep -> refundingDeposit = dep },
                                onEditPayment = { pay ->
                                    recordScreenRequest = RecordScreenRequest(editingPayment = pay)
                                },
                                onConvertWishlist = { wish -> convertingWishlistItem = wish },
                                onQuickAddPayment = { recordScreenRequest = RecordScreenRequest() },
                                onLoadDemoData = { viewModel.loadDemoData() }
                            )

                            MainTab.PROJECTS -> ProjectsScreen(
                                uiState = uiState,
                                requestedSubTab = projectsRequestedSubTab,
                                onConsumeSubTab = { projectsRequestedSubTab = -1 },
                                onOpenProject = { openProjectId = it },
                                onCreateProject = { projectEditorTarget = true to null },
                                onOpenVendor = { openVendorName = it },
                                onCreateVendor = { vendorEditorTarget = true to null }
                            )

                            MainTab.WISHLIST -> WishlistScreen(
                                uiState = uiState,
                                onAddWishlist = { wishlistEditorTarget = true to null },
                                onEditWishlist = { wishlistEditorTarget = true to it },
                                onConvertWishlist = { convertingWishlistItem = it },
                                onToggleIncludeWishlist = { viewModel.toggleIncludeWishlist() }
                            )

                            MainTab.LEDGER -> LedgerScreen(
                                uiState = uiState,
                                onEditPayment = { pay ->
                                    recordScreenRequest = RecordScreenRequest(editingPayment = pay)
                                },
                                onOpenVendor = { vName -> openVendorName = vName },
                                onMergeToExisting = { ids, projId, asAddon ->
                                    viewModel.assignPaymentsToProject(ids, projId, asAddon)
                                },
                                onCreateProjectAndMerge = { proj, ids, asAddon ->
                                    viewModel.createProjectAndAssignPayments(proj, ids, asAddon)
                                },
                                onAssignVendorToPayments = { ids, vName, contact, phone, address ->
                                    viewModel.assignVendorToPayments(ids, vName, contact, phone, address)
                                }
                            )

                            MainTab.STATS -> StatsScreen(
                                uiState = uiState,
                                onOpenProject = { openProjectId = it },
                                onOpenVendor = { openVendorName = it },
                                onOpenGallery = { showGallery = true },
                                onOpenShareReport = { showShareReport = true },
                                onOpenSettings = { showSettings = true },
                                onExportZip = { uri -> viewModel.exportZipBackup(context, uri) },
                                onRestoreZip = { uri -> viewModel.restoreZipBackup(context, uri) },
                                onExportExcel = { uri -> viewModel.exportExcel(context, uri) },
                                onExportCsv = { uri -> viewModel.exportCsv(context, uri) }
                            )
                        }
                    }
                }
            }

            // Layer 1: Full-screen QuickRecordScreen (stays alive when jumping to ProjectEditorScreen!)
            recordScreenRequest?.let { req ->
                QuickRecordScreen(
                    request = req,
                    uiState = uiState,
                    attachmentManager = attachmentManager,
                    newlyCreatedProjectId = newlyCreatedProjectIdForRecord,
                    onConsumeNewlyCreatedProjectId = { newlyCreatedProjectIdForRecord = null },
                    enableBackHandler = !projectEditorTarget.first && !vendorEditorTarget.first && !wishlistEditorTarget.first && !showGallery && !showShareReport && !showSettings,
                    onBack = { recordScreenRequest = null },
                    onSave = { payment, tags, uris, planId, onSaved ->
                        viewModel.savePayment(payment, tags, uris, planId, onSaved)
                    },
                    onDeletePayment = { id -> viewModel.deletePayment(id) },
                    onDeleteSavedAttachment = { att -> viewModel.deleteAttachment(att) },
                    onQuickCreateProject = {
                        projectEditorTarget = true to null
                    }
                )
            }

            // Layer 2: Full-screen ProjectEditorScreen (can open from Projects, ProjectDetail, or inside QuickRecordScreen)
            if (projectEditorTarget.first) {
                ProjectEditorScreen(
                    editingSummary = projectEditorTarget.second,
                    uiState = uiState,
                    attachmentManager = attachmentManager,
                    enableBackHandler = !vendorEditorTarget.first && !wishlistEditorTarget.first && !showGallery && !showShareReport && !showSettings,
                    onBack = { createdProjId ->
                        if (createdProjId != null && recordScreenRequest != null) {
                            newlyCreatedProjectIdForRecord = createdProjId
                        }
                        projectEditorTarget = false to null
                    },
                    onSave = { proj, tags, uris, onSaved ->
                        viewModel.saveProject(proj, tags, uris, onSaved)
                    },
                    onDeleteAttachment = { att -> viewModel.deleteAttachment(att) }
                )
            }

            // Layer 2.5: Full-screen VendorEditorScreen
            if (vendorEditorTarget.first) {
                VendorEditorScreen(
                    editingSummary = vendorEditorTarget.second,
                    enableBackHandler = !wishlistEditorTarget.first && !showGallery && !showShareReport && !showSettings,
                    onBack = { savedName ->
                        if (savedName != null && openVendorName != null) {
                            openVendorName = savedName
                        }
                        vendorEditorTarget = false to null
                    },
                    onSave = { oldName, vendor, onFinished ->
                        viewModel.saveVendorProfile(oldName, vendor, onFinished)
                    }
                )
            }

            // Layer 2.8: Full-screen WishlistEditorScreen
            if (wishlistEditorTarget.first) {
                WishlistEditorScreen(
                    editingItem = wishlistEditorTarget.second,
                    uiState = uiState,
                    attachmentManager = attachmentManager,
                    enableBackHandler = !showGallery && !showShareReport && !showSettings,
                    onBack = { wishlistEditorTarget = false to null },
                    onSave = { item, uris, onFinished -> viewModel.saveWishlistItem(item, uris, onFinished) },
                    onDelete = { id -> viewModel.deleteWishlistItem(id) },
                    onDeleteAttachment = { att -> viewModel.deleteAttachment(att) }
                )
            }

            // Layer 2.9: Full-screen Unified Photo Gallery
            if (showGallery) {
                AttachmentGalleryScreen(
                    uiState = uiState,
                    attachmentManager = attachmentManager,
                    enableBackHandler = !showShareReport && !showSettings,
                    onBack = { showGallery = false },
                    onJumpToOwner = { ownerType, ownerId ->
                        showGallery = false
                        when (ownerType) {
                            AttachmentOwnerType.PROJECT -> {
                                openVendorName = null
                                openProjectId = ownerId
                            }
                            AttachmentOwnerType.PAYMENT -> {
                                uiState.paymentById(ownerId)?.let { pay ->
                                    recordScreenRequest = RecordScreenRequest(editingPayment = pay)
                                }
                            }
                            AttachmentOwnerType.WISHLIST -> {
                                uiState.wishlistById(ownerId)?.let { wish ->
                                    wishlistEditorTarget = true to wish
                                }
                            }
                        }
                    },
                    onDeleteAttachment = { att -> viewModel.deleteAttachment(att) }
                )
            }

            // Layer 2.95: Full-screen Shareable Long Report Image Preview
            if (showShareReport) {
                ShareReportPreviewScreen(
                    uiState = uiState,
                    onBack = { showShareReport = false },
                    onFeedback = { msg -> viewModel.postMessage(msg) }
                )
            }

            // Layer 3: Full-screen SettingsScreen
            if (showSettings) {
                SettingsScreen(
                    uiState = uiState,
                    updateState = updateState,
                    onBack = { showSettings = false },
                    onSaveConfig = { viewModel.updateBudgetConfig(it) },
                    onSaveCategory = { viewModel.saveCategory(it) },
                    onDeleteCategory = { viewModel.deleteCategory(it) },
                    onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
                    onOpenUpdateDialog = { viewModel.openUpdateDialog() },
                    onLoadDemoData = { viewModel.loadDemoData() },
                    onClearAllData = { viewModel.clearAllUserData() }
                )
            }

            // Topmost Snackbar overlay so "已保存" feedback is always visible on full-screen editors too
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (hasFullScreenEditorOpen) 76.dp else 72.dp, start = 12.dp, end = 12.dp)
            )
        }

        if (updateState.showUpdateDialog && updateState.availableRelease != null) {
            UpdateDialog(
                updateState = updateState,
                onDismiss = { viewModel.dismissUpdateDialog() },
                onStartDownload = { viewModel.startDownloadUpdate(context) },
                onCancelDownload = { viewModel.cancelDownloadUpdate() },
                onFeedback = { msg -> viewModel.postMessage(msg) }
            )
        }

        refundingDeposit?.let { dep ->
            DepositRefundDialog(
                deposit = dep,
                uiState = uiState,
                onDismiss = { refundingDeposit = null },
                onConfirmRefund = { actualFen, refundedAt, method, payer, note ->
                    viewModel.refundDeposit(dep.id, actualFen, refundedAt, method, payer, note)
                }
            )
        }

        convertingWishlistItem?.let { item ->
            ConvertWishlistDialog(
                item = item,
                uiState = uiState,
                onDismiss = { convertingWishlistItem = null },
                onConvertToProject = { name, contractFen, vendor ->
                    viewModel.convertWishlistToProject(
                        wishlistId = item.id,
                        projectName = name,
                        categoryId = item.categoryId,
                        contractTotalFen = contractFen,
                        vendorName = vendor,
                        note = item.note
                    ) { newProjId ->
                        openProjectId = newProjId
                    }
                },
                onConvertToPayment = { amountFen, method, payer, vendor ->
                    viewModel.convertWishlistToPayment(
                        wishlistId = item.id,
                        amountFen = amountFen,
                        categoryId = item.categoryId,
                        stageLabel = item.name,
                        paidAt = System.currentTimeMillis(),
                        paymentMethod = method,
                        payer = payer,
                        vendorName = vendor,
                        note = item.note
                    )
                }
            )
        }
    }
}
