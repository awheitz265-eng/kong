# Nuri – Aufstieg ins Kronendach

Eigenständiges Dschungel-Kletterspiel als native Android-App, ausgelegt auf das Samsung Galaxy Z Fold7
(Aussendisplay, aufgeklapptes Hauptdisplay und halb geklappte Tischhaltung).

Die Nacht will nicht enden. Nuri, ein Nasenbär, klettert durch sechs Etagen eines Urwaldriesen vom Flussufer
bis ins Kronendach und weckt die Sonnenblüte. Im Weg: rollende Kugelasseln, Hornkäfer, Stachelfrüchte an
Lianen und Spuckblumen. Tautropfen laden den Kolibri-Blick (Zeitlupe), die Orchidee füllt ihn ganz.

Die Farben sind eine natürliche Dschungelpalette (Grün, Wasserblau, warme Akzente). Figuren, Grafik, Levels, Klänge und Melodie sind eigens für dieses Spiel entstanden. Es werden keine fremden
Spiele-Assets verwendet. Schrift: Nunito Sans (SIL Open Font License, siehe `app/src/main/assets/fonts/OFL.txt`).

## Steuerung

| Aktion | Touch | Tastatur / Gamepad |
|---|---|---|
| Laufen, Klettern, an der Liane Schwung holen | Steuerkreuz links (auch frei aufsetzbar) | Pfeile, WASD, Stick |
| Springen, Liane loslassen | Taste rechts | Leertaste, A |
| Zeitlupe | Uhr-Taste (ab 20 % Ladung) | E, X, B |
| Pause | Taste oben rechts, Zurück-Geste | P, Esc, Start |

Lianen greift Nuri im Sprung von selbst. Auf Hornkäfer kann sie springen, Trampolin-Pilze schleudern sie eine Etage höher.

## Technik

- `core/` – das Spiel in reinem Java ohne Android-Abhängigkeiten: Physik (Lianen als Pendel, Schwanz als
  Seilsimulation, hüpfende Roller), Levels, Klangsynthese und die gesamte Grafik. Alle Sprites werden beim Start
  mit Verläufen und Schattierung in Bitmaps gemalt (`Art.java`) und pro Bild nur noch platziert (`Draw.java`):
  Himmel, ferne Berge mit Fluss, ferner Dschungel, Lichtstrahlen, Stämme, Lianen, Spielfeld mit Spiegelung im
  Fluss, Vordergrundblätter, Schmetterlinge und Glühwürmchen in eigenen Parallax-Ebenen.
- `app/` – Android-Hülle in Kotlin (Activity, SurfaceView mit 120 Hz, Touch, Faltgelenk, Audio, Haptik)
- `tools/` – Tests und Vorschaubilder für den Desktop: `./tools/test.sh`

## Bauen

GitHub Actions baut bei jedem Push auf `uhrwerk-android` die APK und legt sie als Release ab
(`.github/workflows/apk.yml`). Lokal: Android Studio öffnen oder `./gradlew :app:assembleRelease`.

Jeder CI-Build wird mit einem frisch erzeugten Wegwerf-Schlüssel signiert; im Repository liegt kein Schlüssel.
Folge: Vor der Installation einer neueren APK muss die alte Version deinstalliert werden (der Rekord geht dabei
verloren). Wer Updates ohne Deinstallation möchte, hinterlegt einen eigenen Keystore.
