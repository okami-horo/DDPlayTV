package com.xyoye.local_component.ui.metadata

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/** Keeps text readable while fading the artwork continuously into the episode shelf. */
class SeriesBackdropView
    @JvmOverloads
    constructor(
        context: Context,
        attrs: AttributeSet? = null
    ) : View(context, attrs) {
        private val horizontal = Paint()
        private val vertical = Paint()

        override fun onSizeChanged(
            w: Int,
            h: Int,
            oldw: Int,
            oldh: Int
        ) {
            super.onSizeChanged(w, h, oldw, oldh)
            horizontal.shader =
                LinearGradient(
                    0f,
                    0f,
                    w.toFloat(),
                    0f,
                    intArrayOf(
                        Color.parseColor("#FF0C0E13"),
                        Color.parseColor("#F20C0E13"),
                        Color.parseColor("#900C0E13"),
                        Color.parseColor("#000C0E13")
                    ),
                    floatArrayOf(0f, 0.26f, 0.48f, 0.76f),
                    Shader.TileMode.CLAMP
                )
            vertical.shader =
                LinearGradient(
                    0f,
                    0f,
                    0f,
                    h.toFloat(),
                    intArrayOf(
                        Color.parseColor("#380C0E13"),
                        Color.parseColor("#000C0E13"),
                        Color.parseColor("#220C0E13"),
                        Color.parseColor("#E80C0E13"),
                        Color.parseColor("#FF0C0E13")
                    ),
                    floatArrayOf(0f, 0.3f, 0.56f, 0.87f, 1f),
                    Shader.TileMode.CLAMP
                )
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vertical)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), horizontal)
        }
    }
