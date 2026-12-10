package com.studyverse.app

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import android.view.MotionEvent
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Experiment-aware OpenGL ES 2.0 workbench.
 * Every lab family has its own three-dimensional apparatus arrangement and responds
 * to the slider/run state coming from Compose. Drag to orbit the camera.
 */
class StudyVerseLab3DView(
    context: Context,
    private val scene: String = "chemistry"
) : GLSurfaceView(context) {
    private val renderer = LabRenderer(scene)
    private var lastX = 0f
    private var lastY = 0f

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }

    fun updateExperiment(control: Float, running: Boolean) {
        renderer.updateExperiment(control, running)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastX
                val dy = event.y - lastY
                lastX = event.x
                lastY = event.y
                renderer.rotate(dx * .48f, dy * .38f)
                return true
            }
        }
        return true
    }
}

private class LabRenderer(private val scene: String) : GLSurfaceView.Renderer {
    @Volatile private var yaw = -18f
    @Volatile private var pitch = 11f
    @Volatile private var control = .45f
    @Volatile private var running = false

    private var program = 0
    private var positionHandle = 0
    private var mvpHandle = 0
    private var modelHandle = 0
    private var colorHandle = 0
    private var glowHandle = 0

    private lateinit var sphereVertices: FloatBuffer
    private lateinit var sphereIndices: ShortBuffer
    private lateinit var cubeVertices: FloatBuffer
    private lateinit var cubeIndices: ShortBuffer
    private var sphereIndexCount = 0
    private var cubeIndexCount = 0

    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val viewModel = FloatArray(16)
    private val mvp = FloatArray(16)

    private val aqua = floatArrayOf(.19f, .88f, .82f, 1f)
    private val blue = floatArrayOf(.18f, .51f, .98f, 1f)
    private val violet = floatArrayOf(.50f, .34f, .98f, 1f)
    private val gold = floatArrayOf(1f, .68f, .19f, 1f)
    private val red = floatArrayOf(.98f, .25f, .32f, 1f)
    private val glass = floatArrayOf(.31f, .72f, .91f, .28f)
    private val darkMetal = floatArrayOf(.13f, .19f, .31f, 1f)
    private val white = floatArrayOf(.88f, .94f, 1f, 1f)

    fun updateExperiment(value: Float, isRunning: Boolean) {
        control = value.coerceIn(0f, 1f)
        running = isRunning
    }

    fun rotate(dx: Float, dy: Float) {
        yaw = (yaw + dx) % 360f
        pitch = (pitch + dy).coerceIn(-48f, 58f)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(.018f, .026f, .067f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        val vertexShader = """
            attribute vec3 aPosition;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            varying vec3 vNormal;
            varying vec3 vPosition;
            void main() {
                vec4 world = uModel * vec4(aPosition, 1.0);
                gl_Position = uMvp * vec4(aPosition, 1.0);
                vPosition = world.xyz;
                vNormal = normalize(mat3(uModel) * aPosition);
            }
        """.trimIndent()
        val fragmentShader = """
            precision mediump float;
            uniform vec4 uColor;
            uniform float uGlow;
            varying vec3 vNormal;
            varying vec3 vPosition;
            void main() {
                vec3 n = normalize(vNormal);
                vec3 lightDir = normalize(vec3(-.45, .85, .55));
                float diffuse = max(dot(n, lightDir), 0.0);
                float rim = pow(1.0 - abs(dot(n, normalize(vec3(.15,.25,1.0)))), 2.0);
                float shade = .30 + .70 * diffuse + uGlow + rim * .16;
                vec3 lit = min(uColor.rgb * shade, vec3(1.0));
                gl_FragColor = vec4(lit, uColor.a);
            }
        """.trimIndent()
        program = linkProgram(
            compileShader(GLES20.GL_VERTEX_SHADER, vertexShader),
            compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShader)
        )
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        modelHandle = GLES20.glGetUniformLocation(program, "uModel")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        glowHandle = GLES20.glGetUniformLocation(program, "uGlow")
        createSphereMesh()
        createCubeMesh()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(projection, 0, 39f, width.toFloat() / height.coerceAtLeast(1), .1f, 45f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val seconds = SystemClock.uptimeMillis() / 1000f
        val motion = if (running) sin(seconds * 3.1f) else 0f
        val c = control

        Matrix.setLookAtM(view, 0, 0f, 3.1f, 9.5f, 0f, .45f, 0f, 0f, 1f, 0f)

        // Floating, illuminated workbench and soft-looking pedestal.
        drawCube(0f, -.92f, 0f, 4.35f, .22f, 2.45f, floatArrayOf(.055f,.095f,.17f,1f), .05f)
        drawCube(0f, -1.08f, 0f, 3.9f, .12f, 2.12f, floatArrayOf(.16f,.24f,.39f,1f), .05f)
        drawBar(-1.8f,-.77f,-.85f, 1.8f,-.77f,-.85f, .018f, floatArrayOf(.13f,.55f,.88f,1f), .22f)
        drawBar(-1.8f,-.77f,.85f, 1.8f,-.77f,.85f, .018f, floatArrayOf(.48f,.25f,.89f,1f), .22f)

        // A small animated orbital accent behind the apparatus.
        repeat(3) { i ->
            val a = seconds * (.22f + i * .035f) + i * 2.094f
            val x = cos(a) * (2.1f + i * .13f)
            val z = sin(a) * (1.18f + i * .08f)
            drawSphere(x, .55f + sin(a * 1.6f) * .20f, z, .045f, .045f, .045f,
                if (i == 1) violet else aqua, .42f)
        }

        when (scene.lowercase()) {
            "circuit" -> drawCircuit(seconds, motion, c)
            "magnetism" -> drawMagnetism(seconds, motion, c)
            "optics" -> drawOptics(seconds, motion, c)
            "pendulum" -> drawPendulum(seconds, motion, c)
            "biology" -> drawCell(seconds, motion, c)
            "molecule" -> drawMolecule(seconds, motion, c)
            "wave" -> drawWave(seconds, motion, c)
            "measurement" -> drawMeasurement(seconds, motion, c)
            "titration" -> drawTitration(seconds, motion, c)
            "mechanics", "motion", "fluid" -> drawMechanics(seconds, motion, c)
            else -> drawChemistry(seconds, motion, c)
        }
    }

    private fun drawCircuit(t: Float, motion: Float, value: Float) {
        // Battery, connections, load resistor and a bulb with current-dependent glow.
        drawCube(-1.45f, -.28f, 0f, .76f, .58f, .50f, darkMetal, .08f)
        drawCube(-1.45f, -.26f, .27f, .45f, .42f, .08f, blue, .10f)
        drawBar(-1.64f,.04f,.02f, -1.64f,.30f,.02f, .045f, gold, .12f)
        drawBar(-1.30f,.04f,.02f, -1.30f,.22f,.02f, .045f, red, .12f)

        // A resistor is a 3D ceramic body with contrasting terminals.
        drawBar(-.82f,.04f,0f, -.18f,.04f,0f, .14f, floatArrayOf(.83f,.72f,.55f,1f), .03f)
        repeat(4) { i ->
            val x = -.65f + i * .13f
            drawBar(x,-.09f,-.03f, x,.17f,.03f, .028f, if(i%2==0) red else violet, .03f)
        }

        // Lamp and illuminated filament.
        drawBar(.15f,.04f,0f, .92f,.04f,0f, .035f, aqua, .12f)
        drawBar(.92f,.04f,0f, 1.32f,.36f,0f, .035f, aqua, .12f)
        drawSphere(1.32f,.61f,0f,.27f,.31f,.27f,
            floatArrayOf(1f, .77f + value*.22f, .27f, 1f), .20f + value*.62f)
        drawSphere(1.32f,.61f,0f,.15f,.18f,.15f, floatArrayOf(1f,.96f,.67f,1f), .55f + value*.4f)
        drawBar(1.32f,.31f,0f, 1.32f,.38f,0f, .08f, darkMetal, .05f)

        // Animated charge carriers move around the closed loop.
        repeat(8) { i ->
            val p = (t * (.18f + value * .42f) + i / 8f) % 1f
            val x: Float
            val y: Float
            when {
                p < .25f -> { x=-1.45f + p*4f*2.77f; y=.04f }
                p < .50f -> { x=1.32f; y=.04f + (p-.25f)*4f*1.15f }
                p < .75f -> { x=1.32f - (p-.5f)*4f*2.77f; y=.04f + 1.15f }
                else -> { x=-1.45f; y=.04f + 1.15f - (p-.75f)*4f*1.15f }
            }
            drawSphere(x,y,0f,.045f,.045f,.045f,aqua,.34f)
        }
    }

    private fun drawMagnetism(t: Float, motion: Float, value: Float) {
        drawCube(-.82f,-.12f,0f,1.0f,.32f,.42f,red,.12f)
        drawCube(.28f,-.12f,0f,1.0f,.32f,.42f,blue,.12f)
        drawSphere(-1.2f,.16f,0f,.16f,.16f,.16f,white,.15f)
        drawSphere(.72f,.16f,0f,.16f,.16f,.16f,white,.15f)
        // Field lines are 3D loops of luminous sample points.
        repeat(5) { ring ->
            val radius = .60f + ring * .22f
            repeat(36) { i ->
                val a = i * (6.283185f / 36f)
                val x = -.28f + cos(a) * (1.0f + value*.35f)
                val y = .26f + sin(a) * radius * .68f
                val z = sin(a) * radius * .55f
                drawSphere(x,y,z,.018f,.018f,.018f,if(ring%2==0) aqua else violet,.20f)
            }
        }
        repeat(7) { i ->
            val a = t * (.35f + value*.5f) + i*.9f
            drawSphere(cos(a)*1.7f,.35f+sin(a)*.5f,sin(a)*.7f,.05f,.05f,.05f,gold,.3f)
        }
    }

    private fun drawOptics(t: Float, motion: Float, value: Float) {
        // Optical bench, object arrow, lens and real 3D ray segments.
        drawBar(-1.9f,-.38f,0f,1.95f,-.38f,0f,.045f,darkMetal,.06f)
        drawCube(-1.48f,.25f,0f,.17f,1.05f,.17f,red,.14f)
        drawSphere(-1.48f,.82f,0f,.11f,.11f,.11f,gold,.22f)
        drawBar(-.02f,-.55f,0f,-.02f,.68f,0f,.05f,glass,.42f)
        drawSphere(-.02f,.12f,0f,.16f,.65f,.34f,glass,.50f)
        val angle = .10f + value * .75f
        val y0 = .54f
        drawBar(-1.4f,y0,0f,-.02f,y0,0f,.026f,gold,.26f)
        drawBar(-.02f,y0,0f,1.68f,y0 - angle*.74f,0f,.026f,gold,.26f)
        drawBar(-.02f,y0,0f,1.68f,y0 + angle*.22f,0f,.018f,aqua,.18f)
        drawCube(1.75f,-.02f,0f,.10f,1.10f,.12f,violet,.15f)
        drawSphere(1.75f,y0-angle*.74f,0f,.095f,.095f,.095f,white,.38f)
        repeat(5) { i ->
            val p=(t*.22f+i/5f)%1f
            val x=-1.35f+p*3.05f
            val y=y0 - maxOf(0f,x+.02f)*angle*.43f
            drawSphere(x,y,0f,.04f,.04f,.04f,gold,.40f)
        }
    }

    private fun drawPendulum(t: Float, motion: Float, value: Float) {
        drawCube(0f,.95f,0f,2.85f,.13f,.24f,darkMetal,.07f)
        drawBar(-1.25f,-.02f,0f,-1.25f,.95f,0f,.085f,white,.08f)
        drawBar(1.25f,-.02f,0f,1.25f,.95f,0f,.085f,white,.08f)
        val angle = ((value-.5f)*.95f) + if(running) sin(t*2.6f)*.25f else 0f
        val pivotX=.0f
        val pivotY=.88f
        val length=1.45f
        val bobX=pivotX+sin(angle)*length
        val bobY=pivotY-cos(angle)*length
        drawBar(pivotX,pivotY,0f,bobX,bobY,0f,.035f,white,.15f)
        drawSphere(pivotX,pivotY,0f,.10f,.10f,.10f,gold,.25f)
        drawSphere(bobX,bobY,0f,.26f,.26f,.26f,violet,.34f)
        drawSphere(bobX-.06f,bobY+.09f,.17f,.08f,.08f,.08f,white,.35f)
        drawBar(-1.6f,-.82f,0f,1.6f,-.82f,0f,.025f,aqua,.12f)
        drawBar(-1.1f,-.82f,0f,-1.1f,-.66f,0f,.02f,red,.16f)
        drawBar(1.1f,-.82f,0f,1.1f,-.66f,0f,.02f,red,.16f)
    }

    private fun drawChemistry(t: Float, motion: Float, value: Float) {
        // A 3D beaker with a changing reagent level and bubbles.
        val liquidHeight = .25f + value*.72f
        drawBar(-.56f,.56f,0f,-.56f,-.72f,0f,.035f,glass,.20f)
        drawBar(.56f,.56f,0f,.56f,-.72f,0f,.035f,glass,.20f)
        drawBar(-.56f,-.72f,0f,.56f,-.72f,0f,.035f,glass,.22f)
        drawBar(-.56f,.56f,0f,-.42f,.63f,0f,.03f,glass,.22f)
        drawBar(.56f,.56f,0f,.42f,.63f,0f,.03f,glass,.22f)
        drawCube(0f,-.72f+liquidHeight*.50f,0f,.50f,liquidHeight,.45f,
            if(value>.76f) floatArrayOf(.63f,.24f,.70f,.60f) else floatArrayOf(.23f,.52f,.94f,.60f),.23f)
        drawBar(.0f,1.17f,0f,.0f,.72f,0f,.06f,gold,.12f)
        drawSphere(0f,1.20f,0f,.11f,.11f,.11f,gold,.30f)
        repeat(14) { i ->
            val x= -.34f + (i%5)*.17f
            val y= -.58f + ((t*(.18f+value*.65f)+i*.113f)%1f)*liquidHeight
            val z= if(i%2==0) -.18f else .18f
            drawSphere(x,y,z,.025f,.032f,.025f,white,.28f)
        }
        drawBar(1.12f,.64f,0f,1.12f,-.45f,0f,.055f,white,.1f)
        drawSphere(1.12f,-.45f,0f,.10f,.10f,.10f,aqua,.28f)
    }

    private fun drawTitration(t: Float, motion: Float, value: Float) {
        drawCube(0f,-.84f,0f,2.7f,.12f,1.4f,darkMetal,.08f)
        // Flask body and neck.
        drawSphere(0f,-.27f,0f,.67f,.68f,.58f,glass,.30f)
        drawBar(0f,.18f,0f,0f,.92f,0f,.16f,glass,.22f)
        drawCube(0f,-.52f,0f, .80f, .30f, .66f,
            if(value>.72f) floatArrayOf(.86f,.28f,.55f,.65f) else floatArrayOf(.35f,.64f,.9f,.65f),.20f)
        drawBar(-.45f,.93f,0f,.45f,.93f,0f,.04f,white,.12f)
        drawBar(.88f,.96f,0f,.88f,-.24f,0f,.07f,white,.15f)
        drawBar(.64f,-.24f,0f,1.12f,-.24f,0f,.06f,white,.12f)
        repeat(8) { i ->
            val x=.77f+(i%2)*.18f
            val y=.50f - ((t*.25f + i*.14f)%1f)*.76f
            drawSphere(x,y,0f,.035f,.045f,.035f,gold,.38f)
        }
    }

    private fun drawCell(t: Float, motion: Float, value: Float) {
        drawSphere(0f,0f,0f,1.50f,1.02f,.80f,floatArrayOf(.15f,.55f,.43f,.40f),.22f)
        drawSphere(0f,0f,0f,1.41f,.94f,.74f,floatArrayOf(.16f,.88f,.65f,.16f),.26f)
        drawSphere(.08f,.16f,.12f,.48f,.48f,.43f,violet,.33f)
        drawSphere(.17f,.22f,.42f,.13f,.13f,.11f,gold,.43f)
        repeat(8) { i ->
            val a=i*.785f+t*.15f
            val x=cos(a)*(.72f+(i%3)*.10f)
            val y=sin(a)*.48f
            val z=sin(a*1.7f)*.34f
            drawSphere(x,y,z,.20f,.09f,.11f,if(i%2==0) gold else aqua,.18f)
        }
        repeat(15) { i ->
            val a=i*2.399f
            val x=cos(a)*(.45f+(i%4)*.20f)
            val y=sin(a)*(.42f+(i%3)*.12f)
            val z=cos(a*1.3f)*.45f
            drawSphere(x,y,z,.028f,.028f,.028f,white,.25f)
        }
    }

    private fun drawMolecule(t: Float, motion: Float, value: Float) {
        val orbit=value*.5f
        val points = listOf(
            floatArrayOf(-.85f,.15f,0f), floatArrayOf(-.25f,.74f,.15f),
            floatArrayOf(.55f,.60f,-.10f), floatArrayOf(1.05f,-.10f,.18f),
            floatArrayOf(.20f,-.58f,-.25f), floatArrayOf(-.70f,-.53f,.22f)
        )
        val rot=t*.22f
        val rotated=points.map { p ->
            val x=p[0]*cos(rot)-p[2]*sin(rot)
            val z=p[0]*sin(rot)+p[2]*cos(rot)
            floatArrayOf(x,p[1],z)
        }
        val bonds=listOf(0 to 1,1 to 2,2 to 3,2 to 4,4 to 5,5 to 0)
        bonds.forEach { (a,b) ->
            val p=rotated[a]; val q=rotated[b]
            drawBar(p[0],p[1],p[2],q[0],q[1],q[2],.065f,white,.18f)
        }
        rotated.forEachIndexed { i,p ->
            drawSphere(p[0],p[1],p[2],.22f,.22f,.22f,
                when(i%3){0->red;1->white;else->blue},.28f+orbit*.12f)
            drawSphere(p[0]-.07f,p[1]+.08f,p[2]+.18f,.06f,.06f,.06f,gold,.32f)
        }
    }

    private fun drawWave(t: Float, motion: Float, value: Float) {
        val amplitude=.22f+value*.55f
        val cycles=2.0f+value*3.0f
        drawBar(-1.9f,-.74f,0f,1.9f,-.74f,0f,.035f,darkMetal,.10f)
        for(i in 0..38) {
            val p=i/38f
            val x=-1.85f+p*3.7f
            val y=.05f+sin(p*cycles*6.28318f-(if(running)t*3.6f else 0f))*amplitude
            drawSphere(x,y,0f,.05f,.05f,.05f,if(i%2==0) aqua else violet,.35f)
            if(i>0) {
                val pp=(i-1)/38f
                val px=-1.85f+pp*3.7f
                val py=.05f+sin(pp*cycles*6.28318f-(if(running)t*3.6f else 0f))*amplitude
                drawBar(px,py,0f,x,y,0f,.022f,blue,.24f)
            }
        }
        drawCube(-1.9f,.05f,0f,.12f,.45f,.22f,gold,.16f)
        drawCube(1.9f,.05f,0f,.12f,.45f,.22f,red,.16f)
    }

    private fun drawMeasurement(t: Float, motion: Float, value: Float) {
        drawCube(0f,-.55f,0f,3.3f,.12f,.54f,darkMetal,.06f)
        drawBar(-1.55f,-.40f,0f,1.55f,-.40f,0f,.04f,gold,.18f)
        repeat(21) { i ->
            val x=-1.5f+i*.15f
            val h=if(i%5==0) .40f else .20f
            drawBar(x,-.39f,0f,x,-.39f+h,0f,.012f,white,.12f)
        }
        val objectLength=.35f+value*1.7f
        drawCube(-1.30f+objectLength*.50f,-.10f,.12f,objectLength,.22f,.22f,
            floatArrayOf(.22f,.74f,.96f,1f),.18f)
        drawSphere(-1.30f+objectLength,-.10f,.12f,.07f,.13f,.13f,gold,.24f)
    }

    private fun drawMechanics(t: Float, motion: Float, value: Float) {
        drawCube(0f,-.66f,0f,3.1f,.13f,.90f,darkMetal,.06f)
        // Inclined plane and a rolling ball responding to the control.
        drawBar(-1.35f,-.53f,0f,1.15f,.40f,0f,.11f,floatArrayOf(.22f,.52f,.84f,1f),.15f)
        val p=value
        val x=-1.12f+p*2.0f
        val y=-.20f+p*.42f
        drawSphere(x,y+.18f,.06f,.20f,.20f,.20f,gold,.30f)
        repeat(8){i->
            val q=(t*.20f+i/8f)%1f
            drawSphere(-1.20f+q*2.20f,-.52f+q*.95f,.12f,.025f,.025f,.025f,aqua,.22f)
        }
        drawCube(-1.46f,-.22f,0f,.24f,.55f,.42f,violet,.10f)
    }

    private fun drawShape(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,color:FloatArray,glow:Float,rotation:Float=0f) {
        Matrix.setIdentityM(model,0)
        Matrix.rotateM(model,0,yaw,0f,1f,0f)
        Matrix.rotateM(model,0,pitch,1f,0f,0f)
        Matrix.translateM(model,0,x,y,z)
        if(rotation!=0f) Matrix.rotateM(model,0,rotation,0f,0f,1f)
        Matrix.scaleM(model,0,sx,sy,sz)
        drawMesh(sphereVertices,sphereIndices,sphereIndexCount,color,glow)
    }

    private fun drawSphere(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,color:FloatArray,glow:Float=0f) =
        drawShape(x,y,z,sx,sy,sz,color,glow)

    private fun drawCube(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,color:FloatArray,glow:Float=0f) {
        Matrix.setIdentityM(model,0)
        Matrix.rotateM(model,0,yaw,0f,1f,0f)
        Matrix.rotateM(model,0,pitch,1f,0f,0f)
        Matrix.translateM(model,0,x,y,z)
        Matrix.scaleM(model,0,sx,sy,sz)
        drawMesh(cubeVertices,cubeIndices,cubeIndexCount,color,glow)
    }

    private fun drawBar(x1:Float,y1:Float,z1:Float,x2:Float,y2:Float,z2:Float,radius:Float,color:FloatArray,glow:Float=0f) {
        val dx=x2-x1
        val dy=y2-y1
        val dz=z2-z1
        val length=sqrt(dx*dx+dy*dy+dz*dz).coerceAtLeast(.001f)
        val angle=acos((dy/length).coerceIn(-1f,1f))*57.29578f
        val axisX=dz
        val axisZ=-dx
        Matrix.setIdentityM(model,0)
        Matrix.rotateM(model,0,yaw,0f,1f,0f)
        Matrix.rotateM(model,0,pitch,1f,0f,0f)
        Matrix.translateM(model,0,(x1+x2)/2f,(y1+y2)/2f,(z1+z2)/2f)
        if(kotlin.math.abs(angle)>.01f && kotlin.math.abs(axisX)+kotlin.math.abs(axisZ)>.001f) {
            Matrix.rotateM(model,0,angle,axisX,0f,axisZ)
        }
        Matrix.scaleM(model,0,radius,length/2f,radius)
        drawMesh(sphereVertices,sphereIndices,sphereIndexCount,color,glow)
    }

    private fun drawMesh(vertices:FloatBuffer,indices:ShortBuffer,count:Int,color:FloatArray,glow:Float) {
        GLES20.glUseProgram(program)
        Matrix.multiplyMM(viewModel,0,view,0,model,0)
        Matrix.multiplyMM(mvp,0,projection,0,viewModel,0)
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0)
        GLES20.glUniformMatrix4fv(modelHandle,1,false,model,0)
        GLES20.glUniform4fv(colorHandle,1,color,0)
        GLES20.glUniform1f(glowHandle,glow)
        GLES20.glEnableVertexAttribArray(positionHandle)
        vertices.position(0)
        GLES20.glVertexAttribPointer(positionHandle,3,GLES20.GL_FLOAT,false,12,vertices)
        indices.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES,count,GLES20.GL_UNSIGNED_SHORT,indices)
        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    private fun createSphereMesh() {
        val stacks=20
        val slices=28
        val verts=ArrayList<Float>()
        val inds=ArrayList<Short>()
        for(stack in 0..stacks) {
            val phi=Math.PI.toFloat()*stack/stacks
            val ring=kotlin.math.sin(phi)
            val y=kotlin.math.cos(phi)
            for(slice in 0..slices) {
                val theta=(2.0*Math.PI*slice/slices).toFloat()
                verts.add(ring*cos(theta)); verts.add(y); verts.add(ring*sin(theta))
            }
        }
        for(stack in 0 until stacks) for(slice in 0 until slices) {
            val first=stack*(slices+1)+slice
            val second=first+slices+1
            inds.add(first.toShort()); inds.add(second.toShort()); inds.add((first+1).toShort())
            inds.add(second.toShort()); inds.add((second+1).toShort()); inds.add((first+1).toShort())
        }
        sphereVertices=floatBuffer(verts.toFloatArray())
        sphereIndices=shortBuffer(inds.toShortArray())
        sphereIndexCount=inds.size
    }

    private fun createCubeMesh() {
        val verts=floatArrayOf(
            -1f,-1f,-1f, 1f,-1f,-1f, 1f,1f,-1f, -1f,1f,-1f,
            -1f,-1f,1f, 1f,-1f,1f, 1f,1f,1f, -1f,1f,1f
        )
        val inds=shortArrayOf(
            0,1,2,0,2,3, 4,6,5,4,7,6,
            0,4,5,0,5,1, 3,2,6,3,6,7,
            0,3,7,0,7,4, 1,5,6,1,6,2
        )
        cubeVertices=floatBuffer(verts)
        cubeIndices=shortBuffer(inds)
        cubeIndexCount=inds.size
    }

    private fun floatBuffer(values:FloatArray):FloatBuffer =
        ByteBuffer.allocateDirect(values.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply{put(values);position(0)}

    private fun shortBuffer(values:ShortArray):ShortBuffer =
        ByteBuffer.allocateDirect(values.size*2).order(ByteOrder.nativeOrder()).asShortBuffer().apply{put(values);position(0)}

    private fun compileShader(type:Int,source:String):Int {
        val shader=GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader,source)
        GLES20.glCompileShader(shader)
        val status=IntArray(1)
        GLES20.glGetShaderiv(shader,GLES20.GL_COMPILE_STATUS,status,0)
        if(status[0]==0) {
            val error=GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw IllegalStateException("Science lab shader compilation failed: $error")
        }
        return shader
    }

    private fun linkProgram(vertex:Int,fragment:Int):Int {
        val handle=GLES20.glCreateProgram()
        GLES20.glAttachShader(handle,vertex)
        GLES20.glAttachShader(handle,fragment)
        GLES20.glLinkProgram(handle)
        val status=IntArray(1)
        GLES20.glGetProgramiv(handle,GLES20.GL_LINK_STATUS,status,0)
        if(status[0]==0) {
            val error=GLES20.glGetProgramInfoLog(handle)
            GLES20.glDeleteProgram(handle)
            throw IllegalStateException("Science lab program link failed: $error")
        }
        return handle
    }
}
