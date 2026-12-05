package org.fhnw.sport.sportclub.Agent;

import java.util.List;

/** Antwort des Agenten plus die Namen der Tools, die er dafuer aufgerufen hat. */
public record AgentAnswer(String answer, List<String> toolCalls) {
}
