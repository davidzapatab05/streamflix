package com.streamflix.web;

import com.streamflix.data.DatabaseManager;
import com.streamflix.data.ExploratoryAnalyzer;
import com.streamflix.engine.BaselinePopularityRecommender;
import com.streamflix.engine.CollaborativeFilteringRecommender;
import com.streamflix.engine.ContentBasedRecommender;
import com.streamflix.engine.DecisionTreeClassifier;
import com.streamflix.engine.HybridRecommender;
import com.streamflix.engine.Recommender;
import com.streamflix.engine.RecursiveRecommenderUtils;
import com.streamflix.evaluation.CrossValidator;
import com.streamflix.evaluation.EvaluationResult;
import com.streamflix.model.GenreNode;
import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.Recommendation;
import com.streamflix.model.User;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;

/**
 * Backend REST en Java 21 conectado a la base de datos relacional SQLite ({@code data/streamflix.db})
 * y a los 5 motores de recomendación con IA/ML + Validación Cruzada 5-Fold.
 */
public final class StreamFlixWebServer {

    private final DatabaseManager db;
    private final List<User> users;
    private final List<Movie> movies;
    private final Map<Integer, Movie> movieById;
    private final List<Interaction> interactions;
    private final Map<Integer, Set<Integer>> favoritesByUser;
    private final GenreNode taxonomyRoot;
    private final Map<Integer, List<Integer>> similarityGraph;

    private final BaselinePopularityRecommender baselineEngine;
    private final CollaborativeFilteringRecommender cfEngine;
    private final ContentBasedRecommender cbEngine;
    private final DecisionTreeClassifier dtEngine;
    private final HybridRecommender hybridEngine;

    private final ExploratoryAnalyzer.EdaSummary edaSummary;
    private final RecursiveRecommenderUtils.RecursionBenchmarkResult recBenchmark;
    private final List<EvaluationResult> cvResults;
    private final Path staticRoot;

    public StreamFlixWebServer(Path dbPath, Path catalogJsonPath, Path staticRoot) throws SQLException, IOException {
        this.staticRoot = staticRoot;
        this.db = new DatabaseManager(dbPath, catalogJsonPath);
        this.users = new ArrayList<>(db.loadUsers());
        this.movies = new ArrayList<>(db.loadMovies());
        this.interactions = new ArrayList<>(db.loadInteractions());
        this.favoritesByUser = new HashMap<>(db.loadFavorites());

        this.movieById = new HashMap<>();
        for (Movie m : this.movies) {
            this.movieById.put(m.getId(), m);
        }

        this.taxonomyRoot = RecursiveRecommenderUtils.buildGenreTaxonomy(this.movies);
        this.similarityGraph = RecursiveRecommenderUtils.buildMovieSimilarityGraph(this.movies);

        this.baselineEngine = new BaselinePopularityRecommender();
        this.cfEngine = new CollaborativeFilteringRecommender();
        this.cbEngine = new ContentBasedRecommender();
        this.dtEngine = new DecisionTreeClassifier();
        this.hybridEngine = new HybridRecommender();

        retrainAllEngines();

        ExploratoryAnalyzer analyzer = new ExploratoryAnalyzer();
        this.edaSummary = analyzer.analyze(this.users, this.movies, this.interactions);
        this.recBenchmark = RecursiveRecommenderUtils.benchmarkRecursion(this.movies, 5);

        CrossValidator cv = new CrossValidator(5, 42L);
        this.cvResults = cv.evaluateAllModels(this.users, this.movies, this.interactions);
    }

    private synchronized double retrainAllEngines() {
        long t0 = System.nanoTime();
        baselineEngine.train(users, movies, interactions);
        cfEngine.train(users, movies, interactions);
        cbEngine.train(users, movies, interactions);
        dtEngine.train(users, movies, interactions);
        hybridEngine.train(users, movies, interactions);
        return (System.nanoTime() - t0) / 1_000_000.0;
    }

    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/api/bootstrap", this::handleBootstrap);
        server.createContext("/api/recommendations", this::handleRecommendations);
        server.createContext("/api/movie/similar", this::handleSimilarMovies);
        server.createContext("/api/taxonomy", this::handleTaxonomy);
        server.createContext("/api/rate", this::handleRateMovie);
        server.createContext("/api/favorite", this::handleToggleFavorite);
        server.createContext("/api/users", this::handleUsers);
        server.createContext("/api/health", ex -> {
            if (handleCorsPreflight(ex)) return;
            sendJson(ex, 200, "{\"status\":\"UP\",\"runtime\":\"Java 21\",\"database\":\"SQLite 3\"}");
        });
        if (staticRoot != null && Files.exists(staticRoot)) {
            server.createContext("/", this::handleStatic);
        }
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("==========================================================================");
        System.out.println("  STREAMFLIX IA — BACKEND JAVA 21 + SQLITE ACTIVO");
        System.out.println("  Puerto    : " + port + (staticRoot != null && Files.exists(staticRoot) ? " (Full-Stack SPA + API)" : " (API REST)"));
        System.out.println("  Base datos: " + db.getDbPath().toAbsolutePath());
        System.out.println("==========================================================================");
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String rawPath = ex.getRequestURI().getPath();
        if (rawPath == null || rawPath.equals("/") || rawPath.isEmpty()) {
            rawPath = "/index.html";
        }
        String sanitized = rawPath.replace("..", "").replace("\\", "/");
        if (sanitized.startsWith("/")) sanitized = sanitized.substring(1);

        Path target = staticRoot.resolve(sanitized).normalize();
        if (!target.startsWith(staticRoot.normalize()) || !Files.exists(target) || Files.isDirectory(target)) {
            // SPA fallback to index.html for client-side routes
            target = staticRoot.resolve("index.html");
            if (!Files.exists(target)) {
                byte[] nf = "404 Not Found".getBytes(StandardCharsets.UTF_8);
                ex.sendResponseHeaders(404, nf.length);
                try (OutputStream os = ex.getResponseBody()) { os.write(nf); }
                return;
            }
        }
        byte[] bytes = Files.readAllBytes(target);
        String name = target.getFileName().toString().toLowerCase(Locale.ROOT);
        String ct = "application/octet-stream";
        if (name.endsWith(".html")) ct = "text/html; charset=utf-8";
        else if (name.endsWith(".js")) ct = "application/javascript; charset=utf-8";
        else if (name.endsWith(".css")) ct = "text/css; charset=utf-8";
        else if (name.endsWith(".jpg") || name.endsWith(".jpeg")) ct = "image/jpeg";
        else if (name.endsWith(".png")) ct = "image/png";
        else if (name.endsWith(".svg")) ct = "image/svg+xml";
        else if (name.endsWith(".json")) ct = "application/json; charset=utf-8";

        ex.getResponseHeaders().set("Content-Type", ct);
        if (name.endsWith(".jpg") || name.endsWith(".png") || name.endsWith(".js") || name.endsWith(".css")) {
            ex.getResponseHeaders().set("Cache-Control", "public, max-age=86400");
        }
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void handleBootstrap(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String json;
        synchronized (this) {
            Map<String, Integer> counts;
            try {
                counts = db.getTableCounts();
            } catch (SQLException e) {
                counts = Map.of("users", users.size(), "movies", movies.size(), "interactions", interactions.size(), "favorites", 0);
            }

            StringBuilder j = new StringBuilder();
            j.append("{\n");

            // Database info
            j.append("  \"database\": {\n");
            j.append("    \"engine\": \"SQLite 3 (JDBC)\",\n");
            j.append("    \"file\": \"").append(esc(db.getDbPath().getFileName().toString())).append("\",\n");
            j.append(String.format(Locale.US,
                    "    \"tables\": {\"users\":%d,\"movies\":%d,\"interactions\":%d,\"favorites\":%d}%n",
                    counts.getOrDefault("users", 0),
                    counts.getOrDefault("movies", 0),
                    counts.getOrDefault("interactions", 0),
                    counts.getOrDefault("favorites", 0)));
            j.append("  },\n");

            // Users
            j.append("  \"users\": [\n");
            for (int i = 0; i < users.size(); i++) {
                User u = users.get(i);
                long watched = interactions.stream().filter(it -> it.getUserId() == u.getId()).count();
                j.append("    ").append(userToJson(u, watched));
                if (i + 1 < users.size()) j.append(",");
                j.append("\n");
            }
            j.append("  ],\n");

            // Movies
            j.append("  \"movies\": [\n");
            for (int i = 0; i < movies.size(); i++) {
                j.append("    ").append(movieToJson(movies.get(i)));
                if (i + 1 < movies.size()) j.append(",");
                j.append("\n");
            }
            j.append("  ],\n");

            // EDA
            j.append("  \"eda\": {\n");
            j.append(String.format(Locale.US, "    \"userCount\": %d,%n", users.size()));
            j.append(String.format(Locale.US, "    \"movieCount\": %d,%n", movies.size()));
            j.append(String.format(Locale.US, "    \"interactionCount\": %d,%n", interactions.size()));
            j.append(String.format(Locale.US, "    \"meanRating\": %.4f,%n", edaSummary.getMeanRating()));
            j.append(String.format(Locale.US, "    \"stdRating\": %.4f,%n", edaSummary.getStdRating()));
            j.append(String.format(Locale.US, "    \"positiveRate\": %.4f,%n", edaSummary.getPositiveRate()));
            j.append(String.format(Locale.US, "    \"meanCompletionRate\": %.4f,%n", edaSummary.getMeanCompletionRate()));
            j.append(String.format(Locale.US, "    \"pearsonCompletionVsRating\": %.4f%n", edaSummary.getPearsonCompletionVsRating()));
            j.append("  },\n");

            // Feature Importances
            Map<String, Double> fi = dtEngine.getFeatureImportances();
            j.append("  \"featureImportances\": {\n");
            int idx = 0;
            for (Map.Entry<String, Double> e : fi.entrySet()) {
                j.append(String.format(Locale.US, "    \"%s\": %.4f%s%n",
                        esc(e.getKey()), e.getValue(), (++idx < fi.size()) ? "," : ""));
            }
            j.append("  },\n");

            j.append("  \"decisionTreeAscii\": \"").append(esc(dtEngine.formatTree())).append("\",\n");

            // Recursion Benchmark
            j.append("  \"recursionBenchmark\": {\n");
            j.append(String.format(Locale.US, "    \"maxDepth\": %d,%n", recBenchmark.maxDepth()));
            j.append(String.format(Locale.US, "    \"startMovieId\": %d,%n", recBenchmark.startMovieId()));
            j.append(String.format(Locale.US, "    \"reachableMoviesCount\": %d,%n", recBenchmark.reachableMoviesCount()));
            j.append(String.format(Locale.US, "    \"naiveCalls\": %d,%n", recBenchmark.naiveCalls()));
            j.append(String.format(Locale.US, "    \"memoizedCalls\": %d,%n", recBenchmark.memoizedCalls()));
            j.append(String.format(Locale.US, "    \"naiveTimeMs\": %.4f,%n", recBenchmark.naiveTimeMs()));
            j.append(String.format(Locale.US, "    \"memoizedTimeMs\": %.4f,%n", recBenchmark.memoizedTimeMs()));
            j.append(String.format(Locale.US, "    \"callReductionPercent\": %.2f,%n", recBenchmark.callReductionPercent()));
            j.append(String.format(Locale.US, "    \"speedupFactor\": %.2f%n", recBenchmark.speedupFactor()));
            j.append("  },\n");

            // 5-Fold Cross Validation
            j.append("  \"crossValidation5Fold\": [\n");
            for (int i = 0; i < cvResults.size(); i++) {
                EvaluationResult r = cvResults.get(i);
                j.append(String.format(Locale.US,
                        "    {\"modelName\":\"%s\",\"rmse\":%.4f,\"mae\":%.4f,\"precisionAt5\":%.4f,\"recallAt5\":%.4f,\"f1At5\":%.4f,\"ndcgAt5\":%.4f,\"accuracy\":%.4f,\"trainTimeMs\":%.3f,\"avgRecommendLatencyMs\":%.4f,\"estimatedSatisfactionCsat\":%.2f,\"estimatedWatchTimeMin\":%.2f}%s%n",
                        esc(r.getModelName()), r.getRmse(), r.getMae(), r.getPrecisionAt5(), r.getRecallAt5(),
                        r.getF1At5(), r.getNdcgAt5(), r.getAccuracy(), r.getTrainTimeMs(),
                        r.getAvgRecommendLatencyMs(), r.getEstimatedSatisfactionCsat(), r.getEstimatedWatchTimeMin(),
                        (i + 1 < cvResults.size()) ? "," : ""));
            }
            j.append("  ]\n");
            j.append("}\n");
            json = j.toString();
        }
        sendJson(ex, 200, json);
    }

    private void handleRecommendations(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        Map<String, String> params = parseQuery(ex.getRequestURI().getRawQuery());
        int userId = parseInt(params.get("userId"), 1);
        String engineKey = params.getOrDefault("engine", "hybrid").toLowerCase(Locale.ROOT);
        int topK = Math.max(1, Math.min(24, parseInt(params.get("topK"), 12)));

        String json;
        synchronized (this) {
            User user = findUser(userId);
            if (user == null) {
                sendJson(ex, 404, "{\"error\":\"Usuario no encontrado\"}");
                return;
            }
            Recommender engine = selectEngine(engineKey);

            Set<Integer> seen = new HashSet<>();
            Map<Integer, Double> userRatings = new LinkedHashMap<>();
            for (Interaction inter : interactions) {
                if (inter.getUserId() == userId) {
                    seen.add(inter.getMovieId());
                    userRatings.put(inter.getMovieId(), inter.getRating());
                }
            }

            long t0 = System.nanoTime();
            List<Recommendation> recs = engine.recommend(user, movies, seen, topK);
            double latencyMs = (System.nanoTime() - t0) / 1_000_000.0;

            Set<Integer> favs = favoritesByUser.getOrDefault(userId, Set.of());

            StringBuilder j = new StringBuilder();
            j.append("{\n");
            j.append(String.format(Locale.US, "  \"userId\": %d,%n", userId));
            j.append(String.format(Locale.US, "  \"engineKey\": \"%s\",%n", esc(engineKey)));
            j.append(String.format(Locale.US, "  \"engineName\": \"%s\",%n", esc(engine.getName())));
            j.append(String.format(Locale.US, "  \"latencyMs\": %.4f,%n", latencyMs));
            j.append("  \"isColdStart\": ").append(seen.isEmpty()).append(",\n");
            j.append("  \"watchedMovieIds\": ").append(intCollectionToJson(seen)).append(",\n");
            j.append("  \"favoriteMovieIds\": ").append(intCollectionToJson(favs)).append(",\n");

            j.append("  \"userRatings\": {");
            int rIdx = 0;
            for (Map.Entry<Integer, Double> e : userRatings.entrySet()) {
                j.append(String.format(Locale.US, "\"%d\": %.1f", e.getKey(), e.getValue()));
                if (++rIdx < userRatings.size()) j.append(", ");
            }
            j.append("},\n");

            j.append("  \"recommendations\": [\n");
            for (int i = 0; i < recs.size(); i++) {
                Recommendation r = recs.get(i);
                int matchPct = (int) Math.round(Math.max(52, Math.min(99, (r.getPredictedScore() / 5.0) * 100.0)));
                j.append(String.format(Locale.US,
                        "    {\"movieId\":%d,\"predictedScore\":%.4f,\"confidence\":%.4f,\"matchPercent\":%d,\"explanation\":\"%s\",\"engineName\":\"%s\"}%s%n",
                        r.getMovie().getId(), r.getPredictedScore(), r.getConfidence(), matchPct,
                        esc(r.getExplanation()), esc(r.getEngineName()),
                        (i + 1 < recs.size()) ? "," : ""));
            }
            j.append("  ]\n");
            j.append("}\n");
            json = j.toString();
        }
        sendJson(ex, 200, json);
    }

    private void handleSimilarMovies(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        Map<String, String> params = parseQuery(ex.getRequestURI().getRawQuery());
        int movieId = parseInt(params.get("movieId"), 1);
        int depth = Math.max(1, Math.min(4, parseInt(params.get("depth"), 2)));

        long[] calls = new long[1];
        Map<String, List<Integer>> cache = new HashMap<>();
        long t0 = System.nanoTime();
        List<Integer> ids = RecursiveRecommenderUtils.findSimilarMoviesMemoized(similarityGraph, movieId, depth, cache, calls);
        double timeMs = (System.nanoTime() - t0) / 1_000_000.0;

        List<Integer> filtered = new ArrayList<>();
        for (int id : ids) {
            if (id != movieId && movieById.containsKey(id)) {
                filtered.add(id);
                if (filtered.size() >= 8) break;
            }
        }

        String json = String.format(Locale.US,
                "{\"movieId\":%d,\"depth\":%d,\"memoizedCalls\":%d,\"timeMs\":%.4f,\"similarMovieIds\":%s}",
                movieId, depth, calls[0], timeMs, intCollectionToJson(filtered));
        sendJson(ex, 200, json);
    }

    private void handleTaxonomy(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        Map<String, String> params = parseQuery(ex.getRequestURI().getRawQuery());
        String genre = params.getOrDefault("genre", "Catálogo StreamFlix");
        List<Movie> found = new ArrayList<>();
        RecursiveRecommenderUtils.collectMoviesRecursive(taxonomyRoot, genre, found);
        List<Integer> ids = new ArrayList<>();
        for (Movie m : found) {
            ids.add(m.getId());
        }
        String json = String.format(Locale.US,
                "{\"genre\":\"%s\",\"count\":%d,\"movieIds\":%s}",
                esc(genre), ids.size(), intCollectionToJson(ids));
        sendJson(ex, 200, json);
    }

    private void handleRateMovie(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String method = ex.getRequestMethod();
        if ("DELETE".equalsIgnoreCase(method)) {
            Map<String, String> params = parseQuery(ex.getRequestURI().getRawQuery());
            int userId = parseInt(params.get("userId"), -1);
            int movieId = parseInt(params.get("movieId"), -1);
            if (userId <= 0 || !movieById.containsKey(movieId)) {
                sendJson(ex, 400, "{\"error\":\"Parametros invalidos\"}");
                return;
            }
            double retrainMs;
            int totalInteractions;
            synchronized (this) {
                try {
                    db.deleteInteraction(userId, movieId);
                } catch (SQLException e) {
                    sendJson(ex, 500, "{\"error\":\"Error SQLite: " + esc(e.getMessage()) + "\"}");
                    return;
                }
                interactions.removeIf(it -> it.getUserId() == userId && it.getMovieId() == movieId);
                retrainMs = retrainAllEngines();
                totalInteractions = interactions.size();
            }
            sendJson(ex, 200, String.format(Locale.US,
                    "{\"ok\":true,\"deleted\":true,\"userId\":%d,\"movieId\":%d,\"retrainMs\":%.3f,\"interactionCount\":%d}",
                    userId, movieId, retrainMs, totalInteractions));
            return;
        }
        if (!"POST".equalsIgnoreCase(method)) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> form = parseFormOrSimpleJson(readBody(ex));
        int userId = parseInt(form.get("userId"), -1);
        int movieId = parseInt(form.get("movieId"), -1);
        double rating = parseDouble(form.get("rating"), -1);

        if (userId <= 0 || !movieById.containsKey(movieId) || rating < 1.0 || rating > 5.0) {
            sendJson(ex, 400, "{\"error\":\"Parametros invalidos\"}");
            return;
        }

        double retrainMs;
        int totalInteractions;
        synchronized (this) {
            if (findUser(userId) == null) {
                sendJson(ex, 404, "{\"error\":\"Usuario no encontrado\"}");
                return;
            }
            Movie movie = movieById.get(movieId);
            interactions.removeIf(it -> it.getUserId() == userId && it.getMovieId() == movieId);
            double completion = Math.min(1.0, Math.max(0.35, 0.30 + (rating / 5.0) * 0.70));
            int watchMinutes = (int) Math.round(movie.getDurationMinutes() * completion);
            Interaction inter = new Interaction(userId, movieId, rating, completion, watchMinutes, rating >= 4.0, 365);
            interactions.add(inter);

            try {
                db.upsertInteraction(inter);
                if (rating >= 4.5) {
                    favoritesByUser.computeIfAbsent(userId, k -> new LinkedHashSet<>()).add(movieId);
                    db.setFavorite(userId, movieId, true);
                }
            } catch (SQLException e) {
                sendJson(ex, 500, "{\"error\":\"Error SQLite: " + esc(e.getMessage()) + "\"}");
                return;
            }

            retrainMs = retrainAllEngines();
            totalInteractions = interactions.size();
        }

        sendJson(ex, 200, String.format(Locale.US,
                "{\"ok\":true,\"persisted\":true,\"userId\":%d,\"movieId\":%d,\"rating\":%.1f,\"retrainMs\":%.3f,\"interactionCount\":%d}",
                userId, movieId, rating, retrainMs, totalInteractions));
    }

    private void handleToggleFavorite(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> form = parseFormOrSimpleJson(readBody(ex));
        int userId = parseInt(form.get("userId"), -1);
        int movieId = parseInt(form.get("movieId"), -1);
        if (userId <= 0 || !movieById.containsKey(movieId)) {
            sendJson(ex, 400, "{\"error\":\"Parametros invalidos\"}");
            return;
        }

        boolean isFav;
        Set<Integer> favs;
        double retrainMs = 0.0;
        synchronized (this) {
            favs = favoritesByUser.computeIfAbsent(userId, k -> new LinkedHashSet<>());
            isFav = !favs.contains(movieId);
            try {
                db.setFavorite(userId, movieId, isFav);
                // If user adds a favorite and hasn't rated it yet, register implicit 4.5 affinity so AI updates immediately
                boolean hasRating = interactions.stream().anyMatch(it -> it.getUserId() == userId && it.getMovieId() == movieId);
                if (isFav && !hasRating) {
                    Movie movie = movieById.get(movieId);
                    Interaction implicit = new Interaction(userId, movieId, 4.5, 0.92, (int) Math.round(movie.getDurationMinutes() * 0.92), true, 365);
                    interactions.add(implicit);
                    db.upsertInteraction(implicit);
                    retrainMs = retrainAllEngines();
                }
            } catch (SQLException e) {
                sendJson(ex, 500, "{\"error\":\"Error SQLite: " + esc(e.getMessage()) + "\"}");
                return;
            }
            if (isFav) favs.add(movieId);
            else favs.remove(movieId);
        }
        sendJson(ex, 200, String.format(Locale.US,
                "{\"ok\":true,\"persisted\":true,\"isFavorite\":%s,\"retrainMs\":%.3f,\"favoriteMovieIds\":%s}",
                isFav, retrainMs, intCollectionToJson(favs)));
    }

    private void handleUsers(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        Map<String, String> form = parseFormOrSimpleJson(readBody(ex));
        String name = form.getOrDefault("name", "").trim();
        String ageGroup = form.getOrDefault("ageGroup", "18-25").trim();
        String genresRaw = form.getOrDefault("preferredGenres", "Ciencia Ficción,Acción").trim();
        int decade = parseInt(form.get("preferredDecade"), 2020);
        String lang = form.getOrDefault("languagePreference", "Español").trim();

        if (name.isEmpty()) {
            sendJson(ex, 400, "{\"error\":\"El nombre es obligatorio\"}");
            return;
        }

        List<String> prefGenres = new ArrayList<>();
        for (String g : genresRaw.split(",")) {
            String trimmed = g.trim();
            if (!trimmed.isEmpty()) prefGenres.add(trimmed);
        }
        if (prefGenres.isEmpty()) prefGenres.add("Ciencia Ficción");

        User created;
        double retrainMs;
        synchronized (this) {
            int nextId = users.stream().mapToInt(User::getId).max().orElse(0) + 1;
            created = new User(nextId, name, ageGroup, prefGenres, decade, lang, 95.0);
            try {
                db.insertUser(created);
            } catch (SQLException e) {
                sendJson(ex, 500, "{\"error\":\"Error SQLite: " + esc(e.getMessage()) + "\"}");
                return;
            }
            users.add(created);
            retrainMs = retrainAllEngines();
        }

        sendJson(ex, 201, String.format(Locale.US,
                "{\"ok\":true,\"persisted\":true,\"retrainMs\":%.3f,\"user\":%s}",
                retrainMs, userToJson(created, 0)));
    }

    private boolean handleCorsPreflight(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            return true;
        }
        return false;
    }

    private Recommender selectEngine(String key) {
        return switch (key) {
            case "baseline" -> baselineEngine;
            case "collaborative", "cf" -> cfEngine;
            case "content", "cb" -> cbEngine;
            case "tree", "id3" -> dtEngine;
            default -> hybridEngine;
        };
    }

    private User findUser(int id) {
        for (User u : users) {
            if (u.getId() == id) return u;
        }
        return null;
    }

    private String userToJson(User u, long watchedCount) {
        return String.format(Locale.US,
                "{\"id\":%d,\"name\":\"%s\",\"ageGroup\":\"%s\",\"preferredGenres\":%s,\"preferredDecade\":%d,\"languagePreference\":\"%s\",\"avgWatchMinutes\":%.1f,\"watchedCount\":%d}",
                u.getId(), esc(u.getName()), esc(u.getAgeGroup()),
                strListToJson(u.getPreferredGenres()), u.getPreferredDecade(),
                esc(u.getLanguagePreference()), u.getAvgWatchMinutes(), watchedCount);
    }

    private String movieToJson(Movie m) {
        DatabaseManager.MovieExtra extra = db.getMovieExtra(m.getId());
        return String.format(Locale.US,
                "{\"id\":%d,\"title\":\"%s\",\"primaryGenre\":\"%s\",\"subGenre\":\"%s\",\"director\":\"%s\",\"releaseYear\":%d,\"durationMinutes\":%d,\"ageRating\":\"%s\",\"language\":\"%s\",\"popularityScore\":%.2f,\"averageRating\":%.2f,\"tags\":%s,\"synopsis\":\"%s\",\"posterUrl\":\"%s\"}",
                m.getId(), esc(m.getTitle()), esc(m.getPrimaryGenre()), esc(m.getSubGenre()),
                esc(m.getDirector()), m.getReleaseYear(), m.getDurationMinutes(),
                esc(m.getAgeRating()), esc(m.getLanguage()), m.getPopularityScore(),
                m.getAverageRating(), strListToJson(m.getTags()),
                esc(extra.synopsis()), esc(extra.posterUrl()));
    }

    private static String strListToJson(List<String> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            sb.append("\"").append(esc(list.get(i))).append("\"");
            if (i + 1 < list.size()) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    private static String intCollectionToJson(Iterable<Integer> items) {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Integer v : items) {
            if (!first) sb.append(",");
            sb.append(v);
            first = false;
        }
        sb.append("]");
        return sb.toString();
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null || query.isBlank()) return map;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private static Map<String, String> parseFormOrSimpleJson(String body) {
        if (body == null || body.isBlank()) return Map.of();
        String trimmed = body.trim();
        if (!trimmed.startsWith("{")) return parseQuery(trimmed);
        Map<String, String> map = new HashMap<>();
        String inner = trimmed.substring(1, Math.max(1, trimmed.length() - 1)).trim();
        List<String> parts = splitTopLevel(inner);
        for (String part : parts) {
            int colon = part.indexOf(':');
            if (colon > 0) {
                String k = stripQuotes(part.substring(0, colon).trim());
                String v = stripQuotes(part.substring(colon + 1).trim());
                map.put(k, v);
            }
        }
        return map;
    }

    private static List<String> splitTopLevel(String s) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' && (i == 0 || s.charAt(i - 1) != '\\')) inQuotes = !inQuotes;
            if (c == ',' && !inQuotes) {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            String raw = s.substring(1, s.length() - 1).replace("\\\"", "\"").replace("\\\\", "\\");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < raw.length(); i++) {
                if (raw.charAt(i) == '\\' && i + 5 < raw.length() && raw.charAt(i + 1) == 'u') {
                    try {
                        sb.append((char) Integer.parseInt(raw.substring(i + 2, i + 6), 16));
                        i += 5;
                        continue;
                    } catch (NumberFormatException ignored) {}
                }
                sb.append(raw.charAt(i));
            }
            return sb.toString();
        }
        return s;
    }

    private static int parseInt(String s, int def) {
        if (s == null) return def;
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return def; }
    }

    private static double parseDouble(String s, double def) {
        if (s == null) return def;
        try { return Double.parseDouble(s.trim()); } catch (NumberFormatException e) { return def; }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public static void main(String[] args) throws Exception {
        String envPort = System.getenv("PORT");
        int port = envPort != null && !envPort.isBlank()
                ? parseInt(envPort, 8080)
                : (args.length > 0 ? parseInt(args[0], 8080) : 8080);
        Path dbPath = Path.of("data", "streamflix.db");
        Path catalogPath = Path.of("data", "movies_catalog.json");
        Path staticRoot = args.length > 1
                ? Path.of(args[1])
                : (Files.exists(Path.of("public")) ? Path.of("public") : null);
        StreamFlixWebServer app = new StreamFlixWebServer(dbPath, catalogPath, staticRoot);
        app.start(port);
    }
}
