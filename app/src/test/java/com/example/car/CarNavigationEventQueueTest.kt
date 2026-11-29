package com.example.car

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarNavigationEventQueueTest {
    @Test
    fun navigationIntentRemainsQueuedUntilCollectorStarts() = runTest {
        val queue = CarNavigationEventQueue<String>()

        assertTrue(queue.enqueue("geo:0,0?q=Noida"))

        assertEquals("geo:0,0?q=Noida", queue.events.take(1).toList().single())
    }

    @Test
    fun queuedCommandsAreDeliveredInOrder() = runTest {
        val queue = CarNavigationEventQueue<String>()
        queue.enqueue("first")
        queue.enqueue("second")
        queue.enqueue("third")

        assertEquals(listOf("first", "second", "third"), queue.events.take(3).toList())
    }
}
