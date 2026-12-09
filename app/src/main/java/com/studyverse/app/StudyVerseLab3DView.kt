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
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable, touch-rotatable OpenGL ES laboratory workbench.
 * It gives the practical cards a shared animated 3D apparatus scene; the
 * experiment-specific controls and observations remain in the Compose layer.
 */
class StudyVerseLab3DView(context: Context, private val scene: String = "chemistry") : GLSurfaceView(context) {
    private val renderer = LabRenderer(scene)
    private var lastX = 0f
    private var lastY = 0f
    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lastX=event.x; lastY=event.y; return true }
            MotionEvent.ACTION_MOVE -> {
                val dx=event.x-lastX; val dy=event.y-lastY
                lastX=event.x; lastY=event.y
                renderer.rotate(dx*.55f,dy*.35f)
                return true
            }
        }
        return true
    }
}

private class LabRenderer(private val scene:String) : GLSurfaceView.Renderer {
    @Volatile private var yaw=-18f
    @Volatile private var pitch=10f
    private var program=0
    private var pos=0
    private var mvpLoc=0
    private var modelLoc=0
    private var colorLoc=0
    private var lightLoc=0
    private lateinit var vertices:FloatBuffer
    private lateinit var indices:ShortBuffer
    private var indexCount=0
    private val projection=FloatArray(16)
    private val view=FloatArray(16)
    private val model=FloatArray(16)
    private val viewModel=FloatArray(16)
    private val mvp=FloatArray(16)
    fun rotate(dx:Float,dy:Float) { yaw=(yaw+dx)%360f; pitch=(pitch+dy).coerceIn(-55f,55f) }

    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?) {
        GLES20.glClearColor(.025f,.035f,.075f,1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val vs="""
            attribute vec3 aPosition;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            varying vec3 vNormal;
            void main(){
              gl_Position=uMvp*vec4(aPosition,1.0);
              vNormal=normalize(mat3(uModel)*aPosition);
            }
        """.trimIndent()
        val fs="""
            precision mediump float;
            uniform vec4 uColor;
            uniform float uLight;
            varying vec3 vNormal;
            void main(){
              vec3 n=normalize(vNormal);
              float d=max(dot(n,normalize(vec3(-.45,.8,.5))),0.0);
              float shade=.25+.75*d+uLight;
              gl_FragColor=vec4(uColor.rgb*shade,uColor.a);
            }
        """.trimIndent()
        program=link(compile(GLES20.GL_VERTEX_SHADER,vs),compile(GLES20.GL_FRAGMENT_SHADER,fs))
        pos=GLES20.glGetAttribLocation(program,"aPosition")
        mvpLoc=GLES20.glGetUniformLocation(program,"uMvp")
        modelLoc=GLES20.glGetUniformLocation(program,"uModel")
        colorLoc=GLES20.glGetUniformLocation(program,"uColor")
        lightLoc=GLES20.glGetUniformLocation(program,"uLight")
        makeSphere()
    }
    override fun onSurfaceChanged(gl:GL10?,width:Int,height:Int) {
        GLES20.glViewport(0,0,width,height)
        Matrix.perspectiveM(projection,0,43f,width.toFloat()/height.coerceAtLeast(1),.1f,40f)
    }
    override fun onDrawFrame(gl:GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val t=SystemClock.uptimeMillis()/1000f
        Matrix.setLookAtM(view,0,0f,3.2f,8.8f,0f,.5f,0f,0f,1f,0f)
        drawShape(0f,-.85f,0f,3.8f,.18f,2.1f,floatArrayOf(.11f,.18f,.31f,1f),0f)
        // Rear support and clamp: metallic 3D rods.
        drawShape(-1.28f,.25f,-.2f,.10f,1.7f,.10f,floatArrayOf(.60f,.70f,.82f,1f),.12f)
        drawShape(-.78f,1.05f,-.2f,1.1f,.09f,.09f,floatArrayOf(.60f,.70f,.82f,1f),.12f)
        // Stand foot and a central glass vessel.
        drawShape(-1.28f,-.61f,-.2f,.72f,.10f,.38f,floatArrayOf(.35f,.48f,.67f,1f),.08f)
        val vessel = when(scene) {
            "circuit","magnetism" -> floatArrayOf(.22f,.78f,.95f,.92f)
            "biology","molecule" -> floatArrayOf(.25f,.93f,.72f,.92f)
            "optics","wave" -> floatArrayOf(.95f,.74f,.26f,.92f)
            else -> floatArrayOf(.68f,.48f,.98f,.92f)
        }
        drawShape(.15f,-.05f,0f,.68f,.95f,.62f,floatArrayOf(.16f,.28f,.45f,.30f),.18f)
        drawShape(.15f,-.50f,0f,.58f,.22f,.52f,vessel,.22f)
        // Vessel neck and rim.
        drawShape(.15f,.98f,0f,.28f,.32f,.28f,floatArrayOf(.42f,.72f,.90f,.48f),.18f)
        drawShape(.15f,1.28f,0f,.42f,.07f,.42f,floatArrayOf(.64f,.82f,.98f,.72f),.2f)
        // Reagent / sample spheres inside the vessel.
        val count=if(scene=="biology"||scene=="molecule") 9 else 7
        for(i in 0 until count) {
            val a=t*(.45f+i*.025f)+i*6.28f/count
            val x=.15f+cos(a)*(.18f+(i%3)*.07f)
            val y=-.44f+((t*.38f+i*.17f)%1f)*.95f
            val z=sin(a)*(.17f+(i%3)*.07f)
            val c=if(i%2==0) floatArrayOf(.38f,.96f,.78f,1f) else floatArrayOf(.47f,.64f,1f,1f)
            drawShape(x,y,z,.055f,.055f,.055f,c,.30f)
        }
        // Side instruments: reagent bottle and a glowing indicator dial.
        drawShape(1.42f,-.30f,-.12f,.34f,.67f,.32f,floatArrayOf(.16f,.40f,.60f,.82f),.12f)
        drawShape(1.42f,.42f,-.12f,.22f,.10f,.22f,floatArrayOf(.40f,.82f,1f,.95f),.25f)
        drawShape(-1.28f,.02f,.04f,.30f,.30f,.30f,floatArrayOf(.96f,.60f,.24f,1f),.23f)
        drawShape(-1.28f,.02f,.04f,.14f,.14f,.14f,floatArrayOf(1f,.88f,.43f,1f),.35f)
        // Slowly orbiting molecule / electron beads make the workbench feel alive.
        for(i in 0..3) {
            val a=t*(.5f+i*.13f)+i*1.57f
            val x=cos(a)*1.75f
            val z=sin(a)*.95f
            drawShape(x,.60f+sin(a*1.7f)*.18f,z,.09f,.09f,.09f,floatArrayOf(.30f,.78f,1f,1f),.3f)
        }
    }
    private fun drawShape(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,color:FloatArray,glow:Float) {
        Matrix.setIdentityM(model,0)
        Matrix.rotateM(model,0,yaw,0f,1f,0f)
        Matrix.rotateM(model,0,pitch,1f,0f,0f)
        Matrix.translateM(model,0,x,y,z)
        Matrix.scaleM(model,0,sx,sy,sz)
        Matrix.multiplyMM(viewModel,0,view,0,model,0)
        Matrix.multiplyMM(mvp,0,projection,0,viewModel,0)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(mvpLoc,1,false,mvp,0)
        GLES20.glUniformMatrix4fv(modelLoc,1,false,model,0)
        GLES20.glUniform4fv(colorLoc,1,color,0)
        GLES20.glUniform1f(lightLoc,glow)
        GLES20.glEnableVertexAttribArray(pos)
        vertices.position(0)
        GLES20.glVertexAttribPointer(pos,3,GLES20.GL_FLOAT,false,12,vertices)
        indices.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES,indexCount,GLES20.GL_UNSIGNED_SHORT,indices)
        GLES20.glDisableVertexAttribArray(pos)
    }
    private fun makeSphere() {
        val stacks=18; val slices=24
        val v=ArrayList<Float>(); val ix=ArrayList<Short>()
        for(a in 0..stacks) {
            val phi=Math.PI.toFloat()*a/stacks
            val ring=kotlin.math.sin(phi); val yy=kotlin.math.cos(phi)
            for(b in 0..slices) {
                val theta=(2.0*Math.PI*b/slices).toFloat()
                v.add(ring*cos(theta)); v.add(yy); v.add(ring*sin(theta))
            }
        }
        for(a in 0 until stacks) for(b in 0 until slices) {
            val first=a*(slices+1)+b; val second=first+slices+1
            ix.add(first.toShort()); ix.add(second.toShort()); ix.add((first+1).toShort())
            ix.add(second.toShort()); ix.add((second+1).toShort()); ix.add((first+1).toShort())
        }
        vertices=ByteBuffer.allocateDirect(v.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply{put(v.toFloatArray());position(0)}
        indices=ByteBuffer.allocateDirect(ix.size*2).order(ByteOrder.nativeOrder()).asShortBuffer().apply{put(ix.toShortArray());position(0)}
        indexCount=ix.size
    }
    private fun compile(type:Int,source:String):Int {
        val s=GLES20.glCreateShader(type); GLES20.glShaderSource(s,source); GLES20.glCompileShader(s)
        val ok=IntArray(1); GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0)
        if(ok[0]==0) { val error=GLES20.glGetShaderInfoLog(s); GLES20.glDeleteShader(s); error("Lab shader: $error") }
        return s
    }
    private fun link(v:Int,f:Int):Int {
        val p=GLES20.glCreateProgram(); GLES20.glAttachShader(p,v); GLES20.glAttachShader(p,f); GLES20.glLinkProgram(p)
        val ok=IntArray(1); GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,ok,0)
        if(ok[0]==0) { val msg=GLES20.glGetProgramInfoLog(p); GLES20.glDeleteProgram(p); error("Lab program: $msg") }
        return p
    }
}
