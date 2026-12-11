package com.streamflix.engine;

import com.streamflix.model.GenreNode;
import com.streamflix.model.Movie;
import com.streamflix.model.Recommendation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Utilidades de algoritmos recursivos aplicados al motor de recomendaciones de StreamFlix:
 * 1. Construcción de taxonomía jerárquica de géneros ({@link GenreNode}).
 * 2. Recorrido recursivo DFS ({@code collectMoviesRecursive}) para recuperación por subárbol.
 * 3. Ordenamiento recursivo Divide y Vencerás ({@code recursiveMergeSort}) en O(n log n).
 * 4. Exploración recursiva sobre grafo de similitud de películas: versión Ingenua vs Memoizada,
 *    con benchmark de llamadas recursivas y tiempos de ejecución.
 */
public final class RecursiveRecommenderUtils {

    private RecursiveRecommenderUtils() {}

    /**
     * Resultado del benchmark comparativo entre recursión ingenua y recursión con memoización.
     */
    public record RecursionBenchmarkResult(
            int maxDepth,
            int startMovieId,
            int reachableMoviesCount,
            long naiveCalls,
            long memoizedCalls,
            double naiveTimeMs,
            double memoizedTimeMs,
            double callReductionPercent,
            double speedupFactor) {}

    private static final Map<String, String> MACRO_CATEGORY_MAP = Map.of(
            "Ciencia Ficción", "Ficción y Adrenalina",
            "Acción", "Ficción y Adrenalina",
            "Drama", "Narrativa y Suspenso",
            "Terror", "Narrativa y Suspenso",
            "Comedia", "Entretenimiento y Familia",
            "Animación", "Entretenimiento y Familia"
    );

    /**
     * Construye el árbol jerárquico de taxonomía:
     * Catálogo StreamFlix -> Macro-Categoría -> Género -> Subgénero -> Películas.
     */
    public static GenreNode buildGenreTaxonomy(List<Movie> movies) {
        GenreNode root = new GenreNode("Catálogo StreamFlix");
        for (Movie movie : movies) {
            String macro = MACRO_CATEGORY_MAP.getOrDefault(movie.getPrimaryGenre(), "Otros");
            GenreNode macroNode = root.findOrCreateChild(macro);
            GenreNode genreNode = macroNode.findOrCreateChild(movie.getPrimaryGenre());
            GenreNode subGenreNode = genreNode.findOrCreateChild(movie.getSubGenre());
            subGenreNode.addMovie(movie);
        }
        return root;
    }

    /**
     * Recorrido recursivo DFS sobre el árbol de géneros para recolectar todas las películas
     * pertenecientes al subárbol cuya raíz coincide con {@code targetName}.
     */
    public static void collectMoviesRecursive(GenreNode root, String targetName, List<Movie> acc) {
        if (root == null || targetName == null || acc == null) {
            return;
        }
        if (root.getName().equalsIgnoreCase(targetName)) {
            collectAllSubtreeMovies(root, acc);
            return;
        }
        for (GenreNode child : root.getChildren()) {
            collectMoviesRecursive(child, targetName, acc);
        }
    }

    private static void collectAllSubtreeMovies(GenreNode node, List<Movie> acc) {
        acc.addAll(node.getMovies());
        for (GenreNode child : node.getChildren()) {
            collectAllSubtreeMovies(child, acc);
        }
    }

    /**
     * Ordenamiento recursivo Merge Sort (Divide y Vencerás, O(n log n))
     * en orden descendente por {@code predictedScore}, desempatando por
     * {@code confidence} descendente y {@code movie.id} ascendente.
     */
    public static List<Recommendation> recursiveMergeSort(List<Recommendation> list) {
        if (list == null || list.size() <= 1) {
            return list == null ? List.of() : new ArrayList<>(list);
        }
        int mid = list.size() / 2;
        List<Recommendation> left = recursiveMergeSort(list.subList(0, mid));
        List<Recommendation> right = recursiveMergeSort(list.subList(mid, list.size()));
        return merge(left, right);
    }

    private static List<Recommendation> merge(List<Recommendation> left, List<Recommendation> right) {
        List<Recommendation> result = new ArrayList<>(left.size() + right.size());
        int i = 0;
        int j = 0;
        while (i < left.size() && j < right.size()) {
            if (comesBefore(left.get(i), right.get(j))) {
                result.add(left.get(i++));
            } else {
                result.add(right.get(j++));
            }
        }
        while (i < left.size()) result.add(left.get(i++));
        while (j < right.size()) result.add(right.get(j++));
        return result;
    }

    private static boolean comesBefore(Recommendation a, Recommendation b) {
        int scoreCmp = Double.compare(b.getPredictedScore(), a.getPredictedScore());
        if (scoreCmp != 0) return scoreCmp < 0;
        int confCmp = Double.compare(b.getConfidence(), a.getConfidence());
        if (confCmp != 0) return confCmp < 0;
        return a.getMovie().getId() <= b.getMovie().getId();
    }

    /**
     * Construye un grafo no dirigido de similitud entre películas conectando pares
     * que comparten subgénero, director o múltiples etiquetas semánticas.
     */
    public static Map<Integer, List<Integer>> buildMovieSimilarityGraph(List<Movie> movies) {
        Map<Integer, List<Integer>> graph = new HashMap<>();
        for (Movie m : movies) {
            graph.put(m.getId(), new ArrayList<>());
        }
        for (int i = 0; i < movies.size(); i++) {
            Movie a = movies.get(i);
            for (int j = i + 1; j < movies.size(); j++) {
                Movie b = movies.get(j);
                if (areMoviesSimilar(a, b)) {
                    graph.get(a.getId()).add(b.getId());
                    graph.get(b.getId()).add(a.getId());
                }
            }
        }
        return graph;
    }

    private static boolean areMoviesSimilar(Movie a, Movie b) {
        if (a.getSubGenre().equals(b.getSubGenre())) {
            return true;
        }
        if (a.getDirector().equals(b.getDirector())) {
            return true;
        }
        int sharedTags = 0;
        for (String tag : a.getTags()) {
            if (b.getTags().contains(tag)) {
                sharedTags++;
            }
        }
        return a.getPrimaryGenre().equals(b.getPrimaryGenre()) && sharedTags >= 2;
    }

    /**
     * Búsqueda recursiva ingenua (sin memoización) de películas similares hasta {@code depth} saltos.
     * Re-evalúa subproblemas superpuestos en el grafo, evidenciando crecimiento exponencial.
     */
    public static List<Integer> findSimilarMoviesRecursive(
            Map<Integer, List<Integer>> graph,
            int movieId,
            int depth,
            long[] callCounter) {
        callCounter[0]++;
        Set<Integer> result = new HashSet<>();
        result.add(movieId);
        if (depth <= 0) {
            return new ArrayList<>(result);
        }
        for (int neighbor : graph.getOrDefault(movieId, List.of())) {
            result.addAll(findSimilarMoviesRecursive(graph, neighbor, depth - 1, callCounter));
        }
        List<Integer> sorted = new ArrayList<>(result);
        Collections.sort(sorted);
        return sorted;
    }

    /**
     * Versión optimizada con Memoización ({@code Map<String, List<Integer>> cache}) que almacena
     * los subproblemas resueltos por clave {@code movieId:depth}.
     */
    public static List<Integer> findSimilarMoviesMemoized(
            Map<Integer, List<Integer>> graph,
            int movieId,
            int depth,
            Map<String, List<Integer>> cache,
            long[] callCounter) {
        callCounter[0]++;
        String key = movieId + ":" + depth;
        List<Integer> cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        Set<Integer> result = new HashSet<>();
        result.add(movieId);
        if (depth > 0) {
            for (int neighbor : graph.getOrDefault(movieId, List.of())) {
                result.addAll(findSimilarMoviesMemoized(graph, neighbor, depth - 1, cache, callCounter));
            }
        }
        List<Integer> sorted = new ArrayList<>(result);
        Collections.sort(sorted);
        cache.put(key, sorted);
        return sorted;
    }

    /**
     * Ejecuta un benchmark comparativo entre la exploración recursiva ingenua
     * y la versión memoizada sobre el grafo de similitud de películas.
     */
    public static RecursionBenchmarkResult benchmarkRecursion(List<Movie> movies, int maxDepth) {
        Map<Integer, List<Integer>> graph = buildMovieSimilarityGraph(movies);
        int startMovieId = movies.get(0).getId();

        // Warm-up breve para JIT
        findSimilarMoviesMemoized(graph, startMovieId, Math.min(2, maxDepth), new HashMap<>(), new long[1]);

        long[] naiveCalls = new long[1];
        long t0 = System.nanoTime();
        List<Integer> naiveResult = findSimilarMoviesRecursive(graph, startMovieId, maxDepth, naiveCalls);
        long t1 = System.nanoTime();

        long[] memoCalls = new long[1];
        Map<String, List<Integer>> cache = new HashMap<>();
        long t2 = System.nanoTime();
        List<Integer> memoResult = findSimilarMoviesMemoized(graph, startMovieId, maxDepth, cache, memoCalls);
        long t3 = System.nanoTime();

        double naiveMs = (t1 - t0) / 1_000_000.0;
        double memoMs = (t3 - t2) / 1_000_000.0;
        double reductionPct = naiveCalls[0] > 0
                ? (1.0 - ((double) memoCalls[0] / naiveCalls[0])) * 100.0
                : 0.0;
        double speedup = memoMs > 0.0001 ? naiveMs / memoMs : naiveCalls[0] / (double) Math.max(1, memoCalls[0]);

        return new RecursionBenchmarkResult(
                maxDepth,
                startMovieId,
                Math.max(naiveResult.size(), memoResult.size()),
                naiveCalls[0],
                memoCalls[0],
                naiveMs,
                memoMs,
                reductionPct,
                speedup
        );
    }
}
