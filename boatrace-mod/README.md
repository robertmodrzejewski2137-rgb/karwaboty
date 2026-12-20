# Boat Race Autopilot (Fabric 1.21.4)

Kliencki mod: lodka sama jedzie po lodzie. Dziala razem z Sodium (brak mixinow, brak ingerencji w render).

## Uzycie
1. Wsiadz do lodki na torze z lodu (ice / packed ice / blue ice).
2. Stan na linii startu i nacisnij **B** -> **Ustaw start/mete tutaj**.
3. W tym samym menu kliknij **Start wyscigu**: autopilot rusza i jedzie 2 okrazenia (zmienisz w `RaceManager.TOTAL_LAPS`).
   Na ekranie (action bar) widac okrazenie i szacowane miejsce (zielone = top 3, czerwone = poza). Na mecie autopilot sam sie wylacza i pokazuje wynik.
   **Stop** przerywa wyscig.
4. **V** to szybki przelacznik autopilota ON/OFF bez wyscigu.
5. Trzymaj **S**, zeby chwilowo przejac sterowanie (hamulec).

Ograniczenie: pozycja jest szacowana tylko z lodek, ktore widzi Twoj klient (~128 blokow). Rywal, ktory
ukonczyl wyscig poza zasiegiem, nie zostanie policzony, wiec wynik na mecie moze byc zanizony.

Klawisze zmienisz w Ustawienia -> Sterowanie -> Boat Race.

## Budowanie
Wymagania: Java 21 i Gradle 8.12+ (https://gradle.org/install).

    gradle build

Gotowy plik: `build/libs/boatrace-1.0.0.jar` -> wrzuc do `mods/` razem z Fabric API i (opcjonalnie) Sodium.

### Bez instalowania czegokolwiek: GitHub Actions
1. Zaloz repozytorium na GitHubie i wrzuc do niego zawartosc tego folderu (razem z `.github`).
2. Wejdz w zakladke **Actions** -> workflow **Build mod** (uruchamia sie sam po pushu, albo "Run workflow").
3. Po zakonczeniu pobierz artefakt **boatrace-jar** - w srodku jest gotowy `.jar`.

## Jak dziala autopilot
Caly czas trzyma gaz. Co tick rzuca wachlarz 29 "szerokich" promieni (-84..+84 stopni; kazdy ma
trzy sondy: srodek i boki lodki) na 24-70 blokow w przod (dalej przy wiekszej predkosci).
Jedzie w strone najdalszego wolnego punktu, co sciaga zakrety (linia po wewnetrznej), a ocena
kazdego kata to najgorszy z trzech sasiednich katow, wiec trzyma margines od band.
Blue ice dostaje male premie, jazda prosto lekka preferencje, a sterowanie jest tlumione
predkoscia obrotu, zeby lodka nie zygzakowala.

Stale do dostrojenia (na gorze `AutoBoatInput.java`): `HALF_WIDTH` (margines od band),
`STRAIGHT_BIAS`, `RATE_DAMP`, `DEADZONE_DEG`, `HYSTERESIS_BONUS`.
