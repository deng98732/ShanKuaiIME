package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotPetTest {

    @Test
    fun stageForXp_mapsBoundariesAccurately() {
        assertEquals(1, MascotPet.stageForXp(-5).level)
        assertEquals(1, MascotPet.stageForXp(0).level)
        assertEquals(1, MascotPet.stageForXp(49).level)
        assertEquals(2, MascotPet.stageForXp(50).level)
        assertEquals(3, MascotPet.stageForXp(300).level)
        assertEquals(4, MascotPet.stageForXp(1000).level)
        assertEquals(5, MascotPet.stageForXp(3000).level)
        assertEquals(5, MascotPet.stageForXp(99999).level)
    }

    @Test
    fun progressForXp_computesFractionsAndMaxStage() {
        val p = MascotPet.progressForXp(25)
        assertEquals(1, p.level)
        assertEquals(25, p.currentStageXp)
        assertEquals(50, p.nextStageXp)
        assertEquals(0.5f, p.fraction, 0.001f)

        val max = MascotPet.progressForXp(4000)
        assertEquals(5, max.level)
        assertNull(max.nextStageXp)
        assertEquals(1f, max.fraction, 0.001f)
    }

    @Test
    fun didLevelUp_detectsThresholdCrossings() {
        assertFalse(MascotPet.didLevelUp(10, 49))
        assertTrue(MascotPet.didLevelUp(49, 50))
        assertTrue(MascotPet.didLevelUp(299, 305))
        assertFalse(MascotPet.didLevelUp(3000, 3500))
    }

    @Test
    fun greetingForHour_coversAllDayParts() {
        assertEquals("早安呀~", MascotPet.greetingForHour(8))
        assertEquals("午安，吃饭了吗", MascotPet.greetingForHour(12))
        assertEquals("下午好，加油！", MascotPet.greetingForHour(15))
        assertEquals("晚上好~", MascotPet.greetingForHour(20))
        assertEquals("夜深了，早点睡", MascotPet.greetingForHour(2))
    }

    @Test
    fun levelUpMessage_includesLevelAndStageName() {
        val msg = MascotPet.levelUpMessage(3)
        assertTrue(msg.contains("Lv.3"))
        assertTrue(msg.contains("皇冠打字员"))
    }
}
