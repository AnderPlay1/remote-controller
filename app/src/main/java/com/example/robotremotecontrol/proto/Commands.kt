package com.example.robotremotecontrol.proto

import org.json.JSONObject

object Commands {
    fun drive(x: Double, y: Double, seq: Long, tsMs: Long): String =
        JSONObject()
            .put("type", "drive")
            .put("x", x)
            .put("y", y)
            .put("seq", seq)
            .put("ts_ms", tsMs)
            .toString()

    fun estop(on: Boolean, seq: Long, tsMs: Long): String =
        JSONObject()
            .put("type", "estop")
            .put("on", on)
            .put("seq", seq)
            .put("ts_ms", tsMs)
            .toString()

    fun manip(ch: Int, value: Double, seq: Long, tsMs: Long): String =
        JSONObject()
            .put("type", "manip")
            .put("ch", ch)
            .put("value", value)
            .put("seq", seq)
            .put("ts_ms", tsMs)
            .toString()

    fun rec(on: Boolean, seq: Long, tsMs: Long): String =
        JSONObject()
            .put("type", "rec")
            .put("on", on)
            .put("seq", seq)
            .put("ts_ms", tsMs)
            .toString()
}
