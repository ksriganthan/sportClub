package org.fhnw.sport.sportclub.Agent;

import java.util.Map;

/** Ein Tool-Aufruf des Agenten mit Eingabe und Ergebnis (JSON-String oder Fehlermeldung). */
public record AgentToolCall(String tool, Map<String, Object> input, String result, boolean error) {
}
