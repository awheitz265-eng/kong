# Uhrwerk – Aufstieg im Glockenturm

Eigenständiges Kletter-Plattformspiel als native Android-App, ausgelegt auf das Samsung Galaxy Z Fold7
(Aussendisplay, aufgeklapptes Hauptdisplay und halb geklappte Tischhaltung).

Die Turmuhr steht still. Tikka klettert durch sechs Stockwerke nach oben und zieht das Uhrwerk wieder auf.
Lose Zahnräder, Pendel und Dampfventile stehen im Weg; Saphire laden die Zeitlupe, die Unruh füllt sie ganz.

Figuren, Grafik, Levels, Klänge und Melodie sind eigens für dieses Spiel entstanden. Es werden keine fremden
Spiele-Assets verwendet. Schrift: Nunito Sans (SIL Open Font License, siehe `app/src/main/assets/fonts/OFL.txt`).

## Steuerung

| Aktion | Touch | Tastatur / Gamepad |
|---|---|---|
| Laufen, Klettern | Steuerkreuz links (auch frei aufsetzbar) | Pfeile, WASD, Stick |
| Springen | Taste rechts | Leertaste, A |
| Zeitlupe | Uhr-Taste (ab 20 % Ladung) | E, X, B |
| Pause | Taste oben rechts, Zurück-Geste | P, Esc, Start |

## Aufbau

- `core/` – das Spiel in reinem Java ohne Android-Abhängigkeiten (Physik, Levels, Zeichnen, Klangsynthese)
- `app/` – Android-Hülle in Kotlin (Activity, SurfaceView mit 120 Hz, Touch, Faltgelenk, Audio, Haptik)
- `tools/` – Tests und Vorschau für den Desktop: `./tools/test.sh`

## Bauen

GitHub Actions baut bei jedem Push auf `uhrwerk-android` die APK und legt sie als Release ab
(`.github/workflows/apk.yml`). Lokal: Android Studio öffnen oder `./gradlew :app:assembleRelease`.

Jeder CI-Build wird mit einem frisch erzeugten Wegwerf-Schlüssel signiert; im Repository liegt kein Schlüssel.
Folge: Vor der Installation einer neueren APK muss die alte Version deinstalliert werden (der Rekord geht dabei
verloren). Wer Updates ohne Deinstallation möchte, hinterlegt einen eigenen Keystore.
