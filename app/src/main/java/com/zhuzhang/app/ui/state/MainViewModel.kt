package com.zhuzhang.app.ui.state

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhuzhang.app.BuildConfig
import com.zhuzhang.app.data.local.AttachmentEntity
import com.zhuzhang.app.data.local.AttachmentOwnerType
import com.zhuzhang.app.data.local.BudgetConfigEntity
import com.zhuzhang.app.data.local.CategoryEntity
import com.zhuzhang.app.data.local.PaymentEntity
import com.zhuzhang.app.data.local.PaymentPlanEntity
import com.zhuzhang.app.data.local.PaymentTagCrossRef
import com.zhuzhang.app.data.local.ProjectEntity
import com.zhuzhang.app.data.local.ProjectTagCrossRef
import com.zhuzhang.app.data.local.TagEntity
import com.zhuzhang.app.data.local.ThemeMode
import com.zhuzhang.app.data.local.VendorEntity
import com.zhuzhang.app.data.local.WishlistItemEntity
import com.zhuzhang.app.data.local.WishlistStatus
import com.zhuzhang.app.data.repository.ZhuZhangRepository
import com.zhuzhang.app.data.update.ApkCheckResult
import com.zhuzhang.app.data.update.AppUpdater
import com.zhuzhang.app.data.update.ReleaseInfo
import com.zhuzhang.app.data.update.UpdateCheckResult
import com.zhuzhang.app.domain.AccountingEngine
import com.zhuzhang.app.domain.BudgetOverview
import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import com.zhuzhang.app.domain.ProjectSummary
import com.zhuzhang.app.domain.StatsSnapshot
import com.zhuzhang.app.domain.UpcomingPlanItem
import com.zhuzhang.app.domain.VendorSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class UpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val repoOwner: String = BuildConfig.GITHUB_OWNER,
    val repoName: String = BuildConfig.GITHUB_REPO,
    val isChecking: Boolean = false,
    val availableRelease: ReleaseInfo? = null,
    val lastCheckMessage: String? = null,
    val showUpdateDialog: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApkFile: File? = null,
    val installAttempted: Boolean = false,
    val errorMessage: String? = null
) {
    val downloadFraction: Float?
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null

    val repoUrl: String
        get() = AppUpdater.repoWebUrl(repoOwner, repoName)
}

data class GalleryPhotoItem(
    val attachment: AttachmentEntity,
    val ownerType: AttachmentOwnerType,
    val ownerId: Long,
    val title: String,
    val subtitle: String,
    val searchText: String
)

data class MainUiState(
    val isReady: Boolean = false,
    val config: BudgetConfigEntity = BudgetConfigEntity(),
    val categories: List<CategoryEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val projectSummaries: List<ProjectSummary> = emptyList(),
    val activeProjects: List<ProjectSummary> = emptyList(),
    val settledProjects: List<ProjectSummary> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val loosePayments: List<PaymentEntity> = emptyList(),
    val pendingDeposits: List<PaymentEntity> = emptyList(),
    val paymentTagsMap: Map<Long, List<TagEntity>> = emptyMap(),
    val paymentAttachmentsMap: Map<Long, List<AttachmentEntity>> = emptyMap(),
    val wishlistAttachmentsMap: Map<Long, List<AttachmentEntity>> = emptyMap(),
    val galleryItems: List<GalleryPhotoItem> = emptyList(),
    val wishlistItems: List<WishlistItemEntity> = emptyList(),
    val plannedWishlistItems: List<WishlistItemEntity> = emptyList(),
    val upcomingPlans: List<UpcomingPlanItem> = emptyList(),
    val vendorSummaries: List<VendorSummary> = emptyList(),
    val overview: BudgetOverview = BudgetOverview(
        totalBudgetFen = 30000000L,
        paidTotalFen = 0L,
        committedDueFen = 0L,
        wishlistPlannedFen = 0L,
        includeWishlistInRemaining = true,
        remainingWithWishlistFen = 30000000L,
        remainingWithoutWishlistFen = 30000000L
    ),
    val stats: StatsSnapshot = StatsSnapshot(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
) {
    val isCompletelyEmpty: Boolean
        get() = isReady && projectSummaries.isEmpty() && payments.isEmpty() && wishlistItems.isEmpty()

    val allVendorNames: List<String>
        get() = vendorSummaries.map { it.name }

    val pendingDepositsTotalFen: Long
        get() = pendingDeposits.sumOf { it.amountFen }

    fun projectById(id: Long): ProjectSummary? = projectSummaries.find { it.project.id == id }
    fun categoryById(id: Long): CategoryEntity? = categories.find { it.id == id }
    fun vendorByName(name: String): VendorSummary? = vendorSummaries.find { it.name == name }
    fun paymentById(id: Long): PaymentEntity? = payments.find { it.id == id }
    fun wishlistById(id: Long): WishlistItemEntity? = wishlistItems.find { it.id == id }
}

private data class BaseBundle(
    val config: BudgetConfigEntity,
    val categories: List<CategoryEntity>,
    val projects: List<ProjectEntity>,
    val plans: List<PaymentPlanEntity>,
    val payments: List<PaymentEntity>
)

private data class ExtraBundle(
    val wishlist: List<WishlistItemEntity>,
    val tags: List<TagEntity>,
    val projectTags: List<ProjectTagCrossRef>,
    val paymentTags: List<PaymentTagCrossRef>,
    val attachments: List<AttachmentEntity>
)

class MainViewModel(
    val repository: ZhuZhangRepository
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private var downloadJob: Job? = null

    private val baseFlow = combine(
        repository.budgetConfig,
        repository.categories,
        repository.projects,
        repository.paymentPlans,
        repository.payments
    ) { config, categories, projects, plans, payments ->
        BaseBundle(config, categories, projects, plans, payments)
    }

    private val extraFlow = combine(
        repository.wishlistItems,
        repository.tags,
        repository.projectTags,
        repository.paymentTags,
        repository.attachments
    ) { wishlist, tags, projectTags, paymentTags, attachments ->
        ExtraBundle(wishlist, tags, projectTags, paymentTags, attachments)
    }

    val uiState: StateFlow<MainUiState> = combine(baseFlow, extraFlow, repository.vendors) { base, extra, vendors ->
        val catMap = base.categories.associateBy { it.id }
        val tagMap = extra.tags.associateBy { it.id }
        val projTagMap = extra.projectTags.groupBy { it.projectId }
        val payTagMap = extra.paymentTags.groupBy { it.paymentId }
            .mapValues { (_, refs) -> refs.mapNotNull { tagMap[it.tagId] } }

        val projAttMap = extra.attachments
            .filter { it.ownerType == AttachmentOwnerType.PROJECT.name }
            .groupBy { it.ownerId }
        val payAttMap = extra.attachments
            .filter { it.ownerType == AttachmentOwnerType.PAYMENT.name }
            .groupBy { it.ownerId }
        val wishAttMap = extra.attachments
            .filter { it.ownerType == AttachmentOwnerType.WISHLIST.name }
            .groupBy { it.ownerId }

        val projMap = base.projects.associateBy { it.id }
        val payMap = base.payments.associateBy { it.id }
        val wishMap = extra.wishlist.associateBy { it.id }

        val galleryItems = extra.attachments.mapNotNull { att ->
            val ownerTypeEnum = runCatching { AttachmentOwnerType.valueOf(att.ownerType) }.getOrNull() ?: return@mapNotNull null
            when (ownerTypeEnum) {
                AttachmentOwnerType.PROJECT -> {
                    val proj = projMap[att.ownerId] ?: return@mapNotNull null
                    val catName = catMap[proj.categoryId]?.name.orEmpty()
                    GalleryPhotoItem(
                        attachment = att,
                        ownerType = ownerTypeEnum,
                        ownerId = proj.id,
                        title = proj.name,
                        subtitle = listOf("合同/项目照", catName, proj.vendorName).filter { it.isNotBlank() }.joinToString(" · "),
                        searchText = "${proj.name} $catName ${proj.vendorName} ${proj.note}".lowercase()
                    )
                }
                AttachmentOwnerType.PAYMENT -> {
                    val pay = payMap[att.ownerId] ?: return@mapNotNull null
                    val projName = pay.projectId?.let { projMap[it]?.name }
                    val title = if (projName != null) "$projName · ${pay.stageLabel}" else pay.stageLabel.ifBlank { "零星支出" }
                    val sub = listOf(
                        MoneyFormat.formatYuan(pay.amountFen),
                        DateFormatters.formatDate(pay.paidAt),
                        pay.vendorName
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    GalleryPhotoItem(
                        attachment = att,
                        ownerType = ownerTypeEnum,
                        ownerId = pay.id,
                        title = title,
                        subtitle = sub,
                        searchText = "$title ${pay.vendorName} ${pay.note} ${catMap[pay.categoryId]?.name.orEmpty()}".lowercase()
                    )
                }
                AttachmentOwnerType.WISHLIST -> {
                    val wish = wishMap[att.ownerId] ?: return@mapNotNull null
                    val catName = catMap[wish.categoryId]?.name.orEmpty()
                    GalleryPhotoItem(
                        attachment = att,
                        ownerType = ownerTypeEnum,
                        ownerId = wish.id,
                        title = wish.name,
                        subtitle = "待购参考 · 估 ${MoneyFormat.formatYuan(wish.estimatedAmountFen)}${if (catName.isNotBlank()) " · $catName" else ""}",
                        searchText = "${wish.name} $catName ${wish.note}".lowercase()
                    )
                }
            }
        }

        val paysByProject = base.payments.filter { it.projectId != null }.groupBy { it.projectId!! }
        val plansByProject = base.plans.groupBy { it.projectId }

        val summaries = base.projects.map { proj ->
            AccountingEngine.computeProjectSummary(
                project = proj,
                category = catMap[proj.categoryId],
                tags = projTagMap[proj.id].orEmpty().mapNotNull { tagMap[it.tagId] },
                payments = paysByProject[proj.id].orEmpty(),
                plans = plansByProject[proj.id].orEmpty(),
                attachments = projAttMap[proj.id].orEmpty()
            )
        }

        val activeProjects = summaries.filter { !it.project.isSettled() }
        val settledProjects = summaries.filter { it.project.isSettled() }
        val loosePayments = base.payments.filter { it.projectId == null }
        val pendingDeposits = base.payments
            .filter { it.isPendingDeposit() }
            .sortedByDescending { it.paidAt }
        val plannedWishlist = extra.wishlist.filter { it.status == WishlistStatus.PLANNED.name }
        val upcomingPlans = AccountingEngine.computeUpcomingPlans(summaries)
        val vendorSummaries = AccountingEngine.computeVendorSummaries(
            vendors = vendors,
            projectSummaries = summaries,
            allPayments = base.payments
        )
        val overview = AccountingEngine.computeBudgetOverview(
            config = base.config,
            projectSummaries = summaries,
            allPayments = base.payments,
            wishlistItems = extra.wishlist
        )
        val stats = AccountingEngine.computeStats(
            categories = base.categories,
            projectSummaries = summaries,
            allPayments = base.payments,
            wishlistItems = extra.wishlist
        )

        MainUiState(
            isReady = true,
            config = base.config,
            categories = base.categories,
            tags = extra.tags,
            projectSummaries = summaries,
            activeProjects = activeProjects,
            settledProjects = settledProjects,
            payments = base.payments,
            loosePayments = loosePayments,
            pendingDeposits = pendingDeposits,
            paymentTagsMap = payTagMap,
            paymentAttachmentsMap = payAttMap,
            wishlistAttachmentsMap = wishAttMap,
            galleryItems = galleryItems,
            wishlistItems = extra.wishlist,
            plannedWishlistItems = plannedWishlist,
            upcomingPlans = upcomingPlans,
            vendorSummaries = vendorSummaries,
            overview = overview,
            stats = stats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
        // Silent background update check on launch (no popup or error toast if offline)
        checkForUpdates(silent = true)
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_updateState.value.isChecking) return
        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isChecking = true,
                    errorMessage = null,
                    lastCheckMessage = if (silent) it.lastCheckMessage else "正在检查 GitHub 最新版本…"
                )
            }
            val cur = _updateState.value
            val result = AppUpdater.checkLatestRelease(cur.repoOwner, cur.repoName, cur.currentVersion)
            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    // 线上安装包换了（重新发布或新版本）时，之前下载的文件作废
                    val previous = _updateState.value.availableRelease
                    val sameAsset = previous?.apkDownloadUrl == result.release.apkDownloadUrl
                    if (!sameAsset) {
                        AppUpdater.deleteQuietly(_updateState.value.downloadedApkFile)
                    }
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = result.release,
                            lastCheckMessage = "发现新版本 ${result.release.tagName}",
                            showUpdateDialog = if (silent) it.showUpdateDialog else true,
                            downloadedApkFile = if (sameAsset) it.downloadedApkFile else null,
                            installAttempted = if (sameAsset) it.installAttempted else false,
                            errorMessage = null
                        )
                    }
                    if (!silent) {
                        emitMessage("发现新版本 ${result.release.tagName}")
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = null,
                            lastCheckMessage = "已是最新版本（v${result.currentVersion}）"
                        )
                    }
                    if (!silent) {
                        emitMessage("当前已是最新版本 v${result.currentVersion}")
                    }
                }
                UpdateCheckResult.NoReleaseYet -> {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            availableRelease = null,
                            lastCheckMessage = "GitHub 暂未发布新版本（当前 v${cur.currentVersion}）"
                        )
                    }
                    if (!silent) {
                        emitMessage("当前已是最新版本 v${cur.currentVersion}")
                    }
                }
                is UpdateCheckResult.Error -> {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            lastCheckMessage = if (silent) it.lastCheckMessage else result.message
                        )
                    }
                    if (!silent) {
                        emitMessage(result.message)
                    }
                }
            }
        }
    }

    fun openUpdateDialog() {
        val file = _updateState.value.downloadedApkFile
        if (_updateState.value.availableRelease != null) {
            if (file != null && !file.isFile) {
                // 之前下载的安装包已不在（被系统或清理工具删了），回到「立即下载更新」并说明
                _updateState.update {
                    it.copy(
                        showUpdateDialog = true,
                        downloadedApkFile = null,
                        installAttempted = false,
                        errorMessage = "之前下载的安装包已不存在（可能被系统清理），请重新下载。"
                    )
                }
            } else {
                _updateState.update { it.copy(showUpdateDialog = true, errorMessage = null) }
            }
        }
    }

    fun dismissUpdateDialog() {
        if (!_updateState.value.isDownloading) {
            _updateState.update { it.copy(showUpdateDialog = false) }
        }
    }

    fun startDownloadUpdate(context: Context) {
        val release = _updateState.value.availableRelease ?: return
        if (_updateState.value.isDownloading) return
        downloadJob = viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isDownloading = true,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSizeBytes,
                    downloadedApkFile = null,
                    installAttempted = false,
                    errorMessage = null
                )
            }
            try {
                val appContext = context.applicationContext
                val file = AppUpdater.downloadApk(appContext, release) { downloaded, total ->
                    _updateState.update {
                        it.copy(downloadedBytes = downloaded, totalBytes = total)
                    }
                }
                // 下载完先校验：结构、包名、签名都对得上才允许进入安装
                val check = withContext(Dispatchers.IO) { AppUpdater.verifyApkForInstall(appContext, file) }
                if (check.isOk) {
                    _updateState.update {
                        it.copy(isDownloading = false, downloadedApkFile = file)
                    }
                } else {
                    AppUpdater.deleteQuietly(file)
                    _updateState.update {
                        it.copy(
                            isDownloading = false,
                            downloadedApkFile = null,
                            errorMessage = "下载到的安装包没有通过校验：${check.message}。已删除，请重新下载或改用浏览器下载。"
                        )
                    }
                }
            } catch (_: CancellationException) {
                _updateState.update {
                    it.copy(isDownloading = false, errorMessage = "已取消下载")
                }
            } catch (e: Exception) {
                _updateState.update {
                    it.copy(isDownloading = false, downloadedApkFile = null, errorMessage = describeDownloadFailure(e))
                }
            }
        }
    }

    /** 下载异常翻成可读的中文；系统自带的英文原文放在括号里，方便排查。 */
    private fun describeDownloadFailure(e: Exception): String {
        val detail = e.message?.takeIf { it.isNotBlank() }
        val base = when {
            e is java.net.SocketTimeoutException -> "下载超时，请检查网络后重新下载"
            e is java.io.IOException -> "下载中断：网络连接断开或被系统挂起，请回到应用后重新下载"
            else -> detail ?: "下载失败，可改用浏览器打开"
        }
        return if (detail != null && e is java.io.IOException) "$base（$detail）" else base
    }

    /** 对话框开始拉起安装器时调用：每个下载好的安装包只自动拉起一次。 */
    fun markInstallAttempted() {
        _updateState.update { it.copy(installAttempted = true) }
    }

    /** 拉起安装器前校验不通过：删除文件，回到「立即下载更新」并在对话框里说明原因。 */
    fun reportInvalidApk(reason: String) {
        AppUpdater.deleteQuietly(_updateState.value.downloadedApkFile)
        _updateState.update {
            it.copy(
                downloadedApkFile = null,
                installAttempted = false,
                errorMessage = "安装包无效：$reason。已删除，请重新下载。"
            )
        }
    }

    fun cancelDownloadUpdate() {
        downloadJob?.cancel()
        downloadJob = null
    }

    private fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun postMessage(msg: String) {
        emitMessage(msg)
    }

    fun updateBudgetConfig(config: BudgetConfigEntity) {
        viewModelScope.launch {
            repository.saveBudgetConfig(config)
            emitMessage("已更新账本设置")
        }
    }

    fun toggleIncludeWishlist() {
        val current = uiState.value.config
        viewModelScope.launch {
            repository.saveBudgetConfig(
                current.copy(includeWishlistInRemaining = !current.includeWishlistInRemaining)
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        val current = uiState.value.config
        viewModelScope.launch {
            repository.saveBudgetConfig(current.copy(themeMode = mode.name))
        }
    }

    fun saveCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.saveCategory(category)
            emitMessage("已保存大类「${category.name}」")
        }
    }

    fun deleteCategory(categoryId: Long) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            emitMessage("已删除大类")
        }
    }

    fun saveProject(
        project: ProjectEntity,
        tagNames: List<String>,
        newImageUris: List<Uri>,
        onFinished: (Long?) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveProject(project, tagNames, newImageUris)
            }.onSuccess { id ->
                emitMessage(if (project.id == 0L) "已创建项目「${project.name}」" else "已保存项目「${project.name}」")
                onFinished(id)
            }.onFailure {
                emitMessage("保存项目失败：${it.message}")
                onFinished(null)
            }
        }
    }

    fun setProjectSettled(projectId: Long, settled: Boolean) {
        viewModelScope.launch {
            repository.setProjectSettled(projectId, settled)
            emitMessage(if (settled) "已标记为结清，尾款已归零" else "已恢复为进行中")
        }
    }

    fun deleteProject(projectId: Long, deleteChildPayments: Boolean, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteProject(projectId, deleteChildPayments)
            emitMessage(if (deleteChildPayments) "已删除项目及其付款记录" else "已删除项目，原付款已转为零星支出")
            onDeleted()
        }
    }

    fun savePaymentPlan(plan: PaymentPlanEntity) {
        viewModelScope.launch {
            repository.savePaymentPlan(plan)
            emitMessage("已保存待付计划「${plan.title}」")
        }
    }

    fun deletePaymentPlan(planId: Long) {
        viewModelScope.launch {
            repository.deletePaymentPlan(planId)
            emitMessage("已删除待付计划")
        }
    }

    fun savePayment(
        payment: PaymentEntity,
        tagNames: List<String>,
        newImageUris: List<Uri>,
        fulfillingPlanId: Long? = null,
        onFinished: (Long?) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.savePayment(payment, tagNames, newImageUris, fulfillingPlanId)
            }.onSuccess { id ->
                emitMessage(if (fulfillingPlanId != null) "已确认付款并更新待付进度" else if (payment.id == 0L) "已保存记录" else "已更新记录")
                onFinished(id)
            }.onFailure {
                emitMessage("保存失败：${it.message}")
                onFinished(null)
            }
        }
    }

    fun deletePayment(paymentId: Long) {
        viewModelScope.launch {
            repository.deletePayment(paymentId)
            emitMessage("已删除支付记录")
        }
    }

    fun refundDeposit(
        depositId: Long,
        actualRefundFen: Long,
        refundedAt: Long,
        paymentMethod: String,
        payer: String,
        note: String
    ) {
        viewModelScope.launch {
            runCatching {
                repository.refundDeposit(depositId, actualRefundFen, refundedAt, paymentMethod, payer, note)
            }.onSuccess {
                emitMessage("已确认押金退回 ${MoneyFormat.formatYuan(actualRefundFen)}，并自动冲减支出")
            }.onFailure {
                emitMessage("押金退回处理失败：${it.message}")
            }
        }
    }

    fun assignPaymentsToProject(paymentIds: List<Long>, projectId: Long, asAddon: Boolean) {
        viewModelScope.launch {
            repository.assignPaymentsToProject(paymentIds, projectId, asAddon)
            val projName = uiState.value.projectById(projectId)?.project?.name ?: "项目"
            emitMessage("已将 ${paymentIds.size} 笔记录归入「$projName」")
        }
    }

    fun createProjectAndAssignPayments(
        project: ProjectEntity,
        paymentIds: List<Long>,
        asAddon: Boolean
    ) {
        viewModelScope.launch {
            val projId = repository.saveProject(project)
            repository.assignPaymentsToProject(paymentIds, projId, asAddon)
            emitMessage("已新建项目「${project.name}」并归入 ${paymentIds.size} 笔记录")
        }
    }

    fun detachPaymentFromProject(paymentId: Long) {
        viewModelScope.launch {
            repository.detachPaymentFromProject(paymentId)
            emitMessage("已移出项目，转为零星支出")
        }
    }

    fun saveVendorProfile(
        oldName: String?,
        vendor: VendorEntity,
        onFinished: (String?) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveVendorProfile(oldName, vendor)
            }.onSuccess { savedName ->
                val isRename = oldName != null && oldName != savedName
                emitMessage(if (isRename) "已更新并合并店铺「$savedName」" else "已保存商家「$savedName」")
                onFinished(savedName)
            }.onFailure {
                emitMessage("保存商家失败：${it.message}")
                onFinished(null)
            }
        }
    }

    fun assignVendorToPayments(
        paymentIds: List<Long>,
        vendorName: String,
        contact: String = "",
        phone: String = "",
        address: String = "",
        note: String = ""
    ) {
        viewModelScope.launch {
            repository.assignVendorToPayments(paymentIds, vendorName, contact, phone, address, note)
            emitMessage("已将 ${paymentIds.size} 笔支出归入店铺「${vendorName.trim()}」")
        }
    }

    fun clearVendorFromPayment(paymentId: Long) {
        viewModelScope.launch {
            repository.clearVendorFromPayment(paymentId)
            emitMessage("已从该店铺移出这笔支出")
        }
    }

    fun dissolveVendorGroup(vendorName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.dissolveVendorGroup(vendorName)
            emitMessage("已解散店铺分组「$vendorName」（账单记录仍完整保留）")
            onDone()
        }
    }

    fun addAttachments(ownerType: AttachmentOwnerType, ownerId: Long, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                repository.addAttachments(ownerType, ownerId, uris)
            }.onSuccess {
                emitMessage("已添加 ${uris.size} 张凭证图片")
            }.onFailure {
                emitMessage("导入图片失败：${it.message}")
            }
        }
    }

    fun deleteAttachment(attachment: AttachmentEntity) {
        viewModelScope.launch {
            repository.deleteAttachment(attachment)
            emitMessage("已删除凭证图片")
        }
    }

    fun saveWishlistItem(
        item: WishlistItemEntity,
        newImageUris: List<Uri> = emptyList(),
        onFinished: (Long?) -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveWishlistItem(item, newImageUris)
            }.onSuccess { id ->
                emitMessage("已保存待购项「${item.name}」")
                onFinished(id)
            }.onFailure {
                emitMessage("保存待购项失败：${it.message}")
                onFinished(null)
            }
        }
    }

    fun deleteWishlistItem(id: Long) {
        viewModelScope.launch {
            repository.deleteWishlistItem(id)
            emitMessage("已删除待购项")
        }
    }

    fun convertWishlistToProject(
        wishlistId: Long,
        projectName: String,
        categoryId: Long,
        contractTotalFen: Long?,
        vendorName: String,
        note: String,
        onConverted: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val projId = repository.convertWishlistToProject(
                wishlistId, projectName, categoryId, contractTotalFen, vendorName, note
            )
            emitMessage("已转为正式项目「$projectName」")
            onConverted(projId)
        }
    }

    fun convertWishlistToPayment(
        wishlistId: Long,
        amountFen: Long,
        categoryId: Long,
        stageLabel: String,
        paidAt: Long,
        paymentMethod: String,
        payer: String,
        vendorName: String,
        note: String
    ) {
        viewModelScope.launch {
            repository.convertWishlistToPayment(
                wishlistId, amountFen, categoryId, stageLabel, paidAt, paymentMethod, payer, vendorName, note
            )
            emitMessage("已转为单笔实付「$stageLabel」")
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            repository.loadDemoData()
            emitMessage("已载入装修示例账本（含窗户/装修公司等）")
        }
    }

    fun clearAllUserData() {
        viewModelScope.launch {
            repository.clearAllUserData()
            emitMessage("已清空全部记账数据")
        }
    }

    // ---- SAF Backup & Export ----

    fun exportZipBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    repository.exportZipBackup(out)
                } ?: error("无法写入所选文件")
            }.onSuccess { imgCount ->
                emitMessage("完整备份成功（已打包 $imgCount 张凭证图）")
            }.onFailure {
                emitMessage("备份失败：${it.message}")
            }
        }
    }

    fun restoreZipBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    repository.restoreZipBackup(input)
                } ?: error("无法读取备份文件")
            }.onSuccess { (payCount, imgCount) ->
                emitMessage("恢复成功：$payCount 笔账单、$imgCount 张凭证图")
            }.onFailure {
                emitMessage("恢复失败：${it.message}")
            }
        }
    }

    fun exportExcel(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    repository.exportExcelWorkbook(out)
                } ?: error("无法写入 Excel 文件")
            }.onSuccess {
                emitMessage("已导出 4 表 Excel 对账单 (.xlsx)")
            }.onFailure {
                emitMessage("导出 Excel 失败：${it.message}")
            }
        }
    }

    fun exportCsv(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    repository.exportCsv(out)
                } ?: error("无法写入 CSV 文件")
            }.onSuccess {
                emitMessage("已导出支付明细 (.csv)")
            }.onFailure {
                emitMessage("导出 CSV 失败：${it.message}")
            }
        }
    }

    companion object {
        fun factory(repository: ZhuZhangRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(repository) as T
                }
            }
    }
}
