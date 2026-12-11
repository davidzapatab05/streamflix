package com.streamflix.data;

import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.User;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Capa de persistencia relacional en SQLite ({@code data/streamflix.db}).
 * Crea el esquema normalizado (users, movies, interactions, favorites),
 * realiza el sembrado inicial con el catálogo real de 60 películas y persiste
 * en disco todas las calificaciones, favoritos y nuevos usuarios.
 */
public final class DatabaseManager {

    private final Path dbPath;
    private final String jdbcUrl;
    private final Map<Integer, MovieExtra> extrasByMovieId = new HashMap<>();

    public record MovieExtra(String synopsis, String posterUrl) {}

    public DatabaseManager(Path dbPath, Path catalogJsonPath) throws SQLException, IOException {
        this.dbPath = dbPath;
        if (dbPath.getParent() != null) {
            Files.createDirectories(dbPath.getParent());
        }
        this.jdbcUrl = "jdbc:sqlite:" + dbPath.toAbsolutePath();
        initSchema();
        seedIfEmpty(catalogJsonPath);
        loadMovieExtras();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    private void initSchema() throws SQLException {
        try (Connection conn = connect(); Statement st = conn.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS users (
                    id INTEGER PRIMARY KEY,
                    name TEXT NOT NULL,
                    age_group TEXT NOT NULL,
                    preferred_genres TEXT NOT NULL,
                    preferred_decade INTEGER NOT NULL,
                    language_preference TEXT NOT NULL,
                    avg_watch_minutes REAL NOT NULL
                )
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS movies (
                    id INTEGER PRIMARY KEY,
                    title TEXT NOT NULL,
                    primary_genre TEXT NOT NULL,
                    sub_genre TEXT NOT NULL,
                    director TEXT NOT NULL,
                    release_year INTEGER NOT NULL,
                    duration_minutes INTEGER NOT NULL,
                    age_rating TEXT NOT NULL,
                    language TEXT NOT NULL,
                    popularity_score REAL NOT NULL,
                    average_rating REAL NOT NULL,
                    tags TEXT NOT NULL,
                    synopsis TEXT NOT NULL,
                    poster_url TEXT NOT NULL
                )
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS interactions (
                    user_id INTEGER NOT NULL,
                    movie_id INTEGER NOT NULL,
                    rating REAL NOT NULL,
                    completion_rate REAL NOT NULL,
                    watch_minutes INTEGER NOT NULL,
                    liked INTEGER NOT NULL,
                    day_timestamp INTEGER NOT NULL,
                    PRIMARY KEY (user_id, movie_id),
                    FOREIGN KEY (user_id) REFERENCES users(id),
                    FOREIGN KEY (movie_id) REFERENCES movies(id)
                )
                """);
            st.execute("""
                CREATE TABLE IF NOT EXISTS favorites (
                    user_id INTEGER NOT NULL,
                    movie_id INTEGER NOT NULL,
                    PRIMARY KEY (user_id, movie_id),
                    FOREIGN KEY (user_id) REFERENCES users(id),
                    FOREIGN KEY (movie_id) REFERENCES movies(id)
                )
                """);
        }
    }

    private void seedIfEmpty(Path catalogJsonPath) throws SQLException, IOException {
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM movies")) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }

        SyntheticDatasetGenerator generator = new SyntheticDatasetGenerator();
        SyntheticDatasetGenerator.Dataset synthetic = generator.generate();

        // Parse real movie metadata from movies_catalog.json if present
        Map<Integer, Map<String, String>> realCatalog = parseCatalogJson(catalogJsonPath);

        try (Connection conn = connect()) {
            conn.setAutoCommit(false);

            // 1. Insert 60 movies (with real titles, directors, years, posters & synopses)
            String sqlMovie = """
                INSERT OR REPLACE INTO movies
                (id, title, primary_genre, sub_genre, director, release_year, duration_minutes,
                 age_rating, language, popularity_score, average_rating, tags, synopsis, poster_url)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
            try (PreparedStatement ps = conn.prepareStatement(sqlMovie)) {
                for (Movie m : synthetic.getMovies()) {
                    Map<String, String> rc = realCatalog.get(m.getId());
                    String title = rc != null ? rc.getOrDefault("title", m.getTitle()) : m.getTitle();
                    String genre = rc != null ? rc.getOrDefault("primaryGenre", m.getPrimaryGenre()) : m.getPrimaryGenre();
                    String subGenre = rc != null ? rc.getOrDefault("subGenre", m.getSubGenre()) : m.getSubGenre();
                    String director = rc != null ? rc.getOrDefault("director", m.getDirector()) : m.getDirector();
                    int year = rc != null ? parseIntSafe(rc.get("releaseYear"), m.getReleaseYear()) : m.getReleaseYear();
                    int dur = rc != null ? parseIntSafe(rc.get("durationMinutes"), m.getDurationMinutes()) : m.getDurationMinutes();
                    String age = rc != null ? rc.getOrDefault("ageRating", m.getAgeRating()) : m.getAgeRating();
                    String lang = rc != null ? rc.getOrDefault("language", m.getLanguage()) : m.getLanguage();
                    double pop = rc != null ? parseDoubleSafe(rc.get("popularityScore"), m.getPopularityScore()) : m.getPopularityScore();
                    double avg = rc != null ? parseDoubleSafe(rc.get("averageRating"), m.getAverageRating()) : m.getAverageRating();
                    String tags = rc != null ? rc.getOrDefault("tags", String.join(",", m.getTags())) : String.join(",", m.getTags());
                    String synopsis = rc != null ? rc.getOrDefault("synopsis", "Película destacada del catálogo StreamFlix.") : "Película destacada del catálogo StreamFlix.";
                    String posterUrl = rc != null ? rc.getOrDefault("posterUrl", "/posters/" + m.getId() + ".jpg") : "/posters/" + m.getId() + ".jpg";

                    ps.setInt(1, m.getId());
                    ps.setString(2, title);
                    ps.setString(3, genre);
                    ps.setString(4, subGenre);
                    ps.setString(5, director);
                    ps.setInt(6, year);
                    ps.setInt(7, dur);
                    ps.setString(8, age);
                    ps.setString(9, lang);
                    ps.setDouble(10, pop);
                    ps.setDouble(11, avg);
                    ps.setString(12, tags);
                    ps.setString(13, synopsis);
                    ps.setString(14, posterUrl);
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            // 2. Insert 50 users
            String sqlUser = """
                INSERT OR REPLACE INTO users
                (id, name, age_group, preferred_genres, preferred_decade, language_preference, avg_watch_minutes)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
            try (PreparedStatement ps = conn.prepareStatement(sqlUser)) {
                for (User u : synthetic.getUsers()) {
                    ps.setInt(1, u.getId());
                    ps.setString(2, u.getName());
                    ps.setString(3, u.getAgeGroup());
                    ps.setString(4, String.join(",", u.getPreferredGenres()));
                    ps.setInt(5, u.getPreferredDecade());
                    ps.setString(6, u.getLanguagePreference());
                    ps.setDouble(7, u.getAvgWatchMinutes());
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            // 3. Insert interactions & seed favorites
            String sqlInter = """
                INSERT OR REPLACE INTO interactions
                (user_id, movie_id, rating, completion_rate, watch_minutes, liked, day_timestamp)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
            String sqlFav = "INSERT OR IGNORE INTO favorites (user_id, movie_id) VALUES (?, ?)";
            try (PreparedStatement psI = conn.prepareStatement(sqlInter);
                 PreparedStatement psF = conn.prepareStatement(sqlFav)) {
                for (Interaction it : synthetic.getInteractions()) {
                    psI.setInt(1, it.getUserId());
                    psI.setInt(2, it.getMovieId());
                    psI.setDouble(3, it.getRating());
                    psI.setDouble(4, it.getCompletionRate());
                    psI.setInt(5, it.getWatchMinutes());
                    psI.setInt(6, it.isLiked() ? 1 : 0);
                    psI.setInt(7, it.getDayTimestamp());
                    psI.addBatch();
                    if (it.getRating() >= 4.5) {
                        psF.setInt(1, it.getUserId());
                        psF.setInt(2, it.getMovieId());
                        psF.addBatch();
                    }
                }
                psI.executeBatch();
                psF.executeBatch();
            }

            conn.commit();
        }
    }

    private void loadMovieExtras() throws SQLException {
        extrasByMovieId.clear();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, synopsis, poster_url FROM movies")) {
            while (rs.next()) {
                extrasByMovieId.put(rs.getInt("id"),
                        new MovieExtra(rs.getString("synopsis"), rs.getString("poster_url")));
            }
        }
    }

    public MovieExtra getMovieExtra(int movieId) {
        return extrasByMovieId.getOrDefault(movieId, new MovieExtra("", "/posters/" + movieId + ".jpg"));
    }

    public List<User> loadUsers() throws SQLException {
        List<User> list = new ArrayList<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM users ORDER BY id")) {
            while (rs.next()) {
                List<String> genres = splitCsv(rs.getString("preferred_genres"));
                list.add(new User(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("age_group"),
                        genres,
                        rs.getInt("preferred_decade"),
                        rs.getString("language_preference"),
                        rs.getDouble("avg_watch_minutes")));
            }
        }
        return list;
    }

    public List<Movie> loadMovies() throws SQLException {
        List<Movie> list = new ArrayList<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM movies ORDER BY id")) {
            while (rs.next()) {
                list.add(new Movie(
                        rs.getInt("id"),
                        rs.getString("title"),
                        rs.getString("primary_genre"),
                        rs.getString("sub_genre"),
                        rs.getString("director"),
                        rs.getInt("release_year"),
                        rs.getInt("duration_minutes"),
                        rs.getString("age_rating"),
                        rs.getString("language"),
                        rs.getDouble("popularity_score"),
                        rs.getDouble("average_rating"),
                        splitCsv(rs.getString("tags"))));
            }
        }
        return list;
    }

    public List<Interaction> loadInteractions() throws SQLException {
        List<Interaction> list = new ArrayList<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM interactions")) {
            while (rs.next()) {
                list.add(new Interaction(
                        rs.getInt("user_id"),
                        rs.getInt("movie_id"),
                        rs.getDouble("rating"),
                        rs.getDouble("completion_rate"),
                        rs.getInt("watch_minutes"),
                        rs.getInt("liked") == 1,
                        rs.getInt("day_timestamp")));
            }
        }
        return list;
    }

    public Map<Integer, Set<Integer>> loadFavorites() throws SQLException {
        Map<Integer, Set<Integer>> map = new HashMap<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT user_id, movie_id FROM favorites")) {
            while (rs.next()) {
                map.computeIfAbsent(rs.getInt("user_id"), k -> new LinkedHashSet<>())
                        .add(rs.getInt("movie_id"));
            }
        }
        return map;
    }

    public void upsertInteraction(Interaction it) throws SQLException {
        String sql = """
            INSERT OR REPLACE INTO interactions
            (user_id, movie_id, rating, completion_rate, watch_minutes, liked, day_timestamp)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, it.getUserId());
            ps.setInt(2, it.getMovieId());
            ps.setDouble(3, it.getRating());
            ps.setDouble(4, it.getCompletionRate());
            ps.setInt(5, it.getWatchMinutes());
            ps.setInt(6, it.isLiked() ? 1 : 0);
            ps.setInt(7, it.getDayTimestamp());
            ps.executeUpdate();
        }
    }

    public void deleteInteraction(int userId, int movieId) throws SQLException {
        String sql = "DELETE FROM interactions WHERE user_id = ? AND movie_id = ?";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, movieId);
            ps.executeUpdate();
        }
    }

    public void setFavorite(int userId, int movieId, boolean add) throws SQLException {
        String sql = add
                ? "INSERT OR IGNORE INTO favorites (user_id, movie_id) VALUES (?, ?)"
                : "DELETE FROM favorites WHERE user_id = ? AND movie_id = ?";
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, movieId);
            ps.executeUpdate();
        }
    }

    public void insertUser(User u) throws SQLException {
        String sql = """
            INSERT INTO users
            (id, name, age_group, preferred_genres, preferred_decade, language_preference, avg_watch_minutes)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, u.getId());
            ps.setString(2, u.getName());
            ps.setString(3, u.getAgeGroup());
            ps.setString(4, String.join(",", u.getPreferredGenres()));
            ps.setInt(5, u.getPreferredDecade());
            ps.setString(6, u.getLanguagePreference());
            ps.setDouble(7, u.getAvgWatchMinutes());
            ps.executeUpdate();
        }
    }

    public Map<String, Integer> getTableCounts() throws SQLException {
        Map<String, Integer> counts = new LinkedHashMap<>();
        try (Connection conn = connect(); Statement st = conn.createStatement()) {
            for (String tbl : List.of("users", "movies", "interactions", "favorites")) {
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + tbl)) {
                    counts.put(tbl, rs.next() ? rs.getInt(1) : 0);
                }
            }
        }
        return counts;
    }

    public Path getDbPath() {
        return dbPath;
    }

    private static List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        for (String s : csv.split(",")) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    private static Map<Integer, Map<String, String>> parseCatalogJson(Path path) throws IOException {
        Map<Integer, Map<String, String>> result = new HashMap<>();
        if (path == null || !Files.exists(path)) return result;
        String text = Files.readString(path, StandardCharsets.UTF_8);
        Matcher objMatcher = Pattern.compile("\\{[^{}]*\\}").matcher(text);
        while (objMatcher.find()) {
            String obj = objMatcher.group();
            Map<String, String> fields = new HashMap<>();
            Matcher kvStr = Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"").matcher(obj);
            while (kvStr.find()) {
                fields.put(kvStr.group(1), kvStr.group(2).replace("\\\"", "\"").replace("\\\\", "\\"));
            }
            Matcher kvNum = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").matcher(obj);
            while (kvNum.find()) {
                fields.putIfAbsent(kvNum.group(1), kvNum.group(2));
            }
            Matcher kvArr = Pattern.compile("\"tags\"\\s*:\\s*\\[([^\\]]*)\\]").matcher(obj);
            if (kvArr.find()) {
                String raw = kvArr.group(1).replace("\"", "");
                fields.put("tags", Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).reduce((a, b) -> a + "," + b).orElse(""));
            }
            int id = parseIntSafe(fields.get("id"), -1);
            if (id > 0) result.put(id, fields);
        }
        return result;
    }

    private static int parseIntSafe(String s, int def) {
        if (s == null) return def;
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private static double parseDoubleSafe(String s, double def) {
        if (s == null) return def;
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return def; }
    }
}
