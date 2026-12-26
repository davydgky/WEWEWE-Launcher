# WEWEWE – ein Launcher mit Spotlight-Suche für Android

Ein Homescreen für Android 16 und neuer, dessen Kern eine geräteweite Suche nach dem Vorbild von iOS
Spotlight ist. Ein Wischen nach unten an beliebiger Stelle öffnet die Suche, und die Tastatur fährt dabei
mit dem Finger hoch. Ohne Eingabe zeigt die Suche Vorschläge, mit Eingabe Treffer aus allen
Quellen, gruppiert und mit dem besten Treffer ganz oben. Alles bleibt auf dem Gerät.

![Vorschau aus dem Emulator-Test](docs/preview.jpg)

Welche Quelle Android unter welcher Bedingung erlaubt und warum die Architektur so aussieht, steht in
[docs/QUELLEN.md](docs/QUELLEN.md).

## Funktionen

- **Wischgeste mit mitlaufender Tastatur**: Die Tastatur folgt dem Finger Bild für Bild
  (`WindowInsetsController.controlWindowInsetsAnimation`). Loslassen öffnet oder schließt je nach Weg und
  Tempo. Das Suchfeld hat auf dem Homescreen schon den Fokus, ohne Tastatur. Deshalb steht die Verbindung
  zur Tastatur-App, bevor der Finger das Display berührt.
- **Tippen auf einer Hardware-Tastatur** öffnet die Suche direkt vom Homescreen aus.
- **Liquid Glass wie in Velo**: Suchfeld und Trefferflächen brechen und verwischen den Homescreen dahinter
  (Kyant Backdrop). Das Hintergrundbild wird über den systemweiten Fenster-Blur weichgezeichnet. Die
  Textfarben richten sich nach dem Glas, nicht nach dem Hintergrund, und bleiben so auf jedem Bild lesbar.
- **Vorschläge ohne Eingabe**: acht Apps nach Tageszeit, Wochentag und Häufigkeit, dazu passende
  App-Verknüpfungen (die selbst oft genutzten und die wichtigsten der vorgeschlagenen Apps). Mit
  Nutzungsdatenzugriff zählt die Nutzung der letzten 30 Tage, auch außerhalb des Launchers. Ohne ihn bittet
  die Suche einmal darum.
- **Treffer mit Eingabe**: „Top-Treffer“, darunter Gruppen je Quelle, sortiert nach ihrem besten Treffer.
  Jedes Wort ist ein Präfix („goo ma“ findet Google Maps). Umlaute gehen in beiden Schreibweisen
  („Müller“, „Mueller“, „Muller“), Telefonnummern ab jeder Stelle, Initialen („gm“). Tippfehler in Apps,
  Einstellungen, Verknüpfungen und Kontakten werden verziehen („spotfy“, „yuotube“, „bluetoth“). Was man
  öfter auswählt oder benutzt, steigt im Ranking. Die Treffer stapeln sich vom Suchfeld nach oben, der
  beste sitzt also direkt über dem Daumen (umschaltbar); Enter öffnet den Top-Treffer.
- **Rechner und Einheiten** wie bei Spotlight: „12*7“, „5x5“, „(2+3)^2“, „200+15%“, „15% von 80“, „sin 30“,
  „5!“, „2π“, „5 km in mi“, „100 f in c“, „3,5 kg in pfund“, „1 gb in mb“. Das Ergebnis steht direkt im
  Suchfeld („= 84“, antippen rechnet damit weiter) und darüber als Treffer (antippen kopiert). Alles auf dem
  Gerät, deshalb ohne Währungen.
- **Antworten von Gemini Nano** über den Treffern, wie die KI-Antwort bei Google: auf dem Gerät erzeugt
  (ML Kit Prompt API über AICore), live geschrieben, ohne Internet; nichts verlässt das Handy. Läuft auf
  Geräten mit Gemini Nano für Apps, vor allem Pixel 10; sonst erscheint einfach keine Antwort. Abschaltbar
  in den Einstellungen. Nano antwortet auf jede Eingabe außer Summen, Timern und genauen App-, Kontakt- oder
  Einstellungsnamen; Befehle und Fragen bekommen getrennte, kurze Anweisungen mit Beispielen. Findet die
  Suche nichts, schlägt Nano andere Suchbegriffe vor und zeigt, was diese finden („Passend dazu“).
- **Gespräch mit Gemini Nano**: Enter auf eine Frage oder Anweisung schiebt sie als Nachricht nach oben ins
  Nano-Fenster, darunter entsteht die Antwort; weitere Fragen beziehen sich darauf („und morgen?“). Zurück
  oder × beendet das Gespräch. „Fasse meine Nachrichten zusammen“, „was gibt es Neues auf WhatsApp“, „meine
  Chats der letzten Woche“ fassen die gespeicherten Nachrichten des Zeitraums zusammen.
- **Gemini Nano im ganzen Launcher** (nur auf dem Gerät, abschaltbar):
  - Sätze werden zu Aktionen: „ruf Mama an“, „schreib Anna, dass ich später komme“, „navigiere nach Hause“,
    „Termin morgen 15 Uhr Zahnarzt“. Ein Tippen öffnet Telefon, Nachrichten, Karten oder Kalender, wo man
    bestätigt; Nano führt nie selbst etwas aus.
  - Apps nach Zweck finden: Nano beschreibt jede App einmal mit Suchbegriffen („bank“, „musik“, „wetter“),
    während der Startbildschirm offen ist; Apps ohne Kategorie bekommen eine in der App-Mediathek.
  - „Benachrichtigungen zusammenfassen“ im App-Menü, sobald eine App mehrere hat.
  - Neue Ordner bekommen von Nano einen passenden Namen.
  Android erlaubt Gemini Nano nur Apps im Vordergrund und mit einem Akku-Kontingent pro App; Aufgaben, die
  warten können, lassen der Suche immer den Vortritt.
- **Nachrichten durchsuchen und fragen**: Was als Benachrichtigung ankommt (WhatsApp, Instagram, Mails,
  Signal, SMS, jede App), bleibt 90 Tage auf dem Gerät und ist durchsuchbar, dazu auf Wunsch alle SMS der
  letzten 90 Tage. Fragen wie „Wann muss ich zum Bahnhof?“ beantwortet Gemini Nano aus den passenden
  Nachrichten („Um 14:20 am Bahnhof, laut Anna heute 11:02“) und zeigt, aus welcher sie stammt. Andere
  Apps lassen niemanden an ihre Chatverläufe; ältere Chats und Nachrichten ohne Benachrichtigung fehlen
  daher. Aufbewahren lässt sich abschalten, gespeicherte Nachrichten mit einem Tipp löschen.
- **Apps aus dem Play Store**: Passt kaum eine installierte App („bahn tickets“), zeigt die Suche passende
  Apps aus dem Play Store mit Icon, Bewertung und Download-Knopf (öffnet das Installationsfenster des
  Stores). Ohne Netz schlägt Gemini Nano bekannte Apps vor.
- **Timer und Wecker aus der Suche**: „timer 5 min“, „10 minuten timer“, „wecker 7:30“, „wake me at 7 am“;
  Enter oder Antippen startet den Timer bzw. stellt den Wecker in der Uhr-App.
- **Systemeinstellungen** als Quelle: WLAN, Bluetooth, Akku, Display, Ton, Bitte nicht stören, Standort …
  auf Deutsch und Englisch; die Taschenlampe schaltet direkt aus der Suche.
- **Aktionen in Treffern**: Kontakte direkt anrufen, schreiben oder mailen; „Im Play Store suchen“ neben der
  Websuche; „Zuletzt gesucht“ in der leeren Suche (nur auf dem Gerät, löschbar).
- **Quellen**: Apps (auch Arbeitsprofil), Systemeinstellungen, App-Verknüpfungen, Kontakte, Kalender, Velo-Verlauf und -Favoriten, Notizen aus freigegebenen Ordnern (Obsidian öffnet
  direkt die Notiz), Dokumente (Name, bei Text/Markdown/PDF auch Inhalt) und Fotos auf dem Gerät nach
  Album und Aufnahmemonat („Screenshots“, „Oktober 2025“), nach Inhalt („Hund“, „Strand“, „Kuchen“) und
  nach dem Text darin. „In Google Fotos suchen“ öffnet Google Fotos mit dem Suchbegriff, für Fotos, die
  nur in der Cloud liegen (Google lässt andere Apps die Fotomediathek nicht mehr durchsuchen).
- **Erkennung nur beim Laden**: ML Kit mit gebündelten Modellen erkennt Text in Fotos und was sie zeigen,
  auf dem Gerät. Das passiert in einem `JobScheduler`-Job, der nur bei angeschlossenem Ladegerät läuft und
  beim Abstecken pausiert. Album und Datum sind sofort durchsuchbar.
- **Index aktualisiert sich selbst**: `LauncherApps.Callback`, `ContentObserver` für Kontakte, Kalender,
  Medien und Velo, MediaStore-Generationen für inkrementelle Bild- und Dokumentänderungen, regelmäßiger
  Abgleich der Notiz-Ordner.
- **Bearbeitungsmodus wie bei iOS**: Langes Drücken auf den Hintergrund, „Home-Bildschirm bearbeiten“ im
  Menü einer App oder das Ziehen eines Elements startet ihn. Alles wackelt, ein graues Minus nimmt Apps,
  Ordner und Widgets vom Home-Bildschirm (Apps bleiben in der App-Mediathek), und Elemente lassen sich
  sofort verschieben. Die Leiste unten bietet „Widget hinzufügen“, Seiten, Hintergrundbild, Einstellungen
  und „Fertig“. Beenden auch per Tipp auf freie Fläche, Home oder Zurück.
- **Ganze Seiten entfernen**: Im Bearbeitungsmodus zeigen „Seiten“ (oder ein Tipp auf die Seitenpunkte) alle
  Seiten in Miniatur. Das Minus entfernt eine Seite nach Rückfrage; ihre Apps bleiben in der App-Mediathek,
  Widgets und Ordner der Seite verschwinden, die folgenden Seiten rücken nach.
- **Langes Drücken auf eine App wie beim Pixel Launcher**: ihre Benachrichtigungen (Antippen öffnet sie),
  ihre Verknüpfungen mit Symbol, jede per „+“ auch als eigenes Symbol auf dem Home-Bildschirm, „Widgets“ der
  App, „App-Timer“ (Digital Wellbeing), dazu Dock, „Vom Home-Bildschirm entfernen“, „Home-Bildschirm
  bearbeiten“, App-Info und Deinstallieren. Benachrichtigungspunkte an Symbolen und in Ordnern, sobald der
  Zugriff in den Einstellungen erlaubt ist. „Zum Startbildschirm hinzufügen“ aus anderen Apps (z. B. eine
  Seite aus Chrome) legt die Verknüpfung nach Bestätigung auf den Home-Bildschirm.
- **Homescreen frei anordnen**: Was im Weg steht, rückt zur Seite. Am
  Bildschirmrand blättert die Seite um, und hinter der letzten Seite entsteht eine neue. Die erste Anordnung
  stellt die meistgenutzten Apps nach vorn. Über die Seitenpunkte wischen springt zwischen den Seiten.
- **Ordner in vier Formen** (Menü beim langen Drücken auf den Ordner): als klassischer Ordner wie auf
  Pixel-Handys (ein Feld, Antippen öffnet ihn) oder als Fläche im Stil von Nothing OS, deren Apps sich direkt
  antippen lassen: 1 Feld mit 1×2 Apps, 3 Felder mit 2×3 Apps oder 4 Felder mit 3×3 Apps. Flächen fassen bis
  zu neun Apps, klassische Ordner beliebig viele. „Verspielt anordnen“ verschiebt und kippt die Symbole einer
  Fläche leicht, immer gleich für denselben Ordner. Ein Name aus nur einem Leerzeichen blendet den Namen aus.
  Eine App auf eine andere ziehen erzeugt einen Ordner; der Rand einer Fläche öffnet ihn zum Umbenennen.
- **Raster** wählbar (4×5 bis 6×7), Standard 5×6 auf Handys. Beim Wechsel bleibt alles an seinem Platz,
  soweit es passt; Symbole werden bei vielen Spalten kleiner.
- **App-Mediathek** rechts neben der letzten Seite, wie bei iOS, oder mit einem Wisch nach oben wie die App-Übersicht beim Pixel: Vorschläge, zuletzt installiert und Kategorien,
  die die Apps selbst angeben, jeweils nach Nutzung sortiert. Neue Apps landen wahlweise nur hier.
- **Widgets**: im Bearbeitungsmodus über „Widget hinzufügen“; dort zeigen sie Griffe rechts, unten und an der Ecke, mit denen man sie Zelle für Zelle größer oder kleiner zieht (andere Elemente machen live Platz). Die Auswahl zeigt Vorschauen, danach folgt
  bei Bedarf die einmalige Erlaubnis und der Einrichtungsbildschirm des Widgets. Die Größe ändert ein Tipp
  auf das Widget im Bearbeitungsmodus oder langes Drücken.
- **Dock** mit bis zu fünf Apps, per Ziehen oder Menü befüllbar. Ein freier Platz zeigt eine vorgeschlagene
  App (Ring), wie beim Pixel Launcher, aber aus der eigenen Vorhersage nach Tageszeit und Nutzung; langes
  Drücken behält sie im Dock oder schaltet die Vorschläge ab. Darüber ein kleiner Suchen-Knopf wie bei iOS.
  Statusleiste und Beschriftungen passen sich an helle und dunkle Hintergrundbilder an.
- **Einstellungen** („Launcher & Suche“): jede Quelle einzeln abschaltbar, fehlende Berechtigungen mit
  einem Tipp erteilen, Notiz-Ordner verwalten, Fortschritt der Texterkennung, Messwerte, Index neu aufbauen.
- Deutsch und Englisch, Hell- und Dunkelmodus, Material-You-Farben.

## Dynamic Island

Eine Island um die Frontkamera, wie beim iPhone, die über jeder App liegt, auch wenn der Pixel Launcher
der Startbildschirm bleibt. Sie ist schwarz wie die Kamera und öffnet sich mit einem Tippen oder wenn man
sie nach unten zieht.

- **Statusleiste frei** (Standard): Geschlossen bleibt die Island klein und zeigt neben der Kamera nichts
  an, damit sie nie über Symbolen der Statusleiste liegt. Was läuft, steht in der geöffneten Island;
  Bestätigungen wie „Kopiert“ kommen als kurzer Hinweis unten. Die nächsten beiden Punkte gelten nur, wenn
  „Statusleiste frei halten“ aus ist.
- **Neben der Kamera**: Musik (Cover links, Balken in der Farbe des Covers rechts), Timer und Stoppuhr
  der Uhr-App mit Countdown, Anrufe mit Dauer, Navigation, Downloads und Fortschritt, Live Updates
  jeder App (Android 16), ein Termin in den nächsten 15 Minuten, Taschenlampe an, Wach bleiben an.
  Läuft zweierlei, sitzt das Zweite als kleine Blase daneben. Was wichtiger ist, entscheidet
  `IslandPicker` (Anrufe vor Navigation vor Timern vor Musik vor Fortschritt).
- **Kurz eingeblendet**: neue Benachrichtigungen mit Bild des Absenders (Antippen öffnet sie, nach oben
  schieben blendet sie aus, auf dem Sperrbildschirm nur die App), Laden mit Akkustand, Akku schwach,
  Lautlos/Vibrieren/Klingeln, verbundene Kopfhörer.
- **Geöffnet**: Uhrzeit und Akku (die Island deckt die Statusleiste ab), Musik mit Cover, Fortschritt
  und Tasten, alle laufenden Aktivitäten, der nächste Termin, die Ablage, Schalter (Taschenlampe, Wach
  bleiben, Nicht stören, Bildschirmtext, Notiz, Sperren) und die Suche.
- **Gesten**: Tippen öffnet. Nach unten ziehen öffnet unter dem Finger, weiter ziehen und loslassen
  öffnet die Spotlight-Suche. Halten öffnet, was läuft (Musik-App, Timer), ohne Inhalt die Suche. Nach
  oben schieben oder daneben tippen schließt.
- **Bildschirmtext**: ein Bildschirmfoto ohne die Island, mit dem ML-Kit-Modell der Fotosuche auf dem
  Gerät gelesen; der Text lässt sich markieren, kopieren oder suchen.
- **Ablage**: „Teilen“ → „In die Island“ legt Text und Links ab (Links ohne Tracking-Parameter). Dazu
  „Link ohne Tracking kopieren“ als eigenes Teilen-Ziel (`UrlCleaner`: `utm_*`, `fbclid`, `si` bei
  YouTube und Spotify …).
- **Erinnerungen wie im Launcher**: Die geöffnete Island zeigt die offenen Erinnerungen des Organizers
  (überfällige und heutige zuerst), ein Tippen auf den Kreis hakt ab, „+“ legt eine neue an (mit Heute,
  Morgen und Uhrzeit), „Alle“ öffnet den Organizer mit Kalender, Agenda und den Vorschlägen von Gemini
  Nano. Eine Erinnerung mit Uhrzeit meldet sich zur Zeit: als Benachrichtigung (mit „Erledigt“ und „In
  10 Minuten“, exakter Wecker über `USE_EXACT_ALARM`) und in der Island, wo sie ab 15 Minuten vorher
  neben der Kamera steht. Die Island-App hat dafür ein eigenes Symbol „Erinnerungen“.
  Launcher und Island-App teilen dieselben Erinnerungen: Jede App meldet jede Änderung der anderen
  (`OrganizerProvider`, nur für Apps mit demselben Signaturschlüssel), die sie Erinnerung für Erinnerung
  zusammenführt (`OrganizerMerge`: eindeutige IDs, die neuere Fassung gewinnt, Gelöschtes bleibt
  gelöscht); ersetzt wird nie ein ganzer Stand. Erinnern tut nur eine, die Island-App, wenn sie
  installiert ist.
- **Schnellzugriffe** in der geöffneten Island frei wählbar und sortierbar (bis zu 12): Kamera,
  Taschenlampe, Nicht stören, Wach bleiben, Bildschirmtext, Screenshot, Erinnerung, Sperren, WLAN,
  Bluetooth, Lautstärke, Timer, Wecker, Schnelleinstellungen, Bewegungspunkte, Letzte Apps. „Nicht stören“ braucht den
  Zugriff darauf (Einstellungen › Berechtigungen).
- **Keine doppelten Benachrichtigungen**: Was Android selbst als Banner zeigt, zeigt die Island nicht;
  ist für eine App „Pop-up“ aus, kommen ihre Benachrichtigungen in die Island.
- **Höhe und Position der Pille** lassen sich einstellen, falls die gemeldete Kamera-Aussparung nicht
  genau passt. Nach einem Absturz bietet eine Benachrichtigung an, den Bericht zu teilen.
- **Größe**: Die Pille ist höchstens 30 dp hoch, auch wenn das System eine größere Aussparung meldet;
  die Breite neben der Kamera ist einstellbar (Schmal lässt VPN- und andere Symbole der Statusleiste frei).

Technisch ist die Island ein `TYPE_ACCESSIBILITY_OVERLAY`, die einzige Fensterart, die eine App über
die Statusleiste legen darf. Sie hängt am vorhandenen Bedienungshilfen-Dienst (`LockService`, jetzt
„WEWEWE: Dynamic Island und Sperren“), der weiterhin keine Ereignisse empfängt und keine Fensterinhalte
liest. Das Fenster ist nur so groß wie die Island, damit ein Wischen neben der Kamera weiter die
Benachrichtigungsleiste öffnet. Position und Größe kommen aus der Display-Aussparung; sitzt die Kamera
in einer Ecke, sitzt die Island in der Mitte der Statusleiste. Im Querformat und bei Vollbild-Apps
verschwindet sie. Musik kommt aus den Media-Sessions, alles andere aus den Benachrichtigungen (der
Zugriff, den die Benachrichtigungspunkte schon nutzen). Nichts davon wird gespeichert außer der Ablage
(`files/shelf.json`).

### Bewegungspunkte gegen Reiseübelkeit

Punkte am linken und rechten Displayrand bewegen sich mit dem Auto, wie „Fahrzeugbewegungshinweise“ beim
iPhone: in der Rechtskurve nach links, in der Linkskurve nach rechts, beim Gasgeben nach unten, beim Bremsen
nach oben. In Fahrt werden sie zu Ovalen, auf gerader Strecke stehen sie still. Gedacht für Beifahrer.

- **Ein und aus**: in den Einstellungen, über den Schnellzugriff „Im Auto“ in der Island oder die Kachel in
  den Schnelleinstellungen. „Automatisch im Auto“ zeigt sie von selbst, solange Android eine Fahrt erkennt
  (Aktivitätserkennung der Play-Dienste, Freigabe „Körperliche Aktivitäten“, kein Standort). Von Hand
  ausgeschaltet bleiben sie bis zur nächsten Fahrt weg.
- **Berechnung** (`VehicleMotion`, `CueDrift` in `core`): Schwerkraft- und Beschleunigungssensor ergeben, wie
  das Handy gehalten wird und wohin das Auto beschleunigt, flach, schräg oder aufrecht, hoch oder quer. Ein
  Tiefpass (1,5 Hz) hält Zittern heraus, senkrechte Stöße der Straße zählen nicht.
- **Anzeige** (`MotionOverlay`): zwei schmale `TYPE_ACCESSIBILITY_OVERLAY`-Fenster, die keine Berührung
  annehmen und Status- und Navigationsleiste frei lassen. Die Sensoren laufen nur, solange die Punkte zu sehen
  sind und der Bildschirm an ist; steht alles still, wird nichts neu gezeichnet.

### Die Island als eigene App

Die Island gibt es auch als eigene App, **WEWEWE Island** (`io.github.davydgky.island`, Release-Datei
`island-<Nummer>.apk`), für alle, die den Pixel Launcher behalten wollen. Sie wird aus demselben Code
gebaut (Build-Variante `island`, die Launcher-App ist `launcher`) und enthält alles der Island: die
Island selbst, die Suche mit allen Quellen und Gemini Nano, Bildschirmtext, Ablage, Kachel, Widget
und die Assistenten-Geste. Es fehlen nur Startbildschirm, App-Mediathek und Organizer; Notizen landen
dort in der Ablage. Beide Apps lassen sich nebeneinander installieren. Ist die Island-App da, schaltet
die Launcher-App ihre eigene Island ab, damit es nie zwei gibt. Jede App aktualisiert sich aus ihrer
eigenen Release-Datei.

**Berechtigungen**: *Einstellungen › Berechtigungen* zeigt jede Freigabe mit Status und Zweck. Jeder
Knopf öffnet genau die Seite, auf der Android sie erteilt: den Dialog bei Laufzeit-Berechtigungen (und
die App-Infos, sobald Android nicht mehr fragt), sonst die passende Systemseite. Ist die Seite auf
einem Gerät unbekannt, öffnet die nächstbessere. Bei Installation außerhalb eines App-Stores erklärt
die Seite, wie man „Eingeschränkte Einstellungen zulassen“ findet, ohne das Android Bedienungshilfe und
Benachrichtigungszugriff sperrt.

### Ohne WEWEWE als Startbildschirm

Island und Suche brauchen den Launcher nicht. Die Suche läuft dann als eigenes Fenster über der
aktuellen App (`SearchActivity`, der Hintergrund wird vom System weichgezeichnet) und öffnet sich über:

- die Island (nach unten ziehen oder die Suchleiste darin),
- **Wischen aus einer unteren Ecke** oder die Ein-Taste, wenn WEWEWE als digitaler Assistent gewählt ist
  (`ACTION_ASSIST`),
- die **Kachel** „WEWEWE-Suche“ in den Schnelleinstellungen,
- das **Suchleisten-Widget** für den Pixel Launcher oder jeden anderen Startbildschirm.

Alles einzurichten unter *Einstellungen › Dynamic Island*.

### Tests

Robolectric rendert die Island in allen Formen (mit Tippen und Ziehen), die Suche, die Einstellungen, den
Organizer und das Anlegen von Erinnerungen auf der JVM, in beiden Apps (`testLauncherDebugUnitTest`,
`testIslandDebugUnitTest`). So fiel der Absturz beim Loslassen nach dem Ziehen auf: die Feder brauchte die
Bildtakt-Uhr des UI-Threads.

## Zeitbudget und Messung

| Messwert | Budget | Gemessen von … bis … |
|---|---|---|
| Tastatur | < 150 ms | Wischgeste erkannt (Touch-Slop überschritten) → erster Frame, in dem die Tastatur sichtbar ist |
| Ergebnisse | < 50 ms | Eingabe geändert → Frame, der die Ergebnisse zeigt (konservativ: bis zum Beginn des Folgeframes) |

Beides misst die App selbst auf dem Gerät. Unter *Launcher & Suche › Messwerte* stehen Median,
95. Perzentil und Maximum der letzten 200 Messungen. Jeder Einzelwert steht außerdem im Logcat:

```bash
adb logcat -s LauncherPerf
```

Der Suchkern allein braucht für 26.000 Einträge (darunter 20.000 Fotos mit Text) im Schnitt 3–4 ms je
Tastendruck auf einem Desktop-JVM. Ein Unit-Test (`SearchPerformanceTest`) wacht darüber. Die Suche läuft auf
einem eigenen Thread, und eine neue Eingabe bricht die vorige Suche ab.

## Datenschutz

- **Nur zwei Stellen gehen ins Netz.** Der Updater fragt GitHub nach eigenen Updates. Die
  Play-Store-Treffer (`store/`, in den Einstellungen abschaltbar) schicken die Suchwörter an Google Play,
  aber nur wenn kaum eine installierte App passt, ohne Konto und ohne Kennungen. Die CI bricht ab, sobald
  außerhalb von `update/` und `store/` Netzwerkcode auftaucht.
  Den Meldekanal, über den ML Kit Nutzungsstatistiken senden würde, entfernt der Build aus dem Manifest; auch
  das prüft die CI am fertigen APK. Index, Texterkennung und Gemini Nano bleiben auf dem Gerät, Suchanfragen
  auch, außer bei den Play-Store-Treffern (siehe oben).
- Nachrichten aus Benachrichtigungen liegen nur in der Datenbank des Launchers (`messages.db`, App-Speicher,
  von Android verschlüsselt), werden nach 90 Tagen gelöscht und gehen nie ins Netz; Gemini Nano bekommt
  für eine Frage nur die wenigen passenden.
- Kein Backup (`allowBackup=false`). Der Index liegt im App-Speicher: OCR-Text, Dokument- und
  Notizinhalte in SQLite, alles andere nur im Arbeitsspeicher.
- Eine Websuche (letzte Zeile der Treffer) übergibt die Eingabe erst auf Antippen an Velo, die
  Play-Store-Suche an den Play Store.
- Benachrichtigungen liest der Launcher nur mit erteiltem Zugriff und nur in den Arbeitsspeicher (für Punkte
  und das App-Menü); sie werden nie gespeichert oder weitergegeben. „Zuletzt gesucht“ liegt in den
  App-Einstellungen auf dem Gerät und lässt sich löschen.

## Technik

| | |
|---|---|
| Sprache / UI | Kotlin 2.4, Jetpack Compose (BOM 2026.09), Material 3 |
| Build | AGP 9.3, Gradle 9.7, Version Catalog |
| SDK | `compileSdk`/`targetSdk` 37 (Android 17), `minSdk` 36 (Android 16) |
| Texterkennung | ML Kit Text Recognition v2, gebündeltes Lateinisch-Modell |
| Glas | `io.github.kyant0:backdrop` 2.0.1, `io.github.kyant0:shapes` 1.2.1 (wie Velo) |
| Persistenz | DataStore Preferences, SQLite, JSON (Homescreen) |

### Aufbau

```
core/                          Suchkern ohne Android (Kotlin/JVM, Unit-Tests)
├── TextNormalizer.kt          Kleinschreibung, Diakritika, Umlaut-Varianten, Initialen
├── SearchIndex.kt             Präfixindex: sortierte Tokens, Postings, Feldgewichte
├── SearchEngine.kt            Teilindizes je Quelle, Top-K je Gruppe, Top-Treffer
├── Predictor.kt               Vorschläge nach Tageszeit/Wochentag/Häufigkeit; Engagement
├── Snippets.kt                Textausschnitt um den Treffer
├── HomeGrid.kt                Rasterregeln des Homescreens: freie Plätze, Verdrängen, leere Seiten
├── IslandLogic.kt             Reihenfolge der Live-Aktivitäten in der Island, Countdown-Formate
└── UrlCleaner.kt              Tracking-Parameter aus Links entfernen
app/src/main/java/io/github/davydgky/launcher/
├── MainActivity.kt            Homescreen-Activity, Hintergrundbild-Farben
├── apps/                      Apps und Verknüpfungen (LauncherApps), Standard-Apps
├── sources/                   Eine Klasse je Suchquelle
├── index/                     SQLite-Speicher, MediaStore-Abfragen, Lade-Job (OCR, PDF-Text)
├── search/                    Repository, ViewModel, Vorschläge, Icons, Öffnen von Treffern
├── usage/                     Nutzungsstatistik (UsageStatsManager)
├── ui/                        Geste, Tastatursteuerung, Suchpanel, Trefferzeilen, Liquid Glass
├── home/                      Anordnung (Workspace), Seiten, Ordner, Dock, App-Mediathek, Ziehen
├── widgets/                   AppWidgetHost, Hinzufügen mit Erlaubnis und Einrichtung
├── island/                    Dynamic Island: Fenster, Gesten, Inhalte, Musik, Ablage, Kachel, Widget
└── settings/                  Einstellungen
```

## Velo anbinden

Velo stellt Verlauf und Favoriten über einen `ContentProvider` bereit:

| | |
|---|---|
| Authority | `io.github.davydgky.browser.searchdata` |
| Berechtigung | `io.github.davydgky.browser.permission.READ_SEARCH_DATA` (Laufzeitberechtigung) |
| `content://…/history` | `url`, `title`, `last_visited`, `visits` |
| `content://…/bookmarks` | `title`, `url`, `position` |

Die Berechtigung erteilt der Nutzer in *Launcher & Suche › Velo-Verlauf und -Favoriten*. Änderungen meldet
Velo mit `notifyChange`, und der Launcher liest dann neu ein.

## Bauen

```bash
./gradlew assembleDebug                 # APK unter app/build/outputs/apk/debug/
./gradlew :core:test testDebugUnitTest  # Unit-Tests
```

GitHub Actions spart Minuten: Ein Push auf einen Arbeitszweig kompiliert nur und führt die Unit-Tests aus;
reine Doku-Änderungen bauen gar nicht. Auf `main` (oder per „Run workflow“) folgen Release-Build, Lint, die
Netzwerk-Prüfungen (siehe Datenschutz) und der Emulator-Test (`scripts/emulator_smoke.py`). Er macht
ihn zum Standard, wischt nach unten und prüft, dass die Tastatur erscheint. Er tippt einen App-Namen, legt
ein Foto mit Text ab, simuliert das Laden, lässt die Texterkennung laufen und sucht nach einem Wort aus dem
Foto. Er legt einen Ordner per Ziehen an, öffnet die App-Mediathek, startet den Bearbeitungsmodus und
fügt ein Widget hinzu. Die
Screenshots liegen als Artefakt `screenshots` und zusätzlich unter der Git-Referenz `refs/screenshots/latest`
(`git fetch origin refs/screenshots/latest`). Abstürze oder ein „reagiert nicht“ des Launchers gelten als
kritisch; die übrigen Prüfungen sind informativ, weil der Software-Emulator langsam ist.

### Signatur und automatische Updates

Jeder Build von `main`, der den Emulator-Test ohne kritischen Fehler besteht, wird als GitHub-Release
`v0.1.<Build>` mit der APK `launcher-<Build>.apk` veröffentlicht. Der eingebaute Updater (`update/AppUpdater.kt`,
derselbe wie in Velo) sieht spätestens alle sechs Stunden nach. Er lädt neue Versionen nur im WLAN und nur von
den Release-URLs dieses Repos. Vor der Installation prüft er die SHA-256-Prüfsumme und das
Signaturzertifikat. Installiert wird über den `PackageInstaller`. Beim ersten Update fragt Android einmal
nach der Erlaubnis „Unbekannte Apps installieren“. Danach ist der Launcher selbst der Installer, und
Updates laufen ohne Rückfrage, sobald eine andere App im Vordergrund ist. Abschalten lässt sich das unter
*Launcher & Suche › Updates*.
Das Repository muss dafür öffentlich sein: Bei einem privaten Repository antwortet GitHub dem Updater
ohne Anmeldung mit „nicht gefunden“, und die App meldet „Keine Releases gefunden“.

Signiert wird mit `scripts/sign_release.sh`:

- Mit den Secrets `LAUNCHER_KEYSTORE_BASE64` und `LAUNCHER_KEYSTORE_PASSWORD` (Schlüssel-Alias `launcher`)
  signiert die CI mit APK-Signaturschema v3 und **Schlüsselrotation** vom öffentlichen Debug-Schlüssel auf
  den geheimen Release-Schlüssel. Installierte Versionen nehmen das Update an. Danach kann eine nur mit dem
  Debug-Schlüssel signierte APK den Launcher nicht mehr ersetzen. Der Emulator-Job prüft beides.
- Solange die Secrets fehlen, signiert sie mit dem Debug-Schlüssel aus `keystore/`. Updates funktionieren
  dann auch, aber der Schlüssel ist öffentlich. Einen eigenen Schlüssel legt man so an und hinterlegt ihn
  als Secrets im Repo:

  ```bash
  keytool -genkeypair -keystore release.p12 -storetype PKCS12 -alias launcher -keyalg RSA -keysize 4096 -validity 10000
  base64 -w0 release.p12   # Inhalt von LAUNCHER_KEYSTORE_BASE64
  ```

## Bekannte Grenzen

- Notizen nur aus Apps, die Dateien in einem Ordner ablegen. Google Keep, Samsung Notes und Cloud-Notizdienste
  bieten keine lokale Schnittstelle (siehe [docs/QUELLEN.md](docs/QUELLEN.md)).
- Notiz-Ordner melden Änderungen nicht zuverlässig. Sie werden beim Zurückkehren zum Homescreen abgeglichen,
  höchstens alle fünf Minuten.
- Der Private Space bleibt unsichtbar (dafür bräuchte der Launcher `ACCESS_HIDDEN_PROFILES`).
- Anordnung, Ordner und Widgets eines anderen Launchers lassen sich nicht übernehmen; sie liegen in dessen
  privatem Speicher.
- Das Glas bricht den Homescreen, nicht das Hintergrundbild selbst. Das Hintergrundbild ist ein eigenes
  Systemfenster und wird nur weichgezeichnet. Ist der Fenster-Blur aus (z. B. im Energiesparmodus), dunkelt
  die Suche es stattdessen ab.
- Die App-Vorschläge des Pixel Launchers kommen von „Android System Intelligence“ über eine System-API
  (`AppPredictionManager`), die nur vorinstallierte Launcher nutzen dürfen. Der Dock-Vorschlag nutzt
  deshalb die eigene Vorhersage.
- „Bubble“ im App-Menü: Andere Apps direkt in eine Bubble legen darf nur die Systemoberfläche. WEWEWE
  öffnet deshalb eine eigene Bubble und startet die App darin. Apps, die auf einer eigenen Aufgabe
  bestehen, öffnen sich trotzdem im Vollbild. Beim ersten Mal fragt Android nach Benachrichtigungen und
  Bubbles für WEWEWE (eine Benachrichtigung erscheint nie). Apps des Arbeitsprofils gehen nicht.
- Aus dem Pixel-Menü fehlen außerdem „App pausieren“ (pausieren dürfen nur System-Apps; „App-Timer“ öffnet stattdessen
  Digital Wellbeing für die App) und „Geteilter Bildschirm“ (startet nur die Systemoberfläche). Widgets, die
  andere Apps auf den Home-Bildschirm legen wollen, nimmt der Launcher noch nicht an, nur Verknüpfungen.
- Texterkennung nur für lateinische Schrift. Office-Dateien werden nur über den Namen gefunden.
- Für eine Veröffentlichung bei Google Play wären Erklärungen für `READ_CONTACTS` (ab Android 17),
  `MANAGE_EXTERNAL_STORAGE` und `PACKAGE_USAGE_STATS` nötig.

## Drittanbieter

- [Kyant Backdrop und Shapes](https://github.com/Kyant0/AndroidLiquidGlass), Apache License 2.0
- [ML Kit Text Recognition](https://developers.google.com/ml-kit/vision/text-recognition/v2), ML Kit Terms of Service
