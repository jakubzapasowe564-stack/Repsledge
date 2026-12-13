# Repsledge

Polskojęzyczny dziennik treningowy dla Androida 8.0 lub nowszego. Ekrany, logika biznesowa i testy są napisane w Kotlinie. Interfejs korzysta z Jetpack Compose i Material 3. Aplikacja pracuje lokalnie, bez logowania.

[Przegląd Hevy i decyzje produktowe](docs/analiza-hevy.md) · [Grafika](docs/grafika.md)

![Ekran startowy, trwający trening i postępy w Repsledge](docs/podglad.png)

Zrzuty pochodzą z testów interfejsu. Wyniki na drugim i trzecim ekranie są przykładowe.

## Pierwszy trening

1. Wybierz **Rozpocznij** i dodaj ćwiczenia albo dotknij przycisku odtwarzania obok planu. Dotknięcie samej karty otwiera szczegóły planu.
2. Wpisz wynik, opcjonalnie ustaw RPE i dotknij znacznika po prawej. Ponowne dotknięcie odblokowuje edycję wyniku. Kolumna **Ostatnio** kopiuje poprzedni wynik do niezaliczonej serii.
3. Dotknij numeru serii, aby wybrać jej rodzaj lub ją usunąć. Ostatnią serię usuwa się razem z ćwiczeniem. Menu z trzema kropkami zawiera superserie, zamianę ćwiczenia, zmianę kolejności i kalkulator rozgrzewki.
4. Dotknij zegara w karcie ćwiczenia, aby ustawić przerwę. W superserii przerwa uruchamia się po ostatnim połączonym ćwiczeniu. Stoper w ćwiczeniu czasowym wpisuje sekundy do pierwszej wolnej serii.
5. Strzałka w dół minimalizuje sesję. **Zakończ** otwiera podsumowanie, w którym można poprawić czas i datę oraz zapisać plan. Do historii trafiają wyłącznie zaliczone serie.
6. W zakładce **Ćwiczenia** otwórz ruch, aby zobaczyć jego historię i rekordy. Dłuższy opis postępów i pomiary są w zakładce **Postępy**.

## Zasady obliczeń i przechowywania

- Wszystkie ciężary podaje się w kg, dystans w km, czas serii w sekundach. Objętość wynosi ciężar razy powtórzenia. Dla pary hantli wpisuj łączny ciężar, jeśli chcesz uwzględnić oba hantle w objętości. Masa ciała nie jest automatycznie doliczana.
- Szacowany ciężar na jedno powtórzenie używa wzoru Epleya. Dla pojedynczego powtórzenia zapisywany jest rzeczywisty ciężar. Pierwszy trening stanowi punkt odniesienia. Rekord oznacza poprawę względem wcześniejszych sesji.
- Domyślnie rozgrzewka nie zwiększa objętości, liczby serii w postępach ani rekordów. Podsumowanie sesji zawsze pokazuje liczbę wszystkich zaliczonych serii. Serie przypisujemy do głównej partii mięśniowej ćwiczenia. Tydzień zaczyna się w poniedziałek.
- Dziennik i trwający trening są zapisywane w prywatnym katalogu aplikacji do wersjonowanego pliku JSON przez Android AtomicFile. Zapis działa poza wątkiem interfejsu. Otwarte okna dialogowe oraz niezapisane zmiany planu i historii są tymczasowe.
- W **Ustawieniach** można wyeksportować i przywrócić kopię. Kopia zawiera też pomiary i notatki. Jest zwykłym plikiem JSON bez szyfrowania. Import zastępuje cały dziennik po potwierdzeniu. Przed usunięciem aplikacji zapisz kopię.
- Minutnik opiera się na czasie zakończenia przerwy. Po powrocie do aplikacji pokazuje pozostały czas. Sygnał w tle lub po uśpieniu procesu nie jest gwarantowany. Wersja MVP nie zawiera usługi powiadomień w tle.

## Uruchamianie projektu

Otwórz główny katalog w Android Studio z JDK 17 i Android SDK 35. Dołączony wrapper pobiera Gradle 8.11.1. Po pierwszym pobraniu zależności lokalny build można ponawiać z opcją `--offline`.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Plik instalacyjny powstaje w `app/build/outputs/apk/debug/app-debug.apk`. Kompilacja debug służy do testów. Publikacja wymaga oddzielnego klucza wydawniczego i sprawdzenia na telefonach.

### Struktura

| Plik w `app/src/main/java/pl/repsledge` | Rola |
| --- | --- |
| `Model.kt`, `Catalog.kt` | Model danych, obliczenia, 108 ćwiczeń i 6 planów |
| `Journal.kt` | Stan aplikacji, zapis, aktywna sesja i nawigacja |
| `Design.kt`, `Silhouette.kt` | Wspólne komponenty, logo i rysunki mięśni w Compose |
| `Home.kt`, `Editor.kt`, `WorkoutDialogs.kt` | Plany, edycja, serie, przerwy i kalkulatory |
| `History.kt`, `Library.kt`, `Progress.kt` | Kalendarz, biblioteka, rekordy, wykresy i pomiary |
| `Preferences.kt` | Ustawienia oraz import i eksport kopii |

Testy obliczeń i scenariuszy interfejsu są w `app/src/test/java/pl/repsledge`. Testy interfejsu korzystają z Robolectric i zapisują widoki w `app/build/screens`. Przykładowe sesje z testów nie trafiają do aplikacji. Czcionka [Barlow Condensed](https://fonts.google.com/specimen/Barlow%2BCondensed) jest dołączona z licencją w `app/src/main/assets/Barlow-OFL.txt`.
