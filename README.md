# AUTORYNEK — Minecraft 1.21.4 Fabric

Projekt źródłowy moda z transparentnym, lokalnym szkieletem zapisu wysłanych wiadomości i komend. Nie przechwytuje niewysłanego tekstu ani nie przesyła danych do sieci.

## Wymagania
- Minecraft 1.21.4
- Fabric Loader
- Fabric API
- Java 21

## GitHub Actions
Workflow powinien używać JDK 21 i uruchamiać `./gradlew build` (lub `gradle build`, jeśli projekt nie zawiera wrappera).

Gotowy plik JAR będzie w `build/libs/`.

## Log
`autorynek-chat-log.txt` w katalogu Minecrafta. Zapis w tej wersji jest domyślnie wyłączony (`LOGGING_ENABLED = false`).
