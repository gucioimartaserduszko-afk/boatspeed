AUTORYNEK LIVE — Minecraft Fabric 1.21.4

Ważne: ten ZIP zawiera źródła moda i panel, nie gotowy plik .jar.

1. W panel/Server.java i mod/src/main/java/pl/autorynek/AutorynekClient.java ustaw taki sam TOKEN (w obu plikach).
2. W AutorynekClient.java zmień PANEL_URL na adres komputera, na którym uruchomisz panel, np. http://192.168.1.50:8765/log. Nie wpisuj 127.0.0.1, jeśli mod działa na innym komputerze.
3. Uruchom panel: otwórz folder panel i uruchom START.bat. Panel działa pod http://localhost:8765 na komputerze serwera.
4. Zbuduj moda przez Gradle (Java 21): w folderze mod wykonaj gradle build. JAR pojawi się w mod/build/libs/.
5. Włóż JAR do folderu .minecraft/mods u każdego gracza, któremu udostępnianie jest włączone.
6. Jeśli panel jest na innym komputerze, zezwól na port 8765 w zaporze i ustaw jego adres LAN w PANEL_URL.

Mod przekazuje tylko wysłany czat i wysłane komendy, wraz z nickiem gracza. Nie rejestruje wpisywania przed wysłaniem.
