package pl.repsledge

import pl.repsledge.Gear.*
import pl.repsledge.Kind.*
import pl.repsledge.Muscle.*
import java.text.Normalizer

fun String.searchKey(): String = Normalizer.normalize(lowercase().replace('ł','l'), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}"), "")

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
        "incline|Wyciskanie hantli na skosie|DB|Na ławce skośnej wyciśnij hantle znad górnej części klatki.~incline press",
        "incbar|Wyciskanie sztangi na skosie|BAR|Opuść gryf w kierunku górnej części klatki i wyciśnij go.~incline barbell",
        "decline|Wyciskanie na skosie ujemnym|BAR|Na ławce z ujemnym skosem prowadź gryf nad dolną częścią klatki.",
        "fly|Rozpiętki z hantlami|DB|Rozłóż ręce szeroko z lekko ugiętymi łokciami i zbliż hantle po łuku.~flyes",
        "crossover|Rozpiętki na bramie|CABLE|Połącz uchwyty przed klatką, zachowując kąt w łokciach.~cable fly crossover",
        "pec|Rozpiętki na maszynie|MACHINE|Zbliż ramiona maszyny przed mostkiem.~pec deck butterfly",
        "chestpress|Wyciskanie na maszynie|MACHINE|Oprzyj plecy i odepchnij uchwyty od klatki.~chest press",
        "pushup|Pompki|BODY|Opuść klatkę między dłonie i odepchnij się od podłoża.~push up",
        "kneepush|Pompki na kolanach|BODY|Utrzymuj linię od kolan do barków i zegnij łokcie.",
        "widepush|Pompki szerokie|BODY|Rozstaw dłonie szerzej niż barki i opuść klatkę."
    )
    group(BACK,
        "dead|Martwy ciąg|BAR|Wyprostuj biodra i kolana, prowadząc gryf blisko nóg.~deadlift",
        "pullup|Podciąganie nachwytem|BODY|Z pełnego zwisu przyciągnij klatkę w stronę drążka.~pull up",
        "chin|Podciąganie podchwytem|BODY|Z dłońmi skierowanymi do siebie podciągnij się do drążka.~chin up",
        "wpull|Podciąganie z obciążeniem|OTHER|Podciągnij się na drążku. Wpisz tylko dodatkowy ciężar.~weighted pull up",
        "lat|Ściąganie drążka wyciągu|CABLE|Ściągnij drążek do górnej części klatki, kierując łokcie w dół.~lat pulldown",
        "vlat|Ściąganie uchwytu neutralnie|CABLE|Przyciągnij wąski uchwyt wyciągu górnego do klatki.",
        "row|Wiosłowanie sztangą|BAR|W opadzie tułowia przyciągaj sztangę do brzucha.~barbell row",
        "dbrow|Wiosłowanie hantlem|DB|Oprzyj jedną dłoń na ławce i prowadź drugi łokieć do biodra.~dumbbell row",
        "seated|Wiosłowanie na wyciągu|CABLE|Przyciągnij uchwyt do tułowia i powoli wyprostuj ramiona.~seated cable row",
        "mrow|Wiosłowanie na maszynie|MACHINE|Oprzyj klatkę o poduszkę i cofnij łokcie.",
        "tbar|Wiosłowanie końcem sztangi|BAR|Przyciągnij obciążony koniec gryfu do klatki.~t-bar row",
        "pullover|Ściąganie prostymi ramionami|CABLE|Przenieś uchwyt od wysokości głowy do ud.~pullover",
        "shrug|Szrugsy z hantlami|DB|Unieś barki w kierunku uszu i opuść je.~kaptury shrugs",
        "extension|Prostowanie tułowia|BODY|Na ławce rzymskiej unieś tułów do linii nóg.~hyperextension",
        "bandrow|Wiosłowanie z gumą|BAND|Przyciągnij końce gumy do boków tułowia.|REPS"
    )
    group(SHOULDERS,
        "ohp|Wyciskanie żołnierskie|BAR|W pozycji stojącej wyciśnij sztangę znad klatki nad głowę.~overhead press ohp",
        "shoulder|Wyciskanie hantli siedząc|DB|Zacznij z hantlami przy barkach, unieś je nad głowę.~shoulder press",
        "arnold|Arnoldki|DB|Obróć nadgarstki w trakcie wyciskania hantli nad głowę.~arnold press",
        "lateral|Unoszenie hantli bokiem|DB|Unieś lekko ugięte ramiona na boki do wysokości barków.~lateral raise",
        "cablelat|Unoszenie ramienia na wyciągu|CABLE|Pociągnij dolny uchwyt na bok, prowadząc łokieć w górę.",
        "front|Unoszenie hantli w przód|DB|Unieś hantle przed sobą do wysokości ramion.",
        "face|Przyciąganie liny do twarzy|CABLE|Cofnij łokcie szeroko i rozdziel końce liny przy twarzy.~face pull",
        "reverse|Odwrotne rozpiętki|MACHINE|Opierając klatkę o oparcie, rozsuń uchwyty na boki.~rear delt",
        "rear|Odwodzenie w opadzie|DB|W opadzie tułowia unieś hantle na boki.",
        "bandpull|Rozciąganie gumy|BAND|Rozciągnij gumę przed klatką, rozsuwając dłonie.~pull apart|REPS",
        "pike|Pompki w pozycji pike|BODY|Z biodrami wysoko ugnij ręce i zbliż głowę do podłogi."
    )
    group(BICEPS,
        "curl|Uginanie ramion ze sztangą|BAR|Ugnij łokcie, utrzymując ramiona przy tułowiu.~barbell curl",
        "dbcurl|Uginanie ramion z hantlami|DB|Unoś hantle do barków, obracając dłonie do siebie.~biceps curl",
        "hammer|Uginanie młotkowe|DB|Utrzymuj dłonie skierowane do siebie przez cały ruch.~hammer curl",
        "ez|Uginanie ze sztangą łamaną|BAR|Chwyć zagięte odcinki gryfu i zegnij łokcie.~ez curl",
        "preacher|Uginanie na modlitewniku|MACHINE|Oprzyj ramiona na poduszce i unieś uchwyty.~preacher curl",
        "inclcurl|Uginanie na ławce skośnej|DB|Z ramionami opuszczonymi za tułowiem zegnij łokcie.",
        "ccurl|Uginanie na wyciągu|CABLE|Przyciągnij dolny uchwyt do barków."
    )
    group(TRICEPS,
        "rope|Prostowanie ramion z liną|CABLE|Wyprostuj łokcie, rozdzielając końce liny przy udach.~rope pushdown",
        "pushdown|Prostowanie na wyciągu|CABLE|Dociśnij drążek w dół, utrzymując łokcie przy bokach.~triceps pushdown",
        "skull|Wyciskanie francuskie|BAR|Leżąc, zegnij łokcie i przenieś gryf za czoło.~skull crusher",
        "over|Prostowanie hantla zza głowy|DB|Unieś hantel zza głowy poprzez wyprost łokci.",
        "close|Wyciskanie wąsko|BAR|Wyciśnij sztangę leżąc z dłońmi na szerokość barków.~close grip",
        "dip|Pompki na poręczach|BODY|Ugnij łokcie, opuść tułów i wróć do podporu.~dips dipy",
        "wdip|Dipy z obciążeniem|OTHER|Wykonaj pompkę na poręczach. Wpisz tylko dodatkowy ciężar.",
        "diamond|Pompki diamentowe|BODY|Ustaw dłonie blisko siebie pod mostkiem i wykonaj pompkę."
    )
    group(FOREARMS,
        "wrist|Uginanie nadgarstków|DB|Oprzyj przedramiona na udach i zegnij nadgarstki.",
        "revcur|Uginanie nachwytem|BAR|Z grzbietami dłoni do góry unieś gryf.",
        "hang|Zwis na drążku|BODY|Zmierz czas utrzymania chwytu na drążku.~dead hang|TIME"
    )
    group(QUADS,
        "squat|Przysiad ze sztangą|BAR|Ze sztangą na plecach zegnij biodra i kolana, następnie wstań.~back squat",
        "fsquat|Przysiad przedni|BAR|Utrzymaj sztangę z przodu na barkach podczas przysiadu.~front squat",
        "goblet|Przysiad goblet|KB|Trzymaj odważnik blisko klatki i zejdź do przysiadu.",
        "hack|Hack przysiad|MACHINE|Oprzyj plecy o platformę i ugnij kolana.~hack squat",
        "smith|Przysiad na maszynie Smitha|MACHINE|Wykonaj przysiad z gryfem prowadzonym po szynach.",
        "press|Wypychanie na suwnicy|MACHINE|Ugnij kolana i odepchnij platformę stopami.~leg press",
        "legs|Prostowanie nóg na maszynie|MACHINE|Unieś wałek poprzez wyprost kolan.~leg extension",
        "bulgarian|Przysiad bułgarski|DB|Tylną stopę oprzyj na ławce. Ugnij przednią nogę i wstań.~split squat",
        "lunge|Wykroki z hantlami|DB|Zrób krok w przód i opuść tylne kolano.~lunges",
        "airsquat|Przysiady|BODY|Cofnij biodra, ugnij kolana i wróć do stania.~air squat",
        "reverseleg|Zakroki|BODY|Cofnij jedną stopę i zegnij oba kolana.",
        "wall|Krzesełko przy ścianie|BODY|Oprzyj plecy o ścianę i utrzymaj pozycję z ugiętymi kolanami.~wall sit|TIME"
    )
    group(HAMSTRINGS,
        "rdl|Rumuński martwy ciąg|BAR|Cofnij biodra, przesuwając gryf wzdłuż nóg, i wróć do stania.~rdl romanian deadlift",
        "dbrdl|Martwy ciąg z hantlami|DB|Cofnij biodra i opuść hantle wzdłuż ud.",
        "legcurl|Uginanie nóg leżąc|MACHINE|Zegnij kolana, prowadząc wałek w kierunku pośladków.~leg curl",
        "sittingcurl|Uginanie nóg siedząc|MACHINE|Wciśnij wałek pod siedzisko poprzez zgięcie kolan.",
        "gm|Dzień dobry|BAR|Ze sztangą na barkach pochyl tułów, cofając biodra.~good morning"
    )
    group(GLUTES,
        "hip|Hip thrust|BAR|Oprzyj plecy o ławkę i unieś biodra ze sztangą.~wypychanie bioder",
        "bridge|Most biodrowy|BODY|Leżąc na plecach ze zgiętymi nogami unieś biodra.~glute bridge",
        "abduct|Odwodzenie nóg|MACHINE|Rozsuń kolana na boki, naciskając na poduszki.~abduction",
        "kick|Prostowanie nogi na wyciągu|CABLE|Z paskiem wokół kostki przenieś nogę do tyłu.~kickback",
        "sumo|Martwy ciąg sumo|BAR|Rozstaw stopy szeroko, chwyć gryf między kolanami i wstań.",
        "step|Wejścia na podest|DB|Postaw stopę na podwyższeniu i przenieś na nią ciężar ciała.~step up",
        "bandwalk|Chód bokiem z gumą|BAND|Wykonuj kroki na boki, utrzymując napięcie gumy.~monster walk|REPS"
    )
    group(CALVES,
        "calf|Wspięcia na palce stojąc|MACHINE|Unieś pięty i powoli je opuść.~calf raise",
        "calfseat|Wspięcia na palce siedząc|MACHINE|Ze zgiętymi kolanami unieś pięty, podnosząc poduszki.",
        "calfbw|Wspięcia na palce|BODY|Stań na palcach, a następnie opuść pięty."
    )
    group(CORE,
        "plank|Deska|BODY|Oprzyj się na przedramionach i utrzymaj tułów w linii z nogami.~plank|TIME",
        "side|Deska bokiem|BODY|Utrzymaj pozycję boczną na przedramieniu i stopach.~side plank|TIME",
        "crunch|Spięcia brzucha|BODY|Leżąc na plecach, unieś łopatki nad podłoże.~brzuszki crunch",
        "ccrunch|Spięcia na wyciągu|CABLE|W klęku zbliż żebra do bioder, trzymając linę przy głowie.~allahy",
        "raise|Unoszenie nóg w zwisie|BODY|Zawiśnij na drążku i unieś nogi przed siebie.",
        "lying|Unoszenie nóg leżąc|BODY|Unieś nogi z pozycji leżącej i powoli je opuść.",
        "twist|Skręty tułowia|DB|W siadzie przenoś hantel z jednej strony tułowia na drugą.~russian twist",
        "wheel|Kółko do brzucha|OTHER|W klęku przetocz kółko przed siebie i wróć.~ab wheel|REPS",
        "bug|Martwy robak|BODY|Leżąc na plecach wyprostuj przeciwną rękę i nogę.~dead bug",
        "climb|Bieg w podporze|BODY|Naprzemiennie przyciągaj kolana do klatki w podporze.~mountain climbers|TIME"
    )
    group(FULL,
        "swing|Wymachy kettlebell|KB|Przenieś odważnik między nogami i nadaj mu ruch wyprostem bioder.~swing",
        "burpee|Burpees|BODY|Z podporu przejdź do przysiadu i wyskoku.~padnij powstań",
        "farmer|Spacer farmera|DB|Idź z ciężarem w każdej dłoni. Zmierz czas przejścia.~farmer walk|TIME",
        "clean|Zarzut sztangi|BAR|Przenieś sztangę z podłogi na przednią część barków.~power clean",
        "thruster|Przysiad z wyciskaniem|DB|Połącz wstawanie z przysiadu z wyciskaniem hantli nad głowę.~thruster"
    )
    group(Muscle.CARDIO,
        "run|Bieganie|OTHER|Zapisz dystans w kilometrach i czas biegu w sekundach.~running bieg|CARDIO",
        "tread|Bieżnia|MACHINE|Przepisz dystans i czas z wyświetlacza bieżni.~treadmill|CARDIO",
        "bike|Rower|OTHER|Zapisz dystans przejazdu i czas jazdy.~cycling|CARDIO",
        "bikein|Rower stacjonarny|MACHINE|Wpisz dystans i czas z licznika roweru.|CARDIO",
        "erg|Ergometr wioślarski|MACHINE|Zapisz dystans w kilometrach i czas wiosłowania.~wioślarz|CARDIO",
        "walk|Marsz|OTHER|Zanotuj długość trasy i czas spaceru.~spacer|CARDIO",
        "elliptic|Orbitrek|MACHINE|Zanotuj czas pracy na orbitreku.|TIME",
        "swim|Pływanie|OTHER|Zapisz przepłynięty dystans w kilometrach i czas.~basen|CARDIO",
        "jump|Skakanka|OTHER|Zapisz czas skakania w sekundach.|TIME",
        "stairs|Schody|MACHINE|Zapisz czas wchodzenia na schody.|TIME"
    )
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
