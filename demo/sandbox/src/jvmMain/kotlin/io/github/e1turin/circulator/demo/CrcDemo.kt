package io.github.e1turin.circulator.demo

import io.github.e1turin.circulator.demo.sandbox.generated.CrcChiselModel
import java.lang.foreign.Arena


fun main() {
    println("CRC-32 model demo")

    Arena.ofConfined().use { arena ->
        val model = CrcChiselModel.instance(arena, "crcchisel")

        val testData = "123456789".toByteArray()
        var crc = 0xFFFF_FFFFu

        for (b in testData) {
            crc = crc32step(model, crc, b)
            println("  after byte 0x${(b.toInt() and 0xFF).toString(16).padStart(2, '0')}: crc = 0x${crc.toString(16).padStart(8, '0')}")
        }

        val result = crc xor 0xFFFF_FFFFu
        println()
        println("Final CRC-32 : 0x${result.toString(16).padStart(8, '0')}")
        println("Expected: 0xcbf43926")
        if (result == 0xCBF4_3926u) {
            println("OK")
        } else {
            println("ERROR")
        }
    }
}

private fun crc32step(model: CrcChiselModel, crc: UInt, data: Byte): UInt {
    setCrcIn(model, crc)
    model.io_data = data
    model.io_enable = 1
    model.eval()
    return getCrcOut(model)
}

private fun setCrcIn(m: CrcChiselModel, v: UInt) {
    m.io_crc_in_byte0 = (v          and 0xFFu).toByte()
    m.io_crc_in_byte1 = ((v shr 8)  and 0xFFu).toByte()
    m.io_crc_in_byte2 = ((v shr 16) and 0xFFu).toByte()
    m.io_crc_in_byte3 = ((v shr 24) and 0xFFu).toByte()
}

private fun getCrcOut(m: CrcChiselModel): UInt {
    val b0 = (m.io_crc_out_byte0.toInt() and 0xFF)
    val b1 = (m.io_crc_out_byte1.toInt() and 0xFF)
    val b2 = (m.io_crc_out_byte2.toInt() and 0xFF)
    val b3 = (m.io_crc_out_byte3.toInt() and 0xFF)
    return (b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)).toUInt()
}
