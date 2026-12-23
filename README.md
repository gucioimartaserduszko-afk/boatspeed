# BoatSpeed — Fabric Minecraft 1.21.4

Ten projekt zawiera wyłącznie mod BoatSpeed (GUI, zapis trasy, Follow, HUD i renderer) oraz pliki Gradle/GitHub Actions do budowania moda.

## Budowanie
GitHub: wrzuć zawartość repozytorium, otwórz Actions → Build BoatSpeed → Run workflow. Plik JAR będzie w artefakcie `boatspeed-jar`.
Lokalnie: `gradle build`; JAR znajdziesz w `build/libs/boatspeed-1.0.0.jar`.
Skopiuj JAR do `.minecraft/mods`. Wymagane Minecraft 1.21.4, Fabric Loader, Fabric API i Java 21.
