---
name: review
description: Prüft die Änderungen gegenüber master auf fehlende Tests, Fehlerbehandlung/HTTP-Statuscodes, Geldbeträge als Double und Kundendaten/API-Schlüssel. Verwenden bei "review", "prüf meine Änderungen" oder vor einem Commit/PR.
---

# Review der Änderungen seit master

Prüfe nur, was sich gegenüber `master` geändert hat. Bestehender Code ausserhalb des Diffs wird nicht bemängelt.

## 1. Diff ermitteln

```bash
git diff master...HEAD          # committete Änderungen des Branches
git diff HEAD                   # uncommittete Änderungen (staged und unstaged)
git status --short              # neue, nicht verfolgte Dateien
```

Neue untracked Dateien (`??`) mit Read lesen, sie fehlen im Diff. Ist der Branch `master` selbst, nur `git diff HEAD` und untracked Dateien verwenden. Ist der Diff leer, das melden und aufhören.

## 2. Prüfpunkte

1. **Fehlende Tests für neue Logik**
   - Jede neue oder geänderte Methode mit Verzweigung, Berechnung oder Fehlerpfad braucht mindestens einen Test unter `src/test/java` (Projektregel: jede neue Funktion mindestens einen Test).
   - Neue Fehlerpfade (Exceptions, 4xx) brauchen einen eigenen Test.
   - Datenverändernde Tests müssen `@Transactional` sein, sonst brechen die Zahlen in `StatsServiceTest`.
   - Wurden `LoadDatabase`-Testdaten geändert, müssen die Assertions in `StatsServiceTest` angepasst sein.
   - Reine Kommentar-, Format- oder Getter/Setter-Änderungen brauchen keinen Test.

2. **Fehlerbehandlung und HTTP-Statuscodes**
   - Fehlende oder ungültige Eingabe: 400. Unbekannte Ressource: 404 (`*NotFoundException`). Fachlicher Konflikt (z. B. zu wenig `netWorth`, Transfer ins eigene Team): 409. Ausfall eines externen Dienstes (Anthropic): 503.
   - Kein nacktes `500` durch ungeprüfte `null`-Werte, `Optional.get()` ohne Prüfung oder verschluckte Exceptions (`catch` ohne Behandlung).
   - Neue Exceptions brauchen eine Zuordnung zu einem Statuscode (`@ResponseStatus` oder Handler), sonst wird daraus ein 500.
   - Neue Controller-Methoden: stimmen Statuscode bei Erfolg (200/201/204) und Rückgabetyp?

3. **Geldbeträge mit Double statt BigDecimal**
   - In geänderten oder neuen Zeilen: Beträge (`netWorth`, `fee`, Preise, Ablösesummen, Gehälter) als `double`/`Double`/`float` sind zu beanstanden, gewünscht ist `BigDecimal`. Dazu gehören auch Vergleiche mit `<`/`>` und Rechnen mit `+`/`-` auf solchen Werten.
   - Hinweis: Im Bestand sind `Team.netWorth` und `TransferRequest.fee` bereits `Double`. Das nur als einmaligen Hinweis «Altlast» nennen, wenn der Diff diese Felder berührt, und nicht als neuen Fehler zählen, ausser der Diff führt weitere Double-Beträge ein.
   - `BigDecimal` mit `new BigDecimal(double)` ist ebenfalls falsch, richtig sind `BigDecimal.valueOf` oder String-Konstruktor. Vergleich per `compareTo`, nicht `equals`.

4. **Kundendaten oder API-Schlüssel im Code oder in Prompts**
   - Im Diff nach Schlüsseln und Zugangsdaten suchen: `sk-ant-`, `ANTHROPIC_API_KEY=` mit Wert, `api[_-]?key`, `secret`, `token`, `password`, `Bearer `, private Schlüssel.
   - Echte Personendaten (Namen, E-Mail, Telefon, Adresse, IBAN) in Code, Testdaten, Konfiguration oder im Prompt von `SummaryService`. Die fiktiven Seed-Daten in `LoadDatabase` (Messi, Ronaldo, Barcelona …) sind erlaubt.
   - Der Schlüssel darf nur über die Umgebungsvariable `ANTHROPIC_API_KEY` kommen. Auch `.claude/settings.local.json`, `.env` und `application*.properties` im Diff prüfen.
   - Fund immer als **kritisch** melden. Den Schlüsselwert in der Ausgabe nicht wiedergeben, nur Datei und Zeile nennen.

## 3. Ausgabe

Eine kurze Liste auf Deutsch, nach Wichtigkeit sortiert: kritisch → wichtig → gering. Pro Eintrag eine Zeile im Format:

```
[kritisch|wichtig|gering] Datei:Zeile – Problem (Prüfpunkt 1–4) → Vorschlag
```

Reihenfolge der Gewichtung: Schlüssel/Kundendaten (kritisch) vor falschen Statuscodes/fehlender Fehlerbehandlung, vor Double-Beträgen, vor fehlenden Tests. Innerhalb gleicher Stufe die schwerwiegendere zuerst.

Am Ende eine Zeile «Geprüft: N Dateien» und, wenn nichts gefunden wurde, ausdrücklich «Keine Beanstandungen». Keine Befunde erfinden und nichts aufzählen, was in Ordnung ist.

Der Skill ändert keinen Code, führt keine Commits aus und schlägt Korrekturen nur vor.
