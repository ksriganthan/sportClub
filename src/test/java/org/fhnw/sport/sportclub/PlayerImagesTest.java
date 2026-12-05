package org.fhnw.sport.sportclub;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.fhnw.sport.sportclub.Player.Player;
import org.fhnw.sport.sportclub.Player.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class PlayerImagesTest {

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Player player(String name) {
        return playerRepository.findAll().stream().filter(p -> p.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void spielerMitBildHabenUrlUndQuelle() {
        Player messi = player("Lionel Messi");
        assertThat(messi.getImageUrl()).startsWith("https://").contains("wikimedia.org");
        assertThat(messi.getImageSource()).isEqualTo("https://en.wikipedia.org/wiki/Lionel_Messi");
    }

    @Test
    void spielerOhneBildHabenKeineUrl() {
        // Kein eindeutiger Wikipedia-Artikel, bewusst ohne Bild
        Player juanCarlos = player("Juan Carlos Martín");
        assertThat(juanCarlos.getImageUrl()).isNull();
        assertThat(juanCarlos.getImageSource()).isNull();
    }

    @Test
    void jederEintragDerBilddateiGehoertZuEinemSpieler() throws Exception {
        Map<String, Object> images;
        try (InputStream in = new ClassPathResource("data/player-images.json").getInputStream()) {
            images = objectMapper.readValue(in, new TypeReference<>() {
            });
        }
        Set<String> names = playerRepository.findAll().stream().map(Player::getName).collect(Collectors.toSet());
        assertThat(names).containsAll(images.keySet());
        assertThat(playerRepository.findAll().stream().filter(p -> p.getImageUrl() != null).count())
                .isEqualTo(images.size());
    }
}
