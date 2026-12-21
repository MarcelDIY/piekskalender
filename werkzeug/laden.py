#!/usr/bin/env python3
"""Download-Helfer für die Werkzeugkette (nur urllib, kein curl/wget).

Aufrufe:
  laden.py holen <url> <zieldatei> [sha256|sha1:<hex>]   – lädt mit Fortschritt, prüft Prüfsumme
  laden.py text <url>                                      – gibt den Inhalt einer kleinen Textdatei aus
  laden.py versionen                                       – zeigt neueste stabile Versionen der Bausteine
Erlaubte Quellen: Adoptium, dl.google.com, Maven Central, Google Maven, Gradle.
"""
import hashlib
import re
import sys
import urllib.request

ERLAUBT = (
    "https://api.adoptium.net/", "https://github.com/adoptium/", "https://objects.githubusercontent.com/",
    "https://release-assets.githubusercontent.com/",
    "https://dl.google.com/", "https://repo1.maven.org/", "https://repo.maven.apache.org/",
    "https://services.gradle.org/", "https://downloads.gradle.org/", "https://downloads.gradle-dn.com/",
    "https://maven.google.com/",
)


def pruefe_quelle(url):
    if not url.startswith(ERLAUBT):
        sys.exit(f"Quelle nicht erlaubt: {url}")


def oeffnen(url, timeout=60):
    pruefe_quelle(url)
    req = urllib.request.Request(url, headers={"User-Agent": "medi-tagebuch-einrichtung"})
    antwort = urllib.request.urlopen(req, timeout=timeout)
    pruefe_quelle(antwort.geturl())  # auch Weiterleitungsziel prüfen
    return antwort


def text(url):
    with oeffnen(url, 30) as a:
        return a.read().decode("utf-8")


def holen(url, ziel, pruef=None):
    algo, soll = "sha256", None
    if pruef:
        if ":" in pruef:
            algo, soll = pruef.split(":", 1)
        else:
            soll = pruef
    h = hashlib.new(algo)
    with oeffnen(url, 120) as a, open(ziel + ".teil", "wb") as f:
        gesamt = int(a.headers.get("Content-Length") or 0)
        gelesen, naechste = 0, 0
        while True:
            block = a.read(1 << 20)
            if not block:
                break
            f.write(block)
            h.update(block)
            gelesen += len(block)
            if gesamt and gelesen * 100 // gesamt >= naechste:
                print(f"  {gelesen * 100 // gesamt:3d} %  ({gelesen >> 20} MB)", flush=True)
                naechste += 20
    ist = h.hexdigest()
    if soll and ist.lower() != soll.lower():
        sys.exit(f"Prüfsumme falsch für {url}: {ist} statt {soll}")
    import os
    os.replace(ziel + ".teil", ziel)
    print(f"OK {ziel} ({algo} {ist[:16]}…{' geprüft' if soll else ' ungeprüft'})")


def stabil(v):
    return re.fullmatch(r"[0-9]+(\.[0-9]+)*", v) is not None


def maven_neueste(basis, gruppe, artefakt, filter_=stabil):
    xml = text(f"{basis}/{gruppe.replace('.', '/')}/{artefakt}/maven-metadata.xml")
    vs = re.findall(r"<version>([^<]+)</version>", xml)
    vs = [v for v in vs if filter_(v)]
    return vs[-6:]


def versionen():
    g = "https://dl.google.com/dl/android/maven2"
    m = "https://repo1.maven.org/maven2"
    print("gradle current:", text("https://services.gradle.org/versions/current")[:300])
    for basis, gr, art, f in [
        (g, "com.android.tools.build", "gradle", stabil),
        (m, "org.jetbrains.kotlin", "kotlin-gradle-plugin", stabil),
        (m, "com.google.devtools.ksp", "symbol-processing-gradle-plugin", lambda v: re.fullmatch(r"[0-9.]+(-[0-9.]+)?", v) is not None),
        (g, "androidx.compose", "compose-bom", stabil),
        (g, "androidx.room", "room-runtime", stabil),
        (g, "androidx.datastore", "datastore-preferences", stabil),
        (g, "androidx.work", "work-runtime-ktx", stabil),
        (g, "androidx.activity", "activity-compose", stabil),
        (g, "androidx.lifecycle", "lifecycle-viewmodel-compose", stabil),
        (g, "androidx.core", "core-ktx", stabil),
        (g, "androidx.compose.material3", "material3", stabil),
        (m, "com.squareup.okhttp3", "okhttp", stabil),
        (m, "junit", "junit", stabil),
    ]:
        try:
            print(f"{gr}:{art}:", maven_neueste(basis, gr, art, f))
        except Exception as e:  # noqa: BLE001
            print(f"{gr}:{art}: FEHLER {e}")


def jdk_info(major):
    """Gibt 'link sha256' des aktuellen Temurin-JDK (Linux x64) aus."""
    import json
    daten = json.loads(text(f"https://api.adoptium.net/v3/assets/latest/{major}/hotspot"
                            "?architecture=x64&image_type=jdk&os=linux&vendor=eclipse"))
    p = daten[0]["binary"]["package"]
    print(p["link"], p["checksum"])


def cmdline_info():
    """Gibt 'url sha1' der aktuellen Android-cmdline-tools (Linux) aus."""
    xml = text("https://dl.google.com/android/repository/repository2-3.xml")
    block = xml.split('path="cmdline-tools;latest"', 1)[1].split("</remotePackage>", 1)[0]
    for archiv in re.findall(r"<archive>(.*?)</archive>", block, re.S):
        if "<host-os>linux</host-os>" in archiv:
            sha1 = re.search(r'<checksum type="sha1">([0-9a-f]+)</checksum>', archiv).group(1)
            url = re.search(r"<url>([^<]+)</url>", archiv).group(1)
            print("https://dl.google.com/android/repository/" + url, sha1)
            return
    sys.exit("cmdline-tools für Linux nicht gefunden")


def gradle_info(version):
    """Gibt 'url sha256' der Gradle-Distribution (bin) aus."""
    url = f"https://services.gradle.org/distributions/gradle-{version}-bin.zip"
    print(url, text(url + ".sha256").strip())


if __name__ == "__main__":
    if len(sys.argv) >= 3 and sys.argv[1] == "jdk-info":
        jdk_info(sys.argv[2])
    elif len(sys.argv) >= 2 and sys.argv[1] == "cmdline-info":
        cmdline_info()
    elif len(sys.argv) >= 3 and sys.argv[1] == "gradle-info":
        gradle_info(sys.argv[2])
    elif len(sys.argv) >= 2 and sys.argv[1] == "versionen":
        versionen()
    elif len(sys.argv) >= 3 and sys.argv[1] == "text":
        print(text(sys.argv[2]))
    elif len(sys.argv) >= 4 and sys.argv[1] == "holen":
        holen(sys.argv[2], sys.argv[3], sys.argv[4] if len(sys.argv) > 4 else None)
    else:
        sys.exit(__doc__)
