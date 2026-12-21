package id.girs.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class GirsRenderer : GLSurfaceView.Renderer {
    private var program=0
    private var buffer:FloatBuffer?=null
    private var vertexCount=0
    private val projection=FloatArray(16)
    private val view=FloatArray(16)
    private val vp=FloatArray(16)
    private var yaw=0f
    private var pitch=-.25f
    private var mx=0f
    private var mz=0f
    private var sprint=false
    private var px=16f
    private var pz=16f
    private var py=5f
    private var vy=0f
    private var grounded=false
    private var last=0L
    private val world=Array(32){Array(32){BooleanArray(10)}}

    fun rotateCamera(dx:Float,dy:Float){yaw+=dx;pitch=(pitch+dy).coerceIn(-1.1f,.8f)}
    fun setMovement(x:Float,z:Float){mx=x;mz=z}
    fun setSprint(enabled:Boolean){sprint=enabled}
    fun jump(){if(grounded){vy=7f;grounded=false}}

    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?){
        GLES30.glClearColor(.58f,.79f,.94f,1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST); GLES30.glEnable(GLES30.GL_CULL_FACE)
        program=program(VS,FS); generateWorld(); rebuild(); last=System.nanoTime()
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){
        GLES30.glViewport(0,0,w,h)
        Matrix.perspectiveM(projection,0,68f,w.toFloat()/h.coerceAtLeast(1),.1f,120f)
    }
    override fun onDrawFrame(gl:GL10?){
        val now=System.nanoTime(); val dt=((now-last)/1e9f).coerceIn(0f,.04f); last=now
        update(dt)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val fx=sin(yaw); val fz=-cos(yaw)
        val camHeight=4.2f + pitch*2.0f
        Matrix.setLookAtM(view,0,px-fx*7f,py+camHeight,pz-fz*7f,px+fx*2f,py+.7f+pitch,pz+fz*2f,0f,1f,0f)
        Matrix.multiplyMM(vp,0,projection,0,view,0)
        GLES30.glUseProgram(program)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program,"uVP"),1,false,vp,0)
        val a=GLES30.glGetAttribLocation(program,"aPosition")
        val b=GLES30.glGetAttribLocation(program,"aColor")
        buffer?.position(0); GLES30.glEnableVertexAttribArray(a)
        GLES30.glVertexAttribPointer(a,3,GLES30.GL_FLOAT,false,24,buffer)
        buffer?.position(3); GLES30.glEnableVertexAttribArray(b)
        GLES30.glVertexAttribPointer(b,3,GLES30.GL_FLOAT,false,24,buffer)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,vertexCount)
        GLES30.glDisableVertexAttribArray(a); GLES30.glDisableVertexAttribArray(b)
    }
    private fun generateWorld(){
        for(x in 0..31) for(z in 0..31){
            val h=(3+sin(x*.31)*1.5+cos(z*.27)*1.2+sin((x+z)*.16)).toInt().coerceIn(1,6)
            for(y in 0 until h) world[x][z][y]=true
        }
        py=height(16,16)+1f
    }
    private fun height(x:Int,z:Int):Int{
        if(x !in 0..31||z !in 0..31)return 0
        for(y in 9 downTo 0)if(world[x][z][y])return y+1
        return 0
    }
    private fun update(dt:Float){
        val fx=sin(yaw); val fz=-cos(yaw); val rx=cos(yaw); val rz=sin(yaw)
        px=(px+(fx*(-mz)+rx*mx)*(if(sprint)6.2f else 4f)*dt).coerceIn(1f,30f)
        pz=(pz+(fz*(-mz)+rz*mx)*(if(sprint)6.2f else 4f)*dt).coerceIn(1f,30f)
        vy-=18f*dt; py+=vy*dt
        val floor=height(px.roundToInt(),pz.roundToInt()).toFloat()
        if(py<=floor+1f){py=floor+1f;vy=0f;grounded=true}
    }
    fun mineBlock(){
        val x=(px+sin(yaw)*2.4f).roundToInt().coerceIn(0,31)
        val z=(pz-cos(yaw)*2.4f).roundToInt().coerceIn(0,31)
        val y=(height(x,z)-1).coerceIn(0,9)
        world[x][z][y]=false; rebuild()
    }
    fun placeBlock(){
        val x=(px+sin(yaw)*2.4f).roundToInt().coerceIn(0,31)
        val z=(pz-cos(yaw)*2.4f).roundToInt().coerceIn(0,31)
        val y=height(x,z).coerceIn(0,9)
        world[x][z][y]=true; rebuild()
    }
    private fun rebuild(){
        val out=ArrayList<Float>()
        val faces=arrayOf(
            floatArrayOf(0f,1f,0f,1f,1f,0f,1f,1f,1f,0f,1f,1f),
            floatArrayOf(0f,0f,0f,1f,0f,0f,1f,1f,0f,0f,1f,0f),
            floatArrayOf(1f,0f,1f,0f,0f,1f,0f,1f,1f,1f,1f,1f),
            floatArrayOf(0f,0f,1f,0f,0f,0f,0f,1f,0f,0f,1f,1f),
            floatArrayOf(1f,0f,0f,1f,0f,1f,1f,1f,1f,1f,1f,0f),
            floatArrayOf(0f,0f,1f,1f,0f,1f,1f,0f,0f,0f,0f,0f))
        val d=arrayOf(intArrayOf(0,1,0),intArrayOf(0,0,-1),intArrayOf(0,0,1),intArrayOf(-1,0,0),intArrayOf(1,0,0),intArrayOf(0,-1,0))
        val tri=intArrayOf(0,1,2,0,2,3)
        for(x in 0..31)for(z in 0..31)for(y in 0..9)if(world[x][z][y]){
            for(f in 0..5){
                val nx=x+d[f][0];val ny=y+d[f][1];val nz=z+d[f][2]
                if(nx in 0..31&&nz in 0..31&&ny in 0..9&&world[nx][nz][ny])continue
                val col=if(f==0)floatArrayOf(.34f,.65f,.35f) else if(y>=height(x,z)-3)floatArrayOf(.48f,.36f,.24f) else floatArrayOf(.39f,.41f,.43f)
                val shade=when(f){0->1f;1,2->.78f;3,4->.86f;else->.58f}
                for(i in tri){out.add(faces[f][i*3]+x);out.add(faces[f][i*3+1]+y);out.add(faces[f][i*3+2]+z);out.add(col[0]*shade);out.add(col[1]*shade);out.add(col[2]*shade)}
            }
        }
        val a=out.toFloatArray();vertexCount=a.size/6
        buffer=ByteBuffer.allocateDirect(a.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply{put(a);position(0)}
    }
    private fun program(vs:String,fs:String):Int{
        val v=shader(GLES30.GL_VERTEX_SHADER,vs);val f=shader(GLES30.GL_FRAGMENT_SHADER,fs)
        return GLES30.glCreateProgram().also{
            GLES30.glAttachShader(it,v);GLES30.glAttachShader(it,f);GLES30.glLinkProgram(it)
            val s=IntArray(1);GLES30.glGetProgramiv(it,GLES30.GL_LINK_STATUS,s,0)
            check(s[0]==GLES30.GL_TRUE){GLES30.glGetProgramInfoLog(it)}
        }
    }
    private fun shader(type:Int,src:String):Int{
        val s=GLES30.glCreateShader(type);GLES30.glShaderSource(s,src);GLES30.glCompileShader(s)
        val ok=IntArray(1);GLES30.glGetShaderiv(s,GLES30.GL_COMPILE_STATUS,ok,0)
        check(ok[0]==GLES30.GL_TRUE){GLES30.glGetShaderInfoLog(s)}
        return s
    }
    companion object{
        private const val VS="#version 300 es\nprecision highp float;in vec3 aPosition;in vec3 aColor;uniform mat4 uVP;out vec3 vColor;void main(){gl_Position=uVP*vec4(aPosition,1.0);vColor=aColor;}"
        private const val FS="#version 300 es\nprecision mediump float;in vec3 vColor;out vec4 fragColor;void main(){fragColor=vec4(vColor,1.0);}"
    }
}
