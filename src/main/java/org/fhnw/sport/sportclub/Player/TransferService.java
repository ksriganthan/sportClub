package org.fhnw.sport.sportclub.Player;

import org.fhnw.sport.sportclub.Team.Team;
import org.fhnw.sport.sportclub.Team.TeamNotFoundException;
import org.fhnw.sport.sportclub.Team.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TransferService {

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;

    public TransferService(PlayerRepository playerRepository, TeamRepository teamRepository) {
        this.playerRepository = playerRepository;
        this.teamRepository = teamRepository;
    }

    // Wechselt den Spieler ins Zielteam; die Abloesesumme wird vom Zielteam an das abgebende Team gebucht.
    public Player transfer(Integer playerId, TransferRequest request) {
        if (request == null || request.targetTeamId() == null) {
            throw new InvalidTransferException("Zielteam fehlt");
        }
        if (request.fee() == null || request.fee() < 0) {
            throw new InvalidTransferException("Abloesesumme fehlt oder ist negativ");
        }

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new PlayerNotFoundException(playerId));
        Team target = teamRepository.findById(request.targetTeamId())
                .orElseThrow(() -> new TeamNotFoundException(request.targetTeamId()));
        Team source = player.getCurrentTeam();

        if (target.equals(source)) {
            throw new TransferRejectedException("Transfer ins eigene Team ist nicht erlaubt");
        }
        if (target.getNetWorth() < request.fee()) {
            throw new TransferRejectedException("netWorth des Zielteams reicht fuer die Abloesesumme nicht aus");
        }

        target.setNetWorth(target.getNetWorth() - request.fee());
        // Spieler ohne aktuelles Team: keine Gutschrift
        if (source != null) {
            source.setNetWorth(source.getNetWorth() + request.fee());
        }
        player.setCurrentTeam(target);
        return playerRepository.save(player);
    }
}
