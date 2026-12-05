package org.fhnw.sport.sportclub.Agent;

/** Eine fruehere Frage samt Antwort, damit der Agent Rueckfragen im Chat versteht. */
public record AgentExchange(String question, String answer) {
}
