package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.PriorityQueue

/**
 * Deterministic fake scheduler simulating Android Handler.postDelayed / removeCallbacks.
 */
class FakeScheduler : Scheduler {
    private data class Scheduled(val runAtMs: Long, val seq: Long, val task: Runnable) : Comparable<Scheduled> {
        override fun compareTo(other: Scheduled): Int {
            val c = runAtMs.compareTo(other.runAtMs)
            return if (c != 0) c else seq.compareTo(other.seq)
        }
    }

    private var nowMs = 0L
    private var nextSeq = 0L
    private val queue = PriorityQueue<Scheduled>()

    val pendingCount: Int get() = queue.size

    override fun postDelayed(delayMs: Long, task: Runnable) {
        queue.add(Scheduled(nowMs + delayMs, nextSeq++, task))
    }

    override fun removeCallbacks(task: Runnable) {
        queue.removeIf { it.task === task }
    }

    fun advanceBy(ms: Long) {
        val target = nowMs + ms
        while (true) {
            val head = queue.peek() ?: break
            if (head.runAtMs > target) break
            queue.poll()
            nowMs = head.runAtMs
            head.task.run()
        }
        nowMs = target
    }

    /** Captures the next scheduled task WITHOUT executing it, to simulate a race where
     *  a runnable is already dispatched on the Looper right as stopRepeatDelete() runs. */
    fun peekNextTask(): Runnable? = queue.peek()?.task
}

class RepeatTimerControllerTest {

    @Test
    fun repeatDelete_firesAfterInitialDelayAndRepeats() {
        val scheduler = FakeScheduler()
        val timers = RepeatTimerController(scheduler, 400L, 65L, 380L)
        var count = 0

        timers.startRepeatDelete { count++ }
        assertTrue(timers.isRepeatDeleteActive)

        scheduler.advanceBy(399)
        assertEquals(0, count)

        scheduler.advanceBy(1)
        assertEquals(1, count)

        scheduler.advanceBy(65 * 4)
        assertEquals(5, count)

        timers.stopRepeatDelete()
        assertFalse(timers.isRepeatDeleteActive)
        assertEquals(0, scheduler.pendingCount)

        scheduler.advanceBy(1000)
        assertEquals(5, count)
    }

    @Test
    fun repeatDelete_staleRunnableCannotRunAfterStop_preventsZombieUndoLoop() {
        val scheduler = FakeScheduler()
        val timers = RepeatTimerController(scheduler, 400L, 65L, 380L)
        var count = 0

        timers.startRepeatDelete { count++ }
        val leakedRef = scheduler.peekNextTask()!!

        // Simulate detach / finishInput / ACTION_UP
        timers.stopRepeatDelete()
        assertFalse(timers.isRepeatDeleteActive)

        // Even if the Looper had already dequeued the runnable before removeCallbacks,
        // the generation guard MUST reject it and MUST NOT re-schedule!
        leakedRef.run()
        assertEquals(0, count)
        assertEquals(0, scheduler.pendingCount)

        scheduler.advanceBy(5000)
        assertEquals(0, count)
    }

    @Test
    fun repeatDelete_selfCancelInsideStepStopsImmediately() {
        val scheduler = FakeScheduler()
        val timers = RepeatTimerController(scheduler, 400L, 65L, 380L)
        var count = 0

        timers.startRepeatDelete {
            count++
            if (count == 2) timers.stopRepeatDelete()
        }

        scheduler.advanceBy(2000)
        assertEquals(2, count)
        assertFalse(timers.isRepeatDeleteActive)
        assertEquals(0, scheduler.pendingCount)
    }

    @Test
    fun repeatDelete_restartingCancelsPreviousGeneration() {
        val scheduler = FakeScheduler()
        val timers = RepeatTimerController(scheduler, 400L, 65L, 380L)
        var firstCount = 0
        var secondCount = 0

        timers.startRepeatDelete { firstCount++ }
        val firstTask = scheduler.peekNextTask()!!
        timers.startRepeatDelete { secondCount++ }

        firstTask.run()
        assertEquals(0, firstCount)

        scheduler.advanceBy(400)
        assertEquals(0, firstCount)
        assertEquals(1, secondCount)
    }

    @Test
    fun longPress_cancelledByWrongKeyDoesNotCancelActiveKey() {
        val scheduler = FakeScheduler()
        val timers = RepeatTimerController(scheduler, 400L, 65L, 380L)
        var fired = false

        timers.startLongPress("a") { fired = true }
        timers.cancelLongPress("b")
        assertTrue(timers.isLongPressPending)

        scheduler.advanceBy(380)
        assertTrue(fired)
        assertFalse(timers.isLongPressPending)
    }

    @Test
    fun longPress_staleRunnableRejectedAfterCancelAll() {
        val scheduler = FakeScheduler()
        val timers = RepeatTimerController(scheduler, 400L, 65L, 380L)
        var fired = false

        timers.startLongPress("q") { fired = true }
        val stale = scheduler.peekNextTask()!!
        timers.cancelAll()

        stale.run()
        assertFalse(fired)
        assertEquals(0, scheduler.pendingCount)
    }
}
