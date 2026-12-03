---
name: geld-pruefen
description: Anleitung für Code mit Geldbeträgen, etwa Ablösesummen oder netWorth. Verwenden, wenn Geldbeträge berechnet, gespeichert oder verglichen werden.
---

# Geldbeträge richtig behandeln

## Regeln

1. Geldbeträge immer als `BigDecimal`, nie als `double`, `Double` oder `float`.
2. Einen `BigDecimal` aus Text erzeugen, also `new BigDecimal("12.50")`, nie aus einer Kommazahl wie `new BigDecimal(12.5)`.
3. Beträge mit `compareTo` vergleichen, nicht mit `equals`. `equals` hält `1.0` und `1.00` für verschieden.
4. Auf zwei Nachkommastellen runden mit `setScale(2, RoundingMode.HALF_UP)`.
5. Negative Beträge und `null` vor jeder Berechnung ablehnen.

## Vorgehen bei einer Änderung

1. Alle Stellen suchen, an denen der Betrag vorkommt, also Entity, Request, Service und Tests.
2. Den Typ überall gleichzeitig umstellen, sonst passen die Teile nicht zusammen.
3. Für jeden Grenzfall einen Test schreiben, also null, negativ, null Franken und ein Betrag mit vielen Nachkommastellen.