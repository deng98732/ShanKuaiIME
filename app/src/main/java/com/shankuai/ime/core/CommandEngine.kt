package com.shankuai.ime.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * Pure Kotlin offline command & mini-calculator engine.
 * - `=...` evaluates arithmetic expressions (`+ - * / % ( )`, decimals, precedence).
 * - `=...rmb` / `=...dx` converts the evaluated amount into Chinese uppercase RMB (e.g. `壹仟贰佰捌拾元整`).
 * - `/rq`, `/sj`, `/xq`, `/ts`, `/uuid`, `/help` return instant utility candidates.
 * - `rq`, `sj`, `xq` also offer convenient secondary candidates while typing Chinese.
 */
object CommandEngine {

    private val numFmt = DecimalFormat("0.######")
    private val RMB_DIGITS = charArrayOf('零', '壹', '贰', '叁', '肆', '伍', '陆', '柒', '捌', '玖')
    private val RMB_INT_UNITS = arrayOf("", "拾", "佰", "仟")
    private val RMB_BIG_UNITS = arrayOf("", "万", "亿", "兆")

    fun isCommandPrefix(raw: String): Boolean {
        return raw.startsWith("=") || raw.startsWith("/")
    }

    fun evaluateCommand(raw: String, nowMs: Long = System.currentTimeMillis()): List<Candidate> {
        if (raw.isEmpty()) return emptyList()
        if (raw.startsWith("=")) {
            val body = raw.substring(1).trim()
            val out = ArrayList<Candidate>(4)
            if (body.isNotEmpty()) {
                val lower = body.lowercase(Locale.US)
                val wantsRmb = lower.endsWith("rmb") || lower.endsWith("dx")
                val expr = when {
                    lower.endsWith("rmb") -> body.dropLast(3).trim()
                    lower.endsWith("dx") -> body.dropLast(2).trim()
                    else -> body
                }
                if (expr.isNotEmpty()) {
                    val result = evalArithmetic(expr)
                    if (result != null && result.isFinite()) {
                        if (wantsRmb) {
                            val rmb = toRmbUppercase(result)
                            out.add(Candidate(rmb, raw.length, 2100.0))
                            out.add(Candidate(formatNumber(result), raw.length, 2000.0))
                        } else {
                            val formatted = formatNumber(result)
                            out.add(Candidate(formatted, raw.length, 2000.0))
                        }
                    }
                }
            }
            out.add(Candidate(raw, raw.length, -10.0))
            return out
        }

        if (raw.startsWith("/")) {
            val cmd = raw.substring(1).lowercase(Locale.US)
            val now = Date(nowMs)
            val out = ArrayList<Candidate>(8)
            when {
                cmd.isEmpty() || cmd == "help" -> {
                    out.add(Candidate(formatDateIso(now), raw.length, 1500.0))
                    out.add(Candidate(formatTime(now), raw.length, 1490.0))
                    out.add(Candidate(formatWeekday(now), raw.length, 1480.0))
                    out.add(Candidate(nowMs.toString(), raw.length, 1470.0))
                    out.add(Candidate(UUID.randomUUID().toString(), raw.length, 1460.0))
                }
                "rq".startsWith(cmd) || "date".startsWith(cmd) -> {
                    out.add(Candidate(formatDateIso(now), raw.length, 2000.0))
                    out.add(Candidate(formatDateZh(now), raw.length, 1990.0))
                    out.add(Candidate(formatDateTime(now), raw.length, 1980.0))
                }
                "sj".startsWith(cmd) || "time".startsWith(cmd) -> {
                    out.add(Candidate(formatTime(now), raw.length, 2000.0))
                    out.add(Candidate(formatDateTime(now), raw.length, 1990.0))
                }
                "xq".startsWith(cmd) || "week".startsWith(cmd) -> {
                    out.add(Candidate(formatWeekday(now), raw.length, 2000.0))
                    out.add(Candidate("${formatDateIso(now)} ${formatWeekday(now)}", raw.length, 1990.0))
                }
                "ts".startsWith(cmd) -> {
                    out.add(Candidate((nowMs / 1000L).toString(), raw.length, 2000.0))
                    out.add(Candidate(nowMs.toString(), raw.length, 1990.0))
                }
                "uuid".startsWith(cmd) -> {
                    val u = UUID.randomUUID().toString()
                    out.add(Candidate(u, raw.length, 2000.0))
                    out.add(Candidate(u.replace("-", ""), raw.length, 1990.0))
                }
                else -> {
                    out.addAll(RpgTextArt.evaluateSlashCommand(cmd, raw.length))
                    out.addAll(OfflineStudyKit.evaluateSlashCommand(cmd, raw.length))
                }
            }
            out.add(Candidate(raw, raw.length, -10.0))
            return out
        }

        return emptyList()
    }

    /** Converts a numeric amount to standard Chinese financial uppercase RMB string. */
    fun toRmbUppercase(amount: Double): String {
        val bd = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)
        val negative = bd.signum() < 0
        val absBd = bd.abs()
        val centsTotal = absBd.movePointRight(2).longValueExact()
        if (centsTotal == 0L) return "零元整"

        val yuan = centsTotal / 100L
        val jiao = ((centsTotal % 100L) / 10L).toInt()
        val fen = (centsTotal % 10L).toInt()

        val sb = StringBuilder()
        if (negative) sb.append('负')

        if (yuan > 0L) {
            sb.append(convertIntegerToUpper(yuan))
            sb.append('元')
        }

        when {
            jiao == 0 && fen == 0 -> sb.append('整')
            jiao > 0 && fen == 0 -> {
                sb.append(RMB_DIGITS[jiao]).append('角')
            }
            jiao == 0 && fen > 0 -> {
                if (yuan > 0L) sb.append('零')
                sb.append(RMB_DIGITS[fen]).append('分')
            }
            else -> {
                sb.append(RMB_DIGITS[jiao]).append('角')
                sb.append(RMB_DIGITS[fen]).append('分')
            }
        }
        return sb.toString()
    }

    private fun convertIntegerToUpper(num: Long): String {
        var n = num
        val sections = ArrayList<Int>(4)
        while (n > 0L) {
            sections.add((n % 10000L).toInt())
            n /= 10000L
        }

        val sb = StringBuilder()
        var needZeroBetween = false
        for (secIdx in sections.size - 1 downTo 0) {
            val sec = sections[secIdx]
            if (sec == 0) {
                if (sb.isNotEmpty()) needZeroBetween = true
                continue
            }
            if (needZeroBetween || (sb.isNotEmpty() && sec < 1000)) {
                sb.append('零')
            }
            sb.append(convertSection(sec))
            sb.append(RMB_BIG_UNITS.getOrElse(secIdx) { "" })
            needZeroBetween = false
        }
        return sb.toString()
    }

    private fun convertSection(sec: Int): String {
        val sb = StringBuilder()
        var zeroPending = false
        var divisor = 1000
        for (unitIdx in 3 downTo 0) {
            val digit = (sec / divisor) % 10
            if (digit == 0) {
                if (sb.isNotEmpty()) zeroPending = true
            } else {
                if (zeroPending) {
                    sb.append('零')
                    zeroPending = false
                }
                sb.append(RMB_DIGITS[digit])
                sb.append(RMB_INT_UNITS[unitIdx])
            }
            divisor /= 10
        }
        return sb.toString()
    }

    /** Convenience secondary candidates appended when typing `rq` / `sj` / `xq` in Chinese mode. */
    fun bonusCandidatesForPinyin(clean: String, nowMs: Long = System.currentTimeMillis()): List<Candidate> {
        val now = Date(nowMs)
        return when (clean) {
            "rq" -> listOf(
                Candidate(formatDateIso(now), clean.length, 920.0),
                Candidate(formatDateZh(now), clean.length, 919.0)
            )
            "sj" -> listOf(
                Candidate(formatTime(now), clean.length, 920.0),
                Candidate(formatDateTime(now), clean.length, 919.0)
            )
            "xq" -> listOf(
                Candidate(formatWeekday(now), clean.length, 920.0)
            )
            else -> emptyList()
        }
    }

    private fun formatDateIso(date: Date): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    private fun formatDateZh(date: Date): String =
        SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(date)

    private fun formatTime(date: Date): String =
        SimpleDateFormat("HH:mm", Locale.US).format(date)

    private fun formatDateTime(date: Date): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(date)

    private fun formatWeekday(date: Date): String =
        SimpleDateFormat("EEEE", Locale.CHINA).format(date)

    private fun formatNumber(value: Double): String {
        val clean = if (abs(value) < 1e-12) 0.0 else value
        val asLong = clean.toLong()
        return if (clean == asLong.toDouble() && abs(clean) < 1e15) {
            asLong.toString()
        } else {
            numFmt.format(clean)
        }
    }

    /** Safe recursive-descent arithmetic evaluator (`+ - * / % ( )`, unary minus). */
    fun evalArithmetic(expr: String): Double? {
        val s = expr.replace("×", "*").replace("÷", "/").replace(" ", "")
        if (s.isEmpty()) return null
        return try {
            val parser = ExprParser(s)
            val result = parser.parseExpression()
            if (parser.pos != s.length) null else result
        } catch (_: Throwable) {
            null
        }
    }

    private class ExprParser(private val s: String) {
        var pos = 0

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                x = when (s[pos]) {
                    '+' -> { pos++; x + parseTerm() }
                    '-' -> { pos++; x - parseTerm() }
                    else -> break
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (pos < s.length) {
                x = when (s[pos]) {
                    '*' -> { pos++; x * parseFactor() }
                    '/' -> {
                        pos++
                        val d = parseFactor()
                        if (d == 0.0) throw ArithmeticException("divide by zero")
                        x / d
                    }
                    else -> break
                }
            }
            return x
        }

        private fun parseFactor(): Double {
            if (pos >= s.length) throw IllegalArgumentException("unexpected end")
            if (s[pos] == '+') {
                pos++
                return parseFactor()
            }
            if (s[pos] == '-') {
                pos++
                return -parseFactor()
            }
            var v: Double
            if (s[pos] == '(') {
                pos++
                v = parseExpression()
                if (pos >= s.length || s[pos] != ')') {
                    throw IllegalArgumentException("missing )")
                }
                pos++
            } else {
                val start = pos
                var dotSeen = false
                while (pos < s.length) {
                    val c = s[pos]
                    if (c in '0'..'9') {
                        pos++
                    } else if (c == '.' && !dotSeen) {
                        dotSeen = true
                        pos++
                    } else {
                        break
                    }
                }
                if (pos == start) throw IllegalArgumentException("expected number")
                v = s.substring(start, pos).toDouble()
            }
            // Postfix percent operator: e.g. 199*85% -> 199*0.85
            while (pos < s.length && s[pos] == '%') {
                pos++
                v /= 100.0
            }
            return v
        }
    }
}
