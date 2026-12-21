# Selbst bauen

Diese Seite ist für alle, die Piekskalender aus dem Quellcode bauen möchten. Für die normale Nutzung reicht die APK aus den Releases.

## Voraussetzungen

- Linux oder macOS mit Bash und Python 3 (für die Skripte), alternativ Android Studio auf jedem System
- JDK 21
- Android SDK mit Plattform `android-37.2` und Build-Tools `37.0.0`
- Etwa 6 GB freier Platz für SDK, Gradle und Build-Ausgaben

Gebaut wird mit Gradle 9.9.4 über den Wrapper (`gradlew`), dem Android-Gradle-Plugin 9.5.3 und Kotlin 2.5.0. Die genauen Versionen stehen in `gradle/libs.versions.toml`.

## Weg 1: Android Studio

1. Repository klonen und in Android Studio öffnen.
2. Android Studio lädt die fehlenden SDK-Teile nach.
3. Tests: Rechtsklick auf `app/src/test` und „Run Tests“, oder im Terminal `./gradlew :app:testReleaseUnitTest`.
4. Eine Debug-APK baust du mit `./gradlew :app:assembleDebug`.

Für eine signierte Release-APK brauchst du einen eigenen Schlüssel, siehe unten.

## Weg 2: Skripte im Ordner `werkzeug/`

Die Skripte richten alles im Nutzerverzeichnis ein und brauchen keine Administratorrechte.

```
bash werkzeug/einrichten.sh
```

Das lädt JDK 21 nach `~/Android/jdk`, die Android-Kommandozeilenwerkzeuge und die SDK-Pakete nach `~/Android/Sdk` und Gradle nach `~/Android/gradle`. Mit dem Aufruf akzeptierst du die Lizenzen des Android SDK. Die Downloads kommen nur von Adoptium, Google und Gradle und werden per Prüfsumme kontrolliert (siehe `werkzeug/laden.py`). Am Ende legt das Skript einen eigenen Signaturschlüssel in `~/Android/keystores/` an, falls noch keiner da ist. Den Inhaber im Zertifikat setzt du vorher mit `KS_DN`, zum Beispiel `KS_DN="CN=Mein Name"`.

Danach:

```
bash werkzeug/bauen.sh test            # Unit-Tests mit Zusammenfassung
bash werkzeug/bauen.sh apk             # signierte Release-APK bauen und Signatur anzeigen
bash werkzeug/bauen.sh lint            # Android-Lint
bash werkzeug/bauen.sh bereitstellen   # Tests, APK und Kopie in den Ordner output/ neben dem Projekt
```

Alle Build-Ausgaben und Caches landen in einem eigenen Ordner unter `~/.cache`, nicht im Projektordner. Das ist praktisch, wenn der Projektordner synchronisiert wird. Welcher Ordner das ist, steht oben in `werkzeug/bauen.sh` (Variable `CACHE`). Die fertige APK liegt dort unter `build/app/outputs/apk/release/app-release.apk`.

## Eigener Schlüssel

Der Gradle-Build liest die Signatur aus einer Properties-Datei, deren Pfad in der Umgebungsvariablen `MEDI_KEYSTORE_PROPS` steht:

```
storeFile=/pfad/zu/mein-schluessel.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Ohne diese Variable baut Gradle eine unsignierte Release-APK. Leg Schlüssel und Properties-Datei nie in das Repository. Die `.gitignore` schließt `*.jks`, `*.keystore` und `*.apk` aus.

Eine selbst gebaute APK hat deinen Schlüssel. Android installiert sie deshalb nicht als Update über die Version aus den Releases. Deinstalliere vorher die andere Version. Dabei gehen die Einträge verloren, denn eine JSON-Sicherung lässt sich bisher nicht zurück in die App einlesen.

## Projektstruktur

```
app/
  build.gradle.kts           Version, Anzeigename, Signatur
  schemas/                   Room-Datenbankschema (für Migrationen)
  src/main/java/.../domain/  Fachlogik ohne Android: Rhythmus, Plan, Vorrat, Statistik, Export, Einstellungen lesen
  src/main/java/.../data/    Room-Datenbank und DataStore
  src/main/java/.../ui/      Oberfläche mit Jetpack Compose
  src/main/java/.../erinnerung/  Erinnerungen über AlarmManager
  src/main/java/.../sicherung/   WebDAV-Sicherung mit WorkManager und OkHttp
  src/main/java/.../pdf/     PDF für die Praxis mit android.graphics.pdf
  src/test/                  JVM-Unit-Tests der Fachlogik
werkzeug/                    Einrichtung, Bau, Testbericht
docs/                        Handbuch, Datenschutz, Signatur, diese Seite
```

Der Anzeigename steht an genau einer Stelle: `val anzeigename` in `app/build.gradle.kts`. Daraus entstehen der Name unter dem App-Symbol, die Texte in der App und die Dateinamen der Exporte. Die `applicationId` und das Kotlin-Paket bleiben davon unberührt, damit Updates weiter funktionieren.

## Konventionen

- Code, Kommentare und Bezeichner sind auf Deutsch.
- Die Fachlogik in `domain/` hängt nicht von Android ab und ist mit Unit-Tests abgedeckt. Neue Regeln kommen mit Tests.
- Datenbankänderungen nur mit Room-Migration und Migrationstest, nie destruktiv.
- Gespeicherte Einstellungsschlüssel (`domain/Speicher.kt`) werden nie umbenannt. Fehlt ein Schlüssel, gilt das Verhalten der Vorversion.
- Es gibt keine Netzwerkziele außer der WebDAV-Adresse, die die Nutzerin oder der Nutzer selbst einträgt.

## Abhängigkeiten und Lizenzen

| Baustein | Lizenz |
|---|---|
| AndroidX (Core, Activity, Lifecycle, Compose, Material 3, Room, DataStore, WorkManager) | Apache-2.0 |
| Kotlin und Kotlin Coroutines | Apache-2.0 |
| OkHttp | Apache-2.0 |
| JUnit 4 (nur Tests) | EPL-1.0 |
| Schrift DM Mono (`app/src/main/res/font/`, Lizenztext in `app/src/main/assets/DM-Mono-OFL.txt`) | SIL Open Font License 1.1 |

Apache-2.0 ist mit der GPL-3.0 vereinbar. Die Schrift steht unter der OFL und wird unverändert mitgeliefert. JUnit wird nur für die Tests genutzt und ist nicht Teil der APK.
