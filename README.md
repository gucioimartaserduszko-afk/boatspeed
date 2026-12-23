# Panel admina — czat i komendy na TWOIM serwerze

Co to jest i czego NIE robi:

- Ta wtyczka (`plugin/`) instalujesz **na swoim serwerze Minecraft** (folder `plugins/`),
  tak jak każdą inną wtyczkę (np. EssentialsX, LuckPerms).
- Loguje czat i komendy graczy, którzy **łączą się z tym serwerem** — czyli dokładnie
  to, co i tak trafia do `logs/latest.log` serwera. Nic więcej.
- Gracze **niczego nie instalują** u siebie. Nie działa na innych serwerach.
  Nie śledzi nikogo poza Twoim serwerem.

Jeśli chcesz śledzić konkretną osobę na dowolnym serwerze, do którego ona dołączy —
tego to narzędzie nie robi i taki projekt nie zostanie zbudowany.

## Jak uruchomić

### 1. Panel (na komputerze, gdzie stoi serwer)
1. W `panel/PanelServer.java` zmień `TOKEN` na własny, losowy ciąg znaków.
2. Skompiluj i uruchom (wymaga tylko Javy, bez żadnych zależności):
   ```
   cd panel
   javac PanelServer.java
   java PanelServer
   ```
3. Panel będzie dostępny pod `http://localhost:8765` (na komputerze serwera).

### 2. Wtyczka serwerowa
1. W `plugin/src/main/java/pl/autorynek/AutorynekServerPlugin.java` ustaw:
   - `TOKEN` — identyczny jak w `PanelServer.java`,
   - `PANEL_URL` — jeśli panel działa na tym samym komputerze co serwer, zostaw
     `http://localhost:8765/log`.
2. Zbuduj wtyczkę (wymaga Gradle i Javy 21):
   ```
   cd plugin
   gradle build
   ```
3. Gotowy plik `.jar` pojawi się w `plugin/build/libs/`. Wrzuć go do folderu
   `plugins/` na swoim serwerze Paper/Spigot i zrestartuj serwer.

### 3. Podgląd
Wejdź w przeglądarce na `http://localhost:8765` (lub adres LAN komputera serwera,
jeśli oglądasz panel z innego urządzenia w tej samej sieci). Wpisz nick gracza
w wyszukiwarkę, np. `OLEK1212121`, żeby zobaczyć jego wiadomości i komendy
wysłane na Twoim serwerze.

## Uwagi bezpieczeństwa
- Zmień domyślny `TOKEN` — bez tego ktokolwiek znający adres panelu mógłby
  wysyłać fałszywe wpisy.
- Panel nie ma wbudowanego logowania/hasła do przeglądarki — jeśli uruchamiasz
  go na adresie dostępnym z zewnątrz (nie tylko localhost), rozważ dodanie
  prostego uwierzytelniania lub trzymanie go tylko w sieci lokalnej.
