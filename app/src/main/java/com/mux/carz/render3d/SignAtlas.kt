package com.mux.carz.render3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import com.mux.carz.city.CityMeshes

/** Paints every Bengali signboard into one texture, a row each, using the phone's own fonts. */
object SignAtlas {
    const val ROW = 1f / 17f
    private const val WIDTH = 512
    private const val HEIGHT = 1024

    fun upload(): Int {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val boards = intArrayOf(0xFFC62828.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF6A1B9A.toInt(), 0xFF00695C.toInt())
        val row = HEIGHT * ROW
        CityMeshes.SIGN_TEXTS.forEachIndexed { i, text ->
            paint.color = boards[i % boards.size]
            canvas.drawRect(0f, i * row, WIDTH.toFloat(), (i + 1) * row, paint)
            paint.color = Color.WHITE
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = row * 0.62f
            val wide = paint.measureText(text)
            if (wide > WIDTH * 0.94f) paint.textSize *= WIDTH * 0.94f / wide
            canvas.drawText(text, WIDTH / 2f, i * row + row * 0.72f, paint)
        }
        val id = IntArray(1)
        GLES20.glGenTextures(1, id, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        return id[0]
    }
}
