# Logowanie do panelu

- Po połączeniu własnego klienta z serwerem panel zapisuje nick gracza, adres serwera i godzinę.
- Innych graczy można wykryć tylko wtedy, gdy serwer wysyła na czat komunikat dołączenia w rozpoznawanym formacie (np. `OLEK12121 joined the game` albo `OLEK12121 dołączył do gry`).
- Wpisywane przez innych graczy komendy nie są widoczne dla moda klientowego. Panel pokazuje komendy wysłane przez właściciela uruchomionego klienta.
- W panelu są osobne sekcje: Dołączenia, Wiadomości i Komendy.
- Serwer panelu uruchom przez `START.bat`, a stronę otwórz pod `http://localhost:8765/`.
