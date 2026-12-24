package com.shankuai.ime.core

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/**
 * Pure Kotlin offline command & mini-calculator engine.
 * - `=...` evaluates arithmetic expressions (`+ - * / ( )`, decimals, precedence).
 * - `/rq`, `/sj`, `/xq`, `/ts`, `/uuid`, `/help` return instant utility candidates.
 * - `rq`, `sj`, `xq` also offer convenient secondary candidates while typing Chinese.
 */
object CommandEngine {

    private val numFmt = DecimalFormat("0.######")

    fun isCommandPrefix(raw: String): Boolean {
        return raw.startsWith("=") || raw.startsWith("/")
    }

    fun evaluateCommand(raw: String, nowMs: Long = System.currentTimeMillis()): List<Candidate> {
        if (raw.isEmpty()) return emptyList()
        if (raw.startsWith("=")) {
            val expr = raw.substring(1).trim()
            val out = ArrayList<Candidate>(3)
            if (expr.isNotEmpty()) {
                val result = evalArithmetic(expr)
                if (result != null && result.isFinite()) {
                    val formatted = formatNumber(result)
                    out.add(Candidate(formatted, raw.length, 2000.0))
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
            }
            out.add(Candidate(raw, raw.length, -10.0))
            return out
        }

        return emptyList()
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

    /** Safe recursive-descent arithmetic evaluator (`+ - * / ( )`, unary minus). */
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
            if (s[pos] == '(') {
                pos++
                val v = parseExpression()
                if (pos >= s.length || s[pos] != ')') {
                    throw IllegalArgumentException("missing )")
                }
                pos++
                return v
            }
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
            return s.substring(start, pos).toDouble()
        }
    }
}
