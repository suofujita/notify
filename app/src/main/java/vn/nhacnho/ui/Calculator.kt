package vn.nhacnho.ui

import vn.nhacnho.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.math.MathContext

private const val OPS = "+−×÷"

private val KEYS = listOf(
    listOf("C", "⌫", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
    listOf("±", "0", ".", "="),
)

@Composable
fun CalculatorScreen() {
    var expr by rememberSaveable { mutableStateOf("") }
    var justEvaluated by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf(false) }
    val preview = remember(expr) { Calc.evalOrNull(expr) }

    fun press(k: String) {
        error = false
        when {
            k == "C" -> expr = ""
            k == "⌫" -> expr = expr.dropLast(1)
            k == "=" -> {
                val r = Calc.evalOrNull(expr)
                if (r == null) error = expr.isNotEmpty() else expr = r
                justEvaluated = r != null
                return
            }
            k.length == 1 && k[0].isDigit() -> expr = if (justEvaluated) k else expr + k
            k == "." -> {
                if (justEvaluated) expr = ""
                val num = expr.takeLastWhile { it.isDigit() || it == '.' }
                if ('.' !in num && !expr.endsWith("%")) expr += if (num.isEmpty()) "0." else "."
            }
            k[0] in OPS -> {
                val last = expr.lastOrNull()
                expr = when {
                    last == null -> if (k == "−") k else expr
                    last in OPS -> if (expr.length == 1) expr else expr.dropLast(1) + k
                    last == '.' -> expr + "0" + k
                    else -> expr + k
                }
            }
            k == "%" -> if (expr.lastOrNull()?.let { it.isDigit() || it == '%' } == true) expr += "%"
            k == "±" -> expr = toggleSign(expr)
        }
        justEvaluated = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Spacer(Modifier.weight(1f))
        Text(
            expr.ifEmpty { "0" },
            fontSize = if (expr.length > 14) 32.sp else 44.sp,
            textAlign = TextAlign.End,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            when {
                error -> tr("Biểu thức chưa đúng", "Invalid expression")
                preview != null && !justEvaluated && preview != expr -> "= $preview"
                else -> ""
            },
            fontSize = 24.sp,
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        )
        Spacer(Modifier.height(12.dp))
        KEYS.forEach { row ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { k ->
                    val scheme = MaterialTheme.colorScheme
                    val (bg, fg) = when {
                        k == "=" -> scheme.primary to scheme.onPrimary
                        k[0] in OPS -> scheme.secondaryContainer to scheme.onSecondaryContainer
                        k == "C" -> scheme.errorContainer to scheme.onErrorContainer
                        k.length == 1 && (k[0].isDigit() || k == ".") -> scheme.surfaceVariant to scheme.onSurface
                        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
                    }
                    Button(
                        onClick = { press(k) },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(68.dp),
                    ) { Text(k, fontSize = 26.sp) }
                }
            }
        }
    }
}

/** Đổi dấu số cuối cùng trong biểu thức. */
private fun toggleSign(expr: String): String {
    val tail = expr.takeLastWhile { it.isDigit() || it == '.' || it == '%' }
    if (tail.isEmpty()) return expr
    val start = expr.length - tail.length
    val unaryMinus = start > 0 && expr[start - 1] == '−' && (start == 1 || expr[start - 2] in OPS)
    return if (unaryMinus) expr.removeRange(start - 1, start) else expr.substring(0, start) + "−" + tail
}

/** Tính biểu thức + − × ÷ % (đúng thứ tự ưu tiên), dùng BigDecimal để 0.1+0.2 = 0.3. */
object Calc {
    private val MC = MathContext.DECIMAL64

    fun evalOrNull(s: String): String? = try {
        if (s.isBlank()) null else format(Parser(s).parse())
    } catch (e: Exception) {
        null
    }

    private fun format(v: BigDecimal): String {
        val r = v.round(MathContext(12)).stripTrailingZeros()
        val str = if (r.signum() == 0) "0" else r.toPlainString()
        return str.replace("-", "−")
    }

    private class Parser(val s: String) {
        var i = 0

        fun parse(): BigDecimal {
            val v = expr()
            if (i != s.length) throw IllegalArgumentException("thừa ký tự")
            return v
        }

        private fun expr(): BigDecimal {
            var v = term()
            while (i < s.length && (s[i] == '+' || s[i] == '−')) {
                val op = s[i++]
                val r = term()
                v = if (op == '+') v.add(r, MC) else v.subtract(r, MC)
            }
            return v
        }

        private fun term(): BigDecimal {
            var v = factor()
            while (i < s.length && (s[i] == '×' || s[i] == '÷')) {
                val op = s[i++]
                val r = factor()
                v = if (op == '×') v.multiply(r, MC) else {
                    if (r.signum() == 0) throw ArithmeticException("chia 0")
                    v.divide(r, MC)
                }
            }
            return v
        }

        private fun factor(): BigDecimal {
            if (i < s.length && s[i] == '−') {
                i++
                return factor().negate()
            }
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (st == i) throw IllegalArgumentException("thiếu số")
            var v = BigDecimal(s.substring(st, i))
            while (i < s.length && s[i] == '%') {
                v = v.divide(BigDecimal(100), MC)
                i++
            }
            return v
        }
    }
}
