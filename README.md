# AUTORYNEK — Fabric Minecraft 1.21.4

Transparentny, lokalny szkielet moda. Zapisuje tylko wiadomości i komendy, które gracz faktycznie wyśle. Nie przechwytuje niewysłanego tekstu i nie przesyła danych przez Internet.

## Wymagania
Minecraft 1.21.4, Fabric Loader, Fabric API oraz Java 21.

## Budowanie
W katalogu projektu uruchom:
- Windows: `gradlew.bat build`
- Linux/macOS: `./gradlew build`

JAR znajdziesz w `build/libs/`.

## Log
Plik `autorynek-chat-log.txt` powstaje w katalogu Minecrafta, gdy zapis zostanie włączony w kodzie (`loggingEnabled = true`).

## Prywatność
To źródłowy szkielet, nie gotowy skompilowany mod. Nie ma zdalnego panelu ani wysyłania logów. Zdalne udostępnianie wymaga osobnego, jawnego serwera i zgody gracza.
