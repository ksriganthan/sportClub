package org.fhnw.sport.sportclub.Player;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/players")
public class PlayerController {

    @Autowired
    private PlayerRepository repository;

    private final TransferService transferService;

    public PlayerController(PlayerRepository repository, TransferService transferService) {
        this.repository = repository;
        this.transferService = transferService;
    }

    @GetMapping()
    public List<Player> getPlayers() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public Player getPlayer(@PathVariable Integer id) {
        return repository.findById(id).orElseThrow(
                () -> new PlayerNotFoundException(id)
        );
    }

    @PostMapping("/{id}/transfer")
    public Player transfer(@PathVariable Integer id, @RequestBody TransferRequest request) {
        return transferService.transfer(id, request);
    }
}
