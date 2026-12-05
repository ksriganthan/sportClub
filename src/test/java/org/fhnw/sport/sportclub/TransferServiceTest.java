package org.fhnw.sport.sportclub;

import org.fhnw.sport.sportclub.Player.InvalidTransferException;
import org.fhnw.sport.sportclub.Player.Player;
import org.fhnw.sport.sportclub.Player.PlayerNotFoundException;
import org.fhnw.sport.sportclub.Player.PlayerRepository;
import org.fhnw.sport.sportclub.Player.TransferRejectedException;
import org.fhnw.sport.sportclub.Player.TransferRequest;
import org.fhnw.sport.sportclub.Player.TransferService;
import org.fhnw.sport.sportclub.Team.Team;
import org.fhnw.sport.sportclub.Team.TeamNotFoundException;
import org.fhnw.sport.sportclub.Team.TeamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// @Transactional: Rollback pro Test, damit StatsServiceTest die Ausgangsdaten sieht
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TransferServiceTest {

    @Autowired
    private TransferService service;
    @Autowired
    private PlayerRepository playerRepository;
    @Autowired
    private TeamRepository teamRepository;
    @Autowired
    private MockMvc mvc;

    private Player messi;
    private Team barcelona;
    private Team madrid;

    @BeforeEach
    void setUp() {
        messi = playerRepository.findAll().stream().filter(p -> p.getName().equals("Lionel Messi")).findFirst().orElseThrow();
        barcelona = teamRepository.findAll().stream().filter(t -> t.getName().equals("FC Barcelona")).findFirst().orElseThrow();
        madrid = teamRepository.findAll().stream().filter(t -> t.getName().equals("Real Madrid")).findFirst().orElseThrow();
    }

    @Test
    void transferBucht_summeUmUndWechseltTeam() {
        Player result = service.transfer(messi.getPlayerID(), new TransferRequest(madrid.getTeamID(), new BigDecimal("200")));

        assertEquals(madrid, result.getCurrentTeam());
        assertEquals(new BigDecimal("296.00"), madrid.getNetWorth());
        assertEquals(new BigDecimal("1200.00"), barcelona.getNetWorth());
    }

    @Test
    void transferAktualisiertKaderUndTrainer() {
        service.transfer(messi.getPlayerID(), new TransferRequest(madrid.getTeamID(), new BigDecimal("200")));

        org.assertj.core.api.Assertions.assertThat(madrid.getPlayers()).contains(messi);
        org.assertj.core.api.Assertions.assertThat(barcelona.getPlayers()).doesNotContain(messi);
        assertEquals("Carlo Ancelotti", messi.getCoach().getName());
        org.assertj.core.api.Assertions.assertThat(barcelona.getCoaches().getFirst().getPlayers()).doesNotContain(messi);
        org.assertj.core.api.Assertions.assertThat(madrid.getCoaches().getFirst().getPlayers()).contains(messi);
    }

    @Test
    void zuWenigNetWorthWirdAbgelehnt() {
        assertThrows(TransferRejectedException.class,
                () -> service.transfer(messi.getPlayerID(), new TransferRequest(madrid.getTeamID(), new BigDecimal("600"))));
        assertEquals(new BigDecimal("500.00"), madrid.getNetWorth());
        assertEquals(new BigDecimal("1000.00"), barcelona.getNetWorth());
        assertEquals(barcelona, messi.getCurrentTeam());
    }

    @Test
    void transferInEigenesTeamWirdAbgelehnt() {
        assertThrows(TransferRejectedException.class,
                () -> service.transfer(messi.getPlayerID(), new TransferRequest(barcelona.getTeamID(), new BigDecimal("10"))));
        assertEquals(new BigDecimal("1000.00"), barcelona.getNetWorth());
    }

    @Test
    void negativeOderFehlendeSummeWirdAbgelehnt() {
        assertThrows(InvalidTransferException.class,
                () -> service.transfer(messi.getPlayerID(), new TransferRequest(madrid.getTeamID(), new BigDecimal("-1"))));
        assertThrows(InvalidTransferException.class,
                () -> service.transfer(messi.getPlayerID(), new TransferRequest(madrid.getTeamID(), null)));
        assertEquals(new BigDecimal("500.00"), madrid.getNetWorth());
        assertEquals(barcelona, messi.getCurrentTeam());
    }

    @Test
    void gebuehrWirdAufZweiNachkommastellenGerundet() {
        Player result = service.transfer(messi.getPlayerID(),
                new TransferRequest(madrid.getTeamID(), new BigDecimal("123.456")));

        assertEquals(madrid, result.getCurrentTeam());
        assertEquals(new BigDecimal("374.07"), madrid.getNetWorth());
        assertEquals(new BigDecimal("1123.46"), barcelona.getNetWorth());
    }

    @Test
    void nullFrankenAblösesummeWirdAkzeptiert() {
        Player result = service.transfer(messi.getPlayerID(),
                new TransferRequest(madrid.getTeamID(), BigDecimal.ZERO));

        assertEquals(madrid, result.getCurrentTeam());
        assertEquals(new BigDecimal("500.00"), madrid.getNetWorth());
        assertEquals(new BigDecimal("1000.00"), barcelona.getNetWorth());
    }

    @Test
    void fehlenderRequestOderFehlendesZielteamWirdAbgelehnt() {
        assertThrows(InvalidTransferException.class,
                () -> service.transfer(messi.getPlayerID(), null));
        assertThrows(InvalidTransferException.class,
                () -> service.transfer(messi.getPlayerID(), new TransferRequest(null, new BigDecimal("10"))));
        assertEquals(new BigDecimal("500.00"), madrid.getNetWorth());
        assertEquals(new BigDecimal("1000.00"), barcelona.getNetWorth());
        assertEquals(barcelona, messi.getCurrentTeam());
    }

    @Test
    void spielerOhneAktuellesTeamBelastetNurDasZielteam() {
        messi.setCurrentTeam(null);

        Player result = service.transfer(messi.getPlayerID(), new TransferRequest(madrid.getTeamID(), new BigDecimal("200")));

        assertEquals(madrid, result.getCurrentTeam());
        assertEquals(new BigDecimal("296.00"), madrid.getNetWorth());
        assertEquals(new BigDecimal("1000.00"), barcelona.getNetWorth());
    }

    @Test
    void unbekannterSpielerOderUnbekanntesTeam() {
        assertThrows(PlayerNotFoundException.class,
                () -> service.transfer(-1, new TransferRequest(madrid.getTeamID(), new BigDecimal("1"))));
        assertThrows(TeamNotFoundException.class,
                () -> service.transfer(messi.getPlayerID(), new TransferRequest(-1, new BigDecimal("1"))));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void httpStatuscodes() throws Exception {
        String url = "/players/" + messi.getPlayerID() + "/transfer";
        mvc.perform(post(url).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetTeamId\":" + madrid.getTeamID() + ",\"fee\":200}")).andExpect(status().isOk());
        mvc.perform(post(url).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetTeamId\":" + madrid.getTeamID() + ",\"fee\":5000}")).andExpect(status().isConflict());
        mvc.perform(post(url).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetTeamId\":" + madrid.getTeamID() + ",\"fee\":-5}")).andExpect(status().isBadRequest());
        mvc.perform(post("/players/-1/transfer").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetTeamId\":" + madrid.getTeamID() + ",\"fee\":1}")).andExpect(status().isNotFound());
    }
}
