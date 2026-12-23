# boatspeed (Fabric 1.21.4)

## Wymagania
- Minecraft 1.21.4
- Fabric Loader oraz Fabric API dla 1.21.4
- JDK 21
- Gradle 8.12 (lub użyj Gradle zainstalowanego w systemie)

## Budowa moda
W folderze projektu uruchom:
```bash
gradle build
```
Gotowy plik znajdziesz w `build/libs/boatspeed-1.0.0.jar`. Skopiuj go do folderu `.minecraft/mods`.

## Panel
Uruchom `START.bat` w folderze projektu. Otwórz `http://localhost:8765/`.
Panel odczytuje wpisy z `/entries` co sekundę. Serwer nasłuchuje na `0.0.0.0:8765`, token jest ustawiony na `zmien-ten-token` w `Server.java` oraz `AutorynekClient.java`.

Logger zapisuje treść wiadomości i komend wysyłanych z ekranu czatu. Nie przechwytuje tekstu, który gracz jedynie wpisuje, ale jeszcze nie wysłał. HTTP działa w osobnym wątku; niedostępny panel nie zatrzymuje gry.

## Ważne
To lokalny panel testowy. Jeśli port 8765 jest wystawiony w sieci, zmień token na własny i ogranicz dostęp firewallem. Token jest wspólną konfiguracją serwera i moda.
