package vn.nhacnho.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nhacnho.CalcEnv
import vn.nhacnho.CalcMathError
import vn.nhacnho.Num
import vn.nhacnho.SciCalc
import vn.nhacnho.SciFormat
import vn.nhacnho.tr
import kotlin.math.PI

/** Màn Máy tính: 3 tab — Tính toán (khoa học), Đồ thị hàm số, Lissajous. */
@Composable
fun CalculatorScreen() {
    var tab by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                tr("🧮 Tính toán", "🧮 Calculate"),
                tr("📈 Đồ thị", "📈 Graph"),
                tr("➰ Lissajous", "➰ Lissajous"),
            ).forEachIndexed { i, label ->
                FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(label) })
            }
        }
        when (tab) {
            0 -> SciCalculator()
            1 -> GraphPanel()
            else -> LissajousPanel()
        }
    }
}

/** Giữ Ans và chế độ giữa các lần mở màn (trong phiên chạy app). */
private object CalcMemory {
    var ans: Num = Num.ZERO
}

private const val OPS = "+−×÷"

/** Phím gõ vào biểu thức nối tiếp kết quả cũ (Ans + …). */
private val CONTINUE_KEYS = setOf("+", "−", "×", "÷", "^", "/", "²", "⁻¹", "!", "%", "°")

/** Xoá một "từ" ở cuối khi bấm ⌫. */
private val BACK_TOKENS = listOf(
    "sin⁻¹(", "cos⁻¹(", "tan⁻¹(", "conj(", "sin(", "cos(", "tan(", "abs(", "arg(", "log(", "ln(", "√(", "Ans", "⁻¹",
)

private data class Key(val label: String, val insert: String = label)

private val SCI_KEYS = listOf(
    listOf(Key("sin", "sin("), Key("cos", "cos("), Key("tan", "tan("), Key("ln", "ln("), Key("log", "log(")),
    listOf(Key("sin⁻¹", "sin⁻¹("), Key("cos⁻¹", "cos⁻¹("), Key("tan⁻¹", "tan⁻¹("), Key("√", "√("), Key("xʸ", "^")),
    listOf(Key("π"), Key("e"), Key("i"), Key("x²", "²"), Key("x⁻¹", "⁻¹")),
    listOf(Key("|z|", "abs("), Key("arg", "arg("), Key("z̄", "conj("), Key("n!", "!"), Key("a/b", "/")),
    listOf(Key("°"), Key("→rad"), Key("→deg"), Key("Ans"), Key("%")),
)

private val NUM_KEYS = listOf(
    listOf("7", "8", "9", "÷", "C"),
    listOf("4", "5", "6", "×", "⌫"),
    listOf("1", "2", "3", "−", "("),
    listOf("0", ".", ")", "+", "="),
)

@Composable
private fun SciCalculator() {
    var expr by rememberSaveable { mutableStateOf("") }
    var lastExpr by rememberSaveable { mutableStateOf("") }
    var justEvaluated by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var deg by rememberSaveable { mutableStateOf(true) }
    var fracMode by rememberSaveable { mutableStateOf(true) }
    var result by remember { mutableStateOf<Num?>(null) }

    fun env() = CalcEnv(deg = deg, vars = mapOf("Ans" to CalcMemory.ans))
    val preview = remember(expr, deg) {
        try {
            if (expr.isBlank()) null else SciCalc.evaluate(expr, env())
        } catch (e: Exception) {
            null
        }
    }

    fun evaluateNow(): Num? = try {
        val v = SciCalc.evaluate(expr, env())
        error = null
        v
    } catch (e: CalcMathError) {
        error = tr("Lỗi toán: ", "Math error: ") + (e.message ?: "")
        null
    } catch (e: Exception) {
        error = if (expr.isEmpty()) null else tr("Biểu thức chưa đúng", "Invalid expression")
        null
    }

    fun showResult(v: Num, shownExpr: String) {
        CalcMemory.ans = v
        result = v
        lastExpr = shownExpr
        justEvaluated = true
    }

    fun press(k: Key) {
        val t = k.insert
        when (t) {
            "C" -> {
                expr = ""; error = null; justEvaluated = false; result = null
                return
            }
            "⌫" -> {
                if (justEvaluated) {
                    expr = lastExpr; justEvaluated = false
                } else {
                    val tok = BACK_TOKENS.firstOrNull { expr.endsWith(it) }
                    expr = if (tok != null) expr.dropLast(tok.length) else expr.dropLast(1)
                }
                error = null
                return
            }
            "=" -> {
                if (justEvaluated || expr.isBlank()) return
                evaluateNow()?.let { showResult(it, expr) }
                return
            }
            "→rad", "→deg" -> {
                val base = if (justEvaluated) CalcMemory.ans else (if (expr.isBlank()) null else evaluateNow())
                    ?: return
                val src = if (justEvaluated) lastExpr else expr
                val v = if (t == "→rad") base * Num.real(PI / 180) else base * Num.real(180 / PI)
                showResult(v, if (t == "→rad") "($src)° → rad" else "($src) rad → °")
                expr = ""
                return
            }
        }
        error = null
        if (justEvaluated) {
            expr = if (t in CONTINUE_KEYS) "Ans" else ""
            justEvaluated = false
        }
        if (t.length == 1 && t[0] in OPS) {
            // Thay toán tử cuối nếu bấm liên tiếp (trừ dấu âm sau × ÷)
            val last = expr.lastOrNull()
            expr = when {
                last == null -> if (t == "−") t else expr
                last in OPS && !(t == "−" && last in "×÷") -> if (expr.length == 1) expr else expr.dropLast(1) + t
                else -> expr + t
            }
        } else {
            expr += t
        }
    }

    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        // Chế độ góc và cách hiển thị
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(selected = deg, onClick = { deg = true }, label = { Text("DEG") })
            FilterChip(selected = !deg, onClick = { deg = false }, label = { Text("RAD") })
            Spacer(Modifier.weight(1f))
            FilterChip(
                selected = fracMode,
                onClick = { fracMode = !fracMode },
                label = { Text(if (fracMode) tr("Phân số a/b", "Fraction a/b") else tr("Thập phân", "Decimal")) },
            )
        }

        // Màn hình hiển thị
        Column(Modifier.fillMaxWidth().weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.Bottom) {
            val shown = if (justEvaluated) result else preview
            Text(
                if (justEvaluated) "$lastExpr =" else expr.ifEmpty { "0" },
                fontSize = if (justEvaluated) 18.sp else if (expr.length > 16) 26.sp else 34.sp,
                color = if (justEvaluated) scheme.onSurfaceVariant else scheme.onSurface,
                textAlign = TextAlign.End,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            val main = when {
                error != null -> error!!
                shown == null -> ""
                justEvaluated -> SciFormat.format(shown, fracMode)
                else -> "= " + SciFormat.format(shown, fracMode)
            }
            Text(
                main,
                fontSize = if (justEvaluated && error == null) 38.sp else 22.sp,
                color = when {
                    error != null -> scheme.error
                    justEvaluated -> scheme.onSurface
                    else -> scheme.onSurfaceVariant
                },
                textAlign = TextAlign.End,
                maxLines = 2,
                // Chạm vào kết quả để đổi phân số ⇄ thập phân
                modifier = Modifier.fillMaxWidth().clickable { fracMode = !fracMode },
            )
            if (justEvaluated && error == null && shown != null) {
                val alt = buildList {
                    val other = SciFormat.format(shown, !fracMode)
                    if (other != main) add(other)
                    SciFormat.mixed(shown)?.let { add(tr("hỗn số ", "mixed ") + it) }
                    if (!shown.isReal) add(tr("dạng cực ", "polar ") + SciFormat.polar(shown, deg, fracMode))
                }
                if (alt.isNotEmpty()) {
                    Text(
                        alt.joinToString("   ·   "),
                        fontSize = 15.sp,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Phím khoa học (nhỏ) + phím số
        SCI_KEYS.forEach { row ->
            KeyRow(row, 40.dp, 15.sp, ::press) { k ->
                when {
                    k.label == "°" || k.label == "Ans" || k.label == "%" -> scheme.surfaceVariant to scheme.onSurface
                    k.label.startsWith("→") -> scheme.tertiaryContainer to scheme.onTertiaryContainer
                    else -> scheme.secondaryContainer to scheme.onSecondaryContainer
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        NUM_KEYS.forEach { row ->
            KeyRow(row.map { Key(it) }, 54.dp, 24.sp, ::press) { k ->
                when {
                    k.label == "=" -> scheme.primary to scheme.onPrimary
                    k.label == "C" -> scheme.errorContainer to scheme.onErrorContainer
                    k.label[0] in OPS || k.label == "⌫" -> scheme.tertiaryContainer to scheme.onTertiaryContainer
                    else -> scheme.surfaceVariant to scheme.onSurface
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun KeyRow(
    keys: List<Key>,
    height: androidx.compose.ui.unit.Dp,
    fontSize: androidx.compose.ui.unit.TextUnit,
    onPress: (Key) -> Unit,
    colors: @Composable (Key) -> Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color>,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        keys.forEach { k ->
            val (bg, fg) = colors(k)
            Button(
                onClick = { onPress(k) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.weight(1f).height(height),
            ) { Text(k.label, fontSize = fontSize, maxLines = 1) }
        }
    }
}
