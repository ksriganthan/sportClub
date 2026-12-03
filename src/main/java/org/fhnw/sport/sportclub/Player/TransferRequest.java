package org.fhnw.sport.sportclub.Player;

import java.math.BigDecimal;

public record TransferRequest(Integer targetTeamId, BigDecimal fee) {
}
