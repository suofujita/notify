package vn.nhacnho

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

/*
 * Máy tính khoa học: phân số đúng, số phức, lượng giác (độ / radian), hàm số cho đồ thị.
 * Toàn bộ là Kotlin thuần (không dùng Android) để dễ kiểm tra.
 */

/** Lỗi cú pháp (biểu thức gõ sai). */
class CalcSyntaxError(msg: String) : Exception(msg)

/** Lỗi toán học (chia 0, ngoài miền xác định, tràn số). */
class CalcMathError(msg: String) : Exception(msg)

/** Phân số tối giản p/q, q > 0. */
class Frac private constructor(val p: BigInteger, val q: BigInteger) {
    val isInt: Boolean get() = q == BigInteger.ONE
    val signum: Int get() = p.signum()
    val bits: Int get() = p.bitLength() + q.bitLength()

    operator fun plus(o: Frac) = of(p * o.q + o.p * q, q * o.q)
    operator fun minus(o: Frac) = of(p * o.q - o.p * q, q * o.q)
    operator fun times(o: Frac) = of(p * o.p, q * o.q)
    operator fun div(o: Frac): Frac {
        if (o.signum == 0) throw CalcMathError("chia 0")
        return of(p * o.q, q * o.p)
    }
    operator fun unaryMinus() = Frac(p.negate(), q)
    fun abs() = Frac(p.abs(), q)

    fun pow(n: Int): Frac = when {
        n >= 0 -> Frac(p.pow(n), q.pow(n))
        signum == 0 -> throw CalcMathError("chia 0")
        else -> of(q.pow(-n), p.pow(-n))
    }

    fun toBigDecimal(mc: MathContext): BigDecimal = BigDecimal(p).divide(BigDecimal(q), mc)
    fun toDouble(): Double = toBigDecimal(MathContext.DECIMAL64).toDouble()

    override fun equals(other: Any?) = other is Frac && other.p == p && other.q == q
    override fun hashCode() = p.hashCode() * 31 + q.hashCode()
    override fun toString() = if (isInt) "$p" else "$p/$q"

    companion object {
        val ZERO = Frac(BigInteger.ZERO, BigInteger.ONE)
        val ONE = Frac(BigInteger.ONE, BigInteger.ONE)

        fun of(p: BigInteger, q: BigInteger = BigInteger.ONE): Frac {
            if (q.signum() == 0) throw CalcMathError("chia 0")
            var a = p
            var b = q
            if (b.signum() < 0) {
                a = a.negate(); b = b.negate()
            }
            val g = a.gcd(b)
            return if (g > BigInteger.ONE) Frac(a / g, b / g) else Frac(a, b)
        }

        fun of(n: Long) = of(BigInteger.valueOf(n))
        fun of(p: Long, q: Long) = of(BigInteger.valueOf(p), BigInteger.valueOf(q))

        /** "12.345" → 2469/200 (giữ chính xác, nên 0.1 + 0.2 = 3/10). */
        fun parseDecimal(s: String): Frac {
            val bd = BigDecimal(s)
            return if (bd.scale() > 0) of(bd.unscaledValue(), BigInteger.TEN.pow(bd.scale()))
            else of(bd.toBigIntegerExact())
        }
    }
}

/**
 * Một số (có thể phức) re + im·i. [exact] khác null khi giá trị là số hữu tỉ biết chính xác,
 * nhờ đó 1/3 + 1/6 hiện đúng 1/2.
 */
class Num(val re: Double, val im: Double = 0.0, val exact: Frac? = null) {
    val isReal: Boolean get() = im == 0.0
    val isZero: Boolean get() = exact?.signum == 0 || (exact == null && re == 0.0 && im == 0.0)
    val abs: Double get() = hypot(re, im)
    val arg: Double get() = atan2(im, re)

    operator fun plus(o: Num): Num =
        if (exact != null && o.exact != null) of(exact + o.exact) else Num(re + o.re, im + o.im)

    operator fun minus(o: Num): Num =
        if (exact != null && o.exact != null) of(exact - o.exact) else Num(re - o.re, im - o.im)

    operator fun times(o: Num): Num = when {
        exact != null && o.exact != null -> of(exact * o.exact)
        isReal && o.isReal -> Num(re * o.re)
        else -> Num(re * o.re - im * o.im, re * o.im + im * o.re)
    }

    operator fun div(o: Num): Num {
        if (o.isZero) throw CalcMathError("chia 0")
        return when {
            exact != null && o.exact != null -> of(exact / o.exact)
            isReal && o.isReal -> Num(re / o.re)
            else -> {
                val d = o.re * o.re + o.im * o.im
                Num((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
            }
        }
    }

    operator fun unaryMinus(): Num = if (exact != null) of(-exact) else Num(-re, -im)
    fun conj(): Num = if (isReal) this else Num(re, -im)

    companion object {
        val ZERO = of(Frac.ZERO)
        val ONE = of(Frac.ONE)
        val I = Num(0.0, 1.0)

        fun of(f: Frac): Num = if (f.bits > 6000) Num(f.toDouble()) else Num(f.toDouble(), 0.0, f)
        fun of(n: Long) = of(Frac.of(n))
        fun real(d: Double) = Num(d)
    }
}

// ---------- Cây biểu thức ----------

sealed class CNode
private class Lit(val v: Num) : CNode()
private class Var(val name: String) : CNode()
private class Un(val op: String, val a: CNode) : CNode()
private class Bin(val op: Char, val a: CNode, val b: CNode) : CNode()
private class Fn(val name: String, val a: CNode) : CNode()

/** Môi trường tính: [deg] = đang dùng độ (DEG) cho lượng giác; [vars] = Ans, x… */
class CalcEnv(val deg: Boolean = true, val vars: Map<String, Num> = emptyMap())

object SciCalc {
    private val FUNCS = listOf(
        "asin", "acos", "atan", "sinh", "cosh", "tanh", "sqrt", "conj", "sin", "cos", "tan",
        "abs", "arg", "exp", "log", "ln", "re", "im",
    )
    private val CONSTS = listOf("Ans", "pi", "π", "e", "i", "x", "t")

    /** Đọc biểu thức thành cây; lỗi cú pháp ném [CalcSyntaxError]. */
    fun parse(s: String): CNode = Parser(normalize(s)).parseAll()

    fun eval(n: CNode, env: CalcEnv): Num {
        val v = ev(n, env)
        if (!v.re.isFinite() || !v.im.isFinite()) throw CalcMathError("tràn số / không xác định")
        return v
    }

    fun evaluate(s: String, env: CalcEnv): Num = eval(parse(s), env)

    /** Tính hàm thực y = f(x) cho đồ thị (radian); trả NaN nếu không xác định hoặc ra số phức. */
    fun evalReal(n: CNode, x: Double): Double = try {
        val v = ev(n, CalcEnv(deg = false, vars = mapOf("x" to Num.real(x))))
        if (abs(v.im) > 1e-9 * (1 + abs(v.re))) Double.NaN else v.re
    } catch (e: Exception) {
        Double.NaN
    }

    /** Tính giá trị thực của biểu thức theo tham số t (đường cong tham số); NaN nếu không xác định. */
    fun evalRealT(n: CNode, t: Double): Double = try {
        val v = ev(n, CalcEnv(deg = false, vars = mapOf("t" to Num.real(t), "x" to Num.real(t))))
        if (abs(v.im) > 1e-9 * (1 + abs(v.re))) Double.NaN else v.re
    } catch (e: Exception) {
        Double.NaN
    }

    /** Biểu thức có dùng biến x không (để kiểm tra hàm đồ thị). */
    fun usesVar(n: CNode, name: String): Boolean = when (n) {
        is Var -> n.name == name
        is Un -> usesVar(n.a, name)
        is Bin -> usesVar(n.a, name) || usesVar(n.b, name)
        is Fn -> usesVar(n.a, name)
        is Lit -> false
    }

    private fun normalize(s: String): String = s
        .replace('*', '×').replace('-', '−').replace('–', '−').replace(':', '÷')
        .replace(',', '.').replace(" ", "")

    // ---------- Bộ đọc cú pháp ----------

    private class Parser(val s: String) {
        var i = 0

        fun parseAll(): CNode {
            if (s.isEmpty()) throw CalcSyntaxError("rỗng")
            val n = expr()
            if (i != s.length) throw CalcSyntaxError("thừa ký tự '${s[i]}'")
            return n
        }

        private fun peek(): Char? = s.getOrNull(i)
        private fun at(t: String) = s.startsWith(t, i)

        private fun expr(): CNode {
            var v = term()
            while (true) {
                val c = peek()
                if (c == '+' || c == '−') {
                    i++
                    v = Bin(if (c == '+') '+' else '-', v, term())
                } else return v
            }
        }

        private fun startsPrimary(c: Char?): Boolean =
            c != null && (c.isDigit() || c == '.' || c == '(' || c == '√' || c == 'π' || c.isLetter())

        private fun term(): CNode {
            var v = unary()
            while (true) {
                val c = peek()
                v = when {
                    c == '×' -> { i++; Bin('*', v, unary()) }
                    c == '÷' || c == '/' -> { i++; Bin('/', v, unary()) }
                    startsPrimary(c) -> Bin('*', v, power()) // nhân ngầm: 2π, 3i, 2(1+x)
                    else -> return v
                }
            }
        }

        private fun unary(): CNode = when (peek()) {
            '−' -> { i++; Un("neg", unary()) }
            '+' -> { i++; unary() }
            else -> power()
        }

        private fun power(): CNode {
            val b = postfix()
            if (peek() == '^') {
                i++
                return Bin('^', b, unary())
            }
            return b
        }

        private fun postfix(): CNode {
            var v = primary()
            while (true) {
                v = when {
                    at("²") -> { i++; Bin('^', v, Lit(Num.of(2))) }
                    at("³") -> { i++; Bin('^', v, Lit(Num.of(3))) }
                    at("⁻¹") -> { i += 2; Bin('^', v, Lit(Num.of(-1))) }
                    at("!") -> { i++; Un("fact", v) }
                    at("%") -> { i++; Un("pct", v) }
                    at("°") -> { i++; Un("deg", v) }
                    else -> return v
                }
            }
        }

        /** "(" biểu thức ")" — cho phép thiếu ")" ở cuối (tự đóng). */
        private fun paren(): CNode {
            if (peek() != '(') throw CalcSyntaxError("thiếu (")
            i++
            val v = expr()
            if (peek() == ')') i++ else if (i < s.length) throw CalcSyntaxError("thiếu )")
            return v
        }

        private fun primary(): CNode {
            val c = peek() ?: throw CalcSyntaxError("thiếu số")
            if (c == '(') return paren()
            if (c.isDigit() || c == '.') {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                val txt = s.substring(st, i)
                if (txt == "." || txt.count { it == '.' } > 1) throw CalcSyntaxError("số sai")
                return Lit(Num.of(Frac.parseDecimal(txt)))
            }
            if (c == '√') {
                i++
                return Fn("sqrt", if (peek() == '(') paren() else postfix())
            }
            FUNCS.firstOrNull { at(it) }?.let { f ->
                i += f.length
                var name = f
                if (at("⁻¹") && f in listOf("sin", "cos", "tan")) {
                    i += 2
                    name = "a$f"
                }
                val arg = if (peek() == '(') paren() else postfix()
                return Fn(name, arg)
            }
            CONSTS.firstOrNull { at(it) }?.let { k ->
                i += k.length
                return when (k) {
                    "pi", "π" -> Lit(Num.real(PI))
                    "e" -> Lit(Num.real(Math.E))
                    "i" -> Lit(Num.I)
                    else -> Var(k)
                }
            }
            throw CalcSyntaxError("không hiểu '$c'")
        }
    }

    // ---------- Tính giá trị ----------

    private const val RAD_PER_DEG = PI / 180

    private fun ev(n: CNode, env: CalcEnv): Num = when (n) {
        is Lit -> n.v
        is Var -> env.vars[n.name] ?: throw CalcSyntaxError("chưa có ${n.name}")
        is Bin -> {
            val a = ev(n.a, env)
            val b = ev(n.b, env)
            when (n.op) {
                '+' -> a + b
                '-' -> a - b
                '*' -> a * b
                '/' -> a / b
                else -> pow(a, b)
            }
        }
        is Un -> {
            val a = ev(n.a, env)
            when (n.op) {
                "neg" -> -a
                "pct" -> a / Num.of(100)
                "deg" -> if (env.deg) a else a * Num.real(RAD_PER_DEG)
                else -> fact(a)
            }
        }
        is Fn -> fn(n.name, ev(n.a, env), env)
    }

    private fun fact(a: Num): Num {
        val f = a.exact
        if (f == null || !f.isInt || f.signum < 0) throw CalcMathError("n! cần số nguyên ≥ 0")
        val k = f.p.toInt()
        if (f.p.bitLength() > 31 || k > 1000) throw CalcMathError("số quá lớn")
        var r = BigInteger.ONE
        for (j in 2..k) r *= BigInteger.valueOf(j.toLong())
        return Num.of(Frac.of(r))
    }

    /** Làm tròn sai số máy rất nhỏ về 0 (vd. cos 90° = 6e-17). */
    private fun snap(d: Double) = if (abs(d) < 1e-15) 0.0 else d

    private fun cexp(z: Num): Num {
        val m = exp(z.re)
        return if (z.isReal) Num(m) else Num(m * cos(z.im), m * sin(z.im))
    }

    private fun cln(z: Num): Num {
        if (z.isZero) throw CalcMathError("ln 0")
        return if (z.isReal && z.re > 0) Num(ln(z.re)) else Num(ln(z.abs), z.arg)
    }

    private fun csqrt(z: Num): Num {
        val f = z.exact
        if (f != null && f.signum >= 0) {
            val sp = f.p.sqrt()
            val sq = f.q.sqrt()
            if (sp * sp == f.p && sq * sq == f.q) return Num.of(Frac.of(sp, sq))
        }
        if (z.isReal) return if (z.re >= 0) Num(sqrt(z.re)) else Num(0.0, sqrt(-z.re))
        val r = z.abs
        val re = sqrt((r + z.re) / 2)
        val im = sqrt((r - z.re) / 2)
        return Num(re, if (z.im < 0) -im else im)
    }

    private fun pow(a: Num, b: Num): Num {
        val be = b.exact
        val ae = a.exact
        // Số mũ nguyên: tính đúng (kể cả số phức bằng nhân liên tiếp)
        if (be != null && be.isInt && be.p.bitLength() < 14) {
            val k = be.p.toInt()
            if (ae != null) return Num.of(ae.pow(k))
            if (a.isZero && k < 0) throw CalcMathError("chia 0")
            if (a.isReal) return Num(Math.pow(a.re, k.toDouble()))
            var r = Num.ONE
            var base = a
            var e = abs(k)
            while (e > 0) {
                if (e and 1 == 1) r *= base
                base *= base
                e = e shr 1
            }
            return if (k < 0) Num.ONE / r else r
        }
        if (a.isZero) {
            if (b.re > 0) return Num.ZERO
            throw CalcMathError("0 mũ không dương")
        }
        if (a.isReal && b.isReal) {
            if (a.re > 0) return Num(Math.pow(a.re, b.re))
            // (−8)^(1/3) = −2: căn bậc lẻ của số âm
            if (be != null && be.q.testBit(0)) {
                val r = Math.pow(-a.re, b.re)
                return Num(if (be.p.testBit(0)) -r else r)
            }
        }
        return cexp(b * cln(a))
    }

    private fun toRad(z: Num, env: CalcEnv): Num {
        if (!env.deg) return z
        if (z.isReal) return Num((z.re % 360.0) * RAD_PER_DEG)
        return z * Num.real(RAD_PER_DEG)
    }

    private fun fromRad(z: Num, env: CalcEnv): Num =
        if (env.deg && z.isReal) Num(z.re / RAD_PER_DEG) else z

    private fun csin(z: Num) =
        if (z.isReal) Num(snap(sin(z.re))) else Num(sin(z.re) * cosh(z.im), cos(z.re) * sinh(z.im))

    private fun ccos(z: Num) =
        if (z.isReal) Num(snap(cos(z.re))) else Num(cos(z.re) * cosh(z.im), -sin(z.re) * sinh(z.im))

    private fun fn(name: String, a: Num, env: CalcEnv): Num = when (name) {
        "sin" -> csin(toRad(a, env))
        "cos" -> ccos(toRad(a, env))
        "tan" -> {
            if (env.deg && a.isReal) {
                val r = ((a.re % 180.0) + 180.0) % 180.0
                if (abs(r - 90.0) < 1e-12) throw CalcMathError("tan 90°")
            }
            val z = toRad(a, env)
            val c = ccos(z)
            if (c.isZero) throw CalcMathError("tan không xác định")
            csin(z) / c
        }
        "asin", "acos" -> {
            if (a.isReal && a.re >= -1 && a.re <= 1) {
                fromRad(Num(if (name == "asin") Math.asin(a.re) else Math.acos(a.re)), env)
            } else {
                // asin z = −i·ln(iz + √(1 − z²)); acos z = π/2 − asin z
                val s = -Num.I * cln(Num.I * a + csqrt(Num.ONE - a * a))
                if (name == "asin") s else Num.real(PI / 2) - s
            }
        }
        "atan" -> if (a.isReal) fromRad(Num(Math.atan(a.re)), env) else {
            // atan z = (i/2)·ln((i + z)/(i − z))
            Num(0.0, 0.5) * cln((Num.I + a) / (Num.I - a))
        }
        "sinh" -> (cexp(a) - cexp(-a)) / Num.of(2)
        "cosh" -> (cexp(a) + cexp(-a)) / Num.of(2)
        "tanh" -> {
            val p = cexp(a)
            val m = cexp(-a)
            (p - m) / (p + m)
        }
        "sqrt" -> csqrt(a)
        "exp" -> cexp(a)
        "ln" -> cln(a)
        "log" -> {
            val f = a.exact
            // log 1000 = 3 đúng tuyệt đối
            if (f != null && f.signum > 0) {
                val t = BigInteger.TEN
                fun log10Exact(x: BigInteger): Int? {
                    var k = 0
                    var y = x
                    while (y > BigInteger.ONE) {
                        val qr = y.divideAndRemainder(t)
                        if (qr[1].signum() != 0) return null
                        y = qr[0]; k++
                    }
                    return k
                }
                val kp = log10Exact(f.p)
                val kq = log10Exact(f.q)
                if (kp != null && kq != null) Num.of((kp - kq).toLong())
                else cln(a) / Num.real(ln(10.0))
            } else cln(a) / Num.real(ln(10.0))
        }
        "abs" -> if (a.exact != null) Num.of(a.exact.abs()) else Num(a.abs)
        "arg" -> {
            if (a.isZero) throw CalcMathError("arg 0")
            fromRad(Num(a.arg), env)
        }
        "conj" -> a.conj()
        "re" -> if (a.isReal) a else Num(a.re)
        "im" -> if (a.isReal) Num.ZERO else Num(a.im)
        else -> throw CalcSyntaxError(name)
    }
}

// ---------- Hiển thị kết quả ----------

object SciFormat {
    /** Số thập phân, tối đa [sig] chữ số có nghĩa; số rất lớn / rất nhỏ dạng a×10^n. */
    fun decimal(x: Double, sig: Int = 12): String {
        if (x.isNaN()) return "—"
        if (x.isInfinite()) return if (x > 0) "∞" else "−∞"
        if (abs(x) < 1e-14) return "0"
        return decimal(BigDecimal(x), sig)
    }

    fun decimal(v: BigDecimal, sig: Int = 12): String {
        if (v.signum() == 0) return "0"
        val r = v.round(MathContext(sig)).stripTrailingZeros()
        val exp10 = r.precision() - r.scale() - 1
        val s = if (exp10 >= 15 || exp10 < -9) {
            val m = r.movePointLeft(exp10).stripTrailingZeros().toPlainString()
            "$m×10^$exp10"
        } else r.toPlainString()
        return s.replace("-", "−")
    }

    private fun fracStr(f: Frac): String {
        val s = if (f.isInt) "${f.p}" else "${f.p}/${f.q}"
        return s.replace("-", "−")
    }

    /** Hỗn số, vd. 7/3 → "2 1/3" (null nếu không cần). */
    fun mixed(n: Num): String? {
        val f = n.exact ?: return null
        if (f.isInt || f.p.abs() < f.q) return null
        val qr = f.p.abs().divideAndRemainder(f.q)
        val sign = if (f.signum < 0) "−" else ""
        return "$sign${qr[0]} ${qr[1]}/${f.q}"
    }

    /** Tìm p/q gần x (liên phân số), q ≤ [maxDen], sai số tương đối ≤ [tol]. */
    private fun rational(x: Double, maxDen: Long, tol: Double): Pair<Long, Long>? {
        if (!x.isFinite() || abs(x) > 1e12) return null
        var h0 = 0L; var h1 = 1L
        var k0 = 1L; var k1 = 0L
        var y = x
        repeat(40) {
            val a = floor(y)
            if (abs(a) > 1e12) return null
            val al = a.toLong()
            val h2 = al * h1 + h0
            val k2 = al * k1 + k0
            if (k2 > maxDen) return null
            if (abs(h2.toDouble() / k2 - x) <= tol * maxOf(1.0, abs(x))) return h2 to k2
            h0 = h1; h1 = h2; k0 = k1; k1 = k2
            val frac = y - a
            if (frac < 1e-15) return null
            y = 1 / frac
        }
        return null
    }

    /** Dạng đẹp của số thực tính gần đúng: phân số, bội của π, a√b/c — hoặc null. */
    private fun niceReal(x: Double): String? {
        if (abs(x) < 1e-14) return "0"
        rational(x, 10000, 1e-12)?.let { (p, q) ->
            return fracStr(Frac.of(p, q))
        }
        rational(x / PI, 360, 1e-12)?.let { (p, q) ->
            val sign = if (p < 0) "−" else ""
            val a = abs(p)
            return sign + (if (a == 1L) "" else "$a") + "π" + (if (q == 1L) "" else "/$q")
        }
        rational(x * x, 1000, 1e-11)?.let { (p, q) ->
            // x = √(p/q) = √(p·q)/q = s√r/q
            var r = p * q
            if (r <= 0 || r > 1_000_000) return null
            var s = 1L
            var d = 2L
            while (d * d <= r) {
                while (r % (d * d) == 0L) {
                    r /= d * d; s *= d
                }
                d++
            }
            if (r == 1L) return null
            var den = q
            val g = gcd(s, den)
            s /= g; den /= g
            val sign = if (x < 0) "−" else ""
            return sign + (if (s == 1L) "" else "$s") + "√$r" + (if (den == 1L) "" else "/$den")
        }
        return null
    }

    private fun gcd(a: Long, b: Long): Long = if (b == 0L) abs(a) else gcd(b, a % b)

    private fun realStr(x: Double, exact: Frac?, frac: Boolean): String = when {
        exact != null && frac && exact.bits < 100 -> fracStr(exact)
        exact != null -> decimal(exact.toBigDecimal(MathContext(20)))
        frac -> niceReal(x) ?: decimal(x)
        else -> decimal(x)
    }

    /** Kết quả dạng phân số ([frac] = true) hoặc thập phân; số phức dạng a + bi. */
    fun format(n: Num, frac: Boolean): String {
        if (n.isReal) return realStr(n.re, n.exact, frac)
        val scale = maxOf(abs(n.re), abs(n.im))
        val re = if (abs(n.re) < 1e-12 * scale) 0.0 else n.re
        val im = if (abs(n.im) < 1e-12 * scale) 0.0 else n.im
        if (im == 0.0) return realStr(re, null, frac)
        val imAbs = realStr(abs(im), null, frac)
        val imPart = when {
            imAbs == "1" -> "i"
            '/' in imAbs -> "($imAbs)i"
            else -> imAbs + "i"
        }
        if (re == 0.0) return (if (im < 0) "−" else "") + imPart
        return realStr(re, null, frac) + (if (im < 0) " − " else " + ") + imPart
    }

    /** Dạng cực r∠θ của số phức (θ theo độ nếu [deg]). */
    fun polar(n: Num, deg: Boolean, frac: Boolean): String {
        val r = realStr(n.abs, null, frac)
        val a = n.arg
        val ang = if (deg) realStr(a * 180 / PI, null, frac) + "°" else realStr(a, null, frac)
        return "$r∠$ang"
    }
}
