#!/usr/bin/env python3
"""Fasst die JUnit-XML-Ergebnisse zusammen: Tests, Fehler, übersprungen."""
import pathlib
import sys
import xml.etree.ElementTree as ET

wurzel = pathlib.Path(sys.argv[1])
summe = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
for datei in sorted(wurzel.rglob("TEST-*.xml")):
    s = ET.parse(datei).getroot()
    for k in summe:
        summe[k] += int(s.get(k, 0))
    print(f"  {s.get('name').rsplit('.', 1)[-1]:<28} {s.get('tests'):>4} Tests, {int(s.get('failures', 0)) + int(s.get('errors', 0))} Fehler")
print(f"Gesamt: {summe['tests']} Tests, {summe['failures']} Fehlschläge, {summe['errors']} Fehler, {summe['skipped']} übersprungen")
sys.exit(1 if summe["failures"] or summe["errors"] else 0)
