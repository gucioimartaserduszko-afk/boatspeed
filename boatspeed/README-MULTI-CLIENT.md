# Wspólny log CMD dla wielu klientów (jawne logowanie)

1. Na komputerze zbierającym uruchom `START.bat`. CMD wypisuje każdy odebrany wpis.
2. Ustal LAN IP tego komputera (np. `192.168.1.25`) i zezwól na port TCP 8765 w zaporze Windows tylko w zaufanej sieci.
3. Każdy uczestnik, który świadomie zgadza się na logowanie, kopiuje `boatspeed.properties.example` jako `boatspeed.properties` do folderu `.minecraft`.
4. W pliku uczestnika ustaw `endpoint=http://IP_KOMPUTERA_Z_PANELEM:8765` i taki sam token jak w `Server.java`.
5. Każdy uczestnik instaluje ten sam zbudowany mod. Jego własne wysłane wiadomości i komendy pojawią się w CMD wraz z nickiem, serwerem i godziną.

Ograniczenia: mod klientowy rejestruje tylko wiadomości/komendy wysłane przez danego uczestnika, który uruchomił mod i skonfigurował wysyłkę. Nie odczytuje prywatnego tekstu wpisywanego przed wysłaniem ani cudzych komend po stronie serwera. Nie da się uzyskać aktywności wszystkich graczy serwera wyłącznie z jednego klienta.
