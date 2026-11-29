package org.fhnw.sport.sportclub.Stats;

import org.fhnw.sport.sportclub.Skill.SkillType;

public record SkillStats(Integer skillID, SkillType skill, int playerCount, double averageLevel, Integer bestLevel,
                         String bestPlayer) {
}
