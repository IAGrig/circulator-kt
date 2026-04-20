package io.github.e1turin.circulator.demo

import io.github.e1turin.circulator.demo.sandbox.generated.CrcChiselModel
import io.kotest.property.Arb
import io.kotest.property.arbitrary.byte
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.uInt
import io.kotest.property.checkAll
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import java.lang.foreign.Arena

class CrcTest {

    @Test
    fun `CRC-32 for 123456789`() {
        Arena.ofConfined().use { arena ->
            val m = model(arena)
            val crc = crc32("123456789".toByteArray(), m)
            assertEquals(
                0xCBF4_3926u, crc,
                "CRC-32(\"123456789\") should be 0xCBF43926, got 0x${crc.toString(16)}"
            )
        }
    }

    @Test
    fun `raw CRC step with data==0, state==0 is zero`() {
        Arena.ofConfined().use { arena ->
            val m = model(arena)
            val raw = crc32step(m, 0u, 0x00.toByte())
            assertEquals(0u, raw, "raw crc32step(0, 0x00) should be 0")
        }
    }

    @Test
    fun `CRC-32 is deterministic`() {
        Arena.ofConfined().use { arena ->
            val m = model(arena)
            for (b in 0..255) {
                val r1 = crc32(byteArrayOf(b.toByte()), m)
                val r2 = crc32(byteArrayOf(b.toByte()), m)
                assertEquals(r1, r2, "Determinism failed for byte $b")
            }
        }
    }

    @Test
    fun `all single-byte CRCs are different`() {
        Arena.ofConfined().use { arena ->
            val m = model(arena)
            val set = HashSet<UInt>(512)
            for (b in 0..255) {
                set.add(crc32(byteArrayOf(b.toByte()), m))
            }
            assertEquals(256, set.size, "Expected 256 different CRC values")
        }
    }

    @Test
    fun `output == input when enable==0`() = runBlocking {
        checkAll(Arb.uInt()) { v ->
            Arena.ofConfined().use { arena ->
                val m = model(arena)
                setCrcIn(m, v)
                m.io_data = 0x88.toByte()
                m.io_enable = 0
                m.eval()
                val out = getCrcOut(m)
                assertEquals(v, out, "enable==0 failed for 0x${v.toString(16)}")
            }
        }
    }

    @Test
    fun `multi-byte CRC accumulates correctly`() = runBlocking {
        checkAll(Arb.list(Arb.byte(), range = 1..100)) { bytesList ->
            Arena.ofConfined().use { arena ->
                val m = model(arena)
                val bytes = bytesList.toByteArray()

                // bulk calculation
                val crcBulk = crc32(bytes, m)

                // step-by-step calculation
                var crcStep = 0xFFFF_FFFFu
                for (b in bytes) {
                    crcStep = crc32step(m, crcStep, b)
                }
                val crcStepFinal = crcStep xor 0xFFFF_FFFFu

                assertEquals(crcBulk, crcStepFinal, "Stepping and bulk CRC should match for input size ${bytes.size}")
            }
        }
    }

    @Test
    fun `different messages produce different CRCs`() {
        Arena.ofConfined().use { arena ->
            val m = model(arena)
            val crc1 = crc32("AB".toByteArray(), m)
            val crc2 = crc32("BA".toByteArray(), m)
            val crc3 = crc32("CD".toByteArray(), m)
            assertTrue(crc1 != crc2, "CRC(AB) should differ from CRC(BA)")
            assertTrue(crc1 != crc3, "CRC(AB) should differ from CRC(CD)")
            assertTrue(crc2 != crc3, "CRC(BA) should differ from CRC(CD)")
        }
    }


    private fun model(arena: Arena): CrcChiselModel =
        CrcChiselModel.instance(arena, "crcchisel")

    private fun crc32(data: ByteArray, m: CrcChiselModel): UInt {
        var crc = 0xFFFF_FFFFu
        for (b in data) {
            crc = crc32step(m, crc, b)
        }
        return crc xor 0xFFFF_FFFFu
    }

    private fun crc32step(m: CrcChiselModel, crc: UInt, data: Byte): UInt {
        setCrcIn(m, crc)
        m.io_data = data
        m.io_enable = 1
        m.eval()
        return getCrcOut(m)
    }

    private fun setCrcIn(m: CrcChiselModel, v: UInt) {
        m.io_crc_in_byte0 = (v          and 0xFFu).toInt().toByte()
        m.io_crc_in_byte1 = ((v shr  8) and 0xFFu).toInt().toByte()
        m.io_crc_in_byte2 = ((v shr 16) and 0xFFu).toInt().toByte()
        m.io_crc_in_byte3 = ((v shr 24) and 0xFFu).toInt().toByte()
    }

    private fun getCrcOut(m: CrcChiselModel): UInt {
        val b0 = (m.io_crc_out_byte0.toInt() and 0xFF).toUInt()
        val b1 = (m.io_crc_out_byte1.toInt() and 0xFF).toUInt()
        val b2 = (m.io_crc_out_byte2.toInt() and 0xFF).toUInt()
        val b3 = (m.io_crc_out_byte3.toInt() and 0xFF).toUInt()
        return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
    }
}
