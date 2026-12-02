package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.MeasurementUnit
import com.example.core.MoneyMath
import com.example.core.UnitConverter
import com.example.data.model.CateringCosting
import com.example.data.model.ContactRecord
import com.example.data.model.ExportCosting
import com.example.data.model.IncotermModel
import com.example.data.model.InventoryItem
import com.example.data.model.InventoryItemKind
import com.example.data.model.ProductionRun
import com.example.data.model.RecipeIngredient
import com.example.data.model.RecipeRecord
import com.example.data.model.StockMovement
import com.example.data.model.StockMovementType
import com.example.domain.CateringWhatIfParams
import com.example.domain.FinancialEngine
import com.example.ui.components.ClearImeOnDispose
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyFinanceState
import com.example.ui.components.ExecutiveHeroBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.neonOutwardPop
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel

@Composable
fun CostControlProScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "لوحة التكاليف",
        "المخزون والخامات",
        "تكلفة الوصفات",
        "مراقبة الإنتاج",
        "عقود الإعاشة",
        "التصدير الزراعي"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        when (selectedTab) {
            0 -> CostControlDashboardTab(bundle)
            1 -> InventoryAndMovementsTab(bundle, viewModel)
            2 -> RecipesCostingTab(bundle, viewModel)
            3 -> ProductionMonitoringTab(bundle, viewModel)
            4 -> CateringCostingTab(bundle, viewModel)
            5 -> ExportCostingTab(bundle, viewModel)
        }
    }
}

@Composable
private fun CostControlDashboardTab(bundle: FinanceDashboardBundle) {
    val totalInventoryValue = bundle.inventoryItems.sumOf {
        MoneyMath.computeLineCostMinor(it.currentQtyScaled, it.weightedAvgCostMilliMinor)
    }
    val lowStockItems = bundle.inventoryItems.filter {
        it.minStockQtyScaled > 0L && it.currentQtyScaled <= it.minStockQtyScaled
    }
    val negativeRecipes = bundle.recipes.filter {
        val b = FinancialEngine.calculateRecipeCost(it)
        it.sellingPricePerServingMinor > 0L && b.grossProfitPerServingMinor < 0L
    }
    val unprofitableCaterings = bundle.cateringCostings.filter {
        FinancialEngine.calculateCateringCosting(it).netProfitMinor < 0L
    }
    val totalWasteCost = bundle.productionRuns.sumOf { it.wasteCostMinor }
    val totalActualProd = bundle.productionRuns.sumOf { it.actualConsumedCostMinor }
    val wasteBps = MoneyMath.computeMarginBps(totalActualProd, totalWasteCost)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            ExecutiveHeroBanner(
                title = "COST CONTROL PRO",
                subtitle = "نظام الرقابة والتحكم في التكاليف والوصفات والإنتاج والتصدير",
                primaryMetricLabel = "إجمالي قيمة المخزون الحالية (بالمتوسط المرجح)",
                primaryMetricValue = MoneyMath.formatMoney(totalInventoryValue),
                secondaryMetricLabel = "نسبة الهالك الإنتاجي المسجل",
                secondaryMetricValue = MoneyMath.formatPercentFromBps(wasteBps)
            )
        }

        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = ElectricBlue,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(
                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("مؤشرات الرقابة الحرجة", style = MaterialTheme.typography.titleSmall, color = NeonTextPrimary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("أصناف وصلت للحد الأدنى:", style = MaterialTheme.typography.bodySmall)
                        Text("${lowStockItems.size}", fontWeight = FontWeight.Bold, color = if (lowStockItems.isNotEmpty()) LossRed else ProfitGreen)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("وصفات بهامش سالب:", style = MaterialTheme.typography.bodySmall)
                        Text("${negativeRecipes.size}", fontWeight = FontWeight.Bold, color = if (negativeRecipes.isNotEmpty()) LossRed else ProfitGreen)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("عقود إعاشة غير مربحة:", style = MaterialTheme.typography.bodySmall)
                        Text("${unprofitableCaterings.size}", fontWeight = FontWeight.Bold, color = if (unprofitableCaterings.isNotEmpty()) LossRed else ProfitGreen)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("انحرافات إنتاج غير مفسرة:", style = MaterialTheme.typography.bodySmall)
                        Text("${bundle.productionVariances.count { it.isAnomaly }}", fontWeight = FontWeight.Bold, color = BrightGold)
                    }
                }
            }
        }

        if (bundle.cateringCostings.isNotEmpty()) {
            item {
                val totalWorkingCap = bundle.cateringCostings.sumOf {
                    FinancialEngine.calculateCateringCosting(it).workingCapitalRequiredMinor
                }
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = ElectricBlue,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding)) {
                        Text("رأس المال العامل المطلوب لعقود الإعاشة المسجلة", style = MaterialTheme.typography.bodySmall)
                        Text(MoneyMath.formatMoney(totalWorkingCap), style = MaterialTheme.typography.titleMedium, color = ElectricBlue, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryAndMovementsTab(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    var showAddItem by remember { mutableStateOf(false) }
    var movingItem by remember { mutableStateOf<InventoryItem?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            Button(
                onClick = { showAddItem = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinanceDimens.PrimaryActionButtonSize)
                    .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                    .testTag("add_inventory_item_btn"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                Spacer(modifier = Modifier.width(4.dp))
                Text("إضافة مادة خام / منتج جديد")
            }
        }

        if (bundle.inventoryItems.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.Inventory,
                    title = "المخزون فارغ",
                    description = "أضف الخامات والمنتجات مع وحدة القياس الأساسية والحد الأدنى لتتبع المتوسط المرجح للتكلفة وتاريخ أسعار الموردين.",
                    actionLabel = "إضافة أول صنف",
                    onAction = { showAddItem = true }
                )
            }
        } else {
            items(bundle.inventoryItems, key = { it.id }) { item ->
                val unit = MeasurementUnit.safeValueOf(item.baseUnit)
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = ElectricBlue,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(
                        modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${InventoryItemKind.safeValueOf(item.itemKind).arabicLabel} • الوحدة: ${unit.arabicLabel}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                "${MoneyMath.formatQty(item.currentQtyScaled)} ${unit.arabicLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ElectricBlue
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("المتوسط المرجح: ${MoneyMath.milliMinorToUnitPriceDisplay(item.weightedAvgCostMilliMinor)} ${item.currency}", style = MaterialTheme.typography.bodySmall)
                            Text("آخر شراء: ${MoneyMath.milliMinorToUnitPriceDisplay(item.lastPurchaseCostMilliMinor)} ${item.currency}", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = { movingItem = item },
                            modifier = Modifier.height(36.dp),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                        ) {
                            Icon(Icons.Default.SwapVert, contentDescription = null, modifier = Modifier.size(FinanceDimens.SmallActionIconSize))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تسجيل شراء / صرف / مرتجع / هالك", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        if (bundle.stockMovements.isNotEmpty()) {
            item {
                Text("سجل حركات المخزون وأسعار الموردين (${bundle.stockMovements.size})", style = MaterialTheme.typography.titleSmall)
            }
            items(bundle.stockMovements.take(15), key = { it.id }) { m ->
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = RoyalPurple,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${m.itemName} • ${StockMovementType.safeValueOf(m.movementType).arabicLabel}", style = MaterialTheme.typography.labelLarge)
                            Text(MoneyMath.formatMoney(m.totalCostMinor), fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "${MoneyMath.formatQty(m.quantityInputScaled)} ${MeasurementUnit.safeValueOf(m.inputUnit).arabicLabel}" +
                                (m.supplierName?.let { " • المورد: $it" } ?: "") +
                                " • ${MoneyMath.formatDate(m.movementDateMillis)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    if (showAddItem) {
        InventoryItemDialog(
            onSave = { viewModel.saveInventoryItem(it); showAddItem = false },
            onDismiss = { showAddItem = false }
        )
    }

    movingItem?.let { item ->
        StockMovementDialog(
            item = item,
            suppliers = bundle.contacts,
            onSave = { mov -> viewModel.recordStockMovement(item, mov); movingItem = null },
            onDismiss = { movingItem = null }
        )
    }
}

@Composable
private fun RecipesCostingTab(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    var showAddRecipe by remember { mutableStateOf(false) }
    var deletingRecipe by remember { mutableStateOf<RecipeRecord?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            Button(
                onClick = { showAddRecipe = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinanceDimens.PrimaryActionButtonSize)
                    .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                    .testTag("add_recipe_btn"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                Spacer(modifier = Modifier.width(4.dp))
                Text("إنشاء وصفة / وجبة جديدة وحساب تكلفتها")
            }
        }

        if (bundle.recipes.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.RestaurantMenu,
                    title = "لا توجد وصفات مسجلة",
                    description = "أنشئ وصفة بمكوناتها ونسبة الهالك والتغليف والعمالة والطاقة والنقل لحساب تكلفة الوجبة وسعر التعادل.",
                    actionLabel = "إضافة أول وصفة",
                    onAction = { showAddRecipe = true }
                )
            }
        } else {
            items(bundle.recipes, key = { it.id }) { recipe ->
                val b = FinancialEngine.calculateRecipeCost(recipe)
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = if (b.grossProfitPerServingMinor >= 0L) ProfitGreen else LossRed,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(
                        modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("${recipe.name} (إصدار ${recipe.revisionNumber})", style = MaterialTheme.typography.titleSmall)
                                Text("${recipe.category} • ${recipe.servingsCount} وجبة/حصة", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                MoneyMath.formatMoney(b.costPerServingMinor, recipe.currency),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ElectricBlue
                            )
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("إجمالي التكلفة:", style = MaterialTheme.typography.bodySmall)
                            Text(MoneyMath.formatMoney(b.totalRecipeCostMinor, recipe.currency), fontWeight = FontWeight.SemiBold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("سعر البيع للوجبة / التعادل:", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${MoneyMath.formatMoney(b.sellingPricePerServingMinor)} / تعادل ${MoneyMath.formatMoney(b.breakEvenSellingPriceMinor)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("الربح للوجبة والهامش:", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${MoneyMath.formatMoney(b.grossProfitPerServingMinor)} (${MoneyMath.formatPercentFromBps(b.marginBps)})",
                                color = if (b.grossProfitPerServingMinor >= 0L) ProfitGreen else LossRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.duplicateRecipe(recipe) },
                                modifier = Modifier.height(34.dp),
                                shape = RoundedCornerShape(9.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(FinanceDimens.SmallActionIconSize))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("نسخ الوصفة", style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(
                                onClick = { deletingRecipe = recipe },
                                modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف الوصفة",
                                    tint = LossRed,
                                    modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    deletingRecipe?.let { target ->
        com.example.ui.components.ConfirmSensitiveActionDialog(
            title = "تأكيد حذف الوصفة",
            message = "هل أنت متأكد من حذف الوصفة (${target.name})؟",
            onConfirm = {
                viewModel.deleteRecipe(target)
                deletingRecipe = null
            },
            onDismiss = { deletingRecipe = null }
        )
    }

    if (showAddRecipe) {
        RecipeEditorDialog(
            inventoryItems = bundle.inventoryItems,
            onSave = { viewModel.saveRecipe(it); showAddRecipe = false },
            onDismiss = { showAddRecipe = false }
        )
    }
}

@Composable
private fun ProductionMonitoringTab(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    var showAddRun by remember { mutableStateOf(false) }
    val variances = bundle.productionVariances

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            Button(
                onClick = { showAddRun = true },
                enabled = bundle.recipes.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinanceDimens.PrimaryActionButtonSize)
                    .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                    .testTag("add_production_run_btn"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                Spacer(modifier = Modifier.width(4.dp))
                Text("تسجيل تشغيل إنتاج ومقارنة الاستهلاك")
            }
        }

        if (variances.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.Factory,
                    title = "لا توجد تشغيلات إنتاج مسجلة",
                    description = if (bundle.recipes.isEmpty()) {
                        "أنشئ وصفة أولاً ثم سجل الإنتاج المخطط والفعلي لرصد الانحرافات والهالك."
                    } else {
                        "سجّل الكميات المخططة والفعلية والمستهلك النظري والفعلي والهالك."
                    }
                )
            }
        } else {
            items(variances, key = { it.run.id }) { v ->
                val r = v.run
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = if (v.isAnomaly) LossRed else ProfitGreen,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(
                        modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(r.recipeName, style = MaterialTheme.typography.titleSmall)
                            Surface(
                                color = if (v.isAnomaly) LossRed.copy(alpha = 0.14f) else ProfitGreen.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(7.dp)
                            ) {
                                Text(
                                    if (v.isAnomaly) "انحراف غير معتاد" else "ضمن الحد الطبيعي",
                                    color = if (v.isAnomaly) LossRed else ProfitGreen,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("المخطط: ${MoneyMath.formatQty(r.plannedQtyScaled)}", style = MaterialTheme.typography.bodySmall)
                            Text("الفعلي: ${MoneyMath.formatQty(r.actualQtyScaled)}", style = MaterialTheme.typography.bodySmall)
                            Text("تالف: ${MoneyMath.formatQty(r.damagedQtyScaled)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("النظري: ${MoneyMath.formatMoney(r.theoreticalConsumedCostMinor)}", style = MaterialTheme.typography.bodySmall)
                            Text("الفعلي: ${MoneyMath.formatMoney(r.actualConsumedCostMinor)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "الانحراف: ${MoneyMath.formatMoney(v.varianceMinor)} (${MoneyMath.formatPercentFromBps(v.variancePercentBps)}) • الهالك: ${MoneyMath.formatMoney(r.wasteCostMinor)}",
                            color = if (v.varianceMinor > 0L) LossRed else ProfitGreen,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!r.lossReason.isNullOrBlank()) {
                            Text("سبب الفقد: ${r.lossReason}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (showAddRun) {
        ProductionRunDialog(
            recipes = bundle.recipes,
            onSave = { viewModel.saveProductionRun(it); showAddRun = false },
            onDismiss = { showAddRun = false }
        )
    }
}

@Composable
private fun CateringCostingTab(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    var showAdd by remember { mutableStateOf(false) }
    var deletingCatering by remember { mutableStateOf<CateringCosting?>(null) }
    var foodDelta by remember { mutableDoubleStateOf(0.0) }
    var laborDelta by remember { mutableDoubleStateOf(0.0) }
    var priceDelta by remember { mutableDoubleStateOf(0.0) }

    val whatIf = CateringWhatIfParams(
        foodPriceDeltaPct = foodDelta,
        laborDeltaPct = laborDelta,
        sellingPriceDeltaPct = priceDelta
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            Button(
                onClick = { showAdd = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinanceDimens.PrimaryActionButtonSize)
                    .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                    .testTag("add_catering_costing_btn"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                Spacer(modifier = Modifier.width(4.dp))
                Text("إضافة دراسة عقد تغذية مؤسسية / مدرسية")
            }
        }

        if (bundle.cateringCostings.isNotEmpty()) {
            item {
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = RoyalPurple,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding)) {
                        Text("محاكي الحساسية (What-If Simulation)", style = MaterialTheme.typography.titleSmall, color = NeonTextPrimary)
                        Text("تغير أسعار الغذاء: ${foodDelta.toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = foodDelta.toFloat(), onValueChange = { foodDelta = it.toDouble() }, valueRange = -25f..50f)
                        Text("تغير تكلفة العمالة: ${laborDelta.toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = laborDelta.toFloat(), onValueChange = { laborDelta = it.toDouble() }, valueRange = -25f..50f)
                        Text("تغير سعر بيع الوجبة: ${priceDelta.toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = priceDelta.toFloat(), onValueChange = { priceDelta = it.toDouble() }, valueRange = -25f..50f)
                    }
                }
            }
        }

        if (bundle.cateringCostings.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.RestaurantMenu,
                    title = "لا توجد دراسات عقود إعاشة",
                    description = "احسب تكلفة الوجبة ونقطة التعادل ورأس المال العامل المطلوب لعقود التغذية المدرسية والمؤسسية مع محاكاة تغير الأسعار.",
                    actionLabel = "إضافة دراسة عقد إعاشة",
                    onAction = { showAdd = true }
                )
            }
        } else {
            items(bundle.cateringCostings, key = { it.id }) { c ->
                val b = FinancialEngine.calculateCateringCosting(c, whatIf)
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = if (b.netProfitMinor >= 0L) ProfitGreen else LossRed,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(
                        modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(c.contractTitle, style = MaterialTheme.typography.titleSmall)
                            IconButton(
                                onClick = { deletingCatering = c },
                                modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف",
                                    tint = LossRed,
                                    modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                                )
                            }
                        }
                        Text("${c.beneficiariesCount} مستفيد × ${c.mealsPerDay} وجبة × ${c.operatingDays} يوم = ${b.totalMeals} وجبة", style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("إيراد العقد المتوقع:")
                            Text(MoneyMath.formatMoney(b.totalRevenueMinor, c.currency), fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("إجمالي التكاليف:")
                            Text(MoneyMath.formatMoney(b.totalCostMinor, c.currency), color = LossRed)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("صافي الربح / الخسارة:")
                            Text(
                                "${MoneyMath.formatMoney(b.netProfitMinor, c.currency)} (${MoneyMath.formatPercentFromBps(b.marginBps)})",
                                color = if (b.netProfitMinor >= 0L) ProfitGreen else LossRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("تكلفة الوجبة / أقل سعر بيع:")
                            Text(MoneyMath.formatMoney(b.minViablePricePerMealMinor, c.currency))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("نقطة التعادل:")
                            Text("${b.breakEvenMeals} وجبة")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("رأس المال العامل المطلوب:")
                            Text(MoneyMath.formatMoney(b.workingCapitalRequiredMinor, c.currency), color = ElectricBlue, fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("السيولة قبل بدء التشغيل:")
                            Text(MoneyMath.formatMoney(b.preOpsLiquidityRequiredMinor, c.currency))
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        CateringCostingDialog(
            onSave = { viewModel.saveCateringCosting(it); showAdd = false },
            onDismiss = { showAdd = false }
        )
    }

    deletingCatering?.let { target ->
        com.example.ui.components.ConfirmSensitiveActionDialog(
            title = "تأكيد حذف دراسة الإعاشة",
            message = "هل أنت متأكد من حذف دراسة عقد (${target.contractTitle})؟",
            onConfirm = {
                viewModel.deleteCateringCosting(target)
                deletingCatering = null
            },
            onDismiss = { deletingCatering = null }
        )
    }
}

@Composable
private fun ExportCostingTab(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    var showAdd by remember { mutableStateOf(false) }
    var deletingExport by remember { mutableStateOf<ExportCosting?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            Button(
                onClick = { showAdd = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinanceDimens.PrimaryActionButtonSize)
                    .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                    .testTag("add_export_costing_btn"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                Spacer(modifier = Modifier.width(4.dp))
                Text("إضافة دراسة شحنة تصدير زراعي (EXW / FOB / CIF)")
            }
        }

        if (bundle.exportCostings.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.LocalShipping,
                    title = "لا توجد دراسات تصدير زراعي",
                    description = "احسب تكلفة الكيلو والطن وصافي الوزن القابل للتصدير بعد الفرز والرفض ومصاريف الشحن والتبريد والجمارك والبنوك بنماذج EXW وFOB وCIF.",
                    actionLabel = "إضافة دراسة تصدير",
                    onAction = { showAdd = true }
                )
            }
        } else {
            items(bundle.exportCostings, key = { it.id }) { e ->
                val b = FinancialEngine.calculateExportCosting(e)
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = ElectricBlue,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(
                        modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${e.shipmentName} — ${e.cropName}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${IncotermModel.safeValueOf(e.incoterm).arabicLabel} • سعر الصرف: ${MoneyMath.formatQty(e.exchangeRateToEgpScaled)} (${MoneyMath.formatDate(e.exchangeRateDateMillis)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricBlue
                                )
                            }
                            IconButton(
                                onClick = { deletingExport = e },
                                modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف",
                                    tint = LossRed,
                                    modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                                )
                            }
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("المشترى: ${MoneyMath.formatQty(b.grossKgScaled)} كجم")
                            Text("المرفوض: ${MoneyMath.formatQty(b.rejectedKgScaled)} كجم (${MoneyMath.formatPercentFromBps(b.weightLossBps)})")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("الصافي للتصدير:")
                            Text("${MoneyMath.formatQty(b.netExportableKgScaled)} كجم", fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("إجمالي تكلفة الشحنة:")
                            Text(MoneyMath.formatMoney(b.totalShipmentCostEgpMinor), fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("تكلفة الكيلو / الطن:")
                            Text("${MoneyMath.formatMoney(b.costPerKgEgpMinor)} / ${MoneyMath.formatMoney(b.costPerTonEgpMinor)}")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("الإيراد المتوقع (${e.sellingCurrency}):")
                            Text("${MoneyMath.formatMoney(b.expectedRevenueForeignMinor, e.sellingCurrency)} (${MoneyMath.formatMoney(b.expectedRevenueEgpMinor)})")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("صافي الربح والهامش:")
                            Text(
                                "${MoneyMath.formatMoney(b.netProfitEgpMinor)} (${MoneyMath.formatPercentFromBps(b.marginBps)})",
                                color = if (b.netProfitEgpMinor >= 0L) ProfitGreen else LossRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        ExportCostingDialog(
            onSave = { viewModel.saveExportCosting(it); showAdd = false },
            onDismiss = { showAdd = false }
        )
    }

    deletingExport?.let { target ->
        com.example.ui.components.ConfirmSensitiveActionDialog(
            title = "تأكيد حذف دراسة التصدير",
            message = "هل أنت متأكد من حذف دراسة شحنة (${target.shipmentName})؟",
            onConfirm = {
                viewModel.deleteExportCosting(target)
                deletingExport = null
            },
            onDismiss = { deletingExport = null }
        )
    }
}

@Composable
private fun InventoryItemDialog(
    onSave: (InventoryItem) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(InventoryItemKind.RAW_MATERIAL) }
    var baseUnit by remember { mutableStateOf(MeasurementUnit.KILOGRAM) }
    var qtyText by remember { mutableStateOf("0") }
    var minQtyText by remember { mutableStateOf("0") }
    var unitCostText by remember { mutableStateOf("0") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة صنف مخزون") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الصنف *") }, modifier = Modifier.fillMaxWidth())
                DropdownSelectorField(
                    label = "التصنيف",
                    selectedText = kind.arabicLabel,
                    options = InventoryItemKind.entries.map { it to it.arabicLabel },
                    onSelected = { kind = it }
                )
                DropdownSelectorField(
                    label = "وحدة القياس الأساسية",
                    selectedText = baseUnit.arabicLabel,
                    options = MeasurementUnit.entries.map { it to it.arabicLabel },
                    onSelected = { baseUnit = it }
                )
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("الرصيد الافتتاحي") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = minQtyText, onValueChange = { minQtyText = it }, label = { Text("حد التنبيه الأدنى") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = unitCostText, onValueChange = { unitCostText = it }, label = { Text("تكلفة الوحدة الحالية (ج.م)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = MoneyMath.parseToScaled(qtyText.ifBlank { "0" })
                    val minQ = MoneyMath.parseToScaled(minQtyText.ifBlank { "0" }) ?: 0L
                    val costMinor = MoneyMath.parseToMinor(unitCostText.ifBlank { "0" }) ?: 0L
                    if (name.isBlank() || qty == null) {
                        error = "أدخل اسم الصنف والكمية بشكل صحيح"
                    } else {
                        val milli = MoneyMath.unitPriceMinorToMilliMinor(costMinor)
                        onSave(
                            InventoryItem(
                                name = name.trim(),
                                itemKind = kind.name,
                                baseUnit = baseUnit.name,
                                currentQtyScaled = qty,
                                minStockQtyScaled = minQ,
                                weightedAvgCostMilliMinor = milli,
                                lastPurchaseCostMilliMinor = milli
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun StockMovementDialog(
    item: InventoryItem,
    suppliers: List<ContactRecord>,
    onSave: (StockMovement) -> Unit,
    onDismiss: () -> Unit
) {
    val baseUnit = MeasurementUnit.safeValueOf(item.baseUnit)
    val compatible = UnitConverter.compatibleUnits(baseUnit)
    var movType by remember { mutableStateOf(StockMovementType.PURCHASE) }
    var inputUnit by remember { mutableStateOf(baseUnit) }
    var qtyText by remember { mutableStateOf("") }
    var unitCostText by remember { mutableStateOf(MoneyMath.milliMinorToUnitPriceDisplay(item.weightedAvgCostMilliMinor).replace(",", "")) }
    var supplier by remember { mutableStateOf<ContactRecord?>(null) }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حركة مخزون: ${item.name}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DropdownSelectorField(
                    label = "نوع الحركة",
                    selectedText = movType.arabicLabel,
                    options = StockMovementType.entries.map { it to it.arabicLabel },
                    onSelected = { movType = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("الكمية *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    DropdownSelectorField(
                        label = "الوحدة",
                        selectedText = inputUnit.arabicLabel,
                        options = compatible.map { it to it.arabicLabel },
                        onSelected = { inputUnit = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = unitCostText,
                    onValueChange = { unitCostText = it },
                    label = { Text("تكلفة وحدة الأساس (${baseUnit.arabicLabel})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (suppliers.isNotEmpty()) {
                    DropdownSelectorField(
                        label = "المورد (اختياري)",
                        selectedText = supplier?.name ?: "بدون مورد",
                        options = listOf(null to "بدون مورد") + suppliers.map { it to it.name },
                        onSelected = { supplier = it }
                    )
                }
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("البيان / سبب الحركة") }, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = MoneyMath.parseToScaled(qtyText)
                    val costMinor = MoneyMath.parseToMinor(unitCostText.ifBlank { "0" }) ?: 0L
                    if (q == null || q <= 0L) {
                        error = "أدخل كمية صحيحة أكبر من الصفر"
                    } else {
                        onSave(
                            StockMovement(
                                itemId = item.id,
                                itemName = item.name,
                                movementType = movType.name,
                                quantityInputScaled = q,
                                inputUnit = inputUnit.name,
                                unitCostMilliMinor = MoneyMath.unitPriceMinorToMilliMinor(costMinor),
                                supplierContactId = supplier?.id,
                                supplierName = supplier?.name,
                                movementDateMillis = System.currentTimeMillis(),
                                reason = reason.ifBlank { null }
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("تسجيل الحركة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun RecipeEditorDialog(
    inventoryItems: List<InventoryItem>,
    onSave: (RecipeRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("وجبات مدرسية") }
    var servingsText by remember { mutableStateOf("100") }
    var lossPctText by remember { mutableStateOf("5") }
    var packagingText by remember { mutableStateOf("0") }
    var laborText by remember { mutableStateOf("0") }
    var energyText by remember { mutableStateOf("0") }
    var transportText by remember { mutableStateOf("0") }
    var overheadText by remember { mutableStateOf("0") }
    var sellingText by remember { mutableStateOf("0") }

    val ingredients = remember { mutableStateListOf<RecipeIngredient>() }
    var ingName by remember { mutableStateOf(inventoryItems.firstOrNull()?.name ?: "") }
    var ingItem by remember { mutableStateOf(inventoryItems.firstOrNull()) }
    var ingQtyText by remember { mutableStateOf("") }
    var ingUnitCostText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء وصفة وحساب تكلفتها") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم الوصفة / الوجبة *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("الفئة") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = servingsText, onValueChange = { servingsText = it }, label = { Text("عدد الوجبات *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lossPctText, onValueChange = { lossPctText = it }, label = { Text("نسبة فاقد التحضير %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Text("المكونات (${ingredients.size}):", style = MaterialTheme.typography.titleSmall)
                if (inventoryItems.isNotEmpty()) {
                    DropdownSelectorField(
                        label = "اختيار خامة من المخزون",
                        selectedText = ingItem?.name ?: "مكون يدوي",
                        options = inventoryItems.map { it to it.name },
                        onSelected = {
                            ingItem = it
                            ingName = it.name
                            ingUnitCostText = MoneyMath.milliMinorToUnitPriceDisplay(it.weightedAvgCostMilliMinor).replace(",", "")
                        }
                    )
                }
                OutlinedTextField(value = ingName, onValueChange = { ingName = it }, label = { Text("اسم المكون") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = ingQtyText, onValueChange = { ingQtyText = it }, label = { Text("الكمية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = ingUnitCostText, onValueChange = { ingUnitCostText = it }, label = { Text("سعر الوحدة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                OutlinedButton(
                    onClick = {
                        val q = MoneyMath.parseToScaled(ingQtyText)
                        val c = MoneyMath.parseToMinor(ingUnitCostText)
                        if (ingName.isNotBlank() && q != null && q > 0L && c != null) {
                            ingredients.add(
                                RecipeIngredient(
                                    itemId = ingItem?.id ?: "",
                                    itemName = ingName.trim(),
                                    quantityScaled = q,
                                    unit = ingItem?.baseUnit ?: MeasurementUnit.KILOGRAM.name,
                                    unitCostMilliMinor = MoneyMath.unitPriceMinorToMilliMinor(c)
                                )
                            )
                            ingQtyText = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("+ إضافة المكون إلى الوصفة") }

                ingredients.forEach { ing ->
                    Text(
                        "• ${ing.itemName}: ${MoneyMath.formatQty(ing.quantityScaled)} (${MoneyMath.formatMoney(MoneyMath.computeLineCostMinor(ing.quantityScaled, ing.unitCostMilliMinor))})",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = packagingText, onValueChange = { packagingText = it }, label = { Text("تغليف") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = laborText, onValueChange = { laborText = it }, label = { Text("عمالة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = energyText, onValueChange = { energyText = it }, label = { Text("طاقة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = transportText, onValueChange = { transportText = it }, label = { Text("نقل") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = overheadText, onValueChange = { overheadText = it }, label = { Text("غير مباشر") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sellingText, onValueChange = { sellingText = it }, label = { Text("سعر بيع الوجبة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val srv = servingsText.toLongOrNull() ?: 0L
                    if (name.isBlank() || srv <= 0L) {
                        error = "أدخل اسم الوصفة وعدد الوجبات"
                    } else {
                        onSave(
                            RecipeRecord(
                                name = name.trim(),
                                category = category.trim(),
                                servingsCount = srv,
                                prepLossPercentBps = MoneyMath.parsePercentToBps(lossPctText) ?: 0L,
                                packagingCostMinor = MoneyMath.parseToMinor(packagingText) ?: 0L,
                                laborCostMinor = MoneyMath.parseToMinor(laborText) ?: 0L,
                                energyCostMinor = MoneyMath.parseToMinor(energyText) ?: 0L,
                                transportCostMinor = MoneyMath.parseToMinor(transportText) ?: 0L,
                                overheadCostMinor = MoneyMath.parseToMinor(overheadText) ?: 0L,
                                sellingPricePerServingMinor = MoneyMath.parseToMinor(sellingText) ?: 0L,
                                ingredients = ingredients.toList()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("حفظ الوصفة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun ProductionRunDialog(
    recipes: List<RecipeRecord>,
    onSave: (ProductionRun) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRecipe by remember { mutableStateOf(recipes.first()) }
    var plannedText by remember { mutableStateOf("100") }
    var actualText by remember { mutableStateOf("100") }
    var theoCostText by remember { mutableStateOf("") }
    var actCostText by remember { mutableStateOf("") }
    var wasteCostText by remember { mutableStateOf("0") }
    var damagedText by remember { mutableStateOf("0") }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل تشغيل إنتاج") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DropdownSelectorField(
                    label = "الوصفة",
                    selectedText = selectedRecipe.name,
                    options = recipes.map { it to it.name },
                    onSelected = { selectedRecipe = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = plannedText, onValueChange = { plannedText = it }, label = { Text("الإنتاج المخطط") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = actualText, onValueChange = { actualText = it }, label = { Text("الإنتاج الفعلي") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = theoCostText, onValueChange = { theoCostText = it }, label = { Text("تكلفة الاستهلاك النظري *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = actCostText, onValueChange = { actCostText = it }, label = { Text("تكلفة الاستهلاك الفعلي *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = wasteCostText, onValueChange = { wasteCostText = it }, label = { Text("قيمة الهالك") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = damagedText, onValueChange = { damagedText = it }, label = { Text("الكمية التالفة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("سبب الفقد / الانحراف") }, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val theo = MoneyMath.parseToMinor(theoCostText)
                    val act = MoneyMath.parseToMinor(actCostText)
                    if (theo == null || act == null) {
                        error = "أدخل الاستهلاك النظري والفعلي"
                    } else {
                        onSave(
                            ProductionRun(
                                recipeId = selectedRecipe.id,
                                recipeName = selectedRecipe.name,
                                plannedQtyScaled = MoneyMath.parseToScaled(plannedText) ?: 0L,
                                actualQtyScaled = MoneyMath.parseToScaled(actualText) ?: 0L,
                                theoreticalConsumedCostMinor = theo,
                                actualConsumedCostMinor = act,
                                wasteCostMinor = MoneyMath.parseToMinor(wasteCostText) ?: 0L,
                                damagedQtyScaled = MoneyMath.parseToScaled(damagedText) ?: 0L,
                                lossReason = reason.ifBlank { null },
                                runDateMillis = System.currentTimeMillis()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("حفظ التشغيل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun CateringCostingDialog(
    onSave: (CateringCosting) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var benText by remember { mutableStateOf("500") }
    var mealsDayText by remember { mutableStateOf("1") }
    var daysText by remember { mutableStateOf("22") }
    var sellingText by remember { mutableStateOf("") }
    var foodText by remember { mutableStateOf("") }
    var packText by remember { mutableStateOf("0") }
    var laborText by remember { mutableStateOf("0") }
    var transText by remember { mutableStateOf("0") }
    var fuelText by remember { mutableStateOf("0") }
    var utilText by remember { mutableStateOf("0") }
    var mgmtText by remember { mutableStateOf("0") }
    var lagText by remember { mutableStateOf("30") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("دراسة تكلفة عقد إعاشة") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان العقد / المدرسة / المصنع *") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = benText, onValueChange = { benText = it }, label = { Text("المستفيدون") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = mealsDayText, onValueChange = { mealsDayText = it }, label = { Text("وجبات/يوم") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = daysText, onValueChange = { daysText = it }, label = { Text("الأيام") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sellingText, onValueChange = { sellingText = it }, label = { Text("سعر بيع الوجبة *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = foodText, onValueChange = { foodText = it }, label = { Text("غذاء/وجبة *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = packText, onValueChange = { packText = it }, label = { Text("تغليف/وجبة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lagText, onValueChange = { lagText = it }, label = { Text("فترة التحصيل (يوم)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = laborText, onValueChange = { laborText = it }, label = { Text("إجمالي العمالة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = transText, onValueChange = { transText = it }, label = { Text("النقل") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = fuelText, onValueChange = { fuelText = it }, label = { Text("الوقود") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = utilText, onValueChange = { utilText = it }, label = { Text("المرافق") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = mgmtText, onValueChange = { mgmtText = it }, label = { Text("مصروفات إدارية إضافية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sell = MoneyMath.parseToMinor(sellingText)
                    val food = MoneyMath.parseToMinor(foodText)
                    if (title.isBlank() || sell == null || food == null) {
                        error = "أدخل عنوان العقد وسعر البيع وتكلفة الغذاء للوجبة"
                    } else {
                        onSave(
                            CateringCosting(
                                contractTitle = title.trim(),
                                beneficiariesCount = benText.toLongOrNull() ?: 0L,
                                mealsPerDay = mealsDayText.toLongOrNull() ?: 1L,
                                operatingDays = daysText.toLongOrNull() ?: 1L,
                                sellingPricePerMealMinor = sell,
                                foodCostPerMealMinor = food,
                                packagingCostPerMealMinor = MoneyMath.parseToMinor(packText) ?: 0L,
                                laborCostTotalMinor = MoneyMath.parseToMinor(laborText) ?: 0L,
                                transportCostTotalMinor = MoneyMath.parseToMinor(transText) ?: 0L,
                                fuelCostTotalMinor = MoneyMath.parseToMinor(fuelText) ?: 0L,
                                utilitiesCostTotalMinor = MoneyMath.parseToMinor(utilText) ?: 0L,
                                managementOverheadMinor = MoneyMath.parseToMinor(mgmtText) ?: 0L,
                                collectionLagDays = lagText.toLongOrNull() ?: 30L
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("حفظ الدراسة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun ExportCostingDialog(
    onSave: (ExportCosting) -> Unit,
    onDismiss: () -> Unit
) {
    var shipment by remember { mutableStateOf("") }
    var crop by remember { mutableStateOf("") }
    var incoterm by remember { mutableStateOf(IncotermModel.FOB) }
    var grossKgText by remember { mutableStateOf("") }
    var rejectedKgText by remember { mutableStateOf("0") }
    var purchaseText by remember { mutableStateOf("") }
    var harvestText by remember { mutableStateOf("0") }
    var sortText by remember { mutableStateOf("0") }
    var labWashText by remember { mutableStateOf("0") }
    var packText by remember { mutableStateOf("0") }
    var coldText by remember { mutableStateOf("0") }
    var transText by remember { mutableStateOf("0") }
    var customsText by remember { mutableStateOf("0") }
    var shipText by remember { mutableStateOf("0") }
    var insText by remember { mutableStateOf("0") }
    var bankText by remember { mutableStateOf("0") }
    var docsText by remember { mutableStateOf("0") }
    var sellCurrency by remember { mutableStateOf("USD") }
    var exRateText by remember { mutableStateOf("") }
    var rateDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var priceTonForeignText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("دراسة تصدير حاصلات زراعية") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = shipment, onValueChange = { shipment = it }, label = { Text("اسم الشحنة *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = crop, onValueChange = { crop = it }, label = { Text("المحصول الزراعي *") }, modifier = Modifier.fillMaxWidth())
                DropdownSelectorField(
                    label = "نموذج التسليم (Incoterm)",
                    selectedText = incoterm.arabicLabel,
                    options = IncotermModel.entries.map { it to it.arabicLabel },
                    onSelected = { incoterm = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = grossKgText, onValueChange = { grossKgText = it }, label = { Text("الوزن المشترى (كجم) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rejectedKgText, onValueChange = { rejectedKgText = it }, label = { Text("الرفض/الفرز (كجم)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = purchaseText, onValueChange = { purchaseText = it }, label = { Text("تكلفة شراء المحصول (ج.م) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = harvestText, onValueChange = { harvestText = it }, label = { Text("جمع وحصاد") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sortText, onValueChange = { sortText = it }, label = { Text("فرز وتدريج") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = labWashText, onValueChange = { labWashText = it }, label = { Text("غسيل/معمل") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = packText, onValueChange = { packText = it }, label = { Text("تعبئة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = coldText, onValueChange = { coldText = it }, label = { Text("تخزين وتبريد") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = transText, onValueChange = { transText = it }, label = { Text("نقل داخلي") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = customsText, onValueChange = { customsText = it }, label = { Text("تخليص جمركي") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = shipText, onValueChange = { shipText = it }, label = { Text("شحن دولي") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = insText, onValueChange = { insText = it }, label = { Text("تأمين") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bankText, onValueChange = { bankText = it }, label = { Text("عمولات بنكية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = docsText, onValueChange = { docsText = it }, label = { Text("شهادات ومستندات ومصاريف أخرى") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sellCurrency, onValueChange = { sellCurrency = it.uppercase() }, label = { Text("عملة البيع") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = exRateText, onValueChange = { exRateText = it }, label = { Text("سعر الصرف للجنيه *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                DatePickerField(label = "تاريخ سعر الصرف", dateMillis = rateDateMillis, onDateSelected = { rateDateMillis = it })
                OutlinedTextField(value = priceTonForeignText, onValueChange = { priceTonForeignText = it }, label = { Text("سعر بيع الطن بالعملة الأجنبية *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val gross = MoneyMath.parseToScaled(grossKgText)
                    val purch = MoneyMath.parseToMinor(purchaseText)
                    val rate = MoneyMath.parseToScaled(exRateText)
                    val priceTon = MoneyMath.parseToMinor(priceTonForeignText)
                    if (shipment.isBlank() || crop.isBlank() || gross == null || gross <= 0L || purch == null || rate == null || rate <= 0L || priceTon == null) {
                        error = "يرجى إدخال اسم الشحنة والمحصول والوزن والتكلفة وسعر الصرف الفعلي وسعر بيع الطن"
                    } else {
                        onSave(
                            ExportCosting(
                                shipmentName = shipment.trim(),
                                cropName = crop.trim(),
                                incoterm = incoterm.name,
                                grossPurchasedKgScaled = gross,
                                rejectedKgScaled = MoneyMath.parseToScaled(rejectedKgText) ?: 0L,
                                purchaseCostMinor = purch,
                                harvestingCostMinor = MoneyMath.parseToMinor(harvestText) ?: 0L,
                                sortingGradingCostMinor = MoneyMath.parseToMinor(sortText) ?: 0L,
                                washingTreatmentLabCostMinor = MoneyMath.parseToMinor(labWashText) ?: 0L,
                                packagingCostMinor = MoneyMath.parseToMinor(packText) ?: 0L,
                                storageRefrigCostMinor = MoneyMath.parseToMinor(coldText) ?: 0L,
                                internalTransportCostMinor = MoneyMath.parseToMinor(transText) ?: 0L,
                                customsClearanceCostMinor = MoneyMath.parseToMinor(customsText) ?: 0L,
                                shippingCostMinor = MoneyMath.parseToMinor(shipText) ?: 0L,
                                insuranceCostMinor = MoneyMath.parseToMinor(insText) ?: 0L,
                                bankFeesCostMinor = MoneyMath.parseToMinor(bankText) ?: 0L,
                                exportDocsOtherCostMinor = MoneyMath.parseToMinor(docsText) ?: 0L,
                                sellingCurrency = sellCurrency.ifBlank { "USD" },
                                exchangeRateToEgpScaled = rate,
                                exchangeRateDateMillis = rateDateMillis,
                                sellingPricePerTonForeignMinor = priceTon
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("حفظ الدراسة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
