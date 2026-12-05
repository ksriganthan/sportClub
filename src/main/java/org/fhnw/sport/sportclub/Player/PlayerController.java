package org.fhnw.sport.sportclub.Player;

import org.springframework.data.domain.Sort;
import org.fhnw.sport.sportclub.Player.PlayerService.PlayerRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Lesen fuer alle Angemeldeten; Anlegen, Bearbeiten, Loeschen und Transfer nur fuer ADMIN (SecurityConfig). */
@RestController
@RequestMapping("/players")
public class PlayerController {

    private final PlayerRepository repository;
    private final TransferService transferService;
    private final PlayerService playerService;

    public PlayerController(PlayerRepository repository, TransferService transferService,
                            PlayerService playerService) {
        this.repository = repository;
        this.transferService = transferService;
        this.playerService = playerService;
    }

    @GetMapping()
    public List<Player> getPlayers() {
        return repository.findAll(Sort.by("playerID"));
    }

    @GetMapping("/{id}")
    public Player getPlayer(@PathVariable Integer id) {
        return repository.findById(id).orElseThrow(
                () -> new PlayerNotFoundException(id)
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Player createPlayer(@RequestBody(required = false) PlayerRequest request) {
        return playerService.create(request);
    }

    @PutMapping("/{id}")
    public Player updatePlayer(@PathVariable Integer id, @RequestBody(required = false) PlayerRequest request) {
        return playerService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePlayer(@PathVariable Integer id) {
        playerService.delete(id);
    }

    @PostMapping("/{id}/transfer")
    public Player transfer(@PathVariable Integer id, @RequestBody TransferRequest request) {
        return transferService.transfer(id, request);
    }
}
