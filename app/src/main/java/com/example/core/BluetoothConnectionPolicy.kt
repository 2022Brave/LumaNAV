package com.example.core
internal object BluetoothConnectionPolicy {
    fun shouldNotify(address: String, lastAddress: String?, now: Long, last: Long): Boolean =
        lastAddress == null || !address.equals(lastAddress, ignoreCase = true) ||
            last < 0 || now < last || now - last >= 5_000L
}
