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

    @Test fun scheduleRepeatStartAndCompleteFromHome() {
        awaitHome()
        tap("Push")
        tap("Zaplanuj trening")
        tap("4 tyg.")
        tap("Dodaj 4 terminy")
        icon("Wróć")
        ui.onNodeWithText("PUSH").assertExists()
        capture("planned")
        icon("Plan tygodnia")
        ui.onNodeWithContentDescription("Zacznij Push").assertExists()
        capture("week")
        icon("Następny tydzień")
        ui.onNodeWithContentDescription("Zacznij Push").assertDoesNotExist()
        tap("Push")
        icon("Wróć")
        ui.onNodeWithContentDescription("Zacznij Push").assertDoesNotExist()
        tap("Dzisiaj")
        icon("Wróć")
        tap("Rozpocznij")
        ui.onAllNodesWithContentDescription("Obciążenie 1").onFirst().performTextInput("65")
        ui.onAllNodesWithContentDescription("Zalicz serię 1").onFirst().performClick()
        tap("Zakończ")
        tap("Zapisz trening")
        icon("Gotowe")
        ui.onNodeWithText("PUSH").assertDoesNotExist()
        icon("Plan tygodnia")
        ui.onNodeWithText("Wykonano · 1 seria").assertExists()
        ui.runOnIdle {
            val book = androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java].data
            check(book.pendingAppointments(java.time.LocalDate.now()).size == 3)
            check(book.history.single().planId == "push")
        }
    }

    @Test fun setAndReachPersonalGoalFromTraining() {
        awaitHome()
        tap("Postępy")
        tap("Cele ćwiczeń")
        tap("Wybierz ćwiczenie")
        ui.onNodeWithContentDescription("Szukaj ćwiczenia").performTextInput("bench press")
        tap("Wyciskanie sztangi leżąc")
        ui.onNodeWithContentDescription("Ciężar (kg)").performTextInput("80")
        ui.onNodeWithContentDescription("Liczba powtórzeń").performTextInput("8")
        tap("Zapisz cel")
        ui.onNodeWithText("80 kg × 8").assertExists()
        icon("Wróć")
        tap("Trening")
        icon("Rozpocznij Push")
        ui.onNodeWithText("Cel · 80 kg × 8").assertExists()
        ui.onAllNodesWithContentDescription("Obciążenie 1").onFirst().performTextInput("80")
        ui.onAllNodesWithContentDescription("Zalicz serię 1").onFirst().performClick()
        ui.onNodeWithText("Osiągnięty · 80 kg × 8").assertExists()
        capture("goal_live")
        tap("Zakończ")
        tap("Zapisz trening")
        tap("Cel osiągnięty")
        ui.onNodeWithText("Pierwsza zaliczona seria").assertExists()
        capture("goal_finished")
        icon("Edytuj cel · Wyciskanie sztangi leżąc")
        ui.onNodeWithContentDescription("Ciężar (kg)").performTextReplacement("82,5")
        tap("Zapisz cel")
        ui.onNodeWithText("Brakuje 2,5 kg przy 8 powt.").assertExists()
    }

    @Test fun favoritesPickerReplacementAndRecentSets() {
        awaitHome()
        tap("Ćwiczenia")
        ui.onNodeWithContentDescription("Szukaj ćwiczenia").performTextInput("bench press")
        val name = "Wyciskanie sztangi leżąc"
        icon("Dodaj do ulubionych · $name")
        icon("Ulubione")
        tap(name)
        icon("Wróć")
        ui.onNodeWithContentDescription("Szukaj ćwiczenia").assertTextContains("bench press")
        ui.onNodeWithContentDescription("Usuń z ulubionych · $name").assertExists()
        ui.runOnIdle {
            val vm = androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java]
            val older = Workout("Push", started = timestamp()-86400000L, blocks = listOf(Block("bench", listOf(
                Entry("20", "12", done = true, type = SetType.WARM), Entry("71", "9", done = true),
                Entry("67", "10", done = true)))))
            vm.change { it.copy(history = listOf(older)) }
        }
        tap("Trening")
        icon("Rozpocznij Push")
        ui.onAllNodesWithContentDescription("Obciążenie 1").onFirst().assertTextContains("71")
        icon("Ostatnie wyniki · $name")
        tap("Przepisz wyniki")
        ui.onAllNodesWithContentDescription("Wynik 1").onFirst().assertTextContains("9")
        ui.onAllNodesWithContentDescription("Zalicz serię 1").onFirst().performClick()
        ui.onAllNodesWithContentDescription("Opcje ćwiczenia").onFirst().performClick()
        ui.onNodeWithText("Zamień ćwiczenie").performScrollTo().performClick()
        tap("Wybierz zamiennik")
        ui.onNodeWithText(name).assertDoesNotExist()
        ui.onNodeWithContentDescription("Szukaj ćwiczenia").performTextInput("pec deck")
        tap(builtIns.getValue("pec").name)
        ui.runOnIdle {
            val workout = androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java].data.active!!
            check(workout.blocks[0].sets.single() == Entry("71","9",done = true))
            check(workout.blocks[1].exercise == "pec" && workout.blocks[1].sets.size == 2)
        }
    }

    @Test fun workoutPosterPreviewAndExport() {
        awaitHome()
        val demo = sampleStory()
        val w = demo.sessions.last().copy(note = "Prywatna uwaga")
        val dir = File("build/screens").also { it.mkdirs() }
        val book = demo.book
        ui.runOnIdle {
            val vm = androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java]
            vm.change { book.copy(history = listOf(w)) }
            vm.open(Page.Session(w.id, true))
        }
        tap("Karta treningu")
        val context = ui.activity
        ShareStyle.entries.forEach { style ->
            tap(style.title)
            ui.waitUntil(10000) {
                ui.onAllNodesWithContentDescription("Podgląd · ${style.title}", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            capture("share_${style.name}")
            val data = book.workoutCard(w, true, true)
            val png = File(dir, "poster_${style.name}.png")
            // AndroidX FileProvider requires '/' in the canonical path. Robolectric uses
            // the host's separator. Exercise the document stream on Windows and both paths on Unix.
            kotlinx.coroutines.runBlocking {
                val destination = android.net.Uri.fromFile(png)
                val written = context.writeShareImage(destination) { WorkoutArt(context, data, style).render() }
                check(written == destination)
                checkNotNull(context.contentResolver.openInputStream(written)).use { source ->
                    check(source.readBytes().contentEquals(png.readBytes()))
                }
                if (File.separatorChar == '/') {
                    val uri = context.writeShareImage(null) { WorkoutArt(context, data, style).render() }
                    check(uri.authority == "${context.packageName}.wrapped")
                    checkNotNull(context.contentResolver.openInputStream(uri)).use { source ->
                        check(source.readBytes().contentEquals(png.readBytes()))
                    }
                }
            }
            val actual = android.graphics.BitmapFactory.decodeFile(png.path)
            check(actual.width == 1080 && actual.height == 3*style.height)
            check((actual.getPixel(0,0) == android.graphics.Color.TRANSPARENT) == (style == ShareStyle.STICKER))
            actual.recycle()
        }
        val long = book.workoutCard(w, true, true).copy(
            title = "Całe ciało · bardzo długa nazwa treningu ".repeat(3),
            highlights = listOf(SetHighlight("Wiosłowanie na specjalnej maszynie z bardzo długą nazwą ".repeat(2),
                "122,5 kg × 10", 2)))
        val poster = WorkoutArt(context, long, ShareStyle.NIGHT).render()
        File(dir,"poster_long.png").outputStream().use { poster.compress(Bitmap.CompressFormat.PNG, 100, it) }
        poster.recycle()
        tap("Tekst")
        ui.onNodeWithText("Prywatna uwaga", substring = true).assertDoesNotExist()
        icon("Zamknij")
        icon("Wróć")
        ui.onNodeWithText("Trening zapisany").assertExists()
    }

    @Test fun demoEditsStayInMemoryAndLeavingRestoresRealJournal() {
        awaitHome()
        val vm = ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java] }
        val original = Logbook(favorites = setOf("pec"))
        ui.runOnIdle { vm.change { original } }
        tap("Wypróbuj na przykładzie")
        ui.onNodeWithText("DEMO  ·  Dane przykładowe").assertExists()
        ui.onNodeWithText("PUSH").assertExists()
        capture("demoJournal")
        tap("Postępy")
        capture("demoStats")
        tap("Cele ćwiczeń")
        capture("demoGoals")
        icon("Wróć")
        tap("Trening")
        tap("Rozpocznij")
        ui.onAllNodesWithContentDescription("Zalicz serię 1").onFirst().performClick()
        capture("demoSession")
        ui.activityRule.scenario.recreate()
        ui.waitForIdle()
        ui.runOnIdle {
            check(vm.inDemo && vm.data.active?.checked == 1)
            check(vm.store.state == original)
        }
        tap("Wyjdź")
        tap("Zakończ demo")
        ui.onNodeWithText("DEMO  ·  Dane przykładowe").assertDoesNotExist()
        ui.runOnIdle { check(!vm.inDemo && vm.data == original && vm.store.state == original) }
    }

    @Test fun sharingGrantsOnlyReadAccessToOneImageAndKeepsProviderPrivate() {
        awaitHome()
        val context = ui.activity
        val authority = "${context.packageName}.wrapped"
        val provider = checkNotNull(context.packageManager.resolveContentProvider(authority, 0))
        check(!provider.exported && provider.grantUriPermissions)
        val uri = android.net.Uri.parse("content://$authority/stories/Repsledge-sample.png")
        val intent = imageShareIntent(uri)
        check(intent.action == android.content.Intent.ACTION_SEND && intent.type == "image/png")
        check(intent.flags == android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        check(intent.clipData?.itemCount == 1 && intent.clipData?.getItemAt(0)?.uri == uri)
        check(intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java) == uri)
        check(!intent.hasExtra(android.content.Intent.EXTRA_TEXT))
        val outside = File(context.filesDir, "repsledge-v1.json")
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            androidx.core.content.FileProvider.getUriForFile(context, authority, outside)
        }
    }

    @Test fun calendarReschedulesCancelsAndPreservesSavedWork() {
        awaitHome()
        val date = java.time.LocalDate.now()
        val vm = ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java] }
        ui.runOnIdle {
            vm.change { it.schedulePlan("pull", datesForPlan(date,4,setOf(date.dayOfWeek))) }
        }
        icon("${date.label("d MMMM")}, zaplanowano trening")
        ui.onNodeWithContentDescription("Zacznij Pull").performScrollTo().assertExists()
        capture("scheduledCalendar")
        icon("Termin Pull · ${date.label()}")
        tap("Jutro")
        tap("Przenieś trening")
        ui.runOnIdle { check(vm.data.schedule.first().day == date.plusDays(1)) }
        ui.onNodeWithText(date.plusDays(1).label("d MMMM yyyy")).assertExists()
        tap("Trening")
        icon("Plan tygodnia")
        if (date.dayOfWeek == java.time.DayOfWeek.SUNDAY) icon("Następny tydzień")
        val options = "Termin Pull · ${date.plusDays(1).label()}"
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription(options))
        icon(options)
        tap("Usuń z kalendarza")
        tap("Ten i kolejne z cyklu (4)")
        ui.runOnIdle { check(vm.data.schedule.isEmpty() && vm.data.plans.size == 6) }
    }

    @Test fun searchHistoryAndInspectOldMeasurements() {
        awaitHome()
        val now = timestamp()
        val set = Entry("80", "8", done = true)
        val past = listOf(
            Workout("Spokojny wtorek", blocks = listOf(Block("bench", listOf(set), note = "Żółta ławka")), started = now),
            Workout("Test nóg", blocks = listOf(Block("squat", listOf(set))), started = now - 86400000L)
        )
        val items = listOf(80.0, 79.0, 76.0).mapIndexed { i, weight ->
            Measurement(now - 86400000L*i, mapOf(Measure.WEIGHT to weight))
        }
        ui.runOnIdle {
            val vm = androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java]
            vm.change { it.copy(history = past, measurements = items) }
        }
        tap("Historia")
        icon("Szukaj treningu")
        val search = ui.onNodeWithContentDescription("Trening, ćwiczenie lub notatka")
        search.performTextInput("zolta lawka")
        ui.onNodeWithText("Spokojny wtorek").assertExists()
        ui.onNodeWithText("Test nóg").assertDoesNotExist()
        search.performTextReplacement("bench press")
        tap("Spokojny wtorek")
        icon("Wróć")
        search.assertTextContains("bench press")
        search.performTextReplacement("sztanga nog")
        ui.onNodeWithText("Test nóg").assertExists()
        tap("Zamknij")
        tap("Postępy")
        tap("Pomiary ciała")
        val chart = ui.onNodeWithContentDescription("Wykres ·", substring = true)
        chart.performTouchInput { click(centerLeft + androidx.compose.ui.geometry.Offset(1f, 0f)) }
        ui.onNodeWithText("1 / 3").assertExists()
        icon("Następny wynik")
        ui.onNodeWithText("2 / 3").assertExists()
        capture("chart_selected")
        chart.performTouchInput { swipeRight() }
        ui.onNodeWithText("3 / 3").assertExists()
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

    @Test fun restoreVerifiesCheckpointAndCanUndoAnImport() {
        awaitHome()
        val vm = ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java] }
        val original = Logbook(favorites = setOf("bench"), goals = listOf(ExerciseGoal("bench", 72.5, 6)))
            .schedulePlan("push", listOf(java.time.LocalDate.now()))
        val imported = Logbook(settings = Settings(goal = 5), favorites = setOf("plank"))
        ui.runOnIdle {
            vm.change { original }
            kotlinx.coroutines.runBlocking {
                val bad = imported.copy(favorites = setOf("unknown"))
                check(runCatching { vm.restore(bad) }.isFailure)
                check(vm.data == original && !vm.store.restoring)
                vm.restore(imported)
                check(vm.store.hasPrevious)
                check(vm.store.previous() == original)
                check(vm.data == imported)
            }
        }
        icon("Ustawienia")
        ui.onNodeWithText("Wróć do dziennika sprzed importu").performScrollTo().performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithText("Zastąp dane").fetchSemanticsNodes().isNotEmpty() }
        tap("Zastąp dane")
        ui.waitUntil(5000) { ui.onAllNodesWithText("PUSH").fetchSemanticsNodes().isNotEmpty() }
        ui.runOnIdle {
            check(vm.data == original)
            kotlinx.coroutines.runBlocking {
                check(vm.store.previous() == imported)
                vm.store.forgetPrevious()
                check(!vm.store.hasPrevious)
                check(runCatching { vm.store.previous() }.isFailure)
                check(vm.data == original)
            }
        }
    }

    @Test @Config(sdk = [26,35])
    fun experimentalVersionWorksAtAndroidBoundaries() {
        awaitHome()
        if (!BuildConfig.APPLICATION_ID.endsWith(".preview")) {
            check(BuildConfig.VERSION_NAME.endsWith("-experimental"))
            check(ui.activity.packageName == "pl.repsledge.experimental")
        }
        val vm = ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[Journal::class.java] }
        tap("Push")
        tap("Zaplanuj trening")
        tap("Dodaj do kalendarza")
        icon("Wróć")
        tap("Rozpocznij")
        ui.onAllNodesWithContentDescription("Obciążenie 1").onFirst().performTextInput("80")
        ui.onAllNodesWithContentDescription("Zalicz serię 1").onFirst().performClick()
        tap("Zakończ")
        tap("Zapisz trening")
        tap("Karta treningu")
        ui.waitUntil(10000) { ui.onAllNodesWithContentDescription("Podgląd · Noc", substring = true).fetchSemanticsNodes().isNotEmpty() }
        ui.runOnIdle {
            check(vm.data.history.single().planId == "push" && vm.data.active == null)
            check(!vm.store.writeError)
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
        tap("Push")
        tap("Zaplanuj trening")
        tap("Dodaj do kalendarza")
        icon("Wróć")
        capture("small_planned")
        ui.onNodeWithText("Rozpocznij").assertIsDisplayed()
        ui.onNodeWithText("Dowolny").assertIsDisplayed()
        icon("Rozpocznij Push")
        capture("small_editor")
        ui.onAllNodesWithContentDescription("Obciążenie 1").onFirst().performTextInput("100")
        ui.onAllNodesWithContentDescription("Zalicz serię 1").onFirst().performClick()
        ui.onNodeWithText("800 kg").assertExists()
    }
}
