package org.fhnw.sport.sportclub.Player;

import org.fhnw.sport.sportclub.Coach.Coach;
import org.fhnw.sport.sportclub.Team.Team;
import org.fhnw.sport.sportclub.Team.TeamNotFoundException;
import org.fhnw.sport.sportclub.Team.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@Transactional
public class TransferService {

    private static final BigDecimal PROCESSING_FEE_RATE = new BigDecimal("0.02");

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;

    public TransferService(PlayerRepository playerRepository, TeamRepository teamRepository) {
        this.playerRepository = playerRepository;
        this.teamRepository = teamRepository;
    }

    // Gebühr: 2 Prozent der Ablösesumme
    // Wechselt den Spieler ins Zielteam; die Abloesesumme wird vom Zielteam an das abgebende Team gebucht.
    public Player transfer(Integer playerId, TransferRequest request) {
        if (request == null || request.targetTeamId() == null) {
            throw new InvalidTransferException("Zielteam fehlt");
        }
        if (request.fee() == null || request.fee().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidTransferException("Abloesesumme fehlt oder ist negativ");
        }
        BigDecimal fee = request.fee().setScale(2, RoundingMode.HALF_UP);
        BigDecimal processingFee = fee.multiply(PROCESSING_FEE_RATE)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalCost = fee.add(processingFee);

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new PlayerNotFoundException(playerId));
        Team target = teamRepository.findById(request.targetTeamId())
                .orElseThrow(() -> new TeamNotFoundException(request.targetTeamId()));
        Team source = player.getCurrentTeam();

        if (target.equals(source)) {
            throw new TransferRejectedException("Transfer ins eigene Team ist nicht erlaubt");
        }
        if (target.getNetWorth().compareTo(totalCost) < 0) {
            throw new TransferRejectedException("netWorth des Zielteams reicht fuer die Abloesesumme und Gebuehr nicht aus");
        }

        target.setNetWorth(target.getNetWorth().subtract(totalCost));
        // Spieler ohne aktuelles Team: keine Gutschrift
        if (source != null) {
            source.setNetWorth(source.getNetWorth().add(fee));
        }
        // Beide Seiten der Beziehung pflegen, damit Abfragen in derselben Transaktion den neuen Kader sehen
        if (source != null) {
            source.getPlayers().remove(player);
        }
        target.getPlayers().add(player);
        player.setCurrentTeam(target);
        // Der Spieler wechselt zum Trainer des neuen Teams (sonst bliebe der alte Trainer zugeordnet)
        if (player.getCoach() != null) {
            player.getCoach().getPlayers().remove(player);
            player.setCoach(null);
        }
        if (!target.getCoaches().isEmpty()) {
            Coach coach = target.getCoaches().getFirst();
            player.setCoach(coach);
            coach.getPlayers().add(player);
        }
        return playerRepository.save(player);
    }

}
