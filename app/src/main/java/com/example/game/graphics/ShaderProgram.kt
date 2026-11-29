package com.example.game.graphics

import android.opengl.GLES30
import android.util.Log

class ShaderProgram(
  vertexSource: String,
  fragmentSource: String,
  private val debugName: String,
) {
  val programId: Int
  private val uniformCache = HashMap<String, Int>()

  init {
    val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
    val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
    programId = GLES30.glCreateProgram()
    GLES30.glAttachShader(programId, vs)
    GLES30.glAttachShader(programId, fs)
    GLES30.glLinkProgram(programId)

    val linkStatus = IntArray(1)
    GLES30.glGetProgramiv(programId, GLES30.GL_LINK_STATUS, linkStatus, 0)
    if (linkStatus[0] == 0) {
      val log = GLES30.glGetProgramInfoLog(programId)
      Log.e("ShaderProgram", "Link failed for $debugName:\n$log")
      GLES30.glDeleteProgram(programId)
      throw RuntimeException("OpenGL shader link failed ($debugName): $log")
    }

    GLES30.glDeleteShader(vs)
    GLES30.glDeleteShader(fs)
  }

  private fun compileShader(type: Int, source: String): Int {
    val shader = GLES30.glCreateShader(type)
    GLES30.glShaderSource(shader, source)
    GLES30.glCompileShader(shader)

    val compiled = IntArray(1)
    GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
    if (compiled[0] == 0) {
      val log = GLES30.glGetShaderInfoLog(shader)
      val typeName = if (type == GLES30.GL_VERTEX_SHADER) "VS" else "FS"
      Log.e("ShaderProgram", "$typeName compile failed for $debugName:\n$log")
      GLES30.glDeleteShader(shader)
      throw RuntimeException("OpenGL $typeName compile failed ($debugName): $log")
    }
    return shader
  }

  fun use() {
    GLES30.glUseProgram(programId)
  }

  private fun loc(name: String): Int =
    uniformCache.getOrPut(name) { GLES30.glGetUniformLocation(programId, name) }

  fun setMat4(name: String, matrix: FloatArray) {
    val l = loc(name)
    if (l >= 0) GLES30.glUniformMatrix4fv(l, 1, false, matrix, 0)
  }

  fun setVec3(name: String, x: Float, y: Float, z: Float) {
    val l = loc(name)
    if (l >= 0) GLES30.glUniform3f(l, x, y, z)
  }

  fun setVec4(name: String, x: Float, y: Float, z: Float, w: Float) {
    val l = loc(name)
    if (l >= 0) GLES30.glUniform4f(l, x, y, z, w)
  }

  fun setVec2(name: String, x: Float, y: Float) {
    val l = loc(name)
    if (l >= 0) GLES30.glUniform2f(l, x, y)
  }

  fun setFloat(name: String, value: Float) {
    val l = loc(name)
    if (l >= 0) GLES30.glUniform1f(l, value)
  }

  fun setInt(name: String, value: Int) {
    val l = loc(name)
    if (l >= 0) GLES30.glUniform1i(l, value)
  }

  fun release() {
    GLES30.glDeleteProgram(programId)
  }
}
