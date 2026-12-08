package com.zhuzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhuzhang.app.ui.components.ProjectProgressCard
import com.zhuzhang.app.ui.components.SurfaceCard
import com.zhuzhang.app.ui.state.MainUiState
import com.zhuzhang.app.ui.theme.ZhuZhangTheme

@Composable
fun ProjectsScreen(
    uiState: MainUiState,
    requestedSubTab: Int,
    onConsumeSubTab: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onCreateProject: () -> Unit,
    onOpenVendor: (String) -> Unit,
    onCreateVendor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = ZhuZhangTheme.palette
    var subTab by remember { mutableIntStateOf(0) } // 0: 进行中, 1: 商家, 2: 已结清
    var filterCatId by remember { mutableStateOf<Long?>(null) }
    var vendorQuery by remember { mutableStateOf("") }

    LaunchedEffect(requestedSubTab) {
        if (requestedSubTab in 0..2) {
            subTab = requestedSubTab
            onConsumeSubTab()
        }
    }

    val filteredActive = remember(uiState.activeProjects, filterCatId) {
        uiState.activeProjects.filter { filterCatId == null || it.project.categoryId == filterCatId }
    }
    val filteredVendors = remember(uiState.vendorSummaries, vendorQuery) {
        val q = vendorQuery.trim().lowercase()
        if (q.isEmpty()) uiState.vendorSummaries else {
            uiState.vendorSummaries.filter { v ->
                v.name.lowercase().contains(q) ||
                    v.contact.lowercase().contains(q) ||
                    v.address.lowercase().contains(q) ||
                    v.note.lowercase().contains(q)
            }
        }
    }
    val filteredSettled = remember(uiState.settledProjects, filterCatId) {
        uiState.settledProjects.filter { filterCatId == null || it.project.categoryId == filterCatId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas)
            .padding(horizontal = 16.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "项目与商家",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = p.textPrimary
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(p.terracottaSoft)
                    .clickable {
                        if (subTab == 1) onCreateVendor() else onCreateProject()
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = p.terracotta, modifier = Modifier.size(16.dp))
                Text(
                    text = if (subTab == 1) "建商家" else "建项目",
                    style = MaterialTheme.typography.labelMedium,
                    color = p.terracotta
                )
            }
        }

        // Clean 3-pill sub-tabs: 进行中 / 商家 / 已结清
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(p.chipBg)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val tabs = listOf(
                0 to "进行中 (${uiState.activeProjects.size})",
                1 to "商家 (${uiState.vendorSummaries.size})",
                2 to "已结清 (${uiState.settledProjects.size})"
            )
            tabs.forEach { (idx, title) ->
                val selected = subTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) p.surface else Color.Transparent)
                        .clickable { subTab = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) p.textPrimary else p.textMuted,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (subTab == 1) {
            OutlinedTextField(
                value = vendorQuery,
                onValueChange = { vendorQuery = it },
                placeholder = { Text("搜索店铺名、联系人或摊位地址", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (vendorQuery.isNotEmpty()) {
                        IconButton(onClick = { vendorQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清除", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "cat_all") {
                    FilterChip(
                        selected = filterCatId == null,
                        onClick = { filterCatId = null },
                        label = { Text("全部大类") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.terracotta,
                            selectedLabelColor = Color.White
                        )
                    )
                }
                items(uiState.categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = filterCatId == cat.id,
                        onClick = { filterCatId = if (filterCatId == cat.id) null else cat.id },
                        label = { Text(cat.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = p.terracotta,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (subTab) {
                0 -> {
                    if (filteredActive.isEmpty()) {
                        item {
                            SurfaceCard(contentPadding = 22) {
                                Text("暂无进行中的组合项目", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "把“窗户”“装修公司”“全屋定制”这类需要分多次付款的大项建为项目，定金/中期款/尾款一目了然。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.textMuted
                                )
                            }
                        }
                    } else {
                        items(filteredActive, key = { it.project.id }) { summary ->
                            ProjectProgressCard(
                                summary = summary,
                                onClick = { onOpenProject(summary.project.id) }
                            )
                        }
                    }
                }

                1 -> {
                    item(key = "vendor_banner") {
                        SurfaceCard(contentPadding = 13) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Storefront, contentDescription = null, tint = p.terracotta)
                                Column {
                                    Text("同店商家自动组合", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = p.textPrimary)
                                    Text("在同一家店买的多笔零星单笔会自动归到一起，方便找店与售后", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                }
                            }
                        }
                    }

                    if (filteredVendors.isEmpty()) {
                        item {
                            SurfaceCard(contentPadding = 22) {
                                Text("暂无商家店铺分组", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "记零星单笔时填写或选择「商家/店铺」，或在「明细」页多选几笔后点「归为同商家」，就会自动汇总在这里。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.textMuted
                                )
                            }
                        }
                    } else {
                        items(filteredVendors, key = { "v_${it.name}" }) { vendor ->
                            VendorSummaryCard(
                                summary = vendor,
                                onClick = { onOpenVendor(vendor.name) }
                            )
                        }
                    }
                }

                2 -> {
                    if (filteredSettled.isEmpty()) {
                        item {
                            SurfaceCard(contentPadding = 22) {
                                Text("还没有已结清的项目", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "付完尾款或与商家结清后，可在项目详情页点「标记已结清」，自动归档并清零剩余待付。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.textMuted
                                )
                            }
                        }
                    } else {
                        items(filteredSettled, key = { it.project.id }) { summary ->
                            ProjectProgressCard(
                                summary = summary,
                                onClick = { onOpenProject(summary.project.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
