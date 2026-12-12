package com.example.domain

import com.example.data.local.CalculationEntity
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class CalculationType(val key: String) {
    WEIGHT_TO_MONEY("WEIGHT_TO_MONEY"),
    MONEY_TO_WEIGHT("MONEY_TO_WEIGHT"),
    PIECE_TO_MONEY("PIECE_TO_MONEY"),
    COMBINED_BILL("COMBINED_BILL"),
    NORMAL("NORMAL");

    companion object {
        fun fromKey(key: String): CalculationType =
            entries.find { it.key == key } ?: WEIGHT_TO_MONEY
    }
}

enum class WeightUnit {
    KG,
    GRAM
}

enum class BillItemMode {
    WEIGHT,
    PIECE,
    OLD_BALANCE
}

data class BillLineItem(
    val id: Long,
    val mode: BillItemMode = BillItemMode.WEIGHT,
    val itemName: String,
    val pricePerKg: BigDecimal,
    val weightInGrams: BigDecimal = BigDecimal.ZERO,
    val pieceQuantity: BigDecimal = BigDecimal.ZERO,
    val amount: BigDecimal,
    val detailText: String = ""
)

data class CombinedBillTotals(
    val totalWeightInGrams: BigDecimal,
    val wholeKg: Long,
    val remainingGrams: BigDecimal,
    val totalWeightInKg: BigDecimal,
    val totalPieces: BigDecimal,
    val weightItemCount: Int,
    val pieceItemCount: Int,
    val totalAmount: BigDecimal,
    val oldBalanceItemCount: Int = 0,
    val totalOldBalanceAmount: BigDecimal = BigDecimal.ZERO
)

data class PieceMoneyResult(
    val pricePerPiece: BigDecimal,
    val quantity: BigDecimal,
    val totalAmount: BigDecimal
)

data class WeightMoneyResult(
    val pricePerKg: BigDecimal,
    val inputWeight: BigDecimal,
    val inputUnit: WeightUnit,
    val weightInGrams: BigDecimal,
    val weightInKg: BigDecimal,
    val totalAmount: BigDecimal
)

data class MoneyWeightResult(
    val pricePerKg: BigDecimal,
    val customerAmount: BigDecimal,
    val weightInGrams: BigDecimal,
    val weightInKg: BigDecimal,
    val wholeKg: Long,
    val remainingGrams: BigDecimal
)

object CalculatorEngine {
    private val THOUSAND = BigDecimal("1000")
    private val HUNDRED = BigDecimal("100")
    private val CALC_SCALE = 10
    private val MC = MathContext(16, RoundingMode.HALF_UP)
    private val IN_LOCALE = Locale.forLanguageTag("en-IN")
    private val IN_SYMBOLS = DecimalFormatSymbols(IN_LOCALE)
    private val AMOUNT_DECIMAL_FMT = ThreadLocal.withInitial {
        DecimalFormat("#,##0.00", IN_SYMBOLS)
    }
    private val AMOUNT_WHOLE_FMT = ThreadLocal.withInitial {
        DecimalFormat("#,##0", IN_SYMBOLS)
    }

    fun parsePositiveDecimal(raw: String): BigDecimal? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd > BigDecimal.ZERO) bd else null
        } catch (_: NumberFormatException) {
            null
        }
    }

    fun parseDecimal(raw: String): BigDecimal? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            BigDecimal(cleaned)
        } catch (_: NumberFormatException) {
            null
        }
    }

    /**
     * Amount = (Weight in Gram / 1000) * Price per KG
     */
    fun calculateWeightToMoney(
        pricePerKg: BigDecimal,
        weight: BigDecimal,
        unit: WeightUnit
    ): WeightMoneyResult {
        require(pricePerKg > BigDecimal.ZERO) { "Price per KG must be greater than zero" }
        require(weight > BigDecimal.ZERO) { "Weight must be greater than zero" }

        val weightInGrams = when (unit) {
            WeightUnit.KG -> weight.multiply(THOUSAND)
            WeightUnit.GRAM -> weight
        }
        val weightInKg = weightInGrams.divide(THOUSAND, CALC_SCALE, RoundingMode.HALF_UP)
        val totalAmount = weightInKg.multiply(pricePerKg).setScale(2, RoundingMode.HALF_UP)

        return WeightMoneyResult(
            pricePerKg = pricePerKg,
            inputWeight = weight,
            inputUnit = unit,
            weightInGrams = weightInGrams.stripTrailingZerosSafe(),
            weightInKg = weightInKg.stripTrailingZerosSafe(),
            totalAmount = totalAmount.stripTrailingZerosSafe()
        )
    }

    /**
     * Weight in Gram = (Amount / Price per KG) * 1000
     */
    fun calculateMoneyToWeight(
        pricePerKg: BigDecimal,
        amount: BigDecimal
    ): MoneyWeightResult {
        require(pricePerKg > BigDecimal.ZERO) { "Price per KG must be greater than zero" }
        require(amount > BigDecimal.ZERO) { "Amount must be greater than zero" }

        val weightInKg = amount.divide(pricePerKg, CALC_SCALE, RoundingMode.HALF_UP)
        val weightInGrams = weightInKg.multiply(THOUSAND).setScale(2, RoundingMode.HALF_UP)

        val wholeKg = weightInGrams.divideToIntegralValue(THOUSAND).toLong()
        val remainingGrams = weightInGrams.remainder(THOUSAND).setScale(2, RoundingMode.HALF_UP)

        return MoneyWeightResult(
            pricePerKg = pricePerKg,
            customerAmount = amount,
            weightInGrams = weightInGrams.stripTrailingZerosSafe(),
            weightInKg = weightInKg.setScale(3, RoundingMode.HALF_UP).stripTrailingZerosSafe(),
            wholeKg = wholeKg,
            remainingGrams = remainingGrams.stripTrailingZerosSafe()
        )
    }

    /**
     * Amount = Quantity (Pieces) * Price per Piece
     */
    fun calculatePieceToMoney(
        pricePerPiece: BigDecimal,
        quantity: BigDecimal
    ): PieceMoneyResult {
        require(pricePerPiece > BigDecimal.ZERO) { "Price per piece must be greater than zero" }
        require(quantity > BigDecimal.ZERO) { "Quantity must be greater than zero" }

        val totalAmount = pricePerPiece.multiply(quantity).setScale(2, RoundingMode.HALF_UP)

        return PieceMoneyResult(
            pricePerPiece = pricePerPiece.stripTrailingZerosSafe(),
            quantity = quantity.stripTrailingZerosSafe(),
            totalAmount = totalAmount.stripTrailingZerosSafe()
        )
    }

    /**
     * Evaluates a binary arithmetic operation with BigDecimal accuracy.
     */
    fun applyOperation(
        left: BigDecimal,
        right: BigDecimal,
        operator: String
    ): Result<BigDecimal> {
        return try {
            val res = when (operator) {
                "+" -> left.add(right, MC)
                "-" -> left.subtract(right, MC)
                "×", "*" -> left.multiply(right, MC)
                "÷", "/" -> {
                    if (right.compareTo(BigDecimal.ZERO) == 0) {
                        return Result.failure(ArithmeticException("Cannot divide by zero"))
                    }
                    left.divide(right, 10, RoundingMode.HALF_UP)
                }
                else -> right
            }
            Result.success(res.stripTrailingZerosSafe())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun applyPercent(base: BigDecimal?, value: BigDecimal, operator: String?): BigDecimal {
        return if (base != null && (operator == "+" || operator == "-")) {
            base.multiply(value, MC).divide(HUNDRED, 10, RoundingMode.HALF_UP).stripTrailingZerosSafe()
        } else {
            value.divide(HUNDRED, 10, RoundingMode.HALF_UP).stripTrailingZerosSafe()
        }
    }

    /**
     * Evaluates a full expression string such as "100 + 50 - 20", "100 + 50 × 2", or "200 + 10%"
     * using exact BigDecimal arithmetic. If allowTrailingOperator is true (for live preview),
     * any incomplete trailing operator is trimmed before evaluation.
     */
    fun evaluateExpression(
        rawExpression: String,
        allowTrailingOperator: Boolean = false
    ): Result<BigDecimal?> {
        val cleaned = rawExpression.trim()
        if (cleaned.isEmpty()) return Result.success(null)

        val opsSet = setOf('+', '-', '×', '÷', '*', '/')
        val working = if (allowTrailingOperator) {
            cleaned.trimEnd { it == ' ' || it in opsSet }
        } else {
            cleaned
        }
        if (working.isEmpty()) return Result.success(null)
        if (working.last() in opsSet) {
            return Result.failure(IllegalArgumentException("Incomplete expression"))
        }

        // Tokenize into alternating operands and operators
        data class Operand(val value: BigDecimal, val isPercent: Boolean)

        val operands = mutableListOf<Operand>()
        val operators = mutableListOf<Char>()
        val numBuf = StringBuilder()

        var i = 0
        while (i < working.length) {
            val ch = working[i]
            when {
                ch == ' ' -> i++
                ch.isDigit() || ch == '.' -> {
                    numBuf.append(ch)
                    i++
                }
                ch == '-' && numBuf.isEmpty() && operands.size == operators.size -> {
                    // Unary minus at start or right after an operator
                    numBuf.append('-')
                    i++
                }
                ch == '%' -> {
                    val numStr = numBuf.toString()
                    if (numStr.isEmpty() || numStr == "-" || numStr == ".") {
                        return Result.failure(IllegalArgumentException("Invalid percent token"))
                    }
                    val bd = parseDecimal(numStr)
                        ?: return Result.failure(IllegalArgumentException("Invalid number"))
                    operands.add(Operand(bd, isPercent = true))
                    numBuf.clear()
                    i++
                }
                ch in opsSet -> {
                    if (numBuf.isNotEmpty()) {
                        val bd = parseDecimal(numBuf.toString())
                            ?: return Result.failure(IllegalArgumentException("Invalid number"))
                        operands.add(Operand(bd, isPercent = false))
                        numBuf.clear()
                    }
                    if (operands.size <= operators.size) {
                        return Result.failure(IllegalArgumentException("Invalid operator sequence"))
                    }
                    val normalizedOp = when (ch) {
                        '*' -> '×'
                        '/' -> '÷'
                        else -> ch
                    }
                    operators.add(normalizedOp)
                    i++
                }
                else -> return Result.failure(IllegalArgumentException("Unexpected character: $ch"))
            }
        }

        if (numBuf.isNotEmpty()) {
            val bd = parseDecimal(numBuf.toString())
                ?: return Result.failure(IllegalArgumentException("Invalid number"))
            operands.add(Operand(bd, isPercent = false))
        }

        if (operands.isEmpty()) return Result.success(null)
        if (operands.size != operators.size + 1) {
            return Result.failure(IllegalArgumentException("Mismatched operators"))
        }

        // Single operand (e.g., "50%" -> 0.5)
        if (operators.isEmpty()) {
            val only = operands.first()
            val value = if (only.isPercent) {
                only.value.divide(HUNDRED, 10, RoundingMode.HALF_UP).stripTrailingZerosSafe()
            } else {
                only.value.stripTrailingZerosSafe()
            }
            return Result.success(value)
        }

        // Pass 1: Evaluate high-precedence operators (× and ÷)
        val reducedOperands = mutableListOf<Operand>()
        val reducedOperators = mutableListOf<Char>()

        fun Operand.asDirectValue(): BigDecimal =
            if (isPercent) value.divide(HUNDRED, 10, RoundingMode.HALF_UP) else value

        reducedOperands.add(operands[0])
        for (idx in operators.indices) {
            val op = operators[idx]
            val right = operands[idx + 1]
            if (op == '×' || op == '÷') {
                val left = reducedOperands.removeAt(reducedOperands.lastIndex)
                val leftVal = left.asDirectValue()
                val rightVal = right.asDirectValue()
                val res = applyOperation(leftVal, rightVal, op.toString())
                if (res.isFailure) return Result.failure(res.exceptionOrNull()!!)
                reducedOperands.add(Operand(res.getOrThrow(), isPercent = false))
            } else {
                reducedOperators.add(op)
                reducedOperands.add(right)
            }
        }

        // Pass 2: Evaluate + and - left-to-right (supporting shopkeeper percent like 200 + 10% = 220)
        var acc = reducedOperands[0].asDirectValue()
        for (idx in reducedOperators.indices) {
            val op = reducedOperators[idx]
            val right = reducedOperands[idx + 1]
            val rightVal = if (right.isPercent) {
                acc.multiply(right.value, MC).divide(HUNDRED, 10, RoundingMode.HALF_UP)
            } else {
                right.value
            }
            val res = applyOperation(acc, rightVal, op.toString())
            if (res.isFailure) return Result.failure(res.exceptionOrNull()!!)
            acc = res.getOrThrow()
        }

        return Result.success(acc.stripTrailingZerosSafe())
    }

    fun formatAmount(value: BigDecimal): String {
        val scaled = value.setScale(2, RoundingMode.HALF_UP)
        val hasFraction = scaled.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) != 0
        val df = if (hasFraction) AMOUNT_DECIMAL_FMT.get() else AMOUNT_WHOLE_FMT.get()
        return "₹${df!!.format(scaled)}"
    }

    fun formatPlainNumber(value: BigDecimal, maxDecimals: Int = 3): String {
        val stripped = value.setScale(maxDecimals, RoundingMode.HALF_UP).stripTrailingZerosSafe()
        return stripped.toPlainString()
    }

    fun formatWeightHuman(result: MoneyWeightResult, kgLabel: String, gramLabel: String): String {
        return formatGramsHuman(result.weightInGrams, kgLabel, gramLabel)
    }

    fun formatGramsHuman(totalGrams: BigDecimal, kgLabel: String, gramLabel: String): String {
        val wholeKg = totalGrams.divideToIntegralValue(THOUSAND).toLong()
        val remainingGrams = totalGrams.remainder(THOUSAND).setScale(2, RoundingMode.HALF_UP).stripTrailingZerosSafe()
        return when {
            wholeKg > 0 && remainingGrams.compareTo(BigDecimal.ZERO) > 0 ->
                "$wholeKg $kgLabel ${formatPlainNumber(remainingGrams, 2)} $gramLabel"
            wholeKg > 0 ->
                "$wholeKg $kgLabel"
            else ->
                "${formatPlainNumber(totalGrams, 2)} $gramLabel"
        }
    }

    fun extractPositiveAmount(entity: CalculationEntity): BigDecimal? {
        val primary = if (entity.calculationType == CalculationType.MONEY_TO_WEIGHT.key) {
            entity.amountDisplay
        } else {
            entity.finalResult
        }
        val secondary = if (entity.calculationType == CalculationType.MONEY_TO_WEIGHT.key) {
            entity.finalResult
        } else {
            entity.amountDisplay
        }
        return parseCurrencyAmount(primary) ?: parseCurrencyAmount(secondary)
    }

    private fun parseCurrencyAmount(raw: String): BigDecimal? {
        if (raw.isBlank()) return null
        val cleaned = raw.replace("₹", "").replace(",", "").trim()
        return parsePositiveDecimal(cleaned)
    }

    fun calculateCombinedBillTotals(items: List<BillLineItem>): CombinedBillTotals {
        val weightItems = items.filter { it.mode == BillItemMode.WEIGHT }
        val pieceItems = items.filter { it.mode == BillItemMode.PIECE }
        val oldBalanceItems = items.filter { it.mode == BillItemMode.OLD_BALANCE }

        val totalGrams = weightItems.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.weightInGrams) }
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZerosSafe()
        val wholeKg = totalGrams.divideToIntegralValue(THOUSAND).toLong()
        val remainingGrams = totalGrams.remainder(THOUSAND).setScale(2, RoundingMode.HALF_UP).stripTrailingZerosSafe()
        val totalKg = totalGrams.divide(THOUSAND, 3, RoundingMode.HALF_UP).stripTrailingZerosSafe()
        val totalPieces = pieceItems.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.pieceQuantity) }
            .setScale(3, RoundingMode.HALF_UP)
            .stripTrailingZerosSafe()
        val totalOldBalanceAmount = oldBalanceItems.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.amount) }
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZerosSafe()
        val totalAmount = items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.amount) }
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZerosSafe()

        return CombinedBillTotals(
            totalWeightInGrams = totalGrams,
            wholeKg = wholeKg,
            remainingGrams = remainingGrams,
            totalWeightInKg = totalKg,
            totalPieces = totalPieces,
            weightItemCount = weightItems.size,
            pieceItemCount = pieceItems.size,
            totalAmount = totalAmount,
            oldBalanceItemCount = oldBalanceItems.size,
            totalOldBalanceAmount = totalOldBalanceAmount
        )
    }

    private fun BigDecimal.stripTrailingZerosSafe(): BigDecimal {
        return if (this.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal.ZERO
        } else {
            this.stripTrailingZeros()
        }
    }
}
