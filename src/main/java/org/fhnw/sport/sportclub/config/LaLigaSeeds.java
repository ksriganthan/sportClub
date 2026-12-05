package org.fhnw.sport.sportclub.config;

import java.math.BigDecimal;
import java.util.List;

/**
 * Testdaten: alle 20 Teams der La Liga Saison 2014/15.
 * Barcelona und Real Madrid mit grossem Kader und einzeln geschaetzten Ratings,
 * die uebrigen Teams mit ihrer typischen Startelf und Ratings, die aus Position und Gesamtstaerke abgeleitet sind.
 * Kader aus dem Gedaechtnis zusammengestellt (Wechsel waehrend der Saison nicht beruecksichtigt),
 * Ratings und Teamwerte (Mio.) sind Schaetzungen, keine offiziellen Zahlen.
 */
final class LaLigaSeeds {

    private LaLigaSeeds() {
    }

    /** Ein Spieler mit seinen Ratings; null heisst, der Spieler hat diesen Skill nicht. */
    record Seed(String name, Integer attack, Integer defence, Integer keeper,
                Integer mental, Integer technic, Integer physic) {
    }

    record TeamSeed(String name, BigDecimal netWorth, String stadium, String city, String coach, List<Seed> players) {
    }

    // Abgeleitete Ratings aus Gesamtstaerke q: Torhueter ohne Angriff, Feldspieler ohne Keeper-Skill
    static Seed gk(String name, int q) {
        return new Seed(name, null, 40, clamp(q), clamp(q - 4), clamp(q - 16), clamp(q - 10));
    }

    static Seed df(String name, int q) {
        return new Seed(name, clamp(q - 30), clamp(q + 4), null, clamp(q - 4), clamp(q - 12), clamp(q));
    }

    static Seed mf(String name, int q) {
        return new Seed(name, clamp(q - 6), clamp(q - 16), null, clamp(q + 2), clamp(q + 4), clamp(q - 8));
    }

    static Seed fw(String name, int q) {
        return new Seed(name, clamp(q + 4), clamp(q - 46), null, clamp(q - 4), clamp(q), clamp(q - 6));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(100, v));
    }

    private static TeamSeed team(String name, String netWorth, String stadium, String city, String coach, Seed... players) {
        return new TeamSeed(name, new BigDecimal(netWorth), stadium, city, coach, List.of(players));
    }

    static final List<TeamSeed> TEAMS = List.of(
            // netWorth von Barcelona und Real bleibt bei 1000/500, darauf bauen die Transfer-Tests auf
            team("FC Barcelona", "1000.00", "Camp Nou", "Barcelona", "Luis Enrique",
                    new Seed("Marc-André ter Stegen", null, 40, 84, 78, 70, 74),
                    new Seed("Claudio Bravo", null, 40, 85, 82, 65, 72),
                    new Seed("Dani Alves", 72, 78, null, 84, 85, 80),
                    new Seed("Gerard Piqué", 50, 87, null, 84, 72, 82),
                    new Seed("Javier Mascherano", 45, 86, null, 88, 70, 80),
                    new Seed("Jordi Alba", 70, 79, null, 78, 80, 84),
                    new Seed("Jérémy Mathieu", 45, 80, null, 74, 64, 80),
                    new Seed("Marc Bartra", 40, 78, null, 72, 68, 74),
                    new Seed("Adriano", 62, 74, null, 72, 76, 72),
                    new Seed("Sergio Busquets", 55, 84, null, 90, 86, 72),
                    new Seed("Andrés Iniesta", 80, 58, null, 92, 95, 64),
                    new Seed("Ivan Rakitić", 78, 66, null, 84, 86, 76),
                    new Seed("Xavi Hernández", 72, 60, null, 94, 93, 60),
                    new Seed("Sergi Roberto", 62, 66, null, 72, 76, 72),
                    new Seed("Rafinha", 72, 52, null, 72, 80, 70),
                    new Seed("Pedro Rodríguez", 82, 45, null, 80, 82, 70),
                    new Seed("Munir El Haddadi", 72, 30, null, 66, 74, 66),
                    new Seed("Lionel Messi", 98, 38, null, 96, 99, 78),
                    new Seed("Neymar", 90, 30, null, 82, 94, 68),
                    new Seed("Luis Suárez", 93, 42, null, 88, 86, 82)),
            team("Real Madrid", "500.00", "Santiago Bernabéu", "Madrid", "Carlo Ancelotti",
                    new Seed("Iker Casillas", null, 40, 86, 86, 62, 70),
                    new Seed("Keylor Navas", null, 38, 84, 80, 60, 72),
                    new Seed("Dani Carvajal", 65, 80, null, 76, 76, 82),
                    new Seed("Sergio Ramos", 62, 88, null, 86, 74, 86),
                    new Seed("Pepe", 42, 86, null, 82, 64, 88),
                    new Seed("Raphaël Varane", 40, 84, null, 76, 66, 84),
                    new Seed("Marcelo", 74, 76, null, 80, 86, 80),
                    new Seed("Fábio Coentrão", 62, 76, null, 72, 76, 78),
                    new Seed("Álvaro Arbeloa", 48, 76, null, 76, 64, 76),
                    new Seed("Nacho Fernández", 40, 76, null, 72, 64, 76),
                    new Seed("Toni Kroos", 78, 66, null, 90, 90, 70),
                    new Seed("Luka Modrić", 76, 70, null, 90, 92, 70),
                    new Seed("Sami Khedira", 70, 76, null, 82, 74, 84),
                    new Seed("Asier Illarramendi", 55, 72, null, 74, 78, 70),
                    new Seed("Isco", 78, 50, null, 78, 90, 66),
                    new Seed("James Rodríguez", 86, 40, null, 82, 88, 70),
                    new Seed("Gareth Bale", 88, 50, null, 82, 84, 90),
                    new Seed("Karim Benzema", 88, 38, null, 82, 86, 80),
                    new Seed("Javier Hernández", 84, 32, null, 76, 74, 72),
                    new Seed("Jesé Rodríguez", 78, 30, null, 66, 80, 70),
                    new Seed("Cristiano Ronaldo", 96, 35, null, 92, 90, 90)),
            team("Atlético Madrid", "450.00", "Vicente Calderón", "Madrid", "Diego Simeone",
                    gk("Jan Oblak", 82), df("Juanfran", 82), df("Diego Godín", 86), df("João Miranda", 84),
                    df("Guilherme Siqueira", 78), mf("Gabi", 82), mf("Tiago", 81), mf("Koke", 84),
                    mf("Arda Turan", 84), fw("Antoine Griezmann", 85), fw("Mario Mandžukić", 84)),
            team("Valencia CF", "300.00", "Mestalla", "Valencia", "Nuno Espírito Santo",
                    gk("Diego Alves", 84), df("Antonio Barragán", 74), df("Nicolás Otamendi", 84),
                    df("Shkodran Mustafi", 80), df("José Luis Gayà", 76), mf("Dani Parejo", 82),
                    mf("André Gomes", 79), mf("Sofiane Feghouli", 80), mf("Pablo Piatti", 78),
                    fw("Rodrigo Moreno", 78), fw("Paco Alcácer", 79)),
            team("Sevilla FC", "250.00", "Ramón Sánchez-Pizjuán", "Sevilla", "Unai Emery",
                    gk("Beto", 78), df("Aleix Vidal", 79), df("Daniel Carriço", 78), df("Nicolás Pareja", 79),
                    df("Benoît Trémoulinas", 77), mf("Grzegorz Krychowiak", 82), mf("Vicente Iborra", 79),
                    mf("Éver Banega", 82), mf("Vitolo", 80), mf("Denis Suárez", 78), fw("Carlos Bacca", 83)),
            team("Villarreal CF", "180.00", "El Madrigal", "Vila-real", "Marcelino García Toral",
                    gk("Sergio Asenjo", 78), df("Mario Gaspar", 76), df("Gabriel Paulista", 78),
                    df("Mateo Musacchio", 79), df("Jaume Costa", 76), mf("Bruno Soriano", 81),
                    mf("Manu Trigueros", 78), mf("Cani", 78), mf("Moi Gómez", 74),
                    fw("Luciano Vietto", 80), fw("Giovani dos Santos", 80)),
            team("Athletic Club", "200.00", "San Mamés", "Bilbao", "Ernesto Valverde",
                    gk("Gorka Iraizoz", 78), df("Óscar de Marcos", 78), df("Aymeric Laporte", 80),
                    df("Carlos Gurpegui", 76), df("Mikel Balenziaga", 76), mf("Ander Iturraspe", 79),
                    mf("Mikel Rico", 78), mf("Beñat Etxebarria", 79), mf("Markel Susaeta", 78),
                    mf("Iker Muniain", 80), fw("Aritz Aduriz", 83)),
            team("Celta Vigo", "90.00", "Balaídos", "Vigo", "Eduardo Berizzo",
                    gk("Sergio Álvarez", 77), df("Hugo Mallo", 76), df("Gustavo Cabral", 77), df("Sergi Gómez", 74),
                    df("Jonny Castro", 75), mf("Augusto Fernández", 78), mf("Michael Krohn-Dehli", 78),
                    mf("Pablo Hernández", 76), mf("Fabián Orellana", 79), mf("Nolito", 81),
                    fw("Joaquín Larrivey", 76)),
            team("Málaga CF", "100.00", "La Rosaleda", "Málaga", "Javi Gracia",
                    gk("Carlos Kameni", 80), df("Roberto Rosales", 78), df("Marcos Angeleri", 75), df("Weligton", 76),
                    df("Vitorino Antunes", 75), mf("Ignacio Camacho", 79), mf("José Luis Recio", 76),
                    mf("Sergi Darder", 77), mf("Samu Castillejo", 76), mf("Nordin Amrabat", 78), fw("Juanmi", 77)),
            team("RCD Espanyol", "90.00", "RCDE Stadium", "Cornellà de Llobregat", "Sergio González",
                    gk("Kiko Casilla", 79), df("Javi López", 74), df("Héctor Moreno", 79), df("Diego Colotto", 76),
                    df("Rubén Duarte", 72), mf("Víctor Sánchez", 77), mf("José Cañas", 75), mf("Lucas Vázquez", 76),
                    mf("Salva Sevilla", 76), fw("Sergio García", 79), fw("Felipe Caicedo", 77)),
            team("Rayo Vallecano", "40.00", "Campo de Fútbol de Vallecas", "Madrid", "Paco Jémez",
                    gk("Cristian Álvarez", 75), df("Tito", 74), df("Abdoulaye Ba", 75), df("Zé Castro", 74),
                    df("Nacho Martínez", 72), mf("Roberto Trashorras", 77), mf("Raúl Baena", 74),
                    mf("Gaël Kakuta", 76), mf("Alberto Bueno", 77), fw("Leo Baptistão", 75), fw("Manucho", 73)),
            team("Real Sociedad", "150.00", "Anoeta", "San Sebastián", "David Moyes",
                    gk("Gerónimo Rulli", 77), df("Carlos Martínez", 76), df("Iñigo Martínez", 80),
                    df("Mikel González", 76), df("Yuri Berchiche", 74), mf("Markel Bergara", 77),
                    mf("Xabi Prieto", 80), mf("Esteban Granero", 78), mf("Sergio Canales", 79),
                    fw("Carlos Vela", 82), fw("Imanol Agirretxe", 77)),
            team("Elche CF", "30.00", "Martínez Valero", "Elche", "Fran Escribá",
                    gk("Przemysław Tytoń", 76), df("Damián Suárez", 73), df("David Lombán", 73), df("Pelegrín", 72),
                    df("Edu Albácar", 72), mf("Carles Gil", 75), mf("Adrián González", 73),
                    mf("Víctor Rodríguez", 74), mf("Fayçal Fajr", 75), fw("Garry Rodrigues", 73), fw("Jonathas", 76)),
            team("Levante UD", "35.00", "Ciutat de València", "Valencia", "Lucas Alcaraz",
                    gk("Diego Mariño", 75), df("Iván López", 72), df("David Navarro", 73), df("Loukas Vyntra", 72),
                    df("Toño García", 71), mf("Simão Mate", 74), mf("Papakouli Diop", 74), mf("Rubén García", 73),
                    mf("Andreas Ivanschitz", 74), fw("José Luis Morales", 75), fw("Víctor Casadesús", 73)),
            team("Getafe CF", "40.00", "Coliseum Alfonso Pérez", "Getafe", "Cosmin Contra",
                    gk("Vicente Guaita", 77), df("Emiliano Velázquez", 73), df("Alexis Ruano", 75),
                    df("Roberto Lago", 72), df("Sergio Escudero", 73), mf("Mehdi Lacen", 75),
                    mf("Juan Rodríguez", 73), mf("Pedro León", 77), mf("Diego Castro", 77), mf("Sammir", 75),
                    fw("Álvaro Vázquez", 74)),
            team("Deportivo La Coruña", "50.00", "Riazor", "A Coruña", "Víctor Fernández",
                    gk("Fabricio", 75), df("Laure", 72), df("Sidnei", 74), df("Alberto Lopo", 73), df("Luisinho", 73),
                    mf("Álex Bergantiños", 74), mf("José Rodríguez", 73), mf("Juan Domínguez", 75),
                    mf("Isaac Cuenca", 74), fw("Lucas Pérez", 77), fw("Oriol Riera", 74)),
            team("Granada CF", "45.00", "Nuevo Los Cármenes", "Granada", "Joaquín Caparrós",
                    gk("Oier Olazábal", 75), df("Allan Nyom", 75), df("Jeison Murillo", 77), df("Diego Mainz", 72),
                    df("Jean-Sylvain Babin", 74), mf("Fran Rico", 74), mf("Rubén Rochina", 75), mf("Piti", 75),
                    mf("Javi Márquez", 73), fw("Youssef El-Arabi", 78), fw("Isaac Success", 73)),
            team("SD Eibar", "20.00", "Ipurua", "Eibar", "Gaizka Garitano",
                    gk("Xabi Irureta", 74), df("Ander Capa", 72), df("Raúl Navas", 73), df("Raúl Albentosa", 72),
                    df("Abraham Minero", 72), mf("Dani García", 74), mf("Javi Lara", 74), mf("Jota Peleteiro", 74),
                    mf("Saúl Berjón", 73), fw("Manu del Moral", 74), fw("Federico Piovaccari", 72)),
            team("UD Almería", "30.00", "Estadio de los Juegos Mediterráneos", "Almería", "Juan Ignacio Martínez",
                    gk("Rubén Martínez", 73), df("Ximo Navarro", 72), df("Mauro dos Santos", 73),
                    df("Ángel Trujillo", 72), df("Sebastián Dubarbier", 72), mf("Verza", 74), mf("Thomas Partey", 75),
                    mf("Wellington Silva", 74), mf("Édgar Méndez", 73), fw("Thievy Bifouma", 74), fw("Tomer Hemed", 74)),
            team("Córdoba CF", "25.00", "Nuevo Arcángel", "Córdoba", "Miroslav Đukić",
                    gk("Juan Carlos Martín", 73), df("Gunino", 71), df("Íñigo López", 72), df("Aleksandar Pantić", 73),
                    df("José Ángel Crespo", 72), mf("Bebé", 74), mf("Federico Cartabia", 74), mf("Borja García", 74),
                    mf("Fidel Chaves", 73), fw("Nabil Ghilas", 74), fw("Florin Andone", 72)));
}
