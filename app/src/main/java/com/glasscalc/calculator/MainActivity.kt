package com.glasscalc.calculator

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.glasscalc.calculator.databinding.ActivityMainBinding
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    // Expression state
    private val expressionTokens = mutableListOf<String>()
    private var currentNumber = StringBuilder("0")
    private var hasDecimal = false
    private var lastResultShown = false
    private var isErrorState = false
    private var openParensCount = 0

    // Repeat-equals state
    private var lastOperator: String? = null
    private var lastOperand: String? = null

    // Display
    private var expressionDisplay = StringBuilder()
    private var resultDisplay = "0"

    // ─────────────────────────────────────────────
    //  Lifecycle
    // ─────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyBlurEffects()
        setupButtonListeners()
        updateDisplay()
    }

    // ─────────────────────────────────────────────
    //  Blur — RenderEffect for API 31+
    // ─────────────────────────────────────────────

    private fun applyBlurEffects() {
        // FIX: blurring the view itself with RenderEffect blurs its CONTENT (text/icons)
        // making buttons unreadable/near-invisible (as seen in screenshot: only frosted
        // card with "0" visible). Glass effect should be translucent background only,
        // not a self-blur. Keep blur disabled for buttons; optionally keep subtle blur
        // on displayCard background layer. On API 31+ we could blur *behind* the card
        // via window background, but for reliability we skip self-blur.
        // If you want frosted glass, keep it lightweight and only on displayCard:
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Uncomment to keep a subtle blur on display card only (radius 8-12 is enough):
            // val blurEffect = RenderEffect.createBlurEffect(12f, 12f, Shader.TileMode.CLAMP)
            // binding.displayCard.setRenderEffect(blurEffect)
            // Buttons intentionally NOT blurred - their drawable backgrounds already
            // provide the glass look (#1FFFFFFF with white stroke).
        }
    }

    // ─────────────────────────────────────────────
    //  Button wiring
    // ─────────────────────────────────────────────

    private fun setupButtonListeners() {
        val numberListener = View.OnClickListener { v ->
            val tv = v as TextView
            performHaptic(v)
            animatePress(tv)
            onNumberEntered(tv.text.toString())
        }

        val operatorListener = View.OnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            when (v.id) {
                R.id.btnAdd -> onOperatorEntered("+")
                R.id.btnSubtract -> onOperatorEntered("−")
                R.id.btnMultiply -> onOperatorEntered("×")
                R.id.btnDivide -> onOperatorEntered("÷")
            }
        }

        // Number buttons
        binding.btn0.setOnClickListener(numberListener)
        binding.btn1.setOnClickListener(numberListener)
        binding.btn2.setOnClickListener(numberListener)
        binding.btn3.setOnClickListener(numberListener)
        binding.btn4.setOnClickListener(numberListener)
        binding.btn5.setOnClickListener(numberListener)
        binding.btn6.setOnClickListener(numberListener)
        binding.btn7.setOnClickListener(numberListener)
        binding.btn8.setOnClickListener(numberListener)
        binding.btn9.setOnClickListener(numberListener)

        // Decimal
        binding.btnDecimal.setOnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            onDecimalEntered()
        }

        // Operators
        binding.btnAdd.setOnClickListener(operatorListener)
        binding.btnSubtract.setOnClickListener(operatorListener)
        binding.btnMultiply.setOnClickListener(operatorListener)
        binding.btnDivide.setOnClickListener(operatorListener)

        // Equals
        binding.btnEquals.setOnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            onEqualsPressed()
        }

        // Clear
        binding.btnClear.setOnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            onClearPressed()
        }

        // Backspace
        binding.btnBackspace.setOnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            onBackspacePressed()
        }

        // Negate
        binding.btnNegate.setOnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            onNegatePressed()
        }

        // Percent
        binding.btnPercent.setOnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            onPercentPressed()
        }

        // Parentheses
        binding.btnOpenParen.setOnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            onOpenParenPressed()
        }

        binding.btnCloseParen.setOnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            onCloseParenPressed()
        }
    }

    // ─────────────────────────────────────────────
    //  Input handlers
    // ─────────────────────────────────────────────

    private fun onNumberEntered(digit: String) {
        if (isErrorState) onClearPressed()

        if (lastResultShown) {
            expressionTokens.clear()
            expressionDisplay.clear()
            currentNumber.clear()
            hasDecimal = false
            lastResultShown = false
            lastOperator = null
            lastOperand = null
        }

        if (currentNumber.toString() == "0" && digit == "0") return
        if (currentNumber.toString() == "0" && digit != "0") {
            currentNumber.clear()
        }

        currentNumber.append(digit)
        resultDisplay = currentNumber.toString()
        updateDisplay()
    }

    private fun onDecimalEntered() {
        if (isErrorState) onClearPressed()

        if (lastResultShown) {
            expressionTokens.clear()
            expressionDisplay.clear()
            currentNumber.clear()
            currentNumber.append("0")
            hasDecimal = false
            lastResultShown = false
            lastOperator = null
            lastOperand = null
        }

        if (!hasDecimal) {
            hasDecimal = true
            currentNumber.append(".")
            resultDisplay = currentNumber.toString()
            updateDisplay()
        }
    }

    private fun onOperatorEntered(op: String) {
        if (isErrorState) onClearPressed()

        lastOperator = null
        lastOperand = null

        if (lastResultShown) {
            expressionTokens.clear()
            expressionDisplay.clear()
            expressionTokens.add(resultDisplay)
            expressionDisplay.append(resultDisplay)
            lastResultShown = false
        }

        val num = currentNumber.toString()
        if (num.isNotEmpty() && (num != "0" || currentNumber.length > 1)) {
            expressionTokens.add(num)
            expressionDisplay.append(formatExpressionNumber(num))
        }

        if (expressionDisplay.isNotEmpty()) {
            val lastChar = expressionDisplay.last()
            if (lastChar in listOf('+', '−', '×', '÷')) {
                expressionDisplay.deleteCharAt(expressionDisplay.length - 1)
                if (expressionTokens.isNotEmpty()) {
                    expressionTokens.removeAt(expressionTokens.size - 1)
                }
            }
        }

        expressionDisplay.append(op)
        expressionTokens.add(op)

        currentNumber.clear()
        hasDecimal = false
        updateDisplay()
    }

    private fun onEqualsPressed() {
        if (isErrorState) return

        val num = currentNumber.toString()
        if (num.isNotEmpty()) {
            expressionTokens.add(num)
            expressionDisplay.append(formatExpressionNumber(num))
        } else if (lastResultShown && lastOperator != null && lastOperand != null) {
            expressionTokens.clear()
            expressionDisplay.clear()
            val result = resultDisplay
            expressionTokens.add(result)
            expressionDisplay.append(result)
            expressionTokens.add(lastOperator!!)
            expressionDisplay.append(lastOperator!!)
            expressionTokens.add(lastOperand!!)
            expressionDisplay.append(formatExpressionNumber(lastOperand!!))
        }

        if (expressionTokens.size < 1) return

        while (openParensCount > 0) {
            expressionTokens.add(")")
            expressionDisplay.append(")")
            openParensCount--
        }

        val result = evaluateExpression(expressionTokens.toList())

        resultDisplay = if (result == null) {
            isErrorState = true
            "Error"
        } else {
            formatResult(result)
        }

        if (!lastResultShown && expressionTokens.size >= 3) {
            lastOperator = expressionTokens[expressionTokens.size - 2]
            lastOperand = expressionTokens.last()
        }

        expressionDisplay.append("=")
        lastResultShown = true
        currentNumber.clear()
        hasDecimal = false
        updateDisplay()
    }

    private fun onClearPressed() {
        expressionTokens.clear()
        expressionDisplay.clear()
        currentNumber = StringBuilder("0")
        hasDecimal = false
        lastResultShown = false
        isErrorState = false
        openParensCount = 0
        lastOperator = null
        lastOperand = null
        resultDisplay = "0"
        updateDisplay()
    }

    private fun onBackspacePressed() {
        if (isErrorState) {
            onClearPressed()
            return
        }
        if (lastResultShown) return

        if (currentNumber.isNotEmpty() && currentNumber.toString() != "0") {
            currentNumber.deleteCharAt(currentNumber.length - 1)
            if (currentNumber.isEmpty() || currentNumber.toString() == "-") {
                currentNumber = StringBuilder("0")
                hasDecimal = false
            } else if (currentNumber.last() != '.') {
                // keep hasDecimal accurate
            }
            resultDisplay = currentNumber.toString()
            updateDisplay()
            return
        }

        if (expressionTokens.isNotEmpty()) {
            val lastToken = expressionTokens.removeAt(expressionTokens.size - 1)
            if (lastToken == ")") {
                openParensCount++
                currentNumber = StringBuilder("0")
            } else if (lastToken == "(") {
                openParensCount = (openParensCount - 1).coerceAtLeast(0)
                currentNumber = StringBuilder("0")
            } else if (lastToken in listOf("+", "−", "×", "÷")) {
                currentNumber = StringBuilder("0")
            } else {
                currentNumber = StringBuilder(lastToken)
                hasDecimal = lastToken.contains(".")
            }

            rebuildExpressionDisplay()
            resultDisplay = currentNumber.toString()
            updateDisplay()
        }
    }

    private fun onNegatePressed() {
        if (isErrorState) return

        val num = currentNumber.toString()
        if (num == "0" || num.isEmpty()) return

        currentNumber = if (num.startsWith("-")) {
            StringBuilder(num.substring(1))
        } else {
            StringBuilder("-$num")
        }

        resultDisplay = currentNumber.toString()
        updateDisplay()
    }

    private fun onPercentPressed() {
        if (isErrorState) return

        val numStr = currentNumber.toString()
        val num = numStr.toDoubleOrNull() ?: return

        if (expressionTokens.size >= 2) {
            val lastOp = expressionTokens.lastOrNull { it in listOf("+", "−", "×", "÷") }
            if (lastOp != null) {
                val precedingNumStr = expressionTokens.lastOrNull { it !in listOf("+", "−", "×", "÷", "(", ")") }
                val precedingNum = precedingNumStr?.toDoubleOrNull()

                if (precedingNum != null) {
                    val pctValue = when (lastOp) {
                        "+", "−" -> precedingNum * num / 100.0
                        "×", "÷" -> num / 100.0
                        else -> num / 100.0
                    }
                    currentNumber = StringBuilder(formatResult(pctValue))
                    hasDecimal = currentNumber.contains(".")
                    resultDisplay = currentNumber.toString()
                    updateDisplay()
                    return
                }
            }
        }

        val pct = num / 100.0
        currentNumber = StringBuilder(formatResult(pct))
        hasDecimal = currentNumber.contains(".")
        resultDisplay = currentNumber.toString()
        updateDisplay()
    }

    private fun onOpenParenPressed() {
        if (isErrorState) onClearPressed()

        if (lastResultShown) {
            expressionTokens.clear()
            expressionDisplay.clear()
            currentNumber.clear()
            hasDecimal = false
            lastResultShown = false
            lastOperator = null
            lastOperand = null
        }

        val num = currentNumber.toString()
        if (num.isNotEmpty() && num != "0") {
            expressionTokens.add(num)
            expressionDisplay.append(formatExpressionNumber(num))
            expressionTokens.add("×")
            expressionDisplay.append("×")
        } else if (expressionDisplay.isNotEmpty() && expressionDisplay.last() in listOf(')', '0'..'9')) {
            expressionTokens.add("×")
            expressionDisplay.append("×")
        }

        expressionTokens.add("(")
        expressionDisplay.append("(")
        openParensCount++
        currentNumber.clear()
        hasDecimal = false
        updateDisplay()
    }

    private fun onCloseParenPressed() {
        if (isErrorState) return
        if (openParensCount <= 0) return

        val num = currentNumber.toString()
        if (num.isNotEmpty() && num != "0") {
            expressionTokens.add(num)
            expressionDisplay.append(formatExpressionNumber(num))
        }

        expressionTokens.add(")")
        expressionDisplay.append(")")
        openParensCount--
        currentNumber.clear()
        hasDecimal = false
        updateDisplay()
    }

    // ─────────────────────────────────────────────
    //  Expression evaluator (recursive descent, BigDecimal)
    // ─────────────────────────────────────────────

    private var evalPos = 0
    private var evalTokens = listOf<String>()

    private fun evaluateExpression(tokens: List<String>): BigDecimal? {
        try {
            if (tokens.isEmpty()) return BigDecimal.ZERO

            evalTokens = tokens
            evalPos = 0

            val result = evalParseExpression()

            if (tokens.lastOrNull() == "÷") return null

            return result.stripTrailingZeros()
        } catch (e: Exception) {
            return null
        }
    }

    private fun evalParseExpression(): BigDecimal {
        var result = evalParseTerm()
        while (evalPos < evalTokens.size && (evalTokens[evalPos] == "+" || evalTokens[evalPos] == "−")) {
            val op = evalTokens[evalPos++]
            val term = evalParseTerm()
            result = if (op == "+") result.add(term, MathContext.DECIMAL128) else result.subtract(term, MathContext.DECIMAL128)
        }
        return result
    }

    private fun evalParseTerm(): BigDecimal {
        var result = evalParseFactor()
        while (evalPos < evalTokens.size && (evalTokens[evalPos] == "×" || evalTokens[evalPos] == "÷")) {
            val op = evalTokens[evalPos++]
            val factor = evalParseFactor()
            result = if (op == "×") result.multiply(factor, MathContext.DECIMAL128) else {
                if (factor.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO
                result.divide(factor, 15, RoundingMode.HALF_UP)
            }
        }
        return result
    }

    private fun evalParseFactor(): BigDecimal {
        if (evalPos >= evalTokens.size) return BigDecimal.ZERO

        val token = evalTokens[evalPos]

        if (token == "(") {
            evalPos++
            val result = evalParseExpression()
            if (evalPos < evalTokens.size && evalTokens[evalPos] == ")") evalPos++
            return result
        }

        if (token == ")") {
            evalPos++
            return BigDecimal.ZERO
        }

        evalPos++
        return token.toBigDecimalOrNull() ?: BigDecimal.ZERO
    }

    // ─────────────────────────────────────────────
    //  Formatting helpers
    // ─────────────────────────────────────────────

    private fun formatResult(value: BigDecimal): String {
        val stripped = value.stripTrailingZeros()
        val plain = stripped.toPlainString()

        return if (plain.length > 15) {
            val df = DecimalFormat("#.##########")
            df.format(value)
        } else {
            plain
        }
    }

    private fun formatResult(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        return formatResult(BigDecimal.valueOf(value))
    }

    private fun formatExpressionNumber(num: String): String {
        val d = num.toDoubleOrNull() ?: return num
        return formatResult(d)
    }

    // ─────────────────────────────────────────────
    //  Display helpers
    // ─────────────────────────────────────────────

    private fun rebuildExpressionDisplay() {
        expressionDisplay.clear()
        for (token in expressionTokens) {
            when (token) {
                "+", "−", "×", "÷", "(", ")" -> expressionDisplay.append(token)
                else -> expressionDisplay.append(formatExpressionNumber(token))
            }
        }
    }

    private fun updateDisplay() {
        binding.tvExpression.text = expressionDisplay.toString()
        binding.tvResult.text = resultDisplay

        val resultLen = resultDisplay.length
        val size = when {
            resultLen > 14 -> 28f
            resultLen > 10 -> 36f
            resultLen > 7  -> 44f
            else           -> 52f
        }
        binding.tvResult.textSize = size
    }

    // ─────────────────────────────────────────────
    //  Haptic + animation
    // ─────────────────────────────────────────────

    private fun performHaptic(v: View) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun animatePress(view: TextView) {
        view.animate()
            .scaleX(0.92f)
            .scaleY(0.92f)
            .setDuration(80)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(120)
                    .setInterpolator(AccelerateDecelerateInterpolator())
                    .start()
            }
            .start()
    }
}
