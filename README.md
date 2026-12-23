# Piekskalender

Wann war's zuletzt, und wo? Piekskalender merkt es sich: Tagebuch und Erinnerung für regelmäßige Injektionen, für Android. Kostenlos, ohne Konto, die Daten bleiben auf dem Handy.

<p align="center">
  <img src="docs/bilder/heute.png" width="250" alt="Startseite Heute: Injektion heute fällig, darunter die Stelle laut deinem Plan mit kleiner Körperkarte, der Knopf Gespritzt, die Bilanz der letzten 30 Tage und der Vorrat.">
  <img src="docs/bilder/koerperkarte.png" width="250" alt="Körperkarte, Vorderseite: Bauch und Oberschenkel mit je sechs nummerierten Stellen, eingefärbt nach der Zeit seit der letzten Injektion, darunter die Legende.">
  <img src="docs/bilder/verlauf.png" width="250" alt="Verlauf: Monatskalender mit eingetragenen und geplanten Tagen, der Knopf PDF für die Praxis und die Liste der Einträge.">
</p>
<p align="center"><sub>Entwurfsansicht mit Beispieldaten, kann leicht von der App abweichen.</sub></p>

<p align="center">
  <a href="https://github.com/MarcelDIY/piekskalender/releases"><img src="docs/bilder/knopf-apk.svg" height="52" alt="APK herunterladen"></a>
  <a href="#updates-mit-obtainium"><img src="docs/bilder/knopf-obtainium.svg" height="52" alt="Updates mit Obtainium"></a>
</p>

<p align="center">Kein Konto. Keine Werbung. Daten bleiben auf dem Handy.</p>

Kein Play Store, Installation per APK, siehe [unten](#installieren).

## Kennst du das?

War das gestern oder vorgestern? Wo war ich zuletzt? Die Packung ist leer, und es ist Freitagabend.

Piekskalender merkt sich das für dich. Mit eingeschaltetem Plan sind es zwei Tipps: „Gespritzt“, dann „Speichern“. Ohne Plan wählst du die Stelle dazu selbst. Die nächste Erinnerung stellt sich von selbst.

<p align="center"><img src="docs/bilder/eintragen.gif" width="250" alt="Eintragen in zwei Tipps: Auf der Startseite Gespritzt antippen, im Blatt Injektion eintragen auf Speichern tippen, danach zeigt die Startseite Erledigt und die nächste Injektion."></p>

## Was die App macht

- **Fälligkeit:** Die Startseite zeigt, wann die letzte Injektion war und wann die nächste fällig ist. Den Rhythmus legst du selbst fest, von jeden Tag bis alle 14 Tage.
- **Erinnerung:** Du wirst zur eingestellten Uhrzeit erinnert, wenn du die Erlaubnisse gesetzt hast (die App zeigt dir, was noch fehlt). Auf Wunsch kommt 30 Minuten vorher ein Vorab-Hinweis. Verlass dich bei wichtigen Terminen nicht allein auf eine Erinnerung.
- **Körperkarte:** Acht Bereiche mit je sechs Stellen. Jede Stelle zeigt, wie viele Tage sie her ist. Welche du nimmst, entscheidest du.
- **Plan:** Dein eigener Plan, wenn du willst. Du legst eine Reihenfolge der Bereiche fest, die App zeigt dir die nächste Stelle nach diesem Plan. Die Vorlage ist das Schema aus Packungsbeilagen. Stimm sie mit deiner Praxis ab. Die Funktion lässt sich abschalten.
- **Nachtragen:** Vergessen einzutragen? Nachtragen geht mit Datum. Einträge lassen sich auch später korrigieren oder löschen.
- **Vorrat:** Trag eine neue Packung ein, die App zeigt, wie viele Einheiten übrig sind und bis wann sie reichen. Wird es knapp, steht in der App „Nachbestellen“. Eine Benachrichtigung dafür gibt es nicht.
- **PDF:** Für den Termin in der Praxis gibt es den Verlauf als PDF. Dazu kommen Exporte als CSV und JSON und auf Wunsch eine Sicherung in dein Heimnetz.

Das Medikament trägst du selbst ein, oder du lässt das Feld leer. Dann steht in der Erinnerung nur „Injektion fällig“.

## Deine Daten

Kein Konto. Keine Werbung. Kein Tracking. Nichts verlässt das Handy, außer du schickst es weg.

- Alle Einträge liegen nur in der App auf deinem Handy.
- Es gibt keine Analyse, keine Absturzberichte an Dritte und keine Verbindung zu einem Server des Projekts.
- Die App nimmt nicht an der Android-Cloud-Sicherung teil. Beim Umzug auf ein neues Handy überträgt Android die Daten direkt vom alten Handy (ab Android 12). Zusätzlich kannst du per JSON-Export oder Sicherung ins Heimnetz eine Kopie zum Aufbewahren anlegen. Zurück in die App einlesen geht bisher nicht.
- Ins Netz geht die App nur, wenn du eine eigene WebDAV-Adresse einträgst, zum Beispiel deinen Speicher im Heimnetz. Das Passwort für die Sicherung wird verschlüsselt gespeichert.

Die Berechtigungen und warum es sie braucht:

| Berechtigung | Wofür |
|---|---|
| Benachrichtigungen | Die Erinnerung anzeigen |
| Exakte Alarme | Die Erinnerung zur eingestellten Minute auslösen |
| Nach dem Neustart starten | Die Erinnerung nach einem Neustart wieder planen |
| Akku-Optimierung ausnehmen | Damit Android die Erinnerung nicht verschluckt |
| Internet | Nur für die Sicherung an die WebDAV-Adresse, die du selbst einträgst |
| Geräte im lokalen Netzwerk | Ab Android 17 nötig, um einen Speicher im Heimnetz zu erreichen |
| Netzwerkstatus abrufen (`ACCESS_NETWORK_STATE`) | Kommt mit der Android-Bibliothek WorkManager, die die automatische Sicherung im Hintergrund ausführt. Damit wartet die Sicherung, bis das Handy im WLAN ist |
| Ruhezustand verhindern (`WAKE_LOCK`) | Kommt mit WorkManager. Damit eine laufende Sicherung nicht abbricht, wenn das Handy einschläft |
| Vordergrunddienst (`FOREGROUND_SERVICE`) | Kommt mit WorkManager. Die App selbst startet keinen Vordergrunddienst |

Mehr dazu steht in [docs/datenschutz.md](docs/datenschutz.md).

## Installieren

Piekskalender läuft ab Android 10. Es gibt die App nicht im Play Store, sondern als APK-Datei unter [Releases](../../releases).

1. Lade die Datei `piekskalender-<version>.apk` aus dem neuesten Release herunter. Sie landet im Ordner „Download“, schneller geht es über die Benachrichtigung zum fertigen Download.
2. Tippe auf die Benachrichtigung oder öffne die Datei im Ordner „Download“. Android fragt einmal nach „Unbekannte Apps installieren“. Erlaube das für den Browser (oder die Dateien-App, mit der du die Datei öffnest).
3. Prüfe vor dem ersten Start die Signatur, wie in [docs/signatur.md](docs/signatur.md) beschrieben. Das ist freiwillig, aber empfohlen.

### Warnungen beim Installieren und was sie bedeuten

Beim Installieren zeigen Android und Google Warnungen. Das ist zu erwarten und kein Fehler: Die App kommt nicht aus dem Play Store, deshalb kennt Google sie nicht. Je nach Handy siehst du eine oder mehrere der folgenden Meldungen.

**Unbekannte Apps installieren.** Android fragt, ob die App, mit der du die Datei öffnest, Apps installieren darf. Auf einem Pixel heißt der Schalter „Dieser Quelle vertrauen“. Du findest ihn auch unter Einstellungen → Apps → Spezieller App-Zugriff → „Installieren unbekannter Apps“. Bei anderen Herstellern heißt es ähnlich.

**Samsung: „Unbekannte App gesperrt“.** Ab One UI 6.1.1 ist auf Samsung-Handys die „Automatische Sperre“ ab Werk eingeschaltet. Sie lässt keine Apps aus unbekannten Quellen zu. Schalte sie für die Installation aus: Einstellungen → Sicherheit und Datenschutz → Automatische Sperre. Nach der Installation kannst du sie wieder einschalten.

**Play Protect empfiehlt einen Scan.** Google Play Protect fragt, ob du die App vor der Installation prüfen lassen willst, weil sie noch nie gescannt wurde. Stimmst du zu, schickt das Handy App-Details an Google, die dort auf Codeebene bewertet werden. Kurz danach zeigt das Handy, ob die Installation höchstwahrscheinlich sicher ist. Für den Piekskalender ist der Scan unbedenklich und empfohlen.

Eine strengere Sperre, bei der Play Protect die Installation ganz blockiert, gilt nur für Apps, die SMS lesen, Benachrichtigungen anderer Apps mitlesen oder Bedienungshilfen nutzen wollen. Der Piekskalender verlangt keine dieser Berechtigungen, das betrifft ihn nicht.

Google führt außerdem eine Überprüfung von App-Entwicklern ein. Für direkt geladene APKs gilt sie in Deutschland Stand Dezember 2026 noch nicht. Google beginnt ab Januar 2027 schrittweise weltweit, wann Deutschland an der Reihe ist, steht noch nicht fest.

Ob die Datei wirklich aus diesem Projekt stammt, zeigt keine dieser Warnungen. Das prüfst du selbst mit der Prüfsumme und dem Fingerabdruck der Signatur, siehe [docs/signatur.md](docs/signatur.md).

### Updates mit Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) holt neue Versionen direkt aus den Releases dieses Projekts.

1. Installiere Obtainium.
2. Tippe auf „App hinzufügen“ und trag die Adresse dieser Projektseite ein: `https://github.com/MarcelDIY/piekskalender`
3. Tippe auf „Hinzufügen“ und dann auf „Installieren“.

Android installiert ein Update nur, wenn es mit demselben Schlüssel signiert ist wie die installierte App. Die erste Installation prüfst du am besten selbst, siehe [docs/signatur.md](docs/signatur.md).

## Was die App nicht ist

Piekskalender ist ein Tagebuch mit Erinnerung. Es gibt keine medizinischen Empfehlungen und ersetzt keine Absprache mit deiner Arztpraxis. Die Anzeige der nächsten Stelle ist nur eine Reihenfolge, die du selbst festlegst, keine Empfehlung der App. Welche Stellen für dein Medikament geeignet sind, steht in der Packungsbeilage oder kommt aus deiner Praxis.

Die App wird ohne jede Gewähr bereitgestellt, siehe die Abschnitte 15 und 16 der [Lizenz](LICENSE).

## Handbuch und häufige Fragen

Das ausführliche Handbuch steht in [docs/handbuch.md](docs/handbuch.md).

**Kostet die App etwas?** Nein. Es gibt keine Werbung, keine Käufe in der App und keine Spendenaufrufe.

**Brauche ich ein Konto?** Nein.

**Kann ich den Rhythmus ändern?** Ja, in den Einstellungen unter „Rhythmus“, von jeden Tag bis alle 14 Tage.

**Was, wenn ich heute nicht spritze?** Trag nichts ein und wisch die Erinnerung weg, oder tipp ab Version 0.2.1 auf „Heute nicht mehr erinnern“. Dann kommt heute keine Erinnerung mehr. Morgen kommt sie zur gleichen Uhrzeit wieder, der nächste Termin rechnet ab dem Tag, an dem du einträgst. Mehr dazu im [Handbuch](docs/handbuch.md#4-erinnerungen).

**Was passiert mit meinen Daten, wenn ich die App lösche?** Sie sind dann weg. Vorher kannst du PDF, CSV oder JSON exportieren. Zurück in die App einlesen geht bisher nicht.

**Gibt es eine iPhone-Version?** Nein.

## Hobby-Projekt

Piekskalender ist ein privates Hobby-Projekt. Es ist kostenlos, ohne Werbung, ohne Spenden und ohne Datenerhebung. Fehler meldest du bitte als [Issue](../../issues). Es gibt keine Zusage, wann oder ob ein Fehler behoben wird.

Bitte poste in Issues keine Gesundheitsdaten, keine Exporte und keine Screenshots mit deinen eigenen Einträgen.

Wer die App selbst bauen möchte, findet alles in [docs/bauen.md](docs/bauen.md). Die Änderungen je Version stehen im [CHANGELOG](CHANGELOG.md).

## Lizenz

GNU General Public License Version 3, siehe [LICENSE](LICENSE). Die Schrift DM Mono steht unter der SIL Open Font License 1.1.

## English summary

Piekskalender is a free Android app (Android 10 or later) for people who give themselves regular injections. It keeps a diary of each injection with body area and site, reminds you at a set time with a rhythm of every 1 to 14 days, shows how many days ago each site was used, and tracks your supply. An optional plan shows the next site in an order you define yourself. You can export your history as PDF, CSV or JSON and optionally back it up to your own WebDAV server at home. There is no account, no ads, no tracking, and all data stays on your phone. The app gives no medical advice and does not replace talking to your doctor's office. The user interface is in German only. This is a hobby project without support commitments, licensed under GPL-3.0.

Because the APK is installed from outside the Play Store, Android and Google Play Protect show warnings during installation. This is expected: the app requests no SMS, notification access or accessibility permissions, and you can verify the APK yourself as described in [docs/signatur.md](docs/signatur.md).
