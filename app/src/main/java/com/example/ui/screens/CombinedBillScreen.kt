package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CalculationEntity
import com.example.data.local.ShopProfile
import com.example.domain.BillItemMode
import com.example.domain.BillLineItem
import com.example.domain.CalculatorEngine
import com.example.domain.WeightUnit
import com.example.localization.LocalStrings
import com.example.receipt.ReceiptFormatter
import com.example.receipt.ReceiptPdfHelper
import com.example.ui.components.NarendraTopBar
import com.example.ui.components.ResultDetailRow
import com.example.ui.components.WhatsAppActionButton
import com.example.ui.theme.translucentCardBorderColor
import com.example.ui.theme.translucentCardSurfaceColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CombinedBillScreen(
    billItems: List<BillLineItem>,
    historyItems: List<CalculationEntity>,
    shopProfile: ShopProfile,
    onAddWeightItem: (itemName: String, pricePerKg: BigDecimal, weight: BigDecimal, unit: WeightUnit) -> Unit,
    onAddPieceItem: (itemName: String, pricePerPiece: BigDecimal, quantity: BigDecimal) -> Unit,
    onAddOldBalanceItem: (title: String, amount: BigDecimal, detailText: String) -> Unit,
    onAddHistoryItem: (CalculationEntity) -> Boolean,
    onRemoveItem: (Long) -> Unit,
    onClearBill: () -> Unit,
    onSaveBillToHistory: (kgLabel: String, gramLabel: String, pieceLabel: String, onSaved: (CalculationEntity) -> Unit) -> Unit,
    onOpenReceipt: (Long) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var entryMode by remember { mutableStateOf(BillItemMode.WEIGHT) }
    var itemName by remember { mutableStateOf("") }
    var priceInput by remember { mutableStateOf("") }
    var weightOrQtyInput by remember { mutableStateOf("") }
    var oldBalanceAmountInput by remember { mutableStateOf("") }
    var selectedUnit by remember { mutableStateOf(WeightUnit.KG) }
    var priceError by remember { mutableStateOf(false) }
    var qtyOrWeightError by remember { mutableStateOf(false) }
    var oldBalanceAmountError by remember { mutableStateOf(false) }
    var showHistoryPicker by remember { mutableStateOf(false) }

    val totals = remember(billItems) {
        CalculatorEngine.calculateCombinedBillTotals(billItems)
    }

    val pickableHistory = remember(historyItems) {
        historyItems.mapNotNull { entity ->
            val amt = CalculatorEngine.extractPositiveAmount(entity)
            if (amt != null) entity to amt else null
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NarendraTopBar(
                title = strings.combinedBillTitle,
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showHistoryPicker = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bill_pick_history_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = strings.pickFromHistoryBtn,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (billItems.isNotEmpty()) {
                        TextButton(
                            onClick = onClearBill,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bill_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = strings.clearBill,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.clearBill, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Entry Card: By Weight / By Piece / Old Balance (Purana Hisab)
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                        border = BorderStroke(1.dp, translucentCardBorderColor()),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = entryMode == BillItemMode.WEIGHT,
                                    onClick = {
                                        if (entryMode != BillItemMode.WEIGHT) {
                                            entryMode = BillItemMode.WEIGHT
                                            weightOrQtyInput = ""
                                            priceError = false
                                            qtyOrWeightError = false
                                            oldBalanceAmountError = false
                                        }
                                    },
                                    label = {
                                        Text(
                                            strings.byWeightTab,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("bill_mode_weight")
                                )
                                FilterChip(
                                    selected = entryMode == BillItemMode.PIECE,
                                    onClick = {
                                        if (entryMode != BillItemMode.PIECE) {
                                            entryMode = BillItemMode.PIECE
                                            weightOrQtyInput = ""
                                            priceError = false
                                            qtyOrWeightError = false
                                            oldBalanceAmountError = false
                                        }
                                    },
                                    label = {
                                        Text(
                                            strings.byPieceTab,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("bill_mode_piece")
                                )
                                FilterChip(
                                    selected = entryMode == BillItemMode.OLD_BALANCE,
                                    onClick = {
                                        if (entryMode != BillItemMode.OLD_BALANCE) {
                                            entryMode = BillItemMode.OLD_BALANCE
                                            priceError = false
                                            qtyOrWeightError = false
                                            oldBalanceAmountError = false
                                        }
                                    },
                                    label = {
                                        Text(
                                            strings.oldBalanceTab,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("bill_mode_old_balance")
                                )
                            }

                            if (entryMode == BillItemMode.OLD_BALANCE) {
                                OutlinedTextField(
                                    value = itemName,
                                    onValueChange = { itemName = it },
                                    label = { Text(strings.oldBalanceNoteLabel) },
                                    placeholder = { Text(strings.oldBalanceNoteHint) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bill_old_balance_note_input")
                                )

                                OutlinedTextField(
                                    value = oldBalanceAmountInput,
                                    onValueChange = { raw ->
                                        oldBalanceAmountInput = filterDecimal(raw)
                                        oldBalanceAmountError = false
                                    },
                                    label = { Text(strings.oldBalanceAmountLabel) },
                                    prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                                    isError = oldBalanceAmountError,
                                    supportingText = if (oldBalanceAmountError) {
                                        { Text(strings.invalidAmountError) }
                                    } else null,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bill_old_balance_amount_input")
                                )

                                val oldBalancePresets = remember { listOf("50", "100", "200", "500", "1000") }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    oldBalancePresets.forEach { amt ->
                                        AssistChip(
                                            onClick = {
                                                oldBalanceAmountInput = amt
                                                oldBalanceAmountError = false
                                            },
                                            label = { Text("₹$amt") }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val amount = CalculatorEngine.parsePositiveDecimal(oldBalanceAmountInput)
                                            if (amount == null) {
                                                oldBalanceAmountError = true
                                                return@Button
                                            }
                                            onAddOldBalanceItem(itemName, amount, "")
                                            itemName = ""
                                            oldBalanceAmountInput = ""
                                            scope.launch {
                                                snackbarHostState.showSnackbar(strings.addedToBill)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("bill_add_old_balance_button")
                                    ) {
                                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.addOldBalanceBtn,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { showHistoryPicker = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("bill_pick_history_button")
                                ) {
                                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.pickFromHistoryBtn)
                                }
                            } else {
                                OutlinedTextField(
                                    value = itemName,
                                    onValueChange = { itemName = it },
                                    label = { Text(strings.itemNameOptional) },
                                    placeholder = { Text(strings.itemNameHint) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bill_item_name_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = priceInput,
                                        onValueChange = { raw ->
                                            priceInput = filterDecimal(raw)
                                            priceError = false
                                        },
                                        label = {
                                            Text(
                                                if (entryMode == BillItemMode.WEIGHT) {
                                                    strings.productPricePerKg
                                                } else {
                                                    strings.pricePerPieceLabel
                                                }
                                            )
                                        },
                                        prefix = { Text("₹ ") },
                                        isError = priceError,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("bill_price_input")
                                    )
                                    OutlinedTextField(
                                        value = weightOrQtyInput,
                                        onValueChange = { raw ->
                                            weightOrQtyInput = filterDecimal(raw)
                                            qtyOrWeightError = false
                                        },
                                        label = {
                                            Text(
                                                if (entryMode == BillItemMode.WEIGHT) {
                                                    strings.enterWeight
                                                } else {
                                                    strings.enterPiecesLabel
                                                }
                                            )
                                        },
                                        isError = qtyOrWeightError,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("bill_weight_input")
                                    )
                                }

                                if (entryMode == BillItemMode.WEIGHT) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = selectedUnit == WeightUnit.KG,
                                            onClick = { selectedUnit = WeightUnit.KG },
                                            label = { Text(strings.kgUnit) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        FilterChip(
                                            selected = selectedUnit == WeightUnit.GRAM,
                                            onClick = { selectedUnit = WeightUnit.GRAM },
                                            label = { Text(strings.gramUnit) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    val weightPresets = remember {
                                        listOf(
                                            Triple("250g", "250", WeightUnit.GRAM),
                                            Triple("500g", "500", WeightUnit.GRAM),
                                            Triple("1 KG", "1", WeightUnit.KG),
                                            Triple("2 KG", "2", WeightUnit.KG),
                                            Triple("5 KG", "5", WeightUnit.KG)
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        weightPresets.forEach { (label, valStr, unit) ->
                                            AssistChip(
                                                onClick = {
                                                    weightOrQtyInput = valStr
                                                    selectedUnit = unit
                                                    qtyOrWeightError = false
                                                },
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                } else {
                                    val piecePresets = remember { listOf("1", "2", "5", "10", "12", "24") }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        piecePresets.forEach { qty ->
                                            AssistChip(
                                                onClick = {
                                                    weightOrQtyInput = qty
                                                    qtyOrWeightError = false
                                                },
                                                label = { Text("$qty ${strings.pieceUnit}") }
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        val price = CalculatorEngine.parsePositiveDecimal(priceInput)
                                        val value = CalculatorEngine.parsePositiveDecimal(weightOrQtyInput)
                                        if (price == null || value == null) {
                                            priceError = price == null
                                            qtyOrWeightError = value == null
                                            return@Button
                                        }
                                        if (entryMode == BillItemMode.WEIGHT) {
                                            onAddWeightItem(itemName, price, value, selectedUnit)
                                        } else {
                                            onAddPieceItem(itemName, price, value)
                                        }
                                        weightOrQtyInput = ""
                                        scope.launch {
                                            snackbarHostState.showSnackbar(strings.addedToBill)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("bill_add_item_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.addItemToBillBtn)
                                }
                            }
                        }
                    }
                }

                if (billItems.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PostAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = strings.emptyBillTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.emptyBillSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (pickableHistory.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OutlinedButton(
                                        onClick = { showHistoryPicker = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.pickFromHistoryBtn)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(billItems, key = { _, item -> item.id }) { index, lineItem ->
                        val lineDetailText = when (lineItem.mode) {
                            BillItemMode.WEIGHT -> {
                                val weightHuman = CalculatorEngine.formatGramsHuman(
                                    lineItem.weightInGrams,
                                    strings.kgUnit,
                                    strings.gramUnit
                                )
                                val rateText = "${CalculatorEngine.formatAmount(lineItem.pricePerKg)} / KG"
                                "$weightHuman × $rateText"
                            }
                            BillItemMode.PIECE -> {
                                val qtyText = "${CalculatorEngine.formatPlainNumber(lineItem.pieceQuantity, 3)} ${strings.pieceUnit}"
                                val rateText = "${CalculatorEngine.formatAmount(lineItem.pricePerKg)} / ${strings.pieceUnit}"
                                "$qtyText × $rateText"
                            }
                            BillItemMode.OLD_BALANCE -> {
                                lineItem.detailText.ifBlank { strings.oldBalanceTab }
                            }
                        }
                        val amountText = CalculatorEngine.formatAmount(lineItem.amount)

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                            border = BorderStroke(1.dp, translucentCardBorderColor()),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = when (lineItem.mode) {
                                        BillItemMode.PIECE -> MaterialTheme.colorScheme.secondaryContainer
                                        BillItemMode.OLD_BALANCE -> MaterialTheme.colorScheme.tertiaryContainer
                                        BillItemMode.WEIGHT -> MaterialTheme.colorScheme.primaryContainer
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "#${index + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = when (lineItem.mode) {
                                                BillItemMode.PIECE -> MaterialTheme.colorScheme.onSecondaryContainer
                                                BillItemMode.OLD_BALANCE -> MaterialTheme.colorScheme.onTertiaryContainer
                                                BillItemMode.WEIGHT -> MaterialTheme.colorScheme.onPrimaryContainer
                                            }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    if (lineItem.itemName.isNotBlank()) {
                                        Text(
                                            text = lineItem.itemName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = lineDetailText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = amountText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = { onRemoveItem(lineItem.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = strings.deleteEntry,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Combined Grand Total Summary & Direct WhatsApp Share (Text + JPG Photo)
                    item {
                        val totalWeightText = CalculatorEngine.formatGramsHuman(
                            totals.totalWeightInGrams,
                            strings.kgUnit,
                            strings.gramUnit
                        )
                        val totalKgText = "${CalculatorEngine.formatPlainNumber(totals.totalWeightInKg, 3)} KG"
                        val totalPiecesText = "${CalculatorEngine.formatPlainNumber(totals.totalPieces, 3)} ${strings.piecesPlural}"
                        val totalOldBalanceText = CalculatorEngine.formatAmount(totals.totalOldBalanceAmount)
                        val grandTotalText = CalculatorEngine.formatAmount(totals.totalAmount)

                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            ),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = strings.grandTotalLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = grandTotalText,
                                    style = MaterialTheme.typography.displayLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("bill_grand_total_amount")
                                )
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                )
                                ResultDetailRow(
                                    label = strings.billItemsCount,
                                    value = "${billItems.size}"
                                )
                                if (totals.weightItemCount > 0) {
                                    ResultDetailRow(
                                        label = strings.totalWeightLabel,
                                        value = "$totalWeightText ($totalKgText)",
                                        highlightValue = totals.pieceItemCount == 0 && totals.oldBalanceItemCount == 0
                                    )
                                }
                                if (totals.pieceItemCount > 0) {
                                    ResultDetailRow(
                                        label = strings.totalPiecesLabel,
                                        value = totalPiecesText,
                                        highlightValue = totals.weightItemCount == 0 && totals.oldBalanceItemCount == 0
                                    )
                                }
                                if (totals.oldBalanceItemCount > 0) {
                                    ResultDetailRow(
                                        label = strings.totalOldBalanceLabel,
                                        value = totalOldBalanceText,
                                        highlightValue = false
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WhatsAppActionButton(
                                        text = strings.shareWhatsAppText,
                                        onClick = {
                                            onSaveBillToHistory(strings.kgUnit, strings.gramUnit, strings.pieceUnit) { saved ->
                                                val receiptText = ReceiptFormatter.buildWhatsAppTextReceipt(
                                                    saved, shopProfile, strings
                                                )
                                                ReceiptFormatter.shareDirectlyToWhatsApp(
                                                    context, receiptText, strings
                                                )
                                            }
                                        },
                                        testTag = "bill_whatsapp_share_button",
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                    )

                                    WhatsAppActionButton(
                                        text = strings.shareWhatsAppJpg,
                                        onClick = {
                                            onSaveBillToHistory(strings.kgUnit, strings.gramUnit, strings.pieceUnit) { saved ->
                                                scope.launch {
                                                    try {
                                                        val jpgUri = withContext(Dispatchers.IO) {
                                                            ReceiptPdfHelper.createShareableJpgUri(
                                                                context, saved, shopProfile, strings
                                                            )
                                                        }
                                                        val caption = ReceiptFormatter.buildWhatsAppTextReceipt(
                                                            saved, shopProfile, strings
                                                        )
                                                        ReceiptPdfHelper.shareJpgDirectlyToWhatsApp(
                                                            context, jpgUri, caption, strings
                                                        )
                                                    } catch (_: Exception) {
                                                        snackbarHostState.showSnackbar(strings.jpgError)
                                                    }
                                                }
                                            }
                                        },
                                        testTag = "bill_whatsapp_jpg_button",
                                        icon = Icons.Filled.Image,
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        onSaveBillToHistory(strings.kgUnit, strings.gramUnit, strings.pieceUnit) { saved ->
                                            onOpenReceipt(saved.id)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("bill_view_receipt_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.viewReceipt)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHistoryPicker) {
        ModalBottomSheet(
            onDismissRequest = { showHistoryPicker = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.pickFromHistoryTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (pickableHistory.isEmpty()) {
                    Text(
                        text = strings.noHistoryToPickMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(pickableHistory, key = { it.first.id }) { (entity, amount) ->
                            val typeLabel = ReceiptFormatter.calculationTypeLabel(entity.calculationType, strings)
                            val dateStr = ReceiptFormatter.formatTimestamp(entity.timestamp)
                            val title = entity.itemName.ifBlank { typeLabel }
                            val sub = entity.detailsSummary.lineSequence().firstOrNull { it.isNotBlank() }
                                ?: listOf(entity.weightDisplay, entity.ratePerKg).filter { it.isNotBlank() }.joinToString(" • ")

                            Card(
                                onClick = {
                                    val added = onAddHistoryItem(entity)
                                    showHistoryPicker = false
                                    if (added) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(strings.addedToBill)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$typeLabel • $dateStr",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (sub.isNotBlank()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = CalculatorEngine.formatAmount(amount),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun filterDecimal(raw: String): String {
    val sb = StringBuilder()
    var hasDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot) {
            if (sb.isEmpty()) sb.append('0')
            sb.append('.')
            hasDot = true
        }
    }
    return sb.toString()
}
