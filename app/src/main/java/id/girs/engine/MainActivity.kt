package id.girs.engine

import android.app.Activity
import android.os.Bundle
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.opengl.GLSurfaceView
import kotlin.math.hypot

class MainActivity : Activity() {
    private lateinit var surface: GirsSurface
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        surface = GirsSurface(this)
        val root = FrameLayout(this)
        root.addView(surface)
        root.addView(GameControls(this, surface))
        setContentView(root)
    }
    override fun onPause() { super.onPause(); surface.onPause() }
    override fun onResume() { super.onResume(); surface.onResume() }
}

private class GirsSurface(activity: Activity) : GLSurfaceView(activity) {
    val game = GirsRenderer()
    init { setEGLContextClientVersion(3); setRenderer(game); renderMode = RENDERMODE_CONTINUOUSLY }
    fun move(x: Float, z: Float) = game.setMovement(x,z)
    fun sprint(enabled: Boolean) = game.setSprint(enabled)
    fun jump() = game.jump()
    fun mine() = game.mineBlock()
    fun place() = game.placeBlock()
    fun look(dx: Float, dy: Float) = game.rotateCamera(dx*0.006f,dy*0.006f)
}

private class GameControls(context: android.content.Context, private val game: GirsSurface) : View(context) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var joyId=-1
    private var joyX=0f
    private var joyY=0f
    private var dx=0f
    private var dy=0f
    private var lookId=-1
    private var lastX=0f
    private var lastY=0f
    private var sprinting=false
    override fun onDraw(c:Canvas) {
        val w=width.toFloat(); val h=height.toFloat()
        p.color=0x55303030
        c.drawCircle(112f,h-105f,76f,p)
        p.color=0xBBFFFFFF.toInt()
        c.drawCircle(112f+dx*48f,h-105f+dy*48f,28f,p)
        p.color=0xCC10251B.toInt()
        c.drawRoundRect(18f,14f,310f,60f,18f,18f,p)
        p.color=Color.WHITE; p.textSize=17f; p.typeface=android.graphics.Typeface.DEFAULT_BOLD
        c.drawText("AMAZON  •  SURVIVAL",34f,43f,p)
        button(c,w-190f,h-120f,"ATTACK")
        button(c,w-100f,h-120f,"INTERACT")
        button(c,w-100f,h-215f,"JUMP")
        button(c,w-200f,h-215f,if(sprinting) "RUN ON" else "RUN")
        p.color=Color.WHITE; p.textSize=12f
        c.drawText("DRAG RIGHT SIDE TO LOOK",24f,h-22f,p)
    }
    private fun button(c:Canvas,x:Float,y:Float,t:String) {
        p.color=0xCC426B4C.toInt(); c.drawCircle(x,y,42f,p)
        p.color=Color.WHITE; p.textSize=12f; p.textAlign=Paint.Align.CENTER
        c.drawText(t,x,y+4f,p); p.textAlign=Paint.Align.LEFT
    }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        val w=width.toFloat(); val h=height.toFloat()
        when(e.actionMasked) {
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN -> {
                val i=e.actionIndex; val x=e.getX(i); val y=e.getY(i); val id=e.getPointerId(i)
                if(x<w*.42f && y>h*.55f && joyId==-1) { joyId=id; joyX=x; joyY=y }
                else if(x>w*.55f && y>h*.55f) {
                    when {
                        hypot(x-(w-100f),y-(h-215f))<54f -> game.jump()
                        hypot(x-(w-190f),y-(h-120f))<54f -> game.mine()
                        hypot(x-(w-100f),y-(h-120f))<54f -> game.place()
                        hypot(x-(w-200f),y-(h-215f))<54f -> { sprinting=!sprinting; game.sprint(sprinting) }
                        else -> { lookId=id; lastX=x; lastY=y }
                    }
                } else if(x>w*.45f) { lookId=id; lastX=x; lastY=y }
                invalidate(); return true
            }
            MotionEvent.ACTION_MOVE -> {
                for(i in 0 until e.pointerCount) {
                    val id=e.getPointerId(i); val x=e.getX(i); val y=e.getY(i)
                    if(id==joyId) {
                        dx=((x-joyX)/65f).coerceIn(-1f,1f)
                        dy=((y-joyY)/65f).coerceIn(-1f,1f)
                        game.move(dx,dy)
                    } else if(id==lookId) {
                        game.look(x-lastX,y-lastY); lastX=x; lastY=y
                    }
                }
                invalidate(); return true
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP,MotionEvent.ACTION_CANCEL -> {
                val id=e.getPointerId(e.actionIndex)
                if(id==joyId) { joyId=-1; dx=0f; dy=0f; game.move(0f,0f) }
                if(id==lookId) lookId=-1
                invalidate(); return true
            }
        }
        return true
    }
}
