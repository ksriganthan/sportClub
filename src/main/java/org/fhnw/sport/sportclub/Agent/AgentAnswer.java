package org.fhnw.sport.sportclub.Agent;

import java.util.List;

/** Antwort des Agenten plus die Tool-Aufrufe und der Tokenverbrauch des gesamten Laufs. */
public record AgentAnswer(String answer, List<AgentToolCall> toolCalls, long inputTokens, long outputTokens) {
}
