package com.studyverse.app

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import android.os.SystemClock

/** A touch-rotatable OpenGL ES solar-system scene. */
class StudyVerseSolarSystemView(context: Context) : GLSurfaceView(context) {
    private val sceneRenderer = SolarSystemRenderer()
    private var previousX = 0f

    init {
        setEGLContextClientVersion(2)
        setRenderer(sceneRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                previousX = event.x
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val delta = event.x - previousX
                previousX = event.x
                sceneRenderer.rotateBy(delta * 0.45f)
                return true
            }
        }
        return true
    }
}

private class SolarSystemRenderer : GLSurfaceView.Renderer {
    @Volatile private var userRotation = -18f
    private var program = 0
    private var positionHandle = 0
    private var mvpHandle = 0
    private var modelHandle = 0
    private var colorHandle = 0
    private var emissiveHandle = 0
    private lateinit var sphereVertices: FloatBuffer
    private lateinit var sphereIndices: ShortBuffer
    private var indexCount = 0
    private lateinit var orbitVertices: FloatBuffer
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val viewModel = FloatArray(16)
    private val mvp = FloatArray(16)

    fun rotateBy(delta: Float) {
        userRotation = (userRotation + delta) % 360f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.025f, 0.04f, 0.09f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        val vertexShader = """
            attribute vec3 aPosition;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            varying vec3 vNormal;
            void main() {
                gl_Position = uMvp * vec4(aPosition, 1.0);
                vNormal = normalize(mat3(uModel) * aPosition);
            }
        """.trimIndent()
        val fragmentShader = """
            precision mediump float;
            uniform vec4 uColor;
            uniform float uEmissive;
            varying vec3 vNormal;
            void main() {
                vec3 n = normalize(vNormal);
                float light = max(dot(n, normalize(vec3(-0.4, 0.8, 0.5))), 0.0);
                float shade = uEmissive + (1.0 - uEmissive) * (0.22 + 0.78 * light);
                gl_FragColor = vec4(uColor.rgb * shade, uColor.a);
            }
        """.trimIndent()
        program = linkProgram(compileShader(GLES20.GL_VERTEX_SHADER, vertexShader), compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShader))
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        modelHandle = GLES20.glGetUniformLocation(program, "uModel")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        emissiveHandle = GLES20.glGetUniformLocation(program, "uEmissive")
        createSphereMesh()
        createOrbitMesh()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projection, 0, 48f, aspect, 0.1f, 40f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        Matrix.setLookAtM(view, 0, 0f, 5.4f, 13.5f, 0f, 0f, 0f, 0f, 1f, 0f)
        val seconds = SystemClock.uptimeMillis() / 1000f
        val rotation = userRotation

        drawOrbit(1.25f, rotation, floatArrayOf(0.45f, 0.55f, 0.72f, 0.58f))
        drawOrbit(1.9f, rotation, floatArrayOf(0.45f, 0.55f, 0.72f, 0.48f))
        drawOrbit(2.75f, rotation, floatArrayOf(0.45f, 0.55f, 0.72f, 0.48f))
        drawOrbit(3.7f, rotation, floatArrayOf(0.45f, 0.55f, 0.72f, 0.42f))
        drawOrbit(4.8f, rotation, floatArrayOf(0.45f, 0.55f, 0.72f, 0.36f))

        drawPlanet(0f, 0f, 0.58f, rotation, floatArrayOf(1f, 0.62f, 0.19f, 1f), 0.55f)
        drawPlanet(1.25f, seconds * 1.65f, 0.105f, rotation, floatArrayOf(0.68f, 0.72f, 0.78f, 1f), 0f)
        drawPlanet(1.9f, seconds * 1.22f + 0.8f, 0.16f, rotation, floatArrayOf(0.92f, 0.68f, 0.42f, 1f), 0f)
        drawPlanet(2.75f, seconds * 0.86f + 2.1f, 0.18f, rotation, floatArrayOf(0.25f, 0.55f, 1f, 1f), 0f)
        drawPlanet(3.7f, seconds * 0.62f + 3.2f, 0.14f, rotation, floatArrayOf(0.88f, 0.34f, 0.24f, 1f), 0f)
        drawPlanet(4.8f, seconds * 0.34f + 1.4f, 0.31f, rotation, floatArrayOf(0.82f, 0.65f, 0.43f, 1f), 0f)
    }

    private fun drawPlanet(orbit: Float, angle: Float, radius: Float, rotation: Float, color: FloatArray, emissive: Float) {
        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, rotation, 0f, 1f, 0f)
        if (orbit > 0f) {
            Matrix.rotateM(model, 0, angle * 57.29578f, 0f, 1f, 0f)
            Matrix.translateM(model, 0, orbit, 0f, 0f)
        }
        Matrix.rotateM(model, 0, angle * 18f, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, radius, radius, radius)
        drawSphere(color, emissive)
    }

    private fun drawOrbit(radius: Float, rotation: Float, color: FloatArray) {
        GLES20.glUseProgram(program)
        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, rotation, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, radius, 1f, radius)
        applyMatrices()
        GLES20.glUniform4fv(colorHandle, 1, color, 0)
        GLES20.glUniform1f(emissiveHandle, 0.1f)
        GLES20.glEnableVertexAttribArray(positionHandle)
        orbitVertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, orbitVertices)
        GLES20.glDrawArrays(GLES20.GL_LINE_LOOP, 0, 100)
        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    private fun drawSphere(color: FloatArray, emissive: Float) {
        GLES20.glUseProgram(program)
        applyMatrices()
        GLES20.glUniform4fv(colorHandle, 1, color, 0)
        GLES20.glUniform1f(emissiveHandle, emissive)
        GLES20.glEnableVertexAttribArray(positionHandle)
        sphereVertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, sphereVertices)
        sphereIndices.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, sphereIndices)
        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    private fun applyMatrices() {
        Matrix.multiplyMM(viewModel, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, viewModel, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
    }

    private fun createSphereMesh() {
        val stacks = 24
        val slices = 32
        val vertices = ArrayList<Float>()
        val indices = ArrayList<Short>()
        for (stack in 0..stacks) {
            val phi = Math.PI.toFloat() * stack / stacks
            val y = kotlin.math.cos(phi)
            val ring = kotlin.math.sin(phi)
            for (slice in 0..slices) {
                val theta = (2.0 * Math.PI).toFloat() * slice / slices
                vertices.add(ring * kotlin.math.cos(theta))
                vertices.add(y)
                vertices.add(ring * kotlin.math.sin(theta))
            }
        }
        for (stack in 0 until stacks) {
            for (slice in 0 until slices) {
                val first = stack * (slices + 1) + slice
                val second = first + slices + 1
                indices.add(first.toShort()); indices.add(second.toShort()); indices.add((first + 1).toShort())
                indices.add(second.toShort()); indices.add((second + 1).toShort()); indices.add((first + 1).toShort())
            }
        }
        sphereVertices = floatBuffer(vertices.toFloatArray())
        sphereIndices = shortBuffer(indices.toShortArray())
        indexCount = indices.size
    }

    private fun createOrbitMesh() {
        val values = FloatArray(100 * 3)
        for (i in 0 until 100) {
            val angle = (2.0 * Math.PI * i / 100.0).toFloat()
            values[i * 3] = kotlin.math.cos(angle)
            values[i * 3 + 1] = 0f
            values[i * 3 + 2] = kotlin.math.sin(angle)
        }
        orbitVertices = floatBuffer(values)
    }

    private fun floatBuffer(values: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(values); position(0) }

    private fun shortBuffer(values: ShortArray): ShortBuffer =
        ByteBuffer.allocateDirect(values.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(values); position(0) }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val error = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw IllegalStateException("Solar-system shader compilation failed: $error")
        }
        return shader
    }

    private fun linkProgram(vertex: Int, fragment: Int): Int {
        val handle = GLES20.glCreateProgram()
        GLES20.glAttachShader(handle, vertex)
        GLES20.glAttachShader(handle, fragment)
        GLES20.glLinkProgram(handle)
        val status = IntArray(1)
        GLES20.glGetProgramiv(handle, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val error = GLES20.glGetProgramInfoLog(handle)
            GLES20.glDeleteProgram(handle)
            throw IllegalStateException("Solar-system shader link failed: $error")
        }
        return handle
    }
}
