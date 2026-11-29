package org.fhnw.sport.sportclub.Stats;

public record TeamStats(Integer teamID, String name, int playerCount, double averageSkill, Double netWorth,
                        String bestPlayer) {
}
