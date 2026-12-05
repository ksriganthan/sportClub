package org.fhnw.sport.sportclub.Agent;

import java.util.Map;

/** Wird waehrend eines Agent-Laufs benachrichtigt, z. B. um die Schritte live an die UI zu streamen. */
public interface AgentListener {

    AgentListener NONE = new AgentListener() {
    };

    /** Zusammenfassung dessen, was das Modell gerade ueberlegt. */
    default void onThinking(String text) {
    }

    default void onToolCall(String id, String tool, Map<String, Object> input) {
    }

    default void onToolResult(String id, String tool, String result, boolean error) {
    }
}
