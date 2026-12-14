package pl.repsledge

import pl.repsledge.Gear.*
import pl.repsledge.Kind.*
import pl.repsledge.Muscle.*
import java.text.Normalizer

private val accentMarks = Regex("\\p{M}")
private val separators = Regex("[^\\p{L}\\p{N}]+")
fun String.searchKey(): String = Normalizer.normalize(lowercase().replace('ł','l'), Normalizer.Form.NFD)
    .replace(accentMarks, "").replace(separators, " ").trim()

private val commonNames = mapOf(
    "pec" to listOf("rozpiętki", "rozpiętki klasyczne", "klasyczne rozpiętki", "rozpiętki na maszynie",
        "rozpiętki na maszynie (pec deck)", "rozpiętki na maszynie (butterfly / pec deck)", "pec deck", "butterfly", "motylek"),
    "fly" to listOf("rozpiętki z hantlami", "rozpiętki na płaskiej", "rozpiętki z hantlami na płaskiej ławce")
).flatMap { (id, names) -> names.map { it.searchKey() to id } }.toMap()

fun List<Exercise>.hasExerciseName(name: String): Boolean {
    val key = name.searchKey()
    return any { it.id == commonNames[key] || it.name.searchKey() == key }
}

// Preserve the existing recent-first order within each relevance group.
fun List<Exercise>.searchExercises(search: String): List<Exercise> {
    val query = search.searchKey()
    if (query.isBlank()) return this
    val words = query.split(' ')
    return mapNotNull { ex ->
        val name = ex.name.searchKey()
        val full = "$name ${ex.aliases} ${ex.muscle.title} ${ex.gear.title}".searchKey()
        val rank = when {
            name == query -> 0
            ex.id == commonNames[query] -> 1
            name.startsWith(query) -> 2
            words.all { it in name } -> 3
            words.all { it in full } -> 4
            else -> return@mapNotNull null
        }
        rank to ex
    }.sortedBy { it.first }.map { it.second }
}

val builtIns: Map<String, Exercise> = buildList {
    fun group(muscle: Muscle, vararg items: String) {
        for (row in items) {
            val fields = row.split('|')
            val (id, name, tool, description) = fields
            val gear = Gear.valueOf(tool)
            val kind = fields.getOrNull(4)?.let(Kind::valueOf) ?: if (gear == BODY) REPS else LOAD
            val parts = description.split('~')
            add(Exercise(id, name, muscle, gear, kind, parts[0], parts.getOrElse(1) { "" }))
        }
    }

    group(CHEST,
        "bench|Wyciskanie sztangi leżąc|BAR|Opuść sztangę do klatki i wyciśnij ją pionowo nad mostek.~bench press ławka płaska",
        "dbbench|Wyciskanie hantli leżąc|DB|Prowadź hantle po obu stronach klatki, następnie zbliż je nad mostkiem.~dumbbell press",
        "incline|Wyciskanie hantli na skosie dodatnim|DB|Na ławce skośnej wyciśnij hantle znad górnej części klatki.~incline press Wyciskanie hantli na skosie",
        "incbar|Wyciskanie sztangi na skosie dodatnim|BAR|Opuść gryf w kierunku górnej części klatki i wyciśnij go.~incline barbell Wyciskanie sztangi na skosie",
        "decline|Wyciskanie sztangi na skosie ujemnym|BAR|Na ławce z ujemnym skosem prowadź gryf nad dolną częścią klatki.~Wyciskanie na skosie ujemnym",
        "fly|Rozpiętki z hantlami na ławce poziomej|DB|Połóż się na płaskiej ławce z hantlami nad klatką. Lekko ugnij łokcie i utrzymuj ten kąt. Opuść hantle po łuku na boki, a potem zbliż je nad mostkiem.~na płaskiej ławce płaska leżąc hantle hantelki dumbbell fly flyes flat bench chest fly",
        "crossover|Rozpiętki na bramie|CABLE|Połącz uchwyty przed klatką, zachowując kąt w łokciach.~cable fly crossover",
        "pec|Rozpiętki klasyczne na maszynie (pec deck)|MACHINE|Usiądź plecami do oparcia. Chwyć pionowe uchwyty na wysokości klatki piersiowej. Z lekko ugiętymi łokciami zbliż dłonie przed mostkiem. Powoli wróć do pozycji z otwartymi ramionami.~klasyczne rozpiętki na maszynie peck deck peckdeck pecdeck butterfly motylek maszyna siedząc pionowe uchwyty chest fly machine",
        "chestpress|Wyciskanie na maszynie siedząc|MACHINE|Oprzyj plecy i odepchnij uchwyty od klatki.~chest press Wyciskanie na maszynie",
        "pushup|Pompki|BODY|Opuść klatkę między dłonie i odepchnij się od podłoża.~push up",
        "kneepush|Pompki na kolanach|BODY|Utrzymuj linię od kolan do barków i zegnij łokcie.",
        "widepush|Pompki szerokie|BODY|Rozstaw dłonie szerzej niż barki i opuść klatkę."
    )
    group(BACK,
        "dead|Martwy ciąg|BAR|Wyprostuj biodra i kolana, prowadząc gryf blisko nóg.~deadlift",
        "pullup|Podciąganie nachwytem|BODY|Z pełnego zwisu przyciągnij klatkę w stronę drążka.~pull up",
        "chin|Podciąganie podchwytem|BODY|Z dłońmi skierowanymi do siebie podciągnij się do drążka.~chin up",
        "wpull|Podciąganie z obciążeniem|OTHER|Podciągnij się na drążku. Wpisz tylko dodatkowy ciężar.~weighted pull up",
        "lat|Ściąganie drążka wyciągu górnego nachwytem|CABLE|Ściągnij drążek do górnej części klatki, kierując łokcie w dół.~lat pulldown Ściąganie drążka wyciągu",
        "vlat|Ściąganie drążka V do klatki chwytem neutralnym|CABLE|Przyciągnij wąski uchwyt wyciągu górnego do klatki.~Ściąganie uchwytu neutralnie",
        "row|Wiosłowanie sztangą nachwytem w opadzie tułowia|BAR|Chwyć sztangę nachwytem. W opadzie tułowia przyciągaj gryf do brzucha.~barbell row Wiosłowanie sztangą",
        "dbrow|Wiosłowanie hantlem jednorącz|DB|Oprzyj jedną dłoń na ławce i prowadź drugi łokieć do biodra.~dumbbell row Wiosłowanie hantlem",
        "seated|Wiosłowanie na wyciągu dolnym siedząc|CABLE|Przyciągnij uchwyt do tułowia i powoli wyprostuj ramiona.~seated cable row Wiosłowanie na wyciągu",
        "mrow|Wiosłowanie na maszynie|MACHINE|Oprzyj klatkę o poduszkę i cofnij łokcie.",
        "tbar|Wiosłowanie półsztangą z uchwytem V|BAR|Przyciągnij obciążony koniec gryfu do klatki.~t-bar row Wiosłowanie końcem sztangi",
        "pullover|Ściąganie drążka prostymi ramionami|CABLE|Przenieś uchwyt od wysokości głowy do ud.~pullover Ściąganie prostymi ramionami",
        "shrug|Szrugsy z hantlami|DB|Unieś barki w kierunku uszu i opuść je.~kaptury shrugs",
        "extension|Wyprosty tułowia na ławce rzymskiej|BODY|Na ławce rzymskiej unieś tułów do linii nóg.~hyperextension Prostowanie tułowia",
        "bandrow|Wiosłowanie z gumą|BAND|Przyciągnij końce gumy do boków tułowia.|REPS"
    )
    group(SHOULDERS,
        "ohp|Wyciskanie żołnierskie sztangi|BAR|W pozycji stojącej wyciśnij sztangę znad klatki nad głowę.~overhead press ohp Wyciskanie żołnierskie",
        "shoulder|Wyciskanie hantli nad głowę siedząc|DB|Zacznij z hantlami przy barkach, unieś je nad głowę.~shoulder press Wyciskanie hantli siedząc",
        "arnold|Wyciskanie Arnolda (arnoldki)|DB|Obróć nadgarstki w trakcie wyciskania hantli nad głowę.~arnold press Arnoldki",
        "lateral|Unoszenie hantli bokiem stojąc|DB|Unieś lekko ugięte ramiona na boki do wysokości barków.~lateral raise",
        "cablelat|Unoszenie ramienia bokiem na wyciągu|CABLE|Pociągnij dolny uchwyt na bok, prowadząc łokieć w górę.~Unoszenie ramienia na wyciągu",
        "front|Unoszenie hantli w przód|DB|Unieś hantle przed sobą do wysokości ramion.",
        "face|Przyciąganie liny do twarzy|CABLE|Cofnij łokcie szeroko i rozdziel końce liny przy twarzy.~face pull",
        "reverse|Odwrotne rozpiętki na maszynie|MACHINE|Opierając klatkę o oparcie, rozsuń uchwyty na boki.~rear delt Odwrotne rozpiętki",
        "rear|Odwrotne rozpiętki z hantlami w opadzie|DB|W opadzie tułowia unieś hantle na boki.~Odwodzenie w opadzie",
        "bandpull|Rozciąganie gumy|BAND|Rozciągnij gumę przed klatką, rozsuwając dłonie.~pull apart|REPS",
        "pike|Pompki pikowe (pike push-up)|BODY|Z biodrami wysoko ugnij ręce i zbliż głowę do podłogi.~Pompki w pozycji pike"
    )
    group(BICEPS,
        "curl|Uginanie ramion ze sztangą|BAR|Ugnij łokcie, utrzymując ramiona przy tułowiu.~barbell curl",
        "dbcurl|Uginanie ramion z hantlami stojąc|DB|Unoś hantle do barków, obracając dłonie do siebie.~biceps curl",
        "hammer|Uginanie młotkowe z hantlami|DB|Utrzymuj dłonie skierowane do siebie przez cały ruch.~hammer curl Uginanie młotkowe",
        "ez|Uginanie ze sztangą łamaną|BAR|Chwyć zagięte odcinki gryfu i zegnij łokcie.~ez curl",
        "preacher|Uginanie przedramion na maszynie z modlitewnikiem|MACHINE|Oprzyj ramiona na poduszce i unieś uchwyty.~preacher curl Uginanie na modlitewniku",
        "inclcurl|Uginanie na ławce skośnej|DB|Z ramionami opuszczonymi za tułowiem zegnij łokcie.",
        "ccurl|Uginanie na wyciągu|CABLE|Przyciągnij dolny uchwyt do barków."
    )
    group(TRICEPS,
        "rope|Prostowanie przedramion z liną na wyciągu|CABLE|Wyprostuj łokcie, rozdzielając końce liny przy udach.~rope pushdown Prostowanie ramion z liną",
        "pushdown|Prostowanie przedramion z drążkiem wyciągu|CABLE|Dociśnij drążek w dół, utrzymując łokcie przy bokach.~triceps pushdown Prostowanie na wyciągu",
        "skull|Wyciskanie francuskie sztangi leżąc|BAR|Leżąc, zegnij łokcie i przenieś gryf za czoło.~skull crusher Wyciskanie francuskie",
        "over|Prostowanie przedramion z hantlem nad głową|DB|Unieś hantel zza głowy poprzez wyprost łokci.~Prostowanie hantla zza głowy",
        "close|Wyciskanie sztangi leżąc wąskim chwytem|BAR|Wyciśnij sztangę leżąc z dłońmi na szerokość barków.~close grip Wyciskanie wąsko",
        "dip|Pompki na poręczach|BODY|Ugnij łokcie, opuść tułów i wróć do podporu.~dips dipy",
        "wdip|Dipy z obciążeniem|OTHER|Wykonaj pompkę na poręczach. Wpisz tylko dodatkowy ciężar.",
        "diamond|Pompki diamentowe|BODY|Ustaw dłonie blisko siebie pod mostkiem i wykonaj pompkę."
    )
    group(FOREARMS,
        "wrist|Uginanie nadgarstków|DB|Oprzyj przedramiona na udach i zegnij nadgarstki.",
        "revcur|Uginanie przedramion ze sztangą nachwytem|BAR|Z grzbietami dłoni do góry unieś gryf.~Uginanie nachwytem",
        "hang|Zwis oburącz na drążku|BODY|Zmierz czas utrzymania chwytu na drążku.~dead hang Zwis na drążku|TIME"
    )
    group(QUADS,
        "squat|Przysiad ze sztangą|BAR|Ze sztangą na plecach zegnij biodra i kolana, następnie wstań.~back squat",
        "fsquat|Przysiad przedni|BAR|Utrzymaj sztangę z przodu na barkach podczas przysiadu.~front squat",
        "goblet|Przysiad goblet|KB|Trzymaj odważnik blisko klatki i zejdź do przysiadu.",
        "hack|Przysiad na maszynie hack squat|MACHINE|Oprzyj plecy o platformę i ugnij kolana.~hack squat Hack przysiad",
        "smith|Przysiad na maszynie Smitha|MACHINE|Wykonaj przysiad z gryfem prowadzonym po szynach.",
        "press|Wypychanie ciężaru na suwnicy|MACHINE|Ugnij kolana i odepchnij platformę stopami.~leg press Wypychanie na suwnicy",
        "legs|Prostowanie nóg na maszynie|MACHINE|Unieś wałek poprzez wyprost kolan.~leg extension",
        "bulgarian|Przysiad bułgarski z hantlami|DB|Tylną stopę oprzyj na ławce. Ugnij przednią nogę i wstań.~split squat Przysiad bułgarski",
        "lunge|Wykroki z hantlami|DB|Zrób krok w przód i opuść tylne kolano.~lunges",
        "airsquat|Przysiady|BODY|Cofnij biodra, ugnij kolana i wróć do stania.~air squat",
        "reverseleg|Zakroki|BODY|Cofnij jedną stopę i zegnij oba kolana.",
        "wall|Krzesełko przy ścianie|BODY|Oprzyj plecy o ścianę i utrzymaj pozycję z ugiętymi kolanami.~wall sit|TIME"
    )
    group(HAMSTRINGS,
        "rdl|Rumuński martwy ciąg|BAR|Cofnij biodra, przesuwając gryf wzdłuż nóg, i wróć do stania.~rdl romanian deadlift",
        "dbrdl|Martwy ciąg na prostych nogach z hantlami|DB|Cofnij biodra i opuść hantle wzdłuż ud.~Martwy ciąg z hantlami",
        "legcurl|Uginanie nóg leżąc|MACHINE|Zegnij kolana, prowadząc wałek w kierunku pośladków.~leg curl",
        "sittingcurl|Uginanie nóg siedząc|MACHINE|Wciśnij wałek pod siedzisko poprzez zgięcie kolan.",
        "gm|Skłony ze sztangą (dzień dobry)|BAR|Ze sztangą na barkach pochyl tułów, cofając biodra.~good morning Dzień dobry"
    )
    group(GLUTES,
        "hip|Hip thrust ze sztangą|BAR|Oprzyj plecy o ławkę i unieś biodra ze sztangą.~wypychanie bioder Hip thrust",
        "bridge|Most biodrowy|BODY|Leżąc na plecach ze zgiętymi nogami unieś biodra.~glute bridge",
        "abduct|Odwodzenie nóg na maszynie|MACHINE|Rozsuń kolana na boki, naciskając na poduszki.~abduction Odwodzenie nóg",
        "kick|Prostowanie nogi na wyciągu|CABLE|Z paskiem wokół kostki przenieś nogę do tyłu.~kickback",
        "sumo|Martwy ciąg sumo|BAR|Rozstaw stopy szeroko, chwyć gryf między kolanami i wstań.",
        "step|Wejścia na podest z hantlami|DB|Postaw stopę na podwyższeniu i przenieś na nią ciężar ciała.~step up Wejścia na podest",
        "bandwalk|Chód bokiem z gumą|BAND|Wykonuj kroki na boki, utrzymując napięcie gumy.~monster walk|REPS"
    )
    group(CALVES,
        "calf|Wspięcia na palce stojąc na maszynie|MACHINE|Unieś pięty i powoli je opuść.~calf raise Wspięcia na palce stojąc",
        "calfseat|Wspięcia na palce siedząc na maszynie|MACHINE|Ze zgiętymi kolanami unieś pięty, podnosząc poduszki.~Wspięcia na palce siedząc",
        "calfbw|Wspięcia na palce bez obciążenia|BODY|Stań na palcach, a następnie opuść pięty.~Wspięcia na palce"
    )
    group(CORE,
        "plank|Deska|BODY|Oprzyj się na przedramionach i utrzymaj tułów w linii z nogami.~plank|TIME",
        "side|Deska bokiem|BODY|Utrzymaj pozycję boczną na przedramieniu i stopach.~side plank|TIME",
        "crunch|Spięcia brzucha|BODY|Leżąc na plecach, unieś łopatki nad podłoże.~brzuszki crunch",
        "ccrunch|Spięcia na wyciągu|CABLE|W klęku zbliż żebra do bioder, trzymając linę przy głowie.~allahy",
        "raise|Unoszenie nóg w zwisie|BODY|Zawiśnij na drążku i unieś nogi przed siebie.",
        "lying|Unoszenie nóg leżąc|BODY|Unieś nogi z pozycji leżącej i powoli je opuść.",
        "twist|Skręty tułowia z obciążeniem (Russian twist)|DB|W siadzie przenoś hantel z jednej strony tułowia na drugą.~russian twist Skręty tułowia",
        "wheel|Rolowanie kółka w klęku|OTHER|W klęku przetocz kółko przed siebie i wróć.~ab wheel Kółko do brzucha|REPS",
        "bug|Martwy robak|BODY|Leżąc na plecach wyprostuj przeciwną rękę i nogę.~dead bug",
        "climb|Bieg w podporze|BODY|Naprzemiennie przyciągaj kolana do klatki w podporze.~mountain climbers|TIME"
    )
    group(FULL,
        "swing|Wymachy kettlebell oburącz|KB|Chwyć odważnik oburącz. Przenieś go między nogami i nadaj mu ruch wyprostem bioder.~swing",
        "burpee|Burpees|BODY|Z podporu przejdź do przysiadu i wyskoku.~padnij powstań",
        "farmer|Spacer farmera|DB|Idź z ciężarem w każdej dłoni. Zmierz czas przejścia.~farmer walk|TIME",
        "clean|Zarzut sztangi|BAR|Przenieś sztangę z podłogi na przednią część barków.~power clean",
        "thruster|Przysiad z wyciskaniem hantli (thruster)|DB|Połącz wstawanie z przysiadu z wyciskaniem hantli nad głowę.~thruster Przysiad z wyciskaniem"
    )
    group(Muscle.CARDIO,
        "run|Bieganie|OTHER|Zapisz dystans w kilometrach i czas biegu w sekundach.~running bieg|CARDIO",
        "tread|Bieg na bieżni|MACHINE|Przepisz dystans i czas z wyświetlacza bieżni.~treadmill Bieżnia|CARDIO",
        "bike|Rower|OTHER|Zapisz dystans przejazdu i czas jazdy.~cycling|CARDIO",
        "bikein|Rower stacjonarny|MACHINE|Wpisz dystans i czas z licznika roweru.|CARDIO",
        "erg|Ergometr wioślarski|MACHINE|Zapisz dystans w kilometrach i czas wiosłowania.~wioślarz|CARDIO",
        "walk|Marsz w terenie|OTHER|Zanotuj długość trasy i czas spaceru.~spacer Marsz|CARDIO",
        "elliptic|Orbitrek|MACHINE|Zanotuj czas pracy na orbitreku.|TIME",
        "swim|Pływanie|OTHER|Zapisz przepłynięty dystans w kilometrach i czas.~basen|CARDIO",
        "jump|Skakanka|OTHER|Zapisz czas skakania w sekundach.|TIME",
        "stairs|Wchodzenie po schodach na maszynie|MACHINE|Zapisz czas wchodzenia na schody.~Schody|TIME"
    )
    group(CHEST,
        "ex200|Rozpiętki z hantlami na skosie ujemnym|DB|Połóż się na ławce głową w dół i ustabilizuj nogi. Rozłóż hantle po łuku, a następnie złącz je nad mostkiem.~Decline Dumbbell Flyes skos ujemny",
        "ex341|Rozpiętki na bramie na skosie dodatnim|CABLE|Oprzyj plecy o ławkę skośną między wyciągami. Zbliż uchwyty nad górną częścią klatki i wróć po tym samym łuku.~Incline Cable Flye linki wyciąg ławka",
        "ex435|Rozpiętki na bramie od dołu|CABLE|Stań między dolnymi wyciągami. Zbliż dłonie przed klatką, prowadząc uchwyty po łuku w górę. Powoli opuść ramiona.~Low Cable Crossover dół góra linki wyciąg dolny",
        "ex425|Wyciskanie na maszynie na skosie dodatnim|MACHINE|Oprzyj plecy o skośną ławkę. Wypchnij uchwyty od górnej części klatki do przodu i w górę, potem powoli je cofnij.~Leverage Incline Chest Press hammer skos dodatni",
        "ex224|Wyciskanie hantli chwytem neutralnym|DB|Trzymaj dłonie skierowane do siebie i wyciśnij hantle nad klatkę.~Dumbbell Bench Press with Neutral Grip",
        "ex227|Wyciskanie hantli leżąc na podłodze|DB|Opuść ramiona do podłogi i wyciśnij hantle.~Dumbbell Floor Press",
        "ex278|Wyciskanie sztangi leżąc na podłodze|BAR|Zatrzymaj ramiona na podłodze przed wyciśnięciem gryfu.~Floor Press",
        "ex344|Rozpiętki z hantlami na skosie dodatnim|DB|Na ławce skośnej rozłóż ramiona po łuku i złącz hantle nad klatką.~Incline Dumbbell Flyes",
        "ex199|Wyciskanie hantli na skosie ujemnym|DB|Wyciśnij hantle nad klatkę na ławce z głową niżej niż biodra.~Decline Dumbbell Bench Press",
        "ex204|Pompki z nogami na podwyższeniu|BODY|Oprzyj stopy na ławce i opuść klatkę między dłonie.~Decline Push-Up",
        "ex349|Pompki z dłońmi na podwyższeniu|BODY|Oprzyj dłonie na stabilnym podwyższeniu i ugnij łokcie.~Incline Push-Up",
        "ex708|Wyciskanie leżąc na maszynie Smitha|MACHINE|Opuść gryf do klatki i wyciśnij wzdłuż prowadnic.~Smith Machine Bench Press",
        "ex715|Wyciskanie na skosie dodatnim na maszynie Smitha|MACHINE|Na skośnej ławce prowadź gryf nad górną częścią klatki.~Smith Machine Incline Bench Press",
        "ex273|Rozpiętki na wyciągu leżąc|CABLE|Leżąc na ławce między wyciągami, zbliż uchwyty nad klatką.~Flat Bench Cable Flyes"
    )
    group(BACK,
        "ex834|Martwy ciąg z gryfem heksagonalnym|OTHER|Stań w środku gryfu i unieś go, prostując biodra i kolana.~Trap Bar Deadlift",
        "ex583|Martwy ciąg z podpór|BAR|Rozpocznij z gryfem na podporach i wyprostuj biodra.~Rack Pulls",
        "ex598|Wiosłowanie sztangą podchwytem|BAR|W pochyleniu przyciągnij gryf podchwytem do brzucha.~Reverse Grip Bent-Over Rows",
        "ex85|Wiosłowanie hantlami w opadzie tułowia|DB|Cofnij oba łokcie i przyciągnij hantle do tułowia.~Bent Over Two-Dumbbell Row",
        "ex229|Wiosłowanie hantlami z podparciem klatki|DB|Oprzyj klatkę na ławce skośnej i przyciągnij hantle.~Dumbbell Incline Row",
        "ex358|Podciąganie australijskie|BODY|Przyciągnij klatkę do nisko ustawionego drążka, utrzymując tułów w linii z nogami.~Inverted Row",
        "ex36|Podciąganie z gumą oporową|BAND|Z gumą zaczepioną o drążek podciągnij tułów.~Band Assisted Pull-Up|REPS",
        "ex848|Ściąganie drążka podchwytem|CABLE|Prowadź łokcie w dół i przyciągnij drążek do klatki.~Underhand Cable Pulldowns",
        "ex518|Ściąganie uchwytu wyciągu górnego jednorącz|CABLE|Przyciągnij łokieć do boku tułowia.~One Arm Lat Pulldown",
        "ex656|Wiosłowanie jednorącz na wyciągu siedząc|CABLE|Przyciągnij uchwyt dolnego wyciągu do boku brzucha.~Seated One-arm Cable Pulley Rows",
        "ex60|Szrugsy ze sztangą|BAR|Unieś barki z gryfem trzymanym przed udami.~Barbell Shrug",
        "ex501|Wiosłowanie kettlebell jednorącz|KB|Przyciągnij odważnik do biodra w opadzie tułowia.~One-Arm Kettlebell Row",
        "ex709|Wiosłowanie na maszynie Smitha|MACHINE|W pochyleniu prowadź gryf w stronę brzucha.~Smith Machine Bent Over Row"
    )
    group(SHOULDERS,
        "ex764|Wyciskanie hantli nad głowę stojąc|DB|Stojąc, wyciśnij hantle od barków nad głowę.~Standing Dumbbell Press",
        "ex628|Wyciskanie sztangi nad głowę siedząc|BAR|Siedząc, unieś gryf sprzed barków nad głowę.~Seated Barbell Military Press",
        "ex466|Wyciskanie nad głowę na maszynie|MACHINE|Odepchnij uchwyty w górę i opuść do linii barków.~Machine Shoulder (Military) Press",
        "ex660|Unoszenie hantli bokiem siedząc|DB|W siadzie unieś hantle na boki do wysokości barków.~Seated Side Lateral Raise",
        "ex631|Odwrotne rozpiętki z hantlami siedząc|DB|Pochyl tułów nad udami i rozłóż ramiona.~Seated Bent-Over Rear Delt Raise",
        "ex125|Odwrotne rozpiętki na bramie|CABLE|Rozsuń uchwyty skrzyżowanych linek na boki.~Cable Rear Delt Fly",
        "ex413|Unoszenie ramion bokiem z gumą|BAND|Stań na gumie i unieś ramiona na boki.~Lateral Raise - With Bands|REPS",
        "ex295|Unoszenie talerza przed siebie|OTHER|Chwyć talerz oburącz i unieś przed klatkę.~Front Plate Raise"
    )
    group(BICEPS,
        "ex182|Uginanie przedramienia w podporze o udo|DB|Oprzyj ramię o wewnętrzną stronę uda i unieś hantel.~Concentration Curls",
        "ex115|Uginanie młotkowe z liną na wyciągu|CABLE|Chwyć końce liny neutralnie i zegnij łokcie.~Cable Hammer Curls - Rope Attachment",
        "ex561|Uginanie przedramion ze sztangą na modlitewniku|BAR|Oprzyj ramiona o poduszkę i unieś gryf.~Preacher Curl",
        "ex885|Uginanie Zottmana|DB|Unieś hantle podchwytem i opuść nachwytem.~Zottman Curl",
        "ex347|Uginanie młotkowe na ławce skośnej|DB|Utrzymuj neutralny chwyt i zegnij łokcie.~Incline Hammer Curls",
        "ex639|Uginanie przedramion z hantlami siedząc|DB|W siadzie unieś hantle w stronę barków.~Seated Dumbbell Curl"
    )
    group(TRICEPS,
        "ex71|Pompki w podporze tyłem na ławce|BODY|Oprzyj dłonie za sobą na ławce i zegnij łokcie.~Bench Dips",
        "ex209|Wyciskanie na triceps siedząc na maszynie|MACHINE|Usiądź stabilnie i chwyć uchwyty po bokach. Trzymaj łokcie blisko tułowia. Dociśnij uchwyty w dół, prostując łokcie. Powoli wróć do pozycji początkowej.~Pompki na maszynie siedząc dipy na maszynie seated dip machine triceps press tricep press down dociskanie uchwytów w dół wypychanie w dół wyciskanie w dół maszyna siedząco tricepsa siedzać",
        "ex467|Prostowanie przedramion na maszynie z podparciem ramion|MACHINE|Usiądź z ramionami na poduszkach. Wyprostuj łokcie, prowadząc uchwyty do przodu. Powoli ugnij łokcie bez odrywania ramion.~Machine Triceps Extension triceps na modlitewniku siedząc",
        "ex123|Prostowanie przedramienia jednorącz na wyciągu górnym|CABLE|Złap pojedynczy uchwyt podchwytem. Trzymając łokieć przy boku, wyprostuj przedramię w dół. Powoli wróć.~Cable One Arm Tricep Extension triceps wyciąg linka jedną ręką",
        "ex599|Prostowanie przedramion na wyciągu podchwytem|CABLE|Złap drążek podchwytem, ustaw łokcie przy bokach i wyprostuj przedramiona w dół. Kontroluj powrót drążka.~Reverse Grip Triceps Pushdown podchwyt",
        "ex711|Wyciskanie wąsko na maszynie Smitha|MACHINE|Połóż się na ławce. Złap gryf mniej więcej na szerokość barków. Opuść go do klatki z łokciami blisko tułowia i wyciśnij w górę.~Smith Machine Close Grip Bench Press wąski chwyt triceps",
        "ex127|Prostowanie przedramion nad głową z liną|CABLE|Ustaw się tyłem do wyciągu i wyprostuj łokcie nad głową.~Cable Rope Overhead Triceps Extension",
        "ex835|Prostowanie przedramienia z hantlem w opadzie|DB|Zatrzymaj ramię przy tułowiu i wyprostuj łokieć.~Tricep Dumbbell Kickback",
        "ex449|Wyciskanie francuskie hantli leżąc|DB|Opuść hantle po bokach głowy i wyprostuj łokcie.~Lying Dumbbell Tricep Extension",
        "ex840|Prostowanie przedramion z uchwytem V|CABLE|Dociśnij uchwyt w dół bez przesuwania ramion.~Triceps Pushdown - V-Bar Attachment"
    )
    group(FOREARMS,
        "ex537|Uginanie nadgarstków ze sztangą podchwytem|BAR|Oprzyj przedramiona i unieś gryf ruchem nadgarstków.~Palms-Up Barbell Wrist Curl Over A Bench",
        "ex641|Prostowanie nadgarstków z hantlami|DB|Trzymaj hantle nachwytem i unieś grzbiety dłoni.~Seated Dumbbell Palms-Down Wrist Curl"
    )
    group(QUADS,
        "ex248|Przysiad z hantlami|DB|Trzymając hantle po bokach, zejdź do przysiadu.~Dumbbell Squat",
        "ex55|Wykroki ze sztangą|BAR|Z gryfem na plecach wykonaj krok w przód i zegnij kolana.~Barbell Lunge",
        "ex241|Zakroki z hantlami|DB|Cofnij stopę, opuść kolano i wróć do stania.~Dumbbell Rear Lunge",
        "ex96|Wykroki chodzone|BODY|Wykonuj naprzemienne wykroki, przemieszczając się do przodu.~Bodyweight Walking Lunge",
        "ex102|Przysiad do skrzyni|BAR|Cofnij biodra do skrzyni i wstań.~Box Squat",
        "ex284|Przysiad z wyskokiem|BODY|Z przysiadu wyskocz i wyląduj na ugiętych nogach.~Freehand Jump Squat",
        "ex690|Prostowanie jednej nogi na maszynie|MACHINE|Unieś wałek, prostując jedno kolano.~Single-Leg Leg Extension",
        "ex884|Przysiad Zerchera|BAR|Przytrzymaj gryf w zgięciach łokci podczas przysiadu.~Zercher Squats"
    )
    group(HAMSTRINGS,
        "ex777|Uginanie nogi na maszynie stojąc|MACHINE|Zegnij kolano, przyciągając wałek do pośladka.~Standing Leg Curl",
        "ex381|Martwy ciąg na jednej nodze z kettlebell|KB|Pochyl tułów i wyciągnij wolną nogę w tył.~Kettlebell One-Legged Deadlift",
        "ex35|Uginanie nóg na piłce|OTHER|Leżąc z uniesionymi biodrami, przyciągnij piłkę piętami.~Ball Leg Curl|REPS"
    )
    group(GLUTES,
        "ex49|Most biodrowy ze sztangą|BAR|Z plecami na podłodze wyprostuj biodra, unosząc sztangę.~Barbell Glute Bridge",
        "ex694|Most biodrowy na jednej nodze|BODY|Oprzyj jedną stopę o podłoże i unieś biodra.~Single Leg Glute Bridge",
        "ex566|Przeciąganie liny między nogami|CABLE|Stań tyłem do wyciągu i wyprostuj biodra, trzymając linę między nogami.~Pull Through"
    )
    group(CALVES,
        "ex137|Wspięcia na palce na suwnicy|MACHINE|Odepchnij platformę przodostopiem, poruszając stawami skokowymi.~Calf Press On The Leg Press Machine",
        "ex763|Wspięcia na palce z hantlami|DB|Z hantlami po bokach unieś pięty i powoli je opuść.~Standing Dumbbell Calf Raise"
    )
    group(CORE,
        "ex533|Wyciskanie Pallofa|CABLE|Stań bokiem do wyciągu i wypchnij uchwyt przed klatkę, utrzymując tułów nieruchomo.~Pallof Press",
        "ex595|Odwrotne spięcia brzucha|BODY|Przyciągnij kolana do tułowia i podwiń miednicę.~Reverse Crunch",
        "ex7|Rowerek w leżeniu|BODY|Zbliżaj na zmianę łokieć do przeciwnego kolana.~Air Bike",
        "ex397|Unoszenie kolan w podporze na poręczach|BODY|Z podporu na przedramionach unieś kolana do klatki.~Knee/Hip Raise On Parallel Bars",
        "ex2|Spięcia brzucha na maszynie|MACHINE|Zbliż klatkę do miednicy przeciw oporowi maszyny.~Ab Crunch Machine"
    )
    group(FULL,
        "ex505|Wymach kettlebell jednorącz|KB|Nadaj odważnikowi pęd wyprostem bioder, trzymając go jedną ręką.~One-Arm Kettlebell Swings",
        "ex226|Zarzut hantli|DB|Przenieś hantle do barków dynamicznym wyprostem bioder.~Dumbbell Clean",
        "ex68|Fale z linami treningowymi|OTHER|Naprzemiennie unoś i opuszczaj końce lin.~Battling Ropes|TIME",
        "ex373|Pajacyki|BODY|Rozskocz się na boki, unosząc ramiona nad głowę.~Jumping Jacks",
        "ex100|Wskoki na skrzynię|OTHER|Wskocz obunóż na skrzynię i wyprostuj nogi.~Box Jump (Multiple Response)|REPS"
    )
    group(Muscle.CARDIO,
        "ex585|Rower poziomy|MACHINE|Zapisz dystans i czas jazdy w pozycji półleżącej.~Recumbent Bike|CARDIO",
        "ex269|Rower powietrzny|MACHINE|Pracuj jednocześnie nogami i ramionami. Zmierz czas.~Fan Bike|TIME",
        "ex858|Marsz na bieżni|MACHINE|Zapisz przebyty dystans i czas marszu.~Walking, Treadmill|CARDIO",
        "ex821|Pływanie stylem grzbietowym|OTHER|Zapisz czas i dystans przepłynięty na plecach.~Swimming, Backstroke|CARDIO",
        "ex822|Pływanie stylem klasycznym|OTHER|Zapisz dystans i czas pływania żabką.~Swimming, Breaststroke|CARDIO"
    )
}.also { entries ->
    check(entries.distinctBy { it.id }.size == entries.size) { "Powtórzony identyfikator ćwiczenia" }
    check(entries.distinctBy { it.name.searchKey() }.size == entries.size) { "Powtórzona nazwa ćwiczenia" }
}.associateBy { it.id }

fun starterPlans(): List<Workout> {
    fun plan(id: String, name: String, vararg items: Pair<String, Int>, folder: String = "Push / Pull / Legs") =
        Workout(name, id, items.map { (ex, count) ->
            Block(ex, List(3) { Entry(reps = count.toString()) }, key = "$id-$ex")
        }, folder = folder)
    return listOf(
        plan("push", "Push", "bench" to 8, "incline" to 10, "shoulder" to 10, "lateral" to 12, "rope" to 12),
        plan("pull", "Pull", "lat" to 10, "row" to 8, "seated" to 10, "face" to 12, "hammer" to 10),
        plan("lower", "Legs", "squat" to 8, "rdl" to 10, "press" to 10, "legcurl" to 12, "calf" to 15),
        plan("fbw", "Całe ciało", "squat" to 8, "dbbench" to 10, "dbrow" to 10, "ohp" to 8, "plank" to 45, folder = "FBW"),
        plan("home", "Trening w domu", "airsquat" to 12, "pushup" to 10, "reverseleg" to 12, "bridge" to 12, "plank" to 30, folder = "Bez sprzętu"),
        plan("core", "Brzuch", "bug" to 10, "crunch" to 15, "lying" to 12, "side" to 30, folder = "Bez sprzętu")
    )
}
