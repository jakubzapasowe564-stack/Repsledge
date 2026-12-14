package pl.repsledge

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class StoryTest {
    @Test fun allBundledMovementPhotosDecode() {
        val context = RuntimeEnvironment.getApplication()
        val expected = photoPacks.keys.flatMap { listOf("$it-0.jpg","$it-1.jpg") }.toSet()
        val found = mutableSetOf<String>()
        val hashes = mutableSetOf<List<Byte>>()
        for (pack in photoPacks.values.distinct()) {
            java.util.zip.ZipInputStream(context.assets.open("moves/$pack.zip")).use { stream ->
                while (true) {
                    val entry = stream.nextEntry ?: break
                    assertEquals(pack,photoPacks[entry.name.substringBeforeLast('-')])
                    assertTrue(found.add(entry.name))
                    val bytes = stream.readBytes()
                    assertTrue(entry.name,hashes.add(java.security.MessageDigest.getInstance("SHA-256").digest(bytes).toList()))
                    val img = checkNotNull(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size)) { entry.name }
                    assertEquals(480,img.width)
                    assertEquals(320,img.height)
                    img.recycle()
                }
            }
        }
        assertEquals(expected,found)
    }

    @Test fun renderingAcrossPeriodsAndSparseHistory() {
        val annual = sampleStory(PeriodLength.YEAR)
        assertEquals(156,annual.sessions.size)
        assertEquals(156,annual.days.size)
        val single = annual.sessions.first()
        val warm = single.copy(blocks=listOf(Block("bench",listOf(Entry("3","4",type=SetType.WARM,done=true)))))
        val cardio = single.copy(blocks=listOf(Block("run",listOf(Entry("5","1350",done=true)))))
        fun sparse(workout: Workout) = Story(Logbook(history=listOf(workout)),annual.start,PeriodLength.HALF,annual.until)
        assertFalse(Scene.RADAR in sparse(cardio).scenes)
        assertEquals("Czas treningów",sparse(cardio).caption(Scene.LOAD))
        for (story in listOf(annual,sparse(warm),sparse(cardio))) {
            val art = StoryArt(RuntimeEnvironment.getApplication(),story)
            for (scene in story.scenes) {
                for (time in listOf(0f,.35f,.7f,1f)) {
                    val frame = art.poster(scene,time,360)
                    assertEquals(640,frame.height)
                    frame.recycle()
                }
            }
        }
    }

    @Test fun oneBodyweightWorkoutInLeapYear() {
        val first=java.time.LocalDate.of(2024,1,1)
        val start=first.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val w=Workout("Dom",started=start,seconds=300,blocks=listOf(Block("pushup",listOf(Entry(reps="10",done=true)))))
        val s=Story(Logbook(history=listOf(w)),first,PeriodLength.YEAR,first.plusYears(1))
        assertEquals(366,s.span)
        assertEquals(1,s.days.size)
        assertEquals("5 min",s.description(Scene.LOAD))
        assertEquals(0,s.records.size)
        val art=StoryArt(RuntimeEnvironment.getApplication(),s)
        s.scenes.forEach { art.poster(it,width=360).recycle() }
    }

    @Test fun demoFrames() {
        val sample=sampleStory()
        assertEquals(78,sample.days.size)
        assertEquals(18,sample.peak)
        assertEquals(8,sample.scenes.size)
        assertEquals(2,PeriodLength.entries.size)
        val art=StoryArt(RuntimeEnvironment.getApplication(),sample)
        val dir=File("build/story").apply { mkdirs() }
        val export=System.getenv("WRAPPED_VIDEO")=="1"
        var frame=0
        sample.scenes.forEachIndexed { index,scene ->
            val still=art.poster(scene,width=540)
            File(dir,"$index.png").outputStream().use { still.compress(Bitmap.CompressFormat.PNG,100,it) }
            still.recycle()
            if(export) {
                val count=scene.millis*30/1000
                val paint=Paint()
                repeat(count) { i ->
                    val t=i.toFloat()/count
                    val bitmap=art.poster(scene,t,720)
                    val canvas=Canvas(bitmap)
                    repeat(sample.scenes.size) { j ->
                        paint.color=0xff42454a.toInt()
                        canvas.drawRect(12f+j*87,5f,94f+j*87,9f,paint)
                        paint.color=0xffc2fa58.toInt()
                        val f=if(j<index)1f else if(j==index)t else 0f
                        canvas.drawRect(12f+j*87,5f,12f+j*87+82*f,9f,paint)
                    }
                    File(dir,"frame${frame++}.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG,93,it) }
                    bitmap.recycle()
                }
            }
        }
    }
}
