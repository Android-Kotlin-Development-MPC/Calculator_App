package com.glasscalc.calculator

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.glasscalc.calculator.databinding.ActivityMainBinding
import java.math.BigDecimal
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blurRadius = 20f
            val blurEffect = RenderEffect.createBlurEffect(
                blurRadius, blurRadius, Shader.TileMode.CLAMP
            )

            fun applyToView(view: View) {
                view.setRenderEffect(blurEffect)
            }

            // Blur the glass card and glass buttons for authentic frosted look
            applyToView(binding.displayCard)

            val grid = binding.buttonGrid
            for (i in 0 until grid.childCount) {
                applyToView(grid.getChildAt(i))
            }
        }
        // On older APIs the translucent drawables alone provide the glass effect
    }

    // ─────────────────────────────────────────────
    //  Button wiring
    // ─────────────────────────────────────────────

    private fun setupButtonListeners() {
        val numberListener = View.OnClickListener { v ->
            performHaptic(v)
            animatePress(v as TextView)
            onNumberEntered((v as TextView).text.toString())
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

        // If we just showed a result, continue from that result
        if (lastResultShown) {
            expressionTokens.clear()
            expressionDisplay.clear()
            expressionTokens.add(resultDisplay)
            expressionDisplay.append(resultDisplay)
            lastResultShown = false
        }

        // Commit current number
        val num = currentNumber.toString()
        if (num.isNotEmpty() && num != "0" || currentNumber.isNotEmpty()) {
            expressionTokens.add(num)
            expressionDisplay.append(formatExpressionNumber(num))
        }

        // If last token is also an operator, replace it
        if (expressionDisplay.isNotEmpty()) {
            val lastChar = expressionDisplay.last()
            if (lastChar in listOf('+', '−', '×', '÷')) {
                expressionDisplay.deleteCharAt(expressionDisplay.length - 1)
                expressionTokens.removeAt(expressionTokens.size - 1)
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

        // Commit trailing number
        val num = currentNumber.toString()
        if (num.isNotEmpty()) {
            expressionTokens.add(num)
            expressionDisplay.append(formatExpressionNumber(num))
        }

        if (expressionTokens.size < 1) return

        val result = evaluateExpression(expressionTokens.toList())

        resultDisplay = if (result == null) {
            isErrorState = true
            "Error"
        } else {
            formatResult(result)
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
        resultDisplay = "0"
        updateDisplay()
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

        val num = currentNumber.toString().toDoubleOrNull() ?: return
        val pct = num / 100.0
        currentNumber = StringBuilder(formatResult(pct))
        hasDecimal = currentNumber.contains(".")
        resultDisplay = currentNumber.toString()
        updateDisplay()
    }

    // ─────────────────────────────────────────────
    //  Expression evaluator (operator precedence)
    // ─────────────────────────────────────────────

    private fun evaluateExpression(tokens: List<String>): Double? {
        try {
            if (tokens.isEmpty()) return 0.0

            // Parse into numbers and operators
            val numbers = mutableListOf<Double>()
            val operators = mutableListOf<String>()

            var i = 0
            while (i < tokens.size) {
                val token = tokens[i]
                if (token in listOf("+", "−", "×", "÷")) {
                    operators.add(token)
                } else {
                    val value = token.toDoubleOrNull() ?: return null
                    numbers.add(value)
                }
                i++
            }

            if (numbers.isEmpty()) return null
            if (numbers.size != operators.size + 1) return null

            // First pass: × and ÷
            var idx = 0
            while (idx < operators.size) {
                val op = operators[idx]
                if (op == "×" || op == "÷") {
                    val a = numbers[idx]
                    val b = numbers[idx + 1]

                    if (op == "÷" && b == 0.0) return null // divide by zero

                    val res = if (op == "×") a * b else a / b
                    numbers[idx] = res
                    numbers.removeAt(idx + 1)
                    operators.removeAt(idx)
                } else {
                    idx++
                }
            }

            // Second pass: + and −
            var result = numbers[0]
            idx = 0
            while (idx < operators.size) {
                val op = operators[idx]
                val b = numbers[idx + 1]
                result = if (op == "+") result + b else result - b
                idx++
            }

            return result
        } catch (e: Exception) {
            return null
        }
    }

    // ─────────────────────────────────────────────
    //  Formatting helpers
    // ─────────────────────────────────────────────

    private fun formatResult(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"

        val bd = BigDecimal.valueOf(value)

        // If the value fits cleanly in 12 significant digits, show it without trailing zeros
        val stripped = bd.stripTrailingZeros()
        val plain = stripped.toPlainString()

        // If it's excessively long, scale it
        return if (plain.length > 15) {
            val df = DecimalFormat("#.##########")
            df.format(value)
        } else {
            plain
        }
    }

    private fun formatExpressionNumber(num: String): String {
        val d = num.toDoubleOrNull() ?: return num
        return formatResult(d)
    }

    // ─────────────────────────────────────────────
    //  Display update
    // ─────────────────────────────────────────────

    private fun updateDisplay() {
        binding.tvExpression.text = expressionDisplay.toString()
        binding.tvResult.text = resultDisplay

        // Dynamic text sizing for result based on length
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
