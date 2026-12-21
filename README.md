# FireStarEvent – świąteczny event FIRESTAR.PL

Wymagania: Paper 1.21.4 lub nowszy, Java 21, Multiverse-Core (świat `eventswiateczny`), LuckPerms.

## Budowanie pliku .jar
- Na komputerze z Javą 21 i Mavenem: `mvn -f plugin/pom.xml package` → `plugin/target/FireStarEvent-1.0.0.jar`
- Bez instalowania czegokolwiek: wrzuć zawartość tego folderu (razem z `.github`) do prywatnego
  repozytorium GitHub → zakładka Actions → „Buduj plugin” → pobierz artefakt `FireStarEvent-jar`.

## Instalacja
1. Wrzuć jar do `plugins/`, uruchom serwer.
2. W `plugins/FireStarEvent/config.yml` ustaw `resourcepack.adres` (publiczne IP) i otwórz port 8123,
   albo wpisz w `resourcepack.url` własny bezpośredni link do paczki. Potem zrestartuj serwer.
3. `/event spawn dodaj elf|renifer|balwanek`, `/event start`.
4. `/event skrzynka postaw slodyczy|mikolaj`, `/event podglad slodyczy|mikolaj`.
5. `/event admin` → skrzynka → trzymając przedmiot w ręce kliknij „Dodaj nagrodę”.
   Skrzynki są celowo puste.

## Lista kontrolna pierwszego testu
- Czy moby i skrzynie stoją przodem (jeśli nie: `obrot-modeli: 0`).
- Czy tła GUI są równo ze slotami.
- Czy animacje kończyn i wieka wyglądają poprawnie.
- Czy `/event` nie koliduje z komendą Twojego dotychczasowego pluginu.

## Zmiana grafik
`cd tools && python3 build_pack.py` (wymaga Pillow) generuje paczkę od nowa i podmienia ją w pluginie.
