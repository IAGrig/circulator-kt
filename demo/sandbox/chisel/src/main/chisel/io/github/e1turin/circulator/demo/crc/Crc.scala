//> using scala "2.13.12"
//> using dep "org.chipsalliance::chisel:6.7.0"
//> using plugin "org.chipsalliance:::chisel-plugin:6.7.0"
//> using options "-unchecked", "-deprecation", "-language:reflectiveCalls",
//>    "-feature", "-Xcheckinit", "-Ymacro-annotations"

package io.github.e1turin.circulator.demo.crc

import chisel3._
import chisel3.util._
import _root_.circt.stage.ChiselStage

class CrcChisel extends Module {
  val io = IO(new Bundle {
    val data          = Input(UInt(8.W))

    // костыль, чтобы победить проблемы с выравниваем
    val crc_in_byte0  = Input(UInt(8.W))  // bits  7..0
    val crc_in_byte1  = Input(UInt(8.W))  // bits 15..8
    val crc_in_byte2  = Input(UInt(8.W))  // bits 23..16
    val crc_in_byte3  = Input(UInt(8.W))  // bits 31..24

    val enable        = Input(Bool())

    val crc_out_byte0 = Output(UInt(8.W)) // bits  7..0
    val crc_out_byte1 = Output(UInt(8.W)) // bits 15..8
    val crc_out_byte2 = Output(UInt(8.W)) // bits 23..16
    val crc_out_byte3 = Output(UInt(8.W)) // bits 31..24
  })

  val POLY = "hEDB88320".U(32.W)

  val crc_in = Cat(io.crc_in_byte3, io.crc_in_byte2, io.crc_in_byte1, io.crc_in_byte0)

  val xored = crc_in ^ Cat(0.U(24.W), io.data)

  val s = Wire(Vec(9, UInt(32.W)))
  s(0) := xored
  for (i <- 0 until 8) {
    val shifted = s(i) >> 1.U
    s(i + 1) := Mux(s(i)(0), shifted ^ POLY, shifted)
  }

  val result = Mux(io.enable, s(8), crc_in)

  io.crc_out_byte0 := result( 7,  0)
  io.crc_out_byte1 := result(15,  8)
  io.crc_out_byte2 := result(23, 16)
  io.crc_out_byte3 := result(31, 24)
}

object CrcMain extends App {
  ChiselStage.emitCHIRRTLFile(
    new CrcChisel,
    Array("--target-dir", System.getProperty("chisel.output.dir")),
  )
}
