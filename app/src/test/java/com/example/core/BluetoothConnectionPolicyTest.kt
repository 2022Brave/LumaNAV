package com.example.core
import org.junit.Assert.*
import org.junit.Test
class BluetoothConnectionPolicyTest {
    @Test fun debounceAndReboot() {
        assertTrue(BluetoothConnectionPolicy.shouldNotify("AA",null,1000L,-1L))
        assertFalse(BluetoothConnectionPolicy.shouldNotify("AA","AA",2000L,1000L))
        assertTrue(BluetoothConnectionPolicy.shouldNotify("AA","AA",6000L,1000L))
        assertTrue(BluetoothConnectionPolicy.shouldNotify("AA","AA",100L,1000L))
        assertTrue(BluetoothConnectionPolicy.shouldNotify("BB","AA",2000L,1000L))
    }
}
