package com.example.robotremotecontrol.control

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.*
import com.example.robotremotecontrol.R

class JoystickView(context: Context, attrs: AttributeSet) : View(context, attrs) {

    // 🔹 Callback (совместим со старым кодом)
    var listener: ((x: Float, y: Float) -> Unit)? = null

    // 🔹 Текстуры
    private val baseBitmap = BitmapFactory.decodeResource(resources, R.drawable.joystick_base)
    private val knobBitmap = BitmapFactory.decodeResource(resources, R.drawable.joystick_knob)

    // 🔹 Центр
    private var centerX = 0f
    private var centerY = 0f

    // 🔹 Радиусы
    private var baseRadius = 0f
    private var knobRadius = 0f

    // 🔹 Позиция ручки
    private var knobX = 0f
    private var knobY = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        centerX = w / 2f
        centerY = h / 2f

        baseRadius = min(w, h) * 0.45f
        knobRadius = baseRadius * 0.35f

        knobX = centerX
        knobY = centerY
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 🎮 Основание
        val baseScaled = Bitmap.createScaledBitmap(
            baseBitmap,
            (baseRadius * 2).toInt(),
            (baseRadius * 2).toInt(),
            true
        )

        canvas.drawBitmap(
            baseScaled,
            centerX - baseRadius,
            centerY - baseRadius,
            null
        )

        // 🎮 Ручка
        val knobScaled = Bitmap.createScaledBitmap(
            knobBitmap,
            (knobRadius * 2).toInt(),
            (knobRadius * 2).toInt(),
            true
        )

        canvas.drawBitmap(
            knobScaled,
            knobX - knobRadius,
            knobY - knobRadius,
            null
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val dx = event.x - centerX
        val dy = event.y - centerY
        val distance = sqrt(dx * dx + dy * dy)

        when (event.action) {

            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_MOVE -> {

                // 🔒 Ограничение по радиусу
                if (distance <= baseRadius) {
                    knobX = event.x
                    knobY = event.y
                } else {
                    val ratio = baseRadius / distance
                    knobX = centerX + dx * ratio
                    knobY = centerY + dy * ratio
                }

                // 🔢 Нормализация (-1..1)
                val normX = (knobX - centerX) / baseRadius
                val normY = -((knobY - centerY) / baseRadius) // инверсия Y

                listener?.invoke(
                    normX.coerceIn(-1f, 1f),
                    normY.coerceIn(-1f, 1f)
                )

                invalidate()
            }

            MotionEvent.ACTION_UP -> {
                // 🔄 Возврат в центр
                knobX = centerX
                knobY = centerY

                listener?.invoke(0f, 0f)
                invalidate()
            }
        }
        return true
    }
}
