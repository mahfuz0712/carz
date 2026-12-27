package com.mux.carz.render3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import com.mux.carz.city.CityMeshes

/** Paints every Bengali signboard into one texture, in two columns, using the phone's own fonts. */
object SignAtlas {
    const val ROWS = 16
    const val COLUMNS = 2
    private const val SIZE = 1024

    fun upload(): Int {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val boards = intArrayOf(0xFFC62828.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF6A1B9A.toInt(), 0xFF00695C.toInt())
        val row = SIZE.toFloat() / ROWS
        val width = SIZE.toFloat() / COLUMNS
        CityMeshes.SIGN_TEXTS.forEachIndexed { i, text ->
            val left = i / ROWS * width
            val top = i % ROWS * row
            paint.color = if (i >= CityMeshes.SIGN_STATION) 0xFF0F5C43.toInt() else boards[i % boards.size]
            canvas.drawRect(left, top, left + width, top + row, paint)
            paint.color = Color.WHITE
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = row * 0.62f
            val wide = paint.measureText(text)
            if (wide > width * 0.94f) paint.textSize *= width * 0.94f / wide
            canvas.drawText(text, left + width / 2f, top + row * 0.72f, paint)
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
