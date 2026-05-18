package com.example.robotremotecontrol.model

data class ControlCommand(
    val type: String = "control",
    val move: Move,
    val arm: Arm
)

data class Move(val x: Float, val y: Float)
data class Arm(val base: Int, val elbow: Int, val grip: Int)
