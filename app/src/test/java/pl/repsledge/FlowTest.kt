package pl.repsledge

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import android.graphics.Canvas
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pl-rPL-w393dp-h851dp-xxhdpi")
class FlowTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun tap(text: String) = ui.onNodeWithText(text).performClick()
    private fun icon(text: String) = ui.onNodeWithContentDescription(text).performClick()
    private fun awaitHome() {
        ui.waitUntil(15000) { ui.onAllNodesWithText("REPSLEDGE").fetchSemanticsNodes().isNotEmpty() }
        ui.runOnIdle {
            val vm = androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java]
            vm.change { Logbook() }
            vm.root(Tab.HOME)
        }
        ui.waitForIdle()
    }
    private fun capture(name: String) {
        ui.waitForIdle()
        val bitmap = ui.runOnIdle {
            val root = ui.activity.window.decorView
            Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
        }
        val dir = File("build/screens").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun logWorkoutAndReview() {
        awaitHome()
        capture("home")
        tap("Rozpocznij")
        tap("Dodaj ćwiczenia")
        capture("library")
        ui.onNodeWithContentDescription("Szukaj ćwiczenia").performTextInput("bench press")
        tap("Wyciskanie sztangi leżąc")
        tap("Dodaj wybrane (1)")
        ui.onNodeWithContentDescription("Obciążenie 1").performTextInput("72,5")
        ui.onNodeWithContentDescription("Wynik 1").performTextInput("8")
        icon("Zalicz serię 1")
        ui.onNodeWithText("580 kg").assertExists()
        capture("workout")
        tap("Pomiń")
        tap("Zakończ")
        tap("Zapisz trening")
        ui.onNodeWithText("Trening zapisany").assertExists()
        icon("Gotowe")
        tap("Postępy")
        ui.onNodeWithText("REPSLEDGE WRAPPED").assertExists()
        capture("progress")
        tap("Historia")
        ui.onNodeWithText("Trening dowolny").assertExists()
        capture("history")
        tap("Trening dowolny")
        ui.onNodeWithText("Powtórz trening").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Obciążenie 1").assertTextContains("72,5")
        icon("Zminimalizuj")
        tap("Wróć do treningu")
        ui.onNodeWithContentDescription("Wynik 1").assertTextContains("8")
    }

    @Test fun startFromPlanAndRateSet() {
        awaitHome()
        tap("Push")
        capture("plan")
        tap("Rozpocznij trening")
        ui.onAllNodesWithContentDescription("Obciążenie 1").onFirst().performTextInput("65")
        ui.onAllNodesWithContentDescription("RPE serii 1").onFirst().performClick()
        tap("8,5")
        ui.onAllNodesWithContentDescription("Zalicz serię 1").onFirst().performClick()
        ui.onNodeWithText("520 kg").assertExists()
        capture("push")
        tap("Zakończ")
        tap("Zapisz trening")
        ui.onNodeWithText("65 kg × 8  @ 8,5").assertExists()
    }

    @Test fun customPlanAndTimedExercise() {
        awaitHome()
        tap("Nowy")
        ui.onNodeWithContentDescription("Nazwa planu").performTextInput("Test")
        tap("Dodaj ćwiczenia")
        ui.onNodeWithContentDescription("Szukaj ćwiczenia").performTextInput("deska")
        tap("Deska")
        tap("Dodaj wybrane (1)")
        ui.onNodeWithContentDescription("Wynik 1").performTextInput("45")
        tap("Zapisz")
        icon("Rozpocznij Test")
        icon("Zalicz serię 1")
        tap("Zakończ")
        tap("Zapisz trening")
        ui.onNodeWithText("00:45").assertExists()
    }

    @Test fun canRecreateAndFinishAnActiveSession() {
        awaitHome()
        tap("Rozpocznij")
        tap("Dodaj ćwiczenia")
        ui.onNodeWithContentDescription("Szukaj ćwiczenia").performTextInput("pompki")
        tap("Pompki")
        tap("Dodaj wybrane (1)")
        ui.onNodeWithContentDescription("Wynik 1").performTextInput("12")
        icon("Zalicz serię 1")
        ui.activityRule.scenario.recreate()
        ui.waitForIdle()
        ui.onNodeWithContentDescription("Cofnij serię 1").assertExists()
        tap("Zakończ")
        tap("Zapisz trening")
        ui.onNodeWithText("12 powt.").assertExists()
    }

    @Test fun measurementsAndOptions() {
        awaitHome()
        icon("Ustawienia")
        capture("settings")
        tap("Cel tygodniowy")
        tap("5 treningów")
        icon("Wróć")
        ui.onNodeWithText("0 / 5").assertExists()
        tap("Postępy")
        tap("Pomiary ciała")
        tap("Dodaj pomiar")
        ui.onNodeWithContentDescription("kg").performTextInput("82,3")
        ui.onNodeWithText("Zapisz pomiar").performScrollTo().performClick()
        ui.onAllNodesWithText("82,3 kg").assertCountEquals(2)
    }

    @Test fun updateFromSettings() {
        awaitHome()
        icon("Ustawienia")
        val action = ui.onNodeWithText("Sprawdź aktualizacje")
        action.performScrollTo()
        capture("updateSettings")
        if (System.getenv("REPSLEDGE_CHECK_LIVE") == "1") {
            action.performClick()
            ui.waitUntil(20000) {
                ui.onAllNodesWithText("Otwórz wydania na GitHubie").fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithText("Nie udało się sprawdzić aktualizacji.").assertDoesNotExist()
            icon("Zamknij")
        }
    }

    @Test fun commonMovementsHaveBothPhotos() {
        awaitHome()
        tap("Ćwiczenia")
        for ((query, id) in listOf("klasyczne rozpietki" to "pec", "rozpietki na plaskiej" to "fly", "wyciskanie na triceps siedząc" to "ex209",
            "triceps podchwytem" to "ex599")) {
            ui.onNodeWithContentDescription("Szukaj ćwiczenia").performTextReplacement(query)
            val name = builtIns.getValue(id).name
            tap(name)
            ui.waitUntil(10000) { ui.onAllNodesWithContentDescription("$name · 1").fetchSemanticsNodes().isNotEmpty() }
            icon("Obie pozycje")
            ui.onNodeWithContentDescription("$name · 2").assertExists()
            capture(id)
            icon("Wróć")
        }
    }

    @Test fun activeSessionSurvivesDiskRoundTrip() {
        awaitHome()
        val path = File(ui.activity.cacheDir, uid()).apply { mkdirs() }
        val journal = ui.runOnIdle { JournalStore(path) }
        fun flushMainQueue() = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        ui.waitUntil(5000) { flushMainQueue(); journal.state != null || journal.readError }
        org.junit.Assert.assertNotNull(journal.state)
        val workout = Workout("Zapis", blocks = listOf(Block("bench", listOf(Entry("52,5", "10", done = true)))),
            started = timestamp(), runningSince = timestamp())
        val expected = Logbook(active = workout)
        ui.runOnIdle { journal.write(expected) }
        ui.waitUntil(5000) { flushMainQueue(); File(path, "repsledge-v1.json").exists() || journal.writeError }
        org.junit.Assert.assertFalse(journal.writeError)
        val reloaded = ui.runOnIdle { JournalStore(path) }
        ui.waitUntil(5000) { flushMainQueue(); reloaded.state != null || reloaded.readError }
        org.junit.Assert.assertEquals(expected, reloaded.state)
    }

    @Test fun exercisePreview() {
        awaitHome()
        tap("Ćwiczenia")
        ui.onNodeWithContentDescription("Szukaj ćwiczenia").performTextInput("bench press")
        tap("Wyciskanie sztangi leżąc")
        ui.waitUntil(10000) { ui.onAllNodesWithContentDescription("Wyciskanie sztangi leżąc · 1").fetchSemanticsNodes().isNotEmpty() }
        icon("Obie pozycje")
        ui.onNodeWithContentDescription("Wyciskanie sztangi leżąc · 2").assertExists()
        capture("demo")
    }

    @Test fun wrappedDemoDoesNotChangeHistory() {
        awaitHome()
        tap("Postępy")
        icon("Otwórz Wrapped")
        ui.onNodeWithText("Miesiąc").assertDoesNotExist()
        ui.mainClock.autoAdvance = false
        try {
            ui.onNodeWithText("Obejrzyj demo").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            ui.waitForIdle()
            ui.mainClock.advanceTimeBy(300)
            capture("storyPlayer")
            ui.onNodeWithContentDescription("Pauza").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            ui.waitForIdle()
            ui.mainClock.advanceTimeBy(5000)
            ui.onNodeWithText("Prolog").assertDoesNotExist()
            ui.onNodeWithContentDescription("Wznów").assertExists()
            ui.onNodeWithContentDescription("Repsledge Wrapped · DEMO", substring=true).performTouchInput { click() }
            ui.waitForIdle()
            ui.mainClock.advanceTimeBy(200)
            ui.onNodeWithText("Pierwszy i ostatni trening").assertExists()
            icon("Zamknij relację")
            ui.mainClock.advanceTimeBy(100)
        } finally { ui.mainClock.autoAdvance = true }
        ui.runOnIdle {
            check(androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java].data.history.isEmpty())
        }
    }

    @Test fun archivedHalfAndYearOpenRealHistory() {
        awaitHome()
        val year = java.time.LocalDate.now().year - 1
        val first = java.time.LocalDate.of(year,1,1)
        val sample = sampleStory(PeriodLength.YEAR).sessions.mapIndexed { i,w ->
            w.copy(started=first.plusDays(i*2L).atTime(18,30).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
        }
        ui.runOnIdle {
            val vm=androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java]
            vm.change { it.copy(history=sample.reversed()) }
        }
        tap("Postępy")
        icon("Otwórz Wrapped")
        ui.onNodeWithText("Lipiec – grudzień $year").assertExists()
        icon("Starsza relacja")
        ui.onNodeWithText("Styczeń – czerwiec $year").assertExists()
        tap("Rok")
        ui.onNodeWithText(year.toString()).assertExists()
        ui.mainClock.autoAdvance=false
        try {
            fun advance(ms:Long) { ui.waitForIdle(); ui.mainClock.advanceTimeBy(ms) }
            ui.onNodeWithText("Odtwórz relację").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            advance(300)
            ui.onNodeWithText("DEMO",substring=true).assertDoesNotExist()
            ui.onNodeWithText(year.toString()).assertExists()
            for (i in 1..7) {
                ui.onNodeWithText("REPSLEDGE WRAPPED  /  $i·8").assertExists()
                ui.onNodeWithTag("wrappedScene")
                    .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                advance(200)
            }
            advance(8000)
            ui.onNodeWithText("Obejrzyj ponownie").assertExists()
            capture("yearFinal")
            ui.onNodeWithText("Obejrzyj ponownie").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            advance(100)
            ui.onNodeWithText("REPSLEDGE WRAPPED  /  1·8").assertExists()
            advance(47000)
            ui.onNodeWithText("Obejrzyj ponownie").assertExists()
        } finally { ui.mainClock.autoAdvance=true }
    }

    @Test fun analysisWithMultipleWorkouts() {
        awaitHome()
        val today = java.time.LocalDate.now()
        val sample = listOf(13, 11, 9, 6, 4, 2, 0).mapIndexed { i, days ->
            val start = today.minusDays(days.toLong()).atTime(10, 0)
                .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            val plan = starterPlans()[i % 3]
            val groups = plan.blocks.mapIndexed { j, b ->
                val load = listOf(60, 42, 30, 12, 20)[j] + i * 2 + (i % 3) * 5
                b.copy(sets = b.sets.map { it.copy(weight = load.toString(), done = true) })
            }
            Workout(plan.name, blocks = groups, started = start, seconds = 3200 + 100*i)
        }
        ui.runOnIdle {
            val vm = androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java]
            vm.change { it.copy(history = sample.reversed(), measurements = listOf(Measurement(timestamp(), mapOf(Measure.WEIGHT to 78.4)))) }
        }
        tap("Postępy")
        capture("trends")
        icon("Otwórz Wrapped")
        tap("Półrocze")
        tap("Rok")
        capture("wrapped")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Objętość na trening"))
        tap("Historia")
        capture("calendar")
        tap("Trening")
        icon("Rozpocznij Push")
        ui.onAllNodesWithContentDescription("Zalicz serię 1").onFirst().performClick()
        ui.onNodeWithText("1 / 15").assertExists()
        capture("active")
    }

    @Test
    @Config(qualifiers = "pl-rPL-w320dp-h640dp-xhdpi")
    fun compactPhone() {
        awaitHome()
        capture("small")
        icon("Rozpocznij Push")
        capture("small_editor")
        ui.onAllNodesWithContentDescription("Obciążenie 1").onFirst().performTextInput("100")
        ui.onAllNodesWithContentDescription("Zalicz serię 1").onFirst().performClick()
        ui.onNodeWithText("800 kg").assertExists()
    }
}
