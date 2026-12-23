# Panel otwierany jako plik file://

Otwórz `license-admin.html` dwuklikiem w przeglądarce. Nie trzeba otwierać strony pod `http://localhost:8765/`.
Nadal musi działać `START.bat`, ponieważ Java odbiera wpisy i udostępnia API pod `http://localhost:8765/entries`.
W panelu pole adresu API domyślnie wskazuje `http://localhost:8765`. Dla kolektora na innym komputerze wpisz jego adres IP, np. `http://192.168.1.25:8765`.
Serwer ma CORS `*`, aby przeglądarka mogła odczytywać API z pliku file://. Nie wystawiaj portu do publicznego Internetu bez dodatkowego zabezpieczenia.
