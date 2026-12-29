package com.zhuzhang.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.zhuzhang.app.ui.screens.BudgetScreen
import com.zhuzhang.app.ui.screens.HomeScreen
import com.zhuzhang.app.ui.screens.LedgerScreen
import com.zhuzhang.app.ui.screens.ProjectDetailScreen
import com.zhuzhang.app.ui.screens.ProjectsScreen
import com.zhuzhang.app.ui.screens.SettingsScreen
import com.zhuzhang.app.ui.screens.ShareReportPreviewScreen
import com.zhuzhang.app.ui.screens.StatsScreen
import com.zhuzhang.app.ui.screens.VendorDetailScreen
import com.zhuzhang.app.ui.screens.VendorEditorScreen
import com.zhuzhang.app.ui.screens.WishlistDetailScreen
import com.zhuzhang.app.ui.screens.WishlistEditorScreen
import com.zhuzhang.app.ui.screens.WishlistListScreen
import com.zhuzhang.app.ui.state.MainViewModel
import com.zhuzhang.app.ui.state.UiPrefs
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
    HOME("拼盘", Icons.Rounded.GridView),
    LEDGER("流水", Icons.AutoMirrored.Rounded.ReceiptLong),
    BUDGET("预算", Icons.Rounded.PieChart),
    PROJECTS("项目", Icons.Rounded.FolderCopy)
}

@Composable
private fun ZhuZhangRootApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val snackbarHostState = remember { SnackbarHostState() }
    val uiPrefs = remember(context) { UiPrefs(context) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var openProjectId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openVendorName by rememberSaveable { mutableStateOf<String?>(null) }
    var showStats by rememberSaveable { mutableStateOf(false) }
    var showWishlist by rememberSaveable { mutableStateOf(false) }
    var openWishlistItemId by remember { mutableStateOf<Long?>(null) }
    var constructionStage by remember { mutableIntStateOf(uiPrefs.constructionStage) }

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
    val hasProjectOrVendorDetail = openProjectId != null || openVendorName != null
    val wishlistOpen = showWishlist || openWishlistItemId != null
    val hasDetailOpen = hasProjectOrVendorDetail || wishlistOpen
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val dockVisible = !hasDetailOpen && !hasFullScreenEditorOpen && !showStats && !imeVisible

    BackHandler(enabled = showStats && !hasDetailOpen && !hasFullScreenEditorOpen) {
        showStats = false
    }

    BackHandler(enabled = hasProjectOrVendorDetail && !hasFullScreenEditorOpen) {
        if (openProjectId != null) {
            openProjectId = null
        } else {
            openVendorName = null
        }
    }

    BackHandler(enabled = wishlistOpen && !hasFullScreenEditorOpen) {
        if (openWishlistItemId != null) {
            openWishlistItemId = null
        } else {
            showWishlist = false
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
            // Layer 0: four main destinations
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                when (currentTab) {
                    MainTab.HOME -> HomeScreen(
                        uiState = uiState,
                        hasUpdateAvailable = updateState.availableRelease != null,
                        constructionStage = constructionStage,
                        onOpenSettings = { showSettings = true },
                        onOpenGallery = { showGallery = true },
                        onOpenShareReport = { showShareReport = true },
                        onToggleThemeQuick = {
                            val next = if (p.isDark) ThemeMode.LIGHT else ThemeMode.DARK
                            viewModel.setThemeMode(next)
                        },
                        onToggleIncludeWishlist = { viewModel.toggleIncludeWishlist() },
                        onOpenStats = { showStats = true },
                        onOpenBudget = { currentTab = MainTab.BUDGET },
                        onOpenLedger = { currentTab = MainTab.LEDGER },
                        onOpenProjects = { currentTab = MainTab.PROJECTS },
                        onOpenWishlist = { showWishlist = true },
                        onOpenProject = { openProjectId = it },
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
                        onQuickAddPayment = { recordScreenRequest = RecordScreenRequest() },
                        onLoadDemoData = { viewModel.loadDemoData() }
                    )

                    MainTab.LEDGER -> LedgerScreen(
                        uiState = uiState,
                        onEditPayment = { pay ->
                            recordScreenRequest = RecordScreenRequest(editingPayment = pay)
                        },
                        onOpenVendor = { vName -> openVendorName = vName },
                        onRefundDeposit = { dep -> refundingDeposit = dep },
                        onMergeToExisting = { ids, projId, asAddon ->
                            viewModel.assignPaymentsToProject(ids, projId, asAddon)
                        },
                        onCreateProjectAndMerge = { proj, ids, asAddon ->
                            viewModel.createProjectAndAssignPayments(proj, ids, asAddon)
                        },
                        onAssignVendorToPayments = { ids, vName, contact, phone, address ->
                            viewModel.assignVendorToPayments(ids, vName, contact, phone, address)
                        },
                        initialStripView = uiPrefs.ledgerStripView,
                        onViewChanged = { uiPrefs.ledgerStripView = it }
                    )

                    MainTab.BUDGET -> BudgetScreen(
                        uiState = uiState,
                        onToggleIncludeWishlist = { viewModel.toggleIncludeWishlist() }
                    )

                    MainTab.PROJECTS -> ProjectsScreen(
                        uiState = uiState,
                        constructionStage = constructionStage,
                        onStageChange = { stage ->
                            constructionStage = stage.coerceIn(0, UiPrefs.STAGE_COUNT - 1)
                            uiPrefs.constructionStage = constructionStage
                        },
                        onOpenProject = { openProjectId = it },
                        onCreateProject = { projectEditorTarget = true to null },
                        onOpenVendor = { openVendorName = it },
                        onCreateVendor = { vendorEditorTarget = true to null },
                        onAddWishlist = { wishlistEditorTarget = true to null },
                        onOpenWishlist = { showWishlist = true },
                        onOpenWishlistItem = { id ->
                            showWishlist = true
                            openWishlistItemId = id
                        },
                        onConfirmPlan = { plan ->
                            recordScreenRequest = RecordScreenRequest(
                                presetProjectId = plan.projectId,
                                fulfillingPlan = plan
                            )
                        },
                        onAddPaymentForProject = { pid ->
                            recordScreenRequest = RecordScreenRequest(presetProjectId = pid)
                        }
                    )
                }
            }

            // Layer 0.5: floating Bento dock with central "+"
            AnimatedVisibility(
                visible = dockVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                BentoDock(
                    current = currentTab,
                    onSelect = { currentTab = it },
                    onAdd = { recordScreenRequest = RecordScreenRequest() }
                )
            }

            // Layer 0.8: stats (数据星图) as an overlay page reached from 拼盘 / 预算
            if (showStats) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(p.canvas)
                        .statusBarsPadding()
                ) {
                    StatsScreen(
                        uiState = uiState,
                        onBack = { showStats = false },
                        onOpenProject = { openProjectId = it },
                        onOpenVendor = { openVendorName = it },
                        onOpenLedger = {
                            showStats = false
                            currentTab = MainTab.LEDGER
                        },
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

            // Layer 0.85: 待购清单（独立页面，从拼盘「查看待购」或项目页进入）
            if (showWishlist) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(p.canvas)
                        .statusBarsPadding()
                ) {
                    WishlistListScreen(
                        uiState = uiState,
                        onBack = { showWishlist = false },
                        onAdd = { wishlistEditorTarget = true to null },
                        onOpenItem = { openWishlistItemId = it }
                    )
                }
            }

            // Layer 0.9: Project / Vendor detail screens
            val detailId = openProjectId
            val activeVendor = openVendorName
            if (detailId != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(p.canvas)
                        .statusBarsPadding()
                ) {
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
                }
            } else if (activeVendor != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(p.canvas)
                        .statusBarsPadding()
                ) {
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
                }
            }

            // Layer 0.95: 待购详情（记实际成交价 / 标记已买 / 参考图 / 转购买 / 编辑 / 删除）
            val wishlistItemId = openWishlistItemId
            if (wishlistItemId != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(p.canvas)
                        .statusBarsPadding()
                ) {
                    WishlistDetailScreen(
                        itemId = wishlistItemId,
                        uiState = uiState,
                        attachmentManager = attachmentManager,
                        enableBackHandler = !hasFullScreenEditorOpen,
                        onBack = { openWishlistItemId = null },
                        onEdit = { wishlistEditorTarget = true to it },
                        onDelete = { id ->
                            openWishlistItemId = null
                            viewModel.deleteWishlistItem(id)
                        },
                        onConvert = { convertingWishlistItem = it },
                        onMarkBought = { item, actualFen ->
                            viewModel.convertWishlistToPayment(
                                wishlistId = item.id,
                                amountFen = actualFen,
                                categoryId = item.categoryId,
                                stageLabel = item.name,
                                paidAt = System.currentTimeMillis(),
                                paymentMethod = uiState.config.paymentMethodList().firstOrNull() ?: "微信支付",
                                payer = uiState.config.payerList().firstOrNull() ?: "我",
                                vendorName = "",
                                note = item.note
                            )
                        },
                        onOpenPayment = { pay ->
                            recordScreenRequest = RecordScreenRequest(editingPayment = pay)
                        },
                        onOpenProject = { pid ->
                            showWishlist = false
                            openWishlistItemId = null
                            openProjectId = pid
                        }
                    )
                }
            }

            // Layer 1: QuickRecordScreen drawer (stays alive when jumping to ProjectEditorScreen!)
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
                    .padding(
                        bottom = when {
                            hasFullScreenEditorOpen -> 76.dp
                            dockVisible -> 100.dp
                            else -> 24.dp
                        },
                        start = 12.dp,
                        end = 12.dp
                    )
            )
        }

        if (updateState.showUpdateDialog && updateState.availableRelease != null) {
            UpdateDialog(
                updateState = updateState,
                onDismiss = { viewModel.dismissUpdateDialog() },
                onStartDownload = { viewModel.startDownloadUpdate(context) },
                onCancelDownload = { viewModel.cancelDownloadUpdate() },
                onInstallAttempted = { viewModel.markInstallAttempted() },
                onInvalidApk = { reason -> viewModel.reportInvalidApk(reason) }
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
                        showWishlist = false
                        openWishlistItemId = null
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

/** 悬浮导航：拼盘 / 流水 / [+] / 预算 / 项目。 */
@Composable
private fun BentoDock(
    current: MainTab,
    onSelect: (MainTab) -> Unit,
    onAdd: () -> Unit
) {
    val p = ZhuZhangTheme.palette
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // 窄屏（< 340dp）收紧图标宽度与中央留白，避免「项目」被裁切
        val compact = maxWidth < 340.dp
        val itemWidth = if (compact) 50.dp else 60.dp
        val centerGap = if (compact) 62.dp else 74.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(18.dp, CircleShape, ambientColor = p.dockShadow, spotColor = p.dockShadow)
                .clip(CircleShape)
                .background(p.dockBg)
                .padding(horizontal = if (compact) 6.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DockItem(tab = MainTab.HOME, selected = current == MainTab.HOME, onClick = { onSelect(MainTab.HOME) }, width = itemWidth)
            DockItem(tab = MainTab.LEDGER, selected = current == MainTab.LEDGER, onClick = { onSelect(MainTab.LEDGER) }, width = itemWidth)
            Spacer(modifier = Modifier.width(centerGap))
            DockItem(tab = MainTab.BUDGET, selected = current == MainTab.BUDGET, onClick = { onSelect(MainTab.BUDGET) }, width = itemWidth)
            DockItem(tab = MainTab.PROJECTS, selected = current == MainTab.PROJECTS, onClick = { onSelect(MainTab.PROJECTS) }, width = itemWidth)
        }

        // 中央加号：向上浮出约 30dp，外圈留出画布色描边
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 42.dp)
                .size(74.dp)
                .clip(CircleShape)
                .background(p.canvas),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .shadow(14.dp, CircleShape, ambientColor = p.accent.copy(alpha = 0.38f), spotColor = p.accent.copy(alpha = 0.38f))
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF1A8CFF), Color(0xFF007AFF))))
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "记一笔",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun DockItem(
    tab: MainTab,
    selected: Boolean,
    onClick: () -> Unit,
    width: Dp = 60.dp
) {
    val p = ZhuZhangTheme.palette
    Column(
        modifier = Modifier
            .width(width)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = if (selected) p.accent else p.textMuted,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = tab.label,
            color = if (selected) p.accent else p.textMuted,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
