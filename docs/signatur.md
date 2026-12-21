# Signatur prüfen

Jede APK aus den Releases ist mit demselben Schlüssel signiert. Wenn du vor der ersten Installation prüfst, dass die Signatur stimmt, weißt du, dass die Datei aus diesem Projekt stammt und unterwegs nicht verändert wurde.

## Der Fingerabdruck

SHA-256 des Signaturzertifikats:

```
9e986c686f7d2f7864b40e9a79b471e9819e889b91a1bfc98dbe89fa97b7f76f
```

Dasselbe in der Schreibweise, die viele Apps anzeigen:

```
9E:98:6C:68:6F:7D:2F:78:64:B4:0E:9A:79:B4:71:E9:81:9E:88:9B:91:A1:BF:C9:8D:BE:89:FA:97:B7:F7:6F
```

Paketname: `de.marceldiy.meditagebuch`

Im Zertifikat steht als Name noch der frühere Arbeitsname „Medi-Tagebuch“. Das ist richtig so, denn der Schlüssel kann sich nicht ändern, ohne dass Updates brechen.

## Prüfen am Computer

Mit `apksigner` aus den Android Build-Tools:

```
apksigner verify --print-certs piekskalender-0.2.0.apk
```

In der Ausgabe muss die Zeile `certificate SHA-256 digest:` genau den Fingerabdruck von oben zeigen.

## Prüfen auf dem Handy

Die App [AppVerifier](https://github.com/soupslurpr/AppVerifier) zeigt Paketname und Fingerabdruck einer installierten App an. Installiere Piekskalender, öffne AppVerifier, wähle Piekskalender und vergleiche den Fingerabdruck mit dem oben. Stimmt er nicht, deinstalliere die App wieder.

## Prüfsumme der Datei

Zu jedem Release gehört eine Datei mit der Endung `.sha256`. Sie enthält die SHA-256-Prüfsumme der APK-Datei. Die Prüfsumme steht auch in den Release-Notizen.

```
sha256sum -c piekskalender-0.2.0.apk.sha256
```

Die Ausgabe muss `OK` lauten. Die Prüfsumme zeigt, dass die Datei vollständig heruntergeladen wurde. Dass sie aus diesem Projekt stammt, zeigt erst der Fingerabdruck des Zertifikats.

## Was Obtainium prüft und was nicht

Obtainium lädt die APK aus den Releases dieses Projekts und übergibt sie an Android.

- **Updates:** Android installiert ein Update nur, wenn es mit demselben Schlüssel signiert ist wie die installierte App. Eine fremd signierte Datei lehnt Android ab. Bei Updates prüft also Android selbst.
- **Erste Installation:** Hier gibt es noch keine installierte App zum Vergleichen. Android nimmt jede gültig signierte APK an. Prüfe deshalb bei der ersten Installation den Fingerabdruck selbst, mit AppVerifier oder `apksigner`.
