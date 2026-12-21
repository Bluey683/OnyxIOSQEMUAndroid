package com.onyx.iosqemu

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** Reports Android's host OpenGL ES driver; this is not QEMU GPU passthrough. */
class GpuDiagnosticsView(context: Context, private val onResult: (String) -> Unit) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        setRenderer(object : Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                val vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Unknown"
                val renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "Unknown"
                val version = GLES20.glGetString(GLES20.GL_VERSION) ?: "Unknown"
                val id = "$vendor $renderer".lowercase()
                val software = listOf("swiftshader", "llvmpipe", "softpipe", "lavapipe", "software rasterizer").any(id::contains)
                val label = if (software) "Software renderer detected" else "Hardware GPU renderer reported by Android"
                post { onResult("GPU: $label\nVendor: $vendor\nRenderer: $renderer\nOpenGL ES: $version") }
            }
            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) = Unit
            override fun onDrawFrame(gl: GL10?) {
                GLES20.glClearColor(0.04f, 0.05f, 0.07f, 1f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            }
        })
        renderMode = RENDERMODE_WHEN_DIRTY
    }
}
