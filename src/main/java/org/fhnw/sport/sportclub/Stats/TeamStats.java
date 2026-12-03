package org.fhnw.sport.sportclub.Stats;

import java.math.BigDecimal;

public record TeamStats(Integer teamID, String name, int playerCount, double averageSkill, BigDecimal netWorth,
                        String bestPlayer) {
}
