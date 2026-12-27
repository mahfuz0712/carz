package com.mux.carz.render3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Vertex data kept on the graphics card. */
class GlMesh private constructor(bytes: ByteBuffer, val count: Int, private val stride: Int) {
    private val buffer = IntArray(1)

    init {
        GLES20.glGenBuffers(1, buffer, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, count * stride, bytes, GLES20.GL_STATIC_DRAW)
    }

    /** For scenery and models packed by [pack]: position, normal, colour with material. */
    fun draw(position: Int, normal: Int, color: Int) {
        if (count == 0) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer[0])
        GLES20.glVertexAttribPointer(position, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(normal, 3, GLES20.GL_BYTE, true, stride, 12)
        GLES20.glVertexAttribPointer(color, 4, GLES20.GL_UNSIGNED_BYTE, true, stride, 16)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
    }

    /** For signboards: position and texture coordinate. */
    fun drawTextured(position: Int, uv: Int) {
        if (count == 0) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer[0])
        GLES20.glVertexAttribPointer(position, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(uv, 2, GLES20.GL_FLOAT, false, stride, 12)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
    }

    fun release() = GLES20.glDeleteBuffers(1, buffer, 0)

    companion object {
        /** Squeezes each vertex into 20 bytes, half the memory of plain floats. */
        fun pack(data: FloatArray, size: Int, floats: Int): GlMesh {
            val count = size / floats
            val bytes = ByteBuffer.allocateDirect(count * 20).order(ByteOrder.nativeOrder())
            var i = 0
            repeat(count) {
                bytes.putFloat(data[i]).putFloat(data[i + 1]).putFloat(data[i + 2])
                for (k in 3..5) bytes.put((data[i + k] * 127f).toInt().toByte())
                bytes.put(0)
                for (k in 6..8) bytes.put((data[i + k] * 255f).toInt().coerceIn(0, 255).toByte())
                bytes.put((data[i + 9] * 20f).toInt().toByte())
                i += floats
            }
            bytes.position(0)
            return GlMesh(bytes, count, 20)
        }

        fun textured(data: FloatArray): GlMesh {
            val bytes = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
            bytes.asFloatBuffer().put(data)
            return GlMesh(bytes, data.size / 5, 20)
        }
    }
}
