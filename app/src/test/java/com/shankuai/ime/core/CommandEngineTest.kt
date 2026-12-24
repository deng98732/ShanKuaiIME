package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandEngineTest {

    @Test
    fun evalArithmetic_handlesPrecedenceParenthesesAndDecimals() {
        assertEquals(8192.0, CommandEngine.evalArithmetic("128*64")!!, 1e-9)
        assertEquals(387.0, CommandEngine.evalArithmetic("350+18.5*2")!!, 1e-9)
        assertEquals(20.0, CommandEngine.evalArithmetic("(2+3)*4")!!, 1e-9)
        assertEquals(-3.0, CommandEngine.evalArithmetic("-5+2")!!, 1e-9)
        assertEquals(2.5, CommandEngine.evalArithmetic("5/2")!!, 1e-9)
    }

    @Test
    fun evalArithmetic_rejectsInvalidAndDivideByZero() {
        assertNull(CommandEngine.evalArithmetic("10/0"))
        assertNull(CommandEngine.evalArithmetic("1+"))
        assertNull(CommandEngine.evalArithmetic("(2+3"))
        assertNull(CommandEngine.evalArithmetic(""))
        assertNull(CommandEngine.evalArithmetic("abc"))
    }

    @Test
    fun evaluateCommand_calculatesAndFormatsIntegerCleanly() {
        val cands = CommandEngine.evaluateCommand("=128*64")
        assertEquals("8192", cands.first().text)
        assertTrue(cands.any { it.text == "=128*64" })
    }

    @Test
    fun evaluateCommand_slashCommandsReturnUsefulValues() {
        val fixedMs = 1_798_094_400_000L // deterministic timestamp
        val rq = CommandEngine.evaluateCommand("/rq", fixedMs)
        assertTrue(rq.first().text.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))

        val sj = CommandEngine.evaluateCommand("/sj", fixedMs)
        assertTrue(sj.first().text.matches(Regex("\\d{2}:\\d{2}")))

        val ts = CommandEngine.evaluateCommand("/ts", fixedMs)
        assertEquals((fixedMs / 1000L).toString(), ts.first().text)

        val uuid = CommandEngine.evaluateCommand("/uuid", fixedMs)
        assertTrue(uuid.first().text.matches(Regex("[0-9a-f\\-]{36}")))
    }

    @Test
    fun isCommandPrefix_detectsOnlySlashAndEquals() {
        assertTrue(CommandEngine.isCommandPrefix("=1+1"))
        assertTrue(CommandEngine.isCommandPrefix("/rq"))
        assertFalse(CommandEngine.isCommandPrefix("nihao"))
    }

    @Test
    fun toRmbUppercase_handlesStandardFinancialRules() {
        assertEquals("零元整", CommandEngine.toRmbUppercase(0.0))
        assertEquals("壹仟贰佰捌拾元整", CommandEngine.toRmbUppercase(1280.0))
        assertEquals("壹仟零伍元零角".replace("零角", "零陆分"), CommandEngine.toRmbUppercase(1005.06))
        assertEquals("壹万元整", CommandEngine.toRmbUppercase(10000.0))
        assertEquals("壹拾万零伍元伍角", CommandEngine.toRmbUppercase(100005.5))
    }

    @Test
    fun evaluateCommand_supportsRmbAndPercent() {
        val rmb = CommandEngine.evaluateCommand("=1280rmb")
        assertEquals("壹仟贰佰捌拾元整", rmb.first().text)
        assertEquals("1280", rmb[1].text)

        val pct = CommandEngine.evaluateCommand("=200*85%")
        assertEquals("170", pct.first().text)
    }
}
