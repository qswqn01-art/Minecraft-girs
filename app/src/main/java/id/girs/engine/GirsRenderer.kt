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

/**
 * Amazon survival visual prototype.
 * Procedural low-poly natural terrain, river, trees, rocks and a visible third-person player.
 * Designed for OpenGL ES 3 / mobile GPUs; no voxel columns are used for the landscape.
 */
class GirsRenderer : GLSurfaceView.Renderer {
    private var program=0
    private var worldBuffer:FloatBuffer?=null
    private var playerBuffer:FloatBuffer?=null
    private var worldVertices=0
    private val projection=FloatArray(16)
    private val view=FloatArray(16)
    private val vp=FloatArray(16)
    private var yaw=0f
    private var pitch=-.18f
    private var mx=0f
    private var mz=0f
    private var sprint=false
    private var px=16f
    private var pz=23f
    private var py=0f
    private var vy=0f
    private var grounded=false
    private var last=0L
    private var anim=0f

    fun rotateCamera(dx:Float,dy:Float){yaw+=dx;pitch=(pitch+dy).coerceIn(-.65f,.48f)}
    fun setMovement(x:Float,z:Float){mx=x;mz=z}
    fun setSprint(enabled:Boolean){sprint=enabled}
    fun jump(){if(grounded){vy=6.2f;grounded=false}}
    fun mineBlock() { /* reserved for the future interaction system */ }
    fun placeBlock() { /* reserved for the future interaction system */ }

    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?) {
        GLES30.glClearColor(.48f,.69f,.72f,1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        // Keep procedural leaf and terrain triangles visible from both sides.
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        program=program(VS,FS)
        buildWorld()
        last=System.nanoTime()
    }

    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int) {
        GLES30.glViewport(0,0,w,h)
        Matrix.perspectiveM(projection,0,64f,w.toFloat()/h.coerceAtLeast(1),.1f,160f)
    }

    override fun onDrawFrame(gl:GL10?) {
        val now=System.nanoTime()
        val dt=((now-last)/1e9f).coerceIn(0f,.04f)
        last=now
        update(dt)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val fx=sin(yaw); val fz=-cos(yaw)
        val camDistance=7.2f
        val playerY=ground(px,pz)+py
        Matrix.setLookAtM(view,0,px-fx*camDistance,playerY+4.1f+pitch*2f,pz-fz*camDistance,
            px+fx*1.2f,playerY+1.15f+pitch,pz+fz*1.2f,0f,1f,0f)
        Matrix.multiplyMM(vp,0,projection,0,view,0)
        GLES30.glUseProgram(program)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(program,"uVP"),1,false,vp,0)
        draw(worldBuffer,worldVertices)
        val avatar=makePlayer()
        playerBuffer=toBuffer(avatar)
        draw(playerBuffer,avatar.size/6)
    }

    private fun draw(buf:FloatBuffer?,count:Int) {
        if(buf==null||count<=0)return
        val a=GLES30.glGetAttribLocation(program,"aPosition")
        val b=GLES30.glGetAttribLocation(program,"aColor")
        buf.position(0);GLES30.glEnableVertexAttribArray(a)
        GLES30.glVertexAttribPointer(a,3,GLES30.GL_FLOAT,false,24,buf)
        buf.position(3);GLES30.glEnableVertexAttribArray(b)
        GLES30.glVertexAttribPointer(b,3,GLES30.GL_FLOAT,false,24,buf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,count)
        GLES30.glDisableVertexAttribArray(a);GLES30.glDisableVertexAttribArray(b)
    }

    private fun ground(x:Float,z:Float):Float =
        1.05f + .42f*sin(x*.31f)*cos(z*.23f) + .25f*sin((x+z)*.42f) +
        .13f*cos(z*.73f+x*.17f)

    private fun update(dt:Float) {
        val fx=sin(yaw);val fz=-cos(yaw);val rx=cos(yaw);val rz=sin(yaw)
        val speed=if(sprint)5.8f else 3.4f
        val nx=(px+(fx*(-mz)+rx*mx)*speed*dt).coerceIn(2f,30f)
        val nz=(pz+(fz*(-mz)+rz*mx)*speed*dt).coerceIn(2f,30f)
        px=nx;pz=nz
        vy-=17f*dt;py+=vy*dt
        if(py<=0f){py=0f;vy=0f;grounded=true}
        anim+=dt*(if(sprint)13f else 8f)*(abs(mx)+abs(mz)).coerceAtMost(1f)
    }

    private class Mesh {
        val v=ArrayList<Float>()
        fun tri(a:FloatArray,b:FloatArray,c:FloatArray,col:FloatArray) {
            for(p in arrayOf(a,b,c)){v.add(p[0]);v.add(p[1]);v.add(p[2]);v.add(col[0]);v.add(col[1]);v.add(col[2])}
        }
        fun quad(a:FloatArray,b:FloatArray,c:FloatArray,d:FloatArray,col:FloatArray) {
            tri(a,b,c,col);tri(a,c,d,col)
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,col:FloatArray) {
            val x0=x-w/2;val x1=x+w/2;val y0=y;val y1=y+h;val z0=z-d/2;val z1=z+d/2
            quad(floatArrayOf(x0,y1,z0),floatArrayOf(x1,y1,z0),floatArrayOf(x1,y1,z1),floatArrayOf(x0,y1,z1),col)
            quad(floatArrayOf(x0,y0,z1),floatArrayOf(x1,y0,z1),floatArrayOf(x1,y0,z0),floatArrayOf(x0,y0,z0),col)
            quad(floatArrayOf(x0,y0,z0),floatArrayOf(x1,y0,z0),floatArrayOf(x1,y1,z0),floatArrayOf(x0,y1,z0),col)
            quad(floatArrayOf(x1,y0,z1),floatArrayOf(x0,y0,z1),floatArrayOf(x0,y1,z1),floatArrayOf(x1,y1,z1),col)
            quad(floatArrayOf(x0,y0,z1),floatArrayOf(x0,y0,z0),floatArrayOf(x0,y1,z0),floatArrayOf(x0,y1,z1),col)
            quad(floatArrayOf(x1,y0,z0),floatArrayOf(x1,y0,z1),floatArrayOf(x1,y1,z1),floatArrayOf(x1,y1,z0),col)
        }
        fun octa(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,col:FloatArray) {
            val top=floatArrayOf(x,y+sy,z);val bot=floatArrayOf(x,y-sy,z)
            val a=floatArrayOf(x-sx,y,z);val b=floatArrayOf(x,y,z-sz)
            val c=floatArrayOf(x+sx,y,z);val d=floatArrayOf(x,y,z+sz)
            tri(top,a,b,col);tri(top,b,c,col);tri(top,c,d,col);tri(top,d,a,col)
            tri(bot,b,a,col);tri(bot,c,b,col);tri(bot,d,c,col);tri(bot,a,d,col)
        }
        fun coneTree(x:Float,z:Float,base:Float,scale:Float,seed:Float) {
            val trunk= floatArrayOf(.28f,.16f,.09f)
            box(x,base,z,.27f*scale,2.1f*scale,.27f*scale,trunk)
            val greens=arrayOf(floatArrayOf(.10f,.31f,.17f),floatArrayOf(.13f,.39f,.20f),floatArrayOf(.19f,.45f,.23f))
            octa(x,base+2.25f*scale,z,1.25f*scale,1.45f*scale,1.15f*scale,greens[(seed.toInt().absoluteValue)%3])
            octa(x-.48f*scale,base+2.05f*scale,z+.22f*scale,.78f*scale,.95f*scale,.75f*scale,greens[1])
            octa(x+.46f*scale,base+2.12f*scale,z-.18f*scale,.82f*scale,1.02f*scale,.8f*scale,greens[2])
        }
        fun data()=v.toFloatArray()
    }

    private fun buildWorld() {
        val m=Mesh()
        // Continuous triangulated forest floor with natural color variation.
        for(x in 0 until 32)for(z in 0 until 32) {
            val x0=x.toFloat();val z0=z.toFloat();val x1=x0+1f;val z1=z0+1f
            val h00=ground(x0,z0);val h10=ground(x1,z0);val h11=ground(x1,z1);val h01=ground(x0,z1)
            val n=((sin(x*12.7+z*4.1)+1.0)*.5).toFloat()
            val grass=floatArrayOf(.16f+n*.035f,.29f+n*.055f,.13f+n*.025f)
            m.quad(floatArrayOf(x0,h00,z0),floatArrayOf(x1,h10,z0),floatArrayOf(x1,h11,z1),floatArrayOf(x0,h01,z1),grass)
        }
        // Meandering river ribbon.
        for(i in 0 until 70) {
            val z=i*.47f+0.5f
            val center=16f+2.2f*sin(z*.17f)
            val x0=center-1.25f;val x1=center+1.25f
            val y=ground(center,z)-.16f
            val water=floatArrayOf(.10f,.39f,.48f)
            m.quad(floatArrayOf(x0,y,z),floatArrayOf(x1,y,z),floatArrayOf(x1,y,z+.5f),floatArrayOf(x0,y,z+.5f),water)
            if(i%4==0) {
                val glint=floatArrayOf(.31f,.62f,.65f)
                m.tri(floatArrayOf(center-.6f,y+.012f,z+.18f),floatArrayOf(center+.35f,y+.012f,z+.22f),floatArrayOf(center+.8f,y+.012f,z+.26f),glint)
            }
        }
        // Dense but deliberately spaced trees, avoiding the central river and player spawn.
        for(x in 2..29 step 3)for(z in 2..29 step 3) {
            val jitterX=((x*17+z*7)%9)*.11f-.4f
            val jitterZ=((x*5+z*13)%9)*.11f-.4f
            val tx=x+jitterX;val tz=z+jitterZ
            val river=abs(tx-(16f+2.2f*sin(tz*.17f)))
            if(river<2.8f || (abs(tx-16f)<3f&&tz>19f))continue
            val sc=.78f+((x*3+z*5)%5)*.12f
            m.coneTree(tx,tz,ground(tx,tz),sc,(x+z).toFloat())
            // Low ferns and broad-leaf plants around tree roots.
            if((x+z)%2==0) {
                val leaf=floatArrayOf(.18f,.43f,.20f)
                val by=ground(tx+.9f,tz+.3f)
                m.octa(tx+.9f,by+.32f,tz+.3f,.55f,.38f,.5f,leaf)
            }
        }
        // Riverbank stones: varied, faceted natural shapes.
        for(i in 0 until 44) {
            val z=1.5f+(i%22)*1.32f
            val center=16f+2.2f*sin(z*.17f)
            val side=if(i%2==0)-1f else 1f
            val x=center+side*(1.65f+(i%3)*.32f)
            val y=ground(x,z)
            val shade=.20f+(i%4)*.025f
            m.octa(x,y+.22f,z,.35f+(i%3)*.12f,.28f+(i%2)*.12f,.4f,
                floatArrayOf(shade+.20f,shade+.22f,shade+.21f))
        }
        worldVertices=m.v.size/6
        worldBuffer=toBuffer(m.data())
    }

    private fun makePlayer():FloatArray {
        val m=Mesh()
        val bob=if(abs(mx)+abs(mz)>.1f) abs(sin(anim))*.06f else 0f
        val base=ground(px,pz)+py+bob
        val swing=if(abs(mx)+abs(mz)>.1f) sin(anim)*.27f else 0f
        // Simple visible explorer model; later replaced by a skinned character asset.
        m.box(px,base+.72f,pz,.48f,.72f,.30f,floatArrayOf(.19f,.27f,.20f)) // torso
        m.octa(px,base+1.32f,pz,.22f,.25f,.22f,floatArrayOf(.58f,.39f,.25f)) // head
        m.box(px-.32f,base+.42f+swing,pz,.17f,.58f,.18f,floatArrayOf(.42f,.28f,.19f))
        m.box(px+.32f,base+.42f-swing,pz,.17f,.58f,.18f,floatArrayOf(.42f,.28f,.19f))
        m.box(px-.14f,base+.05f-swing,pz,.19f,.48f,.22f,floatArrayOf(.12f,.16f,.15f))
        m.box(px+.14f,base+.05f+swing,pz,.19f,.48f,.22f,floatArrayOf(.12f,.16f,.15f))
        return m.data()
    }

    private fun toBuffer(a:FloatArray):FloatBuffer =
        ByteBuffer.allocateDirect(a.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply{put(a);position(0)}

    private fun program(vs:String,fs:String):Int {
        val v=shader(GLES30.GL_VERTEX_SHADER,vs);val f=shader(GLES30.GL_FRAGMENT_SHADER,fs)
        return GLES30.glCreateProgram().also {
            GLES30.glAttachShader(it,v);GLES30.glAttachShader(it,f);GLES30.glLinkProgram(it)
            val s=IntArray(1);GLES30.glGetProgramiv(it,GLES30.GL_LINK_STATUS,s,0)
            check(s[0]==GLES30.GL_TRUE){GLES30.glGetProgramInfoLog(it)}
        }
    }
    private fun shader(type:Int,src:String):Int {
        val s=GLES30.glCreateShader(type);GLES30.glShaderSource(s,src);GLES30.glCompileShader(s)
        val ok=IntArray(1);GLES30.glGetShaderiv(s,GLES30.GL_COMPILE_STATUS,ok,0)
        check(ok[0]==GLES30.GL_TRUE){GLES30.glGetShaderInfoLog(s)}
        return s
    }
    companion object {
        private const val VS="#version 300 es\nprecision highp float;in vec3 aPosition;in vec3 aColor;uniform mat4 uVP;out vec3 vColor;void main(){gl_Position=uVP*vec4(aPosition,1.0);vColor=aColor;}"
        private const val FS="#version 300 es\nprecision mediump float;in vec3 vColor;out vec4 fragColor;void main(){float light=.82+max(dot(normalize(vec3(.35,.8,.25)),vec3(0.0,1.0,0.0)),0.0)*.18;fragColor=vec4(vColor*light,1.0);}"
    }
}
