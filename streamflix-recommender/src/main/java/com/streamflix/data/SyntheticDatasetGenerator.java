package com.streamflix.data;

import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Generador determinista (semilla fija 42) de un dataset sintético realista
 * para StreamFlix:
 * - 60 películas distribuidas en 6 géneros principales y 12 subgéneros.
 * - 50 usuarios agrupados en 6 clústeres de afinidad cinematográfica.
 * - ~1,100 interacciones con calificaciones (1.0..5.0) y tasas de finalización
 *   coherentes con las preferencias reales del usuario más ruido gaussiano.
 */
public final class SyntheticDatasetGenerator {

    public static final long DEFAULT_SEED = 42L;

    /**
     * Contenedor inmutable del conjunto de datos generado.
     */
    public static final class Dataset {
        private final List<User> users;
        private final List<Movie> movies;
        private final List<Interaction> interactions;

        public Dataset(List<User> users, List<Movie> movies, List<Interaction> interactions) {
            this.users = Collections.unmodifiableList(users);
            this.movies = Collections.unmodifiableList(movies);
            this.interactions = Collections.unmodifiableList(interactions);
        }

        public List<User> getUsers() {
            return users;
        }

        public List<Movie> getMovies() {
            return movies;
        }

        public List<Interaction> getInteractions() {
            return interactions;
        }
    }

    private record TasteCluster(
            String label,
            List<String> primaryGenres,
            Set<String> favoriteSubGenres,
            Set<String> favoriteDirectors,
            int preferredDecade,
            String languagePref,
            String ageGroup,
            double avgWatchMinutes) {}

    public Dataset generate() {
        return generate(DEFAULT_SEED);
    }

    public Dataset generate(long seed) {
        Random rng = new Random(seed);
        List<Movie> movies = buildCatalog();
        List<TasteCluster> clusters = buildClusters();
        List<User> users = new ArrayList<>();
        Map<Integer, TasteCluster> userClusterMap = new HashMap<>();

        String[] firstNames = {
                "Camila", "Mateo", "Valentina", "Sebastián", "Lucía",
                "Diego", "Sofía", "Andrés", "Mariana", "Alejandro",
                "Isabella", "Gabriel", "Paula", "Nicolás", "Fernanda",
                "Joaquín", "Renata", "Emilio", "Valeria", "Rodrigo",
                "Daniela", "Tomás", "Elena", "Martín", "Adriana"
        };
        String[] lastNames = {
                "Mendoza", "Quispe", "Rojas", "Salazar", "Vargas",
                "Castillo", "Flores", "Paredes", "Navarro", "Herrera",
                "Delgado", "Campos", "Morales", "Ríos", "Ortega",
                "Silva", "Peña", "Guzmán", "Reyes", "Chávez"
        };

        // 50 usuarios distribuidos equitativamente entre los 6 clústeres
        for (int i = 0; i < 50; i++) {
            int userId = i + 1;
            TasteCluster cluster = clusters.get(i % clusters.size());
            String fullName = firstNames[i % firstNames.length] + " " + lastNames[(i * 3 + i / 5) % lastNames.length];
            double avgWatch = Math.round((cluster.avgWatchMinutes() + rng.nextGaussian() * 7.0) * 10.0) / 10.0;
            avgWatch = clamp(avgWatch, 85.0, 155.0);

            User user = new User(
                    userId,
                    fullName,
                    cluster.ageGroup(),
                    cluster.primaryGenres(),
                    cluster.preferredDecade(),
                    cluster.languagePref(),
                    avgWatch
            );
            users.add(user);
            userClusterMap.put(userId, cluster);
        }

        List<Interaction> interactions = generateInteractions(users, movies, userClusterMap, rng);
        return new Dataset(users, movies, interactions);
    }

    private List<TasteCluster> buildClusters() {
        return List.of(
                new TasteCluster(
                        "Sci-Fi & Acción Tech",
                        List.of("Ciencia Ficción", "Acción"),
                        Set.of("Cyberpunk", "Ópera Espacial", "Espionaje"),
                        Set.of("Denis Villeneuve", "Christopher Nolan", "Lana Wachowski"),
                        2020, "Español", "18-25", 128.0),
                new TasteCluster(
                        "Cinéfilo Drama & Autor",
                        List.of("Drama", "Ciencia Ficción"),
                        Set.of("Psicológico", "Histórico", "Cyberpunk"),
                        Set.of("Alfonso Cuarón", "Bong Joon-ho", "Denis Villeneuve"),
                        2000, "Español", "36-45", 136.0),
                new TasteCluster(
                        "Comedia & Entretenimiento Ligero",
                        List.of("Comedia", "Animación"),
                        Set.of("Romántica", "Sátira", "Familiar"),
                        Set.of("Greta Gerwig", "Taika Waititi", "Pete Docter"),
                        2010, "Español", "26-35", 100.0),
                new TasteCluster(
                        "Fanático del Terror & Suspenso",
                        List.of("Terror", "Drama"),
                        Set.of("Sobrenatural", "Slasher", "Psicológico"),
                        Set.of("Ari Aster", "James Wan", "Bong Joon-ho"),
                        2010, "Inglés", "26-35", 108.0),
                new TasteCluster(
                        "Familia & Animación/Anime",
                        List.of("Animación", "Comedia"),
                        Set.of("Anime", "Familiar", "Romántica"),
                        Set.of("Hayao Miyazaki", "Makoto Shinkai", "Pete Docter"),
                        2020, "Japonés", "18-25", 98.0),
                new TasteCluster(
                        "Adrenalina Acción & Terror",
                        List.of("Acción", "Terror"),
                        Set.of("Artes Marciales", "Espionaje", "Slasher"),
                        Set.of("Chad Stahelski", "Gareth Evans", "James Wan"),
                        2010, "Inglés", "36-45", 118.0)
        );
    }

    private List<Interaction> generateInteractions(
            List<User> users,
            List<Movie> movies,
            Map<Integer, TasteCluster> userClusterMap,
            Random rng) {

        List<Interaction> interactions = new ArrayList<>();
        // Películas agrupadas por género para muestreo realista (afinidad + exploración)
        Map<String, List<Movie>> byGenre = new HashMap<>();
        for (Movie m : movies) {
            byGenre.computeIfAbsent(m.getPrimaryGenre(), k -> new ArrayList<>()).add(m);
        }

        for (User user : users) {
            TasteCluster cluster = userClusterMap.get(user.getId());
            int targetCount = 20 + rng.nextInt(5); // 20..24 interacciones por usuario (~1,100 total)
            Set<Integer> chosenMovieIds = new HashSet<>();

            // ~55% de interacciones de géneros afines al usuario
            int preferredCount = (int) Math.round(targetCount * 0.55);
            List<Movie> preferredPool = new ArrayList<>();
            for (String g : cluster.primaryGenres()) {
                preferredPool.addAll(byGenre.getOrDefault(g, List.of()));
            }
            Collections.shuffle(preferredPool, rng);

            for (Movie m : preferredPool) {
                if (chosenMovieIds.size() >= preferredCount) break;
                chosenMovieIds.add(m.getId());
            }

            // ~45% de interacciones exploratorias (otros géneros / populares)
            List<Movie> exploratoryPool = new ArrayList<>();
            for (Movie m : movies) {
                if (!chosenMovieIds.contains(m.getId())) {
                    exploratoryPool.add(m);
                }
            }
            Collections.shuffle(exploratoryPool, rng);
            for (Movie m : exploratoryPool) {
                if (chosenMovieIds.size() >= targetCount) break;
                chosenMovieIds.add(m.getId());
            }

            // Generar calificación realista + tasa de finalización correlacionada
            for (int movieId : chosenMovieIds) {
                Movie movie = movies.get(movieId - 1);
                double rawScore = 1.95;

                // Señal principal: coincidencia de género primario
                if (cluster.primaryGenres().contains(movie.getPrimaryGenre())) {
                    rawScore += 1.45;
                }
                // Señal de subgénero favorito
                if (cluster.favoriteSubGenres().contains(movie.getSubGenre())) {
                    rawScore += 0.55;
                }
                // Señal de director afín
                if (cluster.favoriteDirectors().contains(movie.getDirector())) {
                    rawScore += 0.35;
                }
                // Proximidad de década
                if (Math.abs(movie.getDecade() - user.getPreferredDecade()) <= 10) {
                    rawScore += 0.25;
                }
                // Calidad intrínseca de la película
                rawScore += 0.35 * (movie.getAverageRating() - 3.6);
                // Ajuste de duración
                if (Math.abs(movie.getDurationMinutes() - user.getAvgWatchMinutes()) <= 25) {
                    rawScore += 0.15;
                }
                // Ruido realista de comportamiento humano
                rawScore += rng.nextGaussian() * 0.30;

                double rating = Math.round(clamp(rawScore, 1.0, 5.0) * 10.0) / 10.0;

                // Tasa de finalización fuertemente correlacionada con la satisfacción real
                double rawComp = 0.15 + 0.175 * rating + rng.nextGaussian() * 0.055;
                double completionRate = Math.round(clamp(rawComp, 0.20, 1.00) * 100.0) / 100.0;

                int watchMinutes = (int) Math.round(movie.getDurationMinutes() * completionRate);
                boolean liked = rating >= 4.0;
                int dayTimestamp = 1 + rng.nextInt(180);

                interactions.add(new Interaction(
                        user.getId(),
                        movie.getId(),
                        rating,
                        completionRate,
                        watchMinutes,
                        liked,
                        dayTimestamp
                ));
            }
        }

        return interactions;
    }

    /**
     * Construye un catálogo realista de exactamente 60 películas
     * (6 géneros principales x 2 subgéneros x 5 películas).
     */
    private List<Movie> buildCatalog() {
        List<Movie> catalog = new ArrayList<>(60);
        int id = 1;

        // ===== 1. CIENCIA FICCIÓN (10) =====
        // Subgénero: Cyberpunk (5)
        catalog.add(new Movie(id++, "Neón en Neo-Lima", "Ciencia Ficción", "Cyberpunk", "Denis Villeneuve",
                2024, 138, "+16", "Español", 0.91, 4.6, List.of("ia", "distopía", "neón", "hacker")));
        catalog.add(new Movie(id++, "Protocolo Sintético", "Ciencia Ficción", "Cyberpunk", "Lana Wachowski",
                2021, 129, "+16", "Inglés", 0.84, 4.4, List.of("ia", "realidad-virtual", "futurista", "acción")));
        catalog.add(new Movie(id++, "Sombras de Silicio", "Ciencia Ficción", "Cyberpunk", "Denis Villeneuve",
                2018, 144, "+16", "Inglés", 0.78, 4.5, List.of("androides", "distopía", "noir", "futurista")));
        catalog.add(new Movie(id++, "Código Fantasma 2099", "Ciencia Ficción", "Cyberpunk", "Alex Garland",
                2025, 118, "+16", "Español", 0.72, 4.1, List.of("cibernética", "ia", "suspenso", "neón")));
        catalog.add(new Movie(id++, "Memoria Subterránea", "Ciencia Ficción", "Cyberpunk", "Lana Wachowski",
                2003, 124, "+13", "Inglés", 0.66, 3.9, List.of("memoria", "hacker", "distopía", "clásico")));

        // Subgénero: Ópera Espacial (5)
        catalog.add(new Movie(id++, "Horizonte de Andrómeda", "Ciencia Ficción", "Ópera Espacial", "Christopher Nolan",
                2023, 156, "+13", "Inglés", 0.96, 4.8, List.of("espacio", "relatividad", "épica", "exploración")));
        catalog.add(new Movie(id++, "Crónicas de Orión", "Ciencia Ficción", "Ópera Espacial", "Denis Villeneuve",
                2022, 152, "+13", "Inglés", 0.93, 4.7, List.of("galaxia", "imperio", "épica", "política")));
        catalog.add(new Movie(id++, "Última Órbita", "Ciencia Ficción", "Ópera Espacial", "Christopher Nolan",
                2016, 148, "+13", "Inglés", 0.87, 4.5, List.of("espacio", "supervivencia", "ciencia", "drama")));
        catalog.add(new Movie(id++, "Estrella Errante", "Ciencia Ficción", "Ópera Espacial", "Alex Garland",
                2026, 132, "+13", "Español", 0.75, 4.2, List.of("nave", "exploración", "misterio", "galaxia")));
        catalog.add(new Movie(id++, "Guardianes del Vacío", "Ciencia Ficción", "Ópera Espacial", "Gareth Edwards",
                2014, 126, "+13", "Inglés", 0.69, 3.8, List.of("batalla-espacial", "rebelión", "futurista", "épica")));

        // ===== 2. ACCIÓN (10) =====
        // Subgénero: Espionaje (5)
        catalog.add(new Movie(id++, "Operación Cero Absoluto", "Acción", "Espionaje", "Christopher Nolan",
                2020, 142, "+13", "Inglés", 0.94, 4.6, List.of("espías", "intriga", "persecución", "global")));
        catalog.add(new Movie(id++, "Agente en la Sombra", "Acción", "Espionaje", "Chad Stahelski",
                2023, 122, "+16", "Inglés", 0.88, 4.4, List.of("espías", "táctico", "venganza", "adrenalina")));
        catalog.add(new Movie(id++, "Doble Traición en Madrid", "Acción", "Espionaje", "Daniel Monzón",
                2022, 116, "+16", "Español", 0.76, 4.1, List.of("espías", "conspiración", "thriller", "europa")));
        catalog.add(new Movie(id++, "Protocolo Meridiano", "Acción", "Espionaje", "Christopher Nolan",
                2012, 134, "+13", "Inglés", 0.82, 4.3, List.of("inteligencia", "misión", "persecución", "táctico")));
        catalog.add(new Movie(id++, "Clave Silenciosa", "Acción", "Espionaje", "Daniel Monzón",
                2008, 112, "+13", "Español", 0.61, 3.7, List.of("secreto", "espías", "suspenso", "urbano")));

        // Subgénero: Artes Marciales (5)
        catalog.add(new Movie(id++, "Puño del Dragón Nocturno", "Acción", "Artes Marciales", "Gareth Evans",
                2019, 114, "+18", "Inglés", 0.85, 4.5, List.of("combate", "coreografía", "adrenalina", "honor")));
        catalog.add(new Movie(id++, "Senda del Acero", "Acción", "Artes Marciales", "Chad Stahelski",
                2024, 128, "+18", "Inglés", 0.90, 4.6, List.of("combate", "venganza", "neón", "armas")));
        catalog.add(new Movie(id++, "Templo de la Tormenta", "Acción", "Artes Marciales", "Gareth Evans",
                2015, 108, "+16", "Coreano", 0.73, 4.2, List.of("maestro", "combate", "tradición", "duelo")));
        catalog.add(new Movie(id++, "Asalto en la Torre 9", "Acción", "Artes Marciales", "Chad Stahelski",
                2021, 104, "+18", "Inglés", 0.79, 4.3, List.of("supervivencia", "combate", "adrenalina", "vertical")));
        catalog.add(new Movie(id++, "Guerrero del Alba", "Acción", "Artes Marciales", "Zhang Yimou",
                1999, 118, "+13", "Español", 0.64, 3.9, List.of("espadas", "honor", "clásico", "épica")));

        // ===== 3. DRAMA (10) =====
        // Subgénero: Histórico (5)
        catalog.add(new Movie(id++, "Cartas desde los Andes", "Drama", "Histórico", "Alfonso Cuarón",
                2019, 138, "+13", "Español", 0.83, 4.7, List.of("historia", "memoria", "latinoamérica", "autor")));
        catalog.add(new Movie(id++, "El Último Cronista", "Drama", "Histórico", "Alfonso Cuarón",
                2006, 146, "+16", "Español", 0.77, 4.5, List.of("posguerra", "periodismo", "autor", "emotivo")));
        catalog.add(new Movie(id++, "Cenizas del Imperio", "Drama", "Histórico", "Steven Spielberg",
                1998, 162, "+13", "Inglés", 0.92, 4.8, List.of("guerra", "épica", "biografía", "clásico")));
        catalog.add(new Movie(id++, "Voces de 1920", "Drama", "Histórico", "Pablo Larraín",
                2015, 128, "+13", "Español", 0.62, 4.1, List.of("sociedad", "historia", "lucha", "autor")));
        catalog.add(new Movie(id++, "La Ruta del Pacífico", "Drama", "Histórico", "Steven Spielberg",
                2004, 141, "+13", "Inglés", 0.70, 4.0, List.of("viaje", "historia", "superación", "clásico")));

        // Subgénero: Psicológico (5)
        catalog.add(new Movie(id++, "Espejos Rotos", "Drama", "Psicológico", "Bong Joon-ho",
                2021, 132, "+16", "Coreano", 0.95, 4.8, List.of("tensión", "sociedad", "giro", "autor")));
        catalog.add(new Movie(id++, "La Habitación de Cristal", "Drama", "Psicológico", "Bong Joon-ho",
                2017, 126, "+16", "Coreano", 0.80, 4.5, List.of("identidad", "misterio", "mente", "tensión")));
        catalog.add(new Movie(id++, "Silencio en Invierno", "Drama", "Psicológico", "Alfonso Cuarón",
                2009, 134, "+16", "Español", 0.71, 4.3, List.of("duelo", "familia", "intimista", "autor")));
        catalog.add(new Movie(id++, "Laberinto Interior", "Drama", "Psicológico", "Darren Aronofsky",
                2001, 119, "+18", "Inglés", 0.74, 4.4, List.of("obsesión", "mente", "arte", "clásico")));
        catalog.add(new Movie(id++, "El Peso de la Verdad", "Drama", "Psicológico", "Pablo Larraín",
                2023, 122, "+16", "Español", 0.65, 3.9, List.of("juicio", "dilema", "tensión", "realista")));

        // ===== 4. COMEDIA (10) =====
        // Subgénero: Romántica (5)
        catalog.add(new Movie(id++, "Café en Miraflores", "Comedia", "Romántica", "Greta Gerwig",
                2023, 102, "ATP", "Español", 0.86, 4.4, List.of("romance", "ciudad", "ligera", "encanto")));
        catalog.add(new Movie(id++, "Cita en el Aeropuerto", "Comedia", "Romántica", "Greta Gerwig",
                2019, 98, "ATP", "Inglés", 0.89, 4.3, List.of("romance", "viaje", "enredos", "humor")));
        catalog.add(new Movie(id++, "Dos Boletos a Cusco", "Comedia", "Romántica", "Bruno Ascenzo",
                2022, 96, "ATP", "Español", 0.78, 4.0, List.of("romance", "aventura", "latinoamérica", "ligera")));
        catalog.add(new Movie(id++, "Amor en Modo Avión", "Comedia", "Romántica", "Nora Ephron",
                2011, 104, "ATP", "Inglés", 0.72, 3.9, List.of("romance", "tecnología", "humor", "amistad")));
        catalog.add(new Movie(id++, "Vecinos por Accidente", "Comedia", "Romántica", "Bruno Ascenzo",
                2016, 94, "ATP", "Español", 0.63, 3.6, List.of("vecinos", "enredos", "ligera", "romance")));

        // Subgénero: Sátira (5)
        catalog.add(new Movie(id++, "Startup del Caos", "Comedia", "Sátira", "Taika Waititi",
                2024, 106, "+13", "Inglés", 0.91, 4.5, List.of("tecnología", "sátira", "oficina", "ingenio")));
        catalog.add(new Movie(id++, "El Candidato Accidental", "Comedia", "Sátira", "Taika Waititi",
                2020, 108, "+13", "Inglés", 0.81, 4.3, List.of("política", "absurdo", "humor", "crítica")));
        catalog.add(new Movie(id++, "Algoritmo de la Risa", "Comedia", "Sátira", "Greta Gerwig",
                2025, 101, "+13", "Español", 0.77, 4.2, List.of("redes-sociales", "sátira", "ingenio", "moderna")));
        catalog.add(new Movie(id++, "Manual del Incompetente", "Comedia", "Sátira", "Armando Iannucci",
                2013, 99, "+16", "Inglés", 0.68, 4.0, List.of("burocracia", "humor-negro", "crítica", "diálogos")));
        catalog.add(new Movie(id++, "Fama Instantánea", "Comedia", "Sátira", "Armando Iannucci",
                2007, 95, "+13", "Español", 0.58, 3.5, List.of("televisión", "sátira", "absurdo", "ligera")));

        // ===== 5. TERROR (10) =====
        // Subgénero: Sobrenatural (5)
        catalog.add(new Movie(id++, "Susurros del Sótano", "Terror", "Sobrenatural", "James Wan",
                2021, 112, "+18", "Inglés", 0.93, 4.5, List.of("fantasmas", "casa-embrujada", "sustos", "atmósfera")));
        catalog.add(new Movie(id++, "El Ritual del Solsticio", "Terror", "Sobrenatural", "Ari Aster",
                2022, 124, "+18", "Inglés", 0.86, 4.6, List.of("secta", "folklore", "psicológico", "inquietante")));
        catalog.add(new Movie(id++, "Ecos de la Casona", "Terror", "Sobrenatural", "James Wan",
                2016, 109, "+16", "Español", 0.80, 4.3, List.of("espíritus", "misterio", "sustos", "noche")));
        catalog.add(new Movie(id++, "La Vigilia Oscura", "Terror", "Sobrenatural", "Ari Aster",
                2018, 118, "+18", "Inglés", 0.75, 4.4, List.of("maldición", "familia", "atmósfera", "inquietante")));
        catalog.add(new Movie(id++, "Puerta 13", "Terror", "Sobrenatural", "Mike Flanagan",
                2012, 102, "+16", "Inglés", 0.64, 3.8, List.of("hotel", "fantasmas", "suspenso", "noche")));

        // Subgénero: Slasher (5)
        catalog.add(new Movie(id++, "Medianoche en el Campamento", "Terror", "Slasher", "James Wan",
                2019, 98, "+18", "Inglés", 0.84, 4.2, List.of("supervivencia", "bosque", "tensión", "persecución")));
        catalog.add(new Movie(id++, "Máscara de Hierro", "Terror", "Slasher", "Wes Craven",
                2005, 96, "+18", "Inglés", 0.72, 4.0, List.of("asesino", "clásico", "suspenso", "noche")));
        catalog.add(new Movie(id++, "Último Turno", "Terror", "Slasher", "Ari Aster",
                2023, 104, "+18", "Inglés", 0.79, 4.3, List.of("hospital", "tensión", "giro", "supervivencia")));
        catalog.add(new Movie(id++, "Carretera Sin Retorno", "Terror", "Slasher", "Wes Craven",
                2011, 93, "+18", "Español", 0.66, 3.7, List.of("carretera", "persecución", "sustos", "aislamiento")));
        catalog.add(new Movie(id++, "El Coleccionista Nocturno", "Terror", "Slasher", "Mike Flanagan",
                2015, 101, "+18", "Inglés", 0.60, 3.6, List.of("misterio", "asesino", "tensión", "urbano")));

        // ===== 6. ANIMACIÓN (10) =====
        // Subgénero: Anime (5)
        catalog.add(new Movie(id++, "El Jardín de las Nubes", "Animación", "Anime", "Makoto Shinkai",
                2023, 108, "ATP", "Japonés", 0.94, 4.8, List.of("anime", "fantasía", "emotivo", "visual")));
        catalog.add(new Movie(id++, "El Viaje del Espíritu Azul", "Animación", "Anime", "Hayao Miyazaki",
                2020, 116, "ATP", "Japonés", 0.97, 4.9, List.of("anime", "magia", "aventura", "clásico")));
        catalog.add(new Movie(id++, "Estación de Cometas", "Animación", "Anime", "Makoto Shinkai",
                2018, 104, "+13", "Japonés", 0.88, 4.6, List.of("anime", "romance", "tiempo", "visual")));
        catalog.add(new Movie(id++, "Castillo sobre el Mar", "Animación", "Anime", "Hayao Miyazaki",
                2004, 119, "ATP", "Japonés", 0.85, 4.7, List.of("anime", "vuelo", "fantasía", "aventura")));
        catalog.add(new Movie(id++, "Cazadores de Estrellas", "Animación", "Anime", "Mamoru Hosoda",
                2025, 102, "+13", "Japonés", 0.74, 4.2, List.of("anime", "virtual", "amistad", "aventura")));

        // Subgénero: Familiar (5)
        catalog.add(new Movie(id++, "Expedición del Cóndor", "Animación", "Familiar", "Pete Docter",
                2024, 96, "ATP", "Español", 0.92, 4.6, List.of("familia", "aventura", "naturaleza", "emotivo")));
        catalog.add(new Movie(id++, "Taller de Sueños", "Animación", "Familiar", "Pete Docter",
                2021, 99, "ATP", "Inglés", 0.95, 4.7, List.of("familia", "imaginación", "humor", "emotivo")));
        catalog.add(new Movie(id++, "Pequeños Inventores", "Animación", "Familiar", "Brad Bird",
                2017, 94, "ATP", "Inglés", 0.82, 4.3, List.of("ciencia", "familia", "comedia", "aventura")));
        catalog.add(new Movie(id++, "La Isla de los Colores", "Animación", "Familiar", "Pete Docter",
                2015, 91, "ATP", "Español", 0.76, 4.1, List.of("música", "familia", "fantasía", "ligera")));
        catalog.add(new Movie(id++, "Robot en Casa", "Animación", "Familiar", "Brad Bird",
                2010, 89, "ATP", "Inglés", 0.70, 4.0, List.of("robot", "amistad", "familia", "humor")));

        return catalog;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
