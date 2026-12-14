package pl.repsledge

import android.content.Context
import android.graphics.*
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import kotlin.math.*

/** Draws in 360 x 560 design coordinates. Playback and exported stills use the same timeline. */
class StoryArt(context: Context, private val s: Story) {
    private val face = context.resources.getFont(R.font.barlow_bold_italic)
    private val bold = Typeface.create("sans-serif", Typeface.BOLD)
    private val photo = BitmapFactory.decodeResource(context.resources,R.drawable.strength)
    private val ink = Color.rgb(10,12,15)
    private val paper = Color.rgb(247,248,241)
    private val green = Color.rgb(194,250,88)
    private val gold = Color.rgb(255,195,68)
    private val grey = Color.rgb(163,173,183)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private lateinit var c: Canvas
    private var t=0f
    private fun phase(from: Float, len: Float) = ((t-from)/len).coerceIn(0f,1f)
    private fun rise(from: Float, len: Float=.16f) = 1f-(1f-phase(from,len)).pow(3)
    private fun fade(color: Int, alpha: Float) = Color.argb((255*alpha.coerceIn(0f,1f)).toInt(),Color.red(color),Color.green(color),Color.blue(color))
    private fun brush(color: Int, stroke: Float=0f): Paint {
        p.color=color
        p.style=if (stroke==0f) Paint.Style.FILL else Paint.Style.STROKE
        p.strokeWidth=stroke
        return p
    }
    private fun txt(text:String,y:Float,size:Float,col:Int=paper,x:Float=180f,max:Float=320f,font:Typeface=face) {
        p.typeface=font
        p.textSize=size
        p.textAlign=Paint.Align.CENTER
        p.textSize=size*min(1f,max/p.measureText(text).coerceAtLeast(1f))
        c.drawText(text,x,y,brush(col))
    }
    private fun small(text:String,y:Float,col:Int=grey,x:Float=180f,max:Float=314f,size:Float=14f) =
        txt(text,y,size,col,x,max,bold)
    private fun rect(l:Float,top:Float,r:Float,b:Float,color:Int,radius:Float=0f) =
        c.drawRoundRect(l,top,r,b,radius,radius,brush(color))
    private fun dot(x:Float,y:Float,r:Float,color:Int,width:Float=0f) = c.drawCircle(x,y,r,brush(color,width))
    private fun line(x:Float,y:Float,a:Float,b:Float,color:Int,w:Float=1f) = c.drawLine(x,y,a,b,brush(color,w))
    private inline fun at(x:Float,y:Float,scale:Float=1f,angle:Float=0f,draw:()->Unit) {
        c.withTranslation(x,y) {
            c.scale(scale,scale)
            c.rotate(angle)
            draw()
        }
    }
    private fun heading(first:String,second:String) {
        txt(first,58f+22*(1-rise(0f)),36f,fade(paper,rise(0f)))
        txt(second,100f+22*(1-rise(.06f)),43f,fade(green,rise(.06f)))
    }
    private fun burst(from: Float, color: Int) {
        repeat(72) { i ->
            val a=i*2.39996f
            val v=phase(from+i%7*.009f,.37f)
            val r=35+rise(from+i%7*.009f,.37f)*(125+i%11*15)
            at(180+cos(a)*r,283+sin(a)*r+85*v*v,1f,i*33f+240*v) {
                rect(-2f,-6f,2f,6f,fade(if(i%4==0)paper else color,4*v*(1-v)))
            }
        }
    }
    private fun backdrop() {
        val w=620f*photo.width/photo.height
        val z=1+t*.1f
        at(180f,280f,z) {
            c.drawBitmap(photo,null,RectF(-w*.60f,-310f,w*.40f,310f),brush(paper))
        }
        p.shader=LinearGradient(0f,0f,0f,560f,intArrayOf(ink,fade(ink,.3f),ink),null,Shader.TileMode.CLAMP)
        rect(0f,0f,360f,560f,ink)
        p.shader=null
    }
    fun draw(canvas:Canvas,width:Float,height:Float,scene:Scene,progress:Float) {
        c=canvas; t=progress.coerceIn(0f,1f)
        c.withClip(0f,0f,width,height) { paintScene(width,height,scene) }
    }

    private fun paintScene(width: Float,height: Float,scene: Scene) {
        c.drawColor(ink)
        val k=min(width/360,height/560)
        c.translate((width-360*k)/2,(height-560*k)/2)
        c.scale(k,k)
        c.clipRect(0f,0f,360f,560f)
        if(scene==Scene.OPEN || scene==Scene.FINAL) backdrop()
        else {
            p.shader=RadialGradient(180f,280f,240f,Color.rgb(31,40,31),ink,Shader.TileMode.CLAMP)
            rect(0f,0f,360f,560f,ink); p.shader=null
            for (i in 0..16) for(j in 0..24) dot(12+i*21f,24+j*21f,.8f,fade(paper,.08f))
        }
        when(scene) {
            Scene.OPEN -> intro()
            Scene.CARDS -> cards()
            Scene.DAYS -> days()
            Scene.CLOCK -> clock()
            Scene.RADAR -> radar()
            Scene.LOAD -> load()
            Scene.BEST -> best()
            Scene.FINAL -> finale()
        }
        if (t<.07f && scene!=Scene.OPEN) at(180f-500*rise(0f,.07f),280f,1f,14f) {
            rect(-300f,-400f,300f,400f,green)
        }
    }
    private fun intro() {
        repeat(4) { i ->
            at(180f,276f,1f, -23f+i*8+t*18) {
                c.drawArc(-133f-i*12,-133f-i*12,133f+i*12,133f+i*12,180f,300*rise(.02f,.58f),false,brush(fade(green,.7f-i*.13f),2f))
            }
        }
        if(t<.42f) {
            val n=(t/.14f).toInt()
            txt("0${3-n}",340f,194f+34*(t% .14f)/.14f,green)
            small("ZACZYNAMY ZA",163f,paper)
        } else {
            burst(.42f,green)
            at(180f,276f,.7f+.3f*rise(.42f,.08f),-7f) {
                txt("REPSLEDGE", -16f,62f,paper,0f)
                rect(-169f,-3f,169f,82f,green)
                txt("WRAPPED",66f,82f,ink,0f)
            }
            small(s.title.uppercase(polish),466f,fade(paper,rise(.55f)))
            small("Pamiętasz pierwszy trening?",514f,fade(green,rise(.67f)))
        }
    }
    private fun cards() {
        val many=s.sessions.size>1
        heading("Tak to się","zaczęło.")
        fun ticket(w:Workout,n:Int,x:Float,y:Float,ang:Float,from:Float,bg:Int) {
            val u=rise(from,.22f)
            at(x+(1-u)*ang*36,y+(1-u)*320,if(many) .81f*u else u,ang*(2-u)) {
                rect(-99f,-111f,102f,122f,fade(ink,.7f),5f)
                rect(-102f,-116f,102f,116f,bg,4f)
                rect(-94f,-108f,94f,66f,ink)
                small("TRENING   /   $n",-80f,bg,0f,164f,12f)
                txt(w.name.uppercase(polish),-32f,42f,paper,0f,166f)
                repeat(22) { i -> rect(-80+i*7.4f,-10f,-78+i*7.4f+i%3,1f,grey) }
                txt(s.result(w),45f,35f,bg,0f,166f)
                txt(w.trainingDay().label("dd MMM yyyy"),100f,26f,ink,0f)
            }
        }
        val move=if(many)rise(.34f) else 0f
        ticket(s.sessions.first(),1,180-80*move,274-50*move,-7f,.06f,paper)
        if(many) ticket(s.sessions.last(),s.sessions.size,260f,372f,8f,.42f,green)
        small(if(many)"A dziś? Już ${s.sessions.size.sessions()}." else "Pierwszy krok za Tobą.",530f,fade(paper,rise(.64f)),size=18f)
    }
    private fun days() {
        heading("Dzień po dniu.","Ile ich było?")
        val cols=if(s.span>200) 23 else 17
        val dx=308f/(cols-1)
        val u=phase(.12f,.53f)
        val count=(s.span*u).toInt()
        for(i in 0 until s.span) {
            val x=26+i%cols*dx
            val y=273+(i/cols-(s.span-1)/cols/2f)*dx
            val on=i<count && i in s.days
            if(on && count-i<12)dot(x,y,dx*.68f,fade(green,.2f))
            dot(x,y,dx*if(on).343f else .237f,if(on)green else Color.rgb(54,60,61))
        }
        txt(s.days.count { it<count }.toString(),480f,94f,green)
        small(s.days.size.count("dzień z treningiem","dni z treningiem","dni z treningiem").substringAfter(' '),509f,paper,size=19f)
        small("O której zaczynasz najczęściej?",544f,fade(grey,rise(.74f)))
    }
    private fun clock() {
        heading("O której","zaczynasz?")
        at(180f,277f) {
            repeat(96) { i ->
                at(0f,0f,1f,i*3.75f) { line(0f,-118f,0f,if(i%4==0)-106f else -114f,if(i%4==0)paper else grey) }
            }
            repeat(24) { h ->
                val angle=h*PI.toFloat()/12
                if(h%6==0)small(h.toString().padStart(2,'0'),5-87*cos(angle),paper,87*sin(angle))
                val n=s.hourCounts[h] ?: 0
                if(n>0) at(0f,0f,1f,h*15f) {
                    line(0f,-124f,0f,-124f-29*rise(.13f+h*.011f)*n/s.peakCount,green,9f)
                }
            }
            at(0f,0f,1f,(720f+s.peak*15)*rise(.05f,.58f)) { line(0f,16f,0f,-70f,green,5f) }
            dot(0f,0f,10f,paper); dot(0f,0f,5f,ink)
        }
        txt(if(t<.58f)"– – : – –" else "${s.peak.toString().padStart(2,'0')}:00",490f,82f,green)
        val note = if (s.peaks.size > 1) "Jedna z ${s.peaks.size} godzin na pierwszym miejscu"
            else "Między ${s.peak}:00 a ${s.peak}:59 · ${s.peakCount.sessions()}"
        small(note,528f,fade(paper,rise(.6f)))
    }

    private fun radar() {
        heading("Gdzie wpadło","najwięcej serii?")
        val data=s.groups
        val n=max(3,data.size)
        fun x(i:Int)=sin(i*2*PI/n).toFloat()
        fun y(i:Int)=-cos(i*2*PI/n).toFloat()
        if (data.size < 3) {
            data.forEachIndexed { i,g ->
                val y = 282f + (i-(data.size-1)/2f)*120f
                val u = rise(.15f+i*.12f,.29f)
                txt(g.key.title.uppercase(polish),y-13f,34f,fade(paper,u))
                rect(40f,y,320f,y+14f,fade(grey,.28f),7f)
                rect(40f,y,40f+280f*u*g.value/data.first().value,y+14f,green,7f)
                small(g.value.sets(),y+42f,fade(green,u))
            }
        } else at(180f,280f) {
            fun polygon(r:(Int)->Float):Path {
                val path=Path()
                repeat(n) { i ->
                    val a=x(i)*r(i); val b=y(i)*r(i)
                    if(i==0)path.moveTo(a,b) else path.lineTo(a,b)
                }
                path.close()
                return path
            }
            repeat(5) { k -> c.drawPath(polygon { (k+1)*23f },brush(fade(grey,.36f),1f)) }
            repeat(n) { i -> line(0f,0f,x(i)*115,y(i)*115,fade(grey,.28f)) }
            fun radius(i:Int):Float {
                val value=data.getOrNull(i)?.value ?: return 0f
                return 115f*value/data.first().value*rise(.14f+(n-i)*.055f,.19f)
            }
            val shape=polygon(::radius)
            c.drawPath(shape,brush(fade(green,.26f)))
            c.drawPath(shape,brush(green,2f))
            data.forEachIndexed { i,g ->
                val r=radius(i)
                dot(r*x(i),r*y(i),4f,paper)
                val u=rise(.14f+(n-i)*.055f)
                small(g.key.title,139*y(i),fade(paper,u),130*x(i),if(i==0)142f else 84f,12f)
                small(g.value.toString(),139*y(i)+16,fade(green,u),130*x(i))
            }
        }
        val leaders=s.leaders
        val title=if (leaders.size>2) "REMIS · ${leaders.size} PARTII" else leaders.joinToString(" + ") { it.key.title.uppercase(polish) }
        txt(title,495f,41f,fade(green,rise(.62f)))
        small((if(leaders.size>1) "Po " else "") + "${data.first().value.sets()} · bez rozgrzewki",527f,fade(paper,rise(.67f)))
    }
    private fun load() {
        val loaded=s.kg>0
        heading(if(loaded)"A gdyby zsumować" else "Ile czasu", if(loaded)"każdy kilogram?" else "to zajęło?")
        at(180f,282f) {
            repeat(5) { i ->
                val u=rise(.08f+i*.052f,.22f)
                at(0f,0f,u,360*u+i*38f+t*50) {
                    dot(0f,0f,140f-i*16,fade(green,.28f+i*.13f),3f)
                    repeat(3) { j -> c.drawArc(-133f+i*16,-133f+i*16,133f-i*16,133f-i*16,j*120f,61f,false,brush(green,7f)) }
                }
            }
        }
        rect(0f,224f,360f,342f,ink)
        val u=rise(.12f,.58f)
        val total = when {
            !loaded -> (s.seconds*u.toDouble()).roundToLong().storyClock()
            u >= 1f || s.kg < 1.0 -> (s.kg*u).kilos()
            else -> (s.kg*u).roundToLong().spaced()
        }
        txt(total,310f,88f,if(t>.61f)green else paper)
        if(loaded)small("KG",333f,paper)
        burst(.64f,green)
        small(if(loaded)"Ciężar × powtórzenia" else "Łączny czas treningów",478f,grey)
        txt("${s.sets.sets()}".uppercase(polish),525f,39f,fade(paper,rise(.67f)))
    }
    private fun best() {
        val record=s.records.firstOrNull()
        heading(if(record!=null)"W ilu ćwiczeniach" else "Co wracało",if(record!=null)"padł rekord?" else "najczęściej?")
        val u=rise(.34f,.23f)
        at(180f,276f,.9f+.1f*u) {
            repeat(36) { i ->
                at(0f,0f,1f,i*10f+60*t) {
                    line(0f,-107f,0f,-115f-u*(if(i%2==0)35f else 13f),gold,2f)
                }
            }
            dot(0f,0f,99f,gold)
            dot(0f,0f,90f,ink,2f)
            txt(if(t<.39f)"?" else if(record==null)"#1" else s.records.size.toString(),40f,121f,ink,0f,149f)
        }
        burst(.39f,gold)
        small(if(record==null)"TWÓJ NUMER JEDEN" else "JEDEN Z TWOICH WYNIKÓW",453f,fade(gold,u))
        txt((record?.exercise?.name ?: s.most.orEmpty()).uppercase(polish),496f,32f,fade(paper,u))
        record?.let { small("${it.best.name} · ${it.best.text()}",530f,fade(gold,u),size=18f) }
    }
    private fun finale() {
        heading("To wszystko","Twoja robota.")
        val stats=listOf("TRENINGI" to s.sessions.size.toString(),"CZAS" to s.seconds.duration(),
            "SERIE" to s.sets.toString(),if(s.kg>0)"KILOGRAMY" to s.kg.kilos() else "AKTYWNE DNI" to s.days.size.toString())
        stats.forEachIndexed { i,(title,value) ->
            val u=rise(.08f+i*.09f,.23f)
            val left=i%2==0
            val color=if(i==0||i==3)green else paper
            at((if(left)99f else 260f)+(1-u)*(if(left)-280 else 280),201f+i/2*152f+15*(i%2),1f,(if(left)-7f else 6f)*(3-2*u)) {
                rect(-78f,-71f,78f,71f,color,3f)
                rect(-72f,-65f,72f,35f,ink)
                small(title,-39f,color,0f,130f,12f)
                txt(value,14f,46f,paper,0f,132f)
                txt("RS   /   0${i+1}",60f,19f,ink,0f)
            }
        }
        small(s.change?.let { "Treningi względem poprzedniego okresu  $it" } ?: s.title,483f,fade(paper,rise(.52f)))
        txt("REPSLEDGE WRAPPED",533f,34f,fade(green,rise(.58f)))
    }

    fun poster(scene: Scene, progress: Float=.94f, width: Int=1080):Bitmap {
        val bitmap=createBitmap(width,width*16/9)
        val canvas=Canvas(bitmap)
        canvas.drawColor(ink)
        canvas.scale(width/360f,width/360f)
        canvas.withTranslation(0f,40f) { this@StoryArt.draw(canvas,360f,560f,scene,progress) }
        small(s.label.uppercase(polish),27f,paper,size=12f)
        txt("REPSLEDGE  /  WRAPPED",624f,17f,green)
        return bitmap
    }
}
