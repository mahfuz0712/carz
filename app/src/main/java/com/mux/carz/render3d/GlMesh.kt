package com.mux.carz.render3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Vertex data kept on the graphics card. */
class GlMesh(data: FloatArray, size: Int, private val stride: Int) {
    private val buffer = IntArray(1)
    val count = size / stride

    init {
        val bytes = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder())
        bytes.asFloatBuffer().put(data, 0, size)
        GLES20.glGenBuffers(1, buffer, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, size * 4, bytes, GLES20.GL_STATIC_DRAW)
    }

    /** Draws with position at [position] and [extraSize] further values at [extra]. */
    fun draw(position: Int, extra: Int, extraSize: Int) {
        if (count == 0) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer[0])
        GLES20.glVertexAttribPointer(position, 3, GLES20.GL_FLOAT, false, stride * 4, 0)
        GLES20.glVertexAttribPointer(extra, extraSize, GLES20.GL_FLOAT, false, stride * 4, 12)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
    }
}
