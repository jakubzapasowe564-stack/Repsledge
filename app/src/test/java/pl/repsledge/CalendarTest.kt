package pl.repsledge

import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CalendarTest {
    private val half = PeriodLength.HALF
    private val year = PeriodLength.YEAR
    private val january = LocalDate.of(2026,1,1)
    private val july = january.plusMonths(6)
    private val next = january.plusYears(1)
    private val zone = ZoneId.of("Europe/Warsaw")
    private val work = Entry("20","10", done=true)
    private fun workout(day: LocalDate, hour: Int = 12, minute: Int = 0, sets: List<Entry> = listOf(work)) =
        Workout("Test", started=day.atTime(hour,minute).atZone(zone).toInstant().toEpochMilli(),
            startZone=zone.id, seconds=1800, blocks=listOf(Block("bench",sets)))

    @Test fun cutoffsAndPreviews() {
        val june = july.minusDays(1)
        val december = next.minusDays(1)
        val first = workout(january,0)
        val late = workout(june,23,59)
        val book = Logbook(history=listOf(workout(next,0),workout(july,0),late,first,
            workout(december,23,59),workout(january.minusDays(1),23,59))).validate()
        for ((period,start) in listOf(half to january,half to july,year to january)) {
            val end = start.plusMonths(period.months)
            val last = Story(book,start,period,end.minusDays(1))
            val final = Story(book,start,period,end)
            assertFalse(last.complete)
            assertTrue(last.label.contains("PODGLĄD"))
            assertNull(last.change)
            assertTrue(final.complete)
            assertFalse(final.label.contains("PODGLĄD"))
            assertEquals(last.sessions,final.sessions)
            assertEquals(if (period==year) 4 else 2,final.sessions.size)
            assertEquals(0,final.days.minOrNull())
            assertEquals(final.span-1,final.days.maxOrNull())
        }
        assertEquals("+1",Story(book,january,half,july).change)
        assertEquals(listOf(first,late),Story(book,january,half,next).sessions)
        assertEquals(listOf(january,january.minusMonths(6)),half.periods(book.history,june))
        assertEquals(listOf(july,january,january.minusMonths(6)),half.periods(book.history,july))
        assertEquals(listOf(next,january,january.minusYears(1)),year.periods(book.history,next))
    }

    @Test fun oldBackupsAndTravel() {
        val w = workout(july,0,1)
        assertEquals(july,w.trainingDay())
        assertEquals(july.minusDays(1),w.copy(startZone="UTC").trainingDay())
        val backup=storageJson.encodeToString(Logbook(history=listOf(w)))
        assertEquals(july,decodeBackup(backup).history.single().trainingDay())
        val legacy=backup.replace(",\"startZone\":\"Europe/Warsaw\"","").replace(",\"startZone\":null","")
        assertNull(decodeBackup(legacy).history.single().startZone)
    }

    @Test fun onlyHistoryAndDistinctDaysCount() {
        assertEquals("866 012,5",866012.50.kilos())
        assertEquals("0,25",0.25.kilos())
        val w=workout(january,15)
        val second=workout(january,20)
        val book=Logbook(history=listOf(second,w), active=workout(january.plusDays(2)))
        val story=Story(book,january,year,next)
        assertEquals(2,story.sessions.size)
        assertEquals(1,story.days.size)
        assertEquals(3600L,story.seconds)
        assertEquals(listOf(15,20),story.peaks)
        assertEquals(400.0,story.kg,0.001)
        assertTrue(Story(Logbook(),january,half,july).scenes.isEmpty())
        assertEquals(1,Story(book.copy(history=listOf(w)),january,half,july).sessions.size)
    }

    @Test fun warmupsAndRepeatedExercisesDoNotCreateFakeRecords() {
        val warm=work.copy(type=SetType.WARM,weight="99")
        val early=workout(january,sets=listOf(warm))
        val first=workout(january.plusDays(2))
        val double=first.copy(blocks=first.blocks + Block("bench",listOf(work.copy(weight="50"))))
        val book=Logbook(history=listOf(early,double,workout(january.plusDays(3))))
        val story=Story(book,january,year,next)
        assertEquals(3,story.sets)
        assertEquals(2,story.popular.single().value)
        assertEquals(900.0,story.kg,0.01)
        assertTrue(story.records.isEmpty())
        val incl=Story(book.copy(settings=Settings(warmups=true)),january,year,next)
        assertEquals(4,incl.sets)
        assertEquals(1890.0,incl.kg,0.01)
        assertEquals(3,incl.groups.single().value)
        val only=Story(Logbook(history=listOf(early)),january,half,july)
        assertFalse(Scene.BEST in only.scenes)
        assertFalse(Scene.RADAR in only.scenes)
        assertEquals(0,only.sets)
    }

    @Test fun twoYearsAndLeapDaySurviveBackupAndRestore() {
        val first=LocalDate.of(2024,1,1)
        val history=List(731) { i -> workout(first.plusDays(i.toLong()),i%24,sets=List(10) { work }) }
        val book=decodeBackup(storageJson.encodeToString(Logbook(history=history)))
        val leap=Story(book,first,year,january)
        val ordinary=Story(book,first.plusYears(1),year,january)
        assertEquals(366,leap.days.size)
        assertEquals(365,ordinary.days.size)
        assertEquals("-1",ordinary.change)
        assertEquals(3660,leap.sets)
        assertEquals(732000.0,leap.kg,0.01)
        assertEquals(182,Story(book,first,half,january).days.size)
        assertEquals(184,Story(book,first.plusMonths(6),half,january).days.size)
    }

    @Test fun exerciseNamesKeepOriginalIds() {
        val all=builtIns.values.sortedBy { it.name }
        for (text in listOf("klasyczne rozpiętki", "rozpietki klasyczne", "rozpiętki", "pec deck", "motylek", "rozpiętki na maszynie")) {
            assertEquals(text,"pec",all.reversed().searchExercises(text).first().id)
        }
        assertTrue(all.hasExerciseName("  ROZPIETKI   klasyczne na maszynie - Pec Deck "))
        assertTrue(all.hasExerciseName("Klasyczne rozpiętki"))
        assertTrue(all.hasExerciseName("Pec-Deck"))
        assertFalse(all.hasExerciseName("Rozpiętki z gumą na stojąco"))
        assertEquals("reverse",all.searchExercises("odwrotne rozpiętki na maszynie").single().id)
        for (text in listOf("rozpietki z hantlami", "rozpiętki na płaskiej"))
            assertEquals(text,"fly",all.searchExercises(text).first().id)
        for (text in listOf("wyciskanie na triceps siedzać na maszynie","seated dip","pompki na maszynie siedząc","dociskanie w dół"))
            assertEquals(text,"ex209",all.searchExercises(text).first().id)
        assertEquals("pec",all.searchExercises("butterfly").first().id)
        assertEquals(192,builtIns.values.distinctBy { it.name }.size)
    }
}
