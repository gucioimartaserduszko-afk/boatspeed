# AUTORYNEK LIVE — Minecraft Fabric 1.21.4

Ten projekt automatycznie wysyła do panelu **wiadomości i komendy, które gracz faktycznie wyśle**. Nie przechwytuje tekstu niewysłanego. Mod pokazuje widoczne powiadomienie, że udostępnianie jest aktywne.

## Uruchom panel
Wymagany Python 3:
`python panel/server.py`
Panel będzie pod `http://localhost:8765`.

## Konfiguracja moda
W `mod/src/main/java/pl/autorynek/AutorynekClient.java` ustaw:
- `PANEL_URL` na adres panelu, np. `http://IP_KOMPUTERA:8765/log`
- `TOKEN` na własny sekret

W `panel/server.py` ustaw taki sam `TOKEN`. Nie wystawiaj panelu do Internetu bez dodatkowych zabezpieczeń. W sieci lokalnej może być potrzebne zezwolenie zapory na port 8765.

## Build
Java 21 + Fabric Loader + Fabric API. W katalogu `mod` uruchom `gradle build`; JAR będzie w `mod/build/libs/`.

## Uwaga
To projekt źródłowy, nie skompilowany JAR. Działa tylko wtedy, gdy komputer z panelem jest osiągalny z komputera gracza i adres/token zostały ustawione. Udostępnianie powinno być jawne i za zgodą osoby grającej.
