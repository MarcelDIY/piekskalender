# Datenschutz

Kurz gesagt: Alles bleibt auf deinem Handy. Es gibt kein Konto, keine Werbung, kein Tracking und keinen Server des Projekts. Nichts verlässt das Handy, außer du schickst es weg.

## Welche Daten die App speichert

| Was | Wo |
|---|---|
| Einträge mit Datum, Uhrzeit, Bereich, Stelle, auf Wunsch Hautreaktion und Notiz | Datenbank in der App auf dem Handy |
| Gemiedene Stellen, Packungen, verworfene Einheiten | Datenbank in der App auf dem Handy |
| Einstellungen wie Uhrzeit, Rhythmus, Medikamentenname, Reihenfolge des Plans | Einstellungsdatei in der App auf dem Handy |
| WebDAV-Adresse, Benutzer, Passwort (nur wenn du die Sicherung nutzt) | Einstellungsdatei in der App. Das Passwort für die Sicherung wird verschlüsselt gespeichert, mit einem Schlüssel aus dem Android-Keystore, der das Gerät nicht verlässt. |

Android trennt die Daten jeder App von anderen Apps. Einen eigenen Schutz über den von Android hinaus haben die Einträge nicht. Es gilt also vor allem deine Displaysperre.

## Was die App nicht tut

- Kein Konto, keine Anmeldung.
- Keine Werbung, keine Analyse, keine Absturzberichte an Dritte.
- Keine Verbindung zu einem Server des Projekts. Es gibt keinen.
- Keine Teilnahme an der Android-Cloud-Sicherung.

## Wann Daten das Handy verlassen

Nur in diesen Fällen, und immer, weil du es auslöst:

- **Export.** Du erstellst ein PDF, eine CSV- oder eine JSON-Datei und teilst oder speicherst sie. Wohin, entscheidest du im Teilen-Dialog von Android.
- **Sicherung ins Heimnetz.** Du trägst eine eigene WebDAV-Adresse ein. Die App schickt dann eine JSON- und eine CSV-Datei genau dorthin und an keine andere Adresse. Die automatische Sicherung läuft nur im WLAN.
- **Handywechsel.** Ab Android 12 überträgt Android die App-Daten direkt vom alten auf das neue Handy, wenn du das beim Einrichten wählst.

Exporte enthalten nie Zugangsdaten. Die Benachrichtigung zeigt auf dem Sperrbildschirm nur den App-Namen.

## Berechtigungen

| Berechtigung | Wofür |
|---|---|
| `POST_NOTIFICATIONS` Benachrichtigungen | Die Erinnerung anzeigen. |
| `USE_EXACT_ALARM`, bis Android 12 `SCHEDULE_EXACT_ALARM` | Die Erinnerung zur eingestellten Minute auslösen, auch im Ruhemodus des Handys. |
| `RECEIVE_BOOT_COMPLETED` | Nach einem Neustart die nächste Erinnerung wieder planen. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Dich fragen zu können, ob die App von der Akku-Optimierung ausgenommen werden darf. Sonst kann Android Erinnerungen verzögern. |
| `INTERNET` | Nur für die Sicherung an die WebDAV-Adresse, die du selbst einträgst. |
| `ACCESS_LOCAL_NETWORK` Geräte in der Nähe | Ab Android 17 nötig, um einen Speicher im Heimnetz zu erreichen. Wird erst beim ersten Synchronisieren abgefragt. |
| `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE` | Bringt die Android-Bibliothek WorkManager mit. Sie sorgt dafür, dass die automatische Sicherung nur im WLAN und zuverlässig im Hintergrund läuft. |

Die App fragt weder nach Standort, Kontakten, Kamera, Mikrofon noch nach Dateizugriff. Exporte laufen über den Teilen- und Speichern-Dialog von Android.

## Daten löschen

Einzelne Einträge löschst du im Verlauf. Alles auf einmal löschst du, indem du die App deinstallierst oder in den Android-Einstellungen unter Apps, Piekskalender, Speicher die Daten löschst. Exporte und Sicherungen, die du selbst angelegt hast, bleiben davon unberührt. Die löschst du dort, wo du sie abgelegt hast.

## Quellcode

Der vollständige Quellcode liegt in diesem Repository. Jede Aussage auf dieser Seite lässt sich dort nachprüfen, zum Beispiel im `AndroidManifest.xml` und in `app/src/main/res/xml/`.
