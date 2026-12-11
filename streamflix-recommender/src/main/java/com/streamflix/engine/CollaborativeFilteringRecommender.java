package com.streamflix.engine;

import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.Recommendation;
import com.streamflix.model.User;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Motor de Filtrado Colaborativo Usuario-Usuario (User-User CF).
 * Calcula similitud entre usuarios combinando Similitud del Coseno y Correlación
 * de Pearson con ponderación por significancia de ítems compartidos, seleccionando
 * los k=10 vecinos más cercanos (k-NN) y prediciendo mediante centrado por media.
 */
public final class CollaborativeFilteringRecommender implements Recommender {

    public static final int DEFAULT_K = 10;
    private static final int SIGNIFICANCE_THRESHOLD = 5;

    private final int kNeighbors;
    private final Map<Integer, Map<Integer, Double>> userRatings = new HashMap<>();
    private final Map<Integer, Double> userMeans = new HashMap<>();
    private final Map<Integer, Double> movieMeans = new HashMap<>();
    private final Map<Integer, Map<Integer, Double>> similarityCache = new HashMap<>();
    private double globalMean = 3.5;

    public CollaborativeFilteringRecommender() {
        this(DEFAULT_K);
    }

    public CollaborativeFilteringRecommender(int kNeighbors) {
        this.kNeighbors = Math.max(1, kNeighbors);
    }

    @Override
    public String getName() {
        return "Filtrado Colaborativo";
    }

    @Override
    public void train(List<User> users, List<Movie> movies, List<Interaction> trainInteractions) {
        userRatings.clear();
        userMeans.clear();
        movieMeans.clear();
        similarityCache.clear();

        if (trainInteractions.isEmpty()) {
            globalMean = 3.5;
            return;
        }

        double totalSum = 0.0;
        Map<Integer, double[]> movieAcc = new HashMap<>();
        for (Interaction inter : trainInteractions) {
            userRatings.computeIfAbsent(inter.getUserId(), k -> new HashMap<>())
                    .put(inter.getMovieId(), inter.getRating());
            totalSum += inter.getRating();
            double[] acc = movieAcc.computeIfAbsent(inter.getMovieId(), k -> new double[2]);
            acc[0] += inter.getRating();
            acc[1] += 1.0;
        }
        globalMean = totalSum / trainInteractions.size();

        for (Map.Entry<Integer, Map<Integer, Double>> entry : userRatings.entrySet()) {
            double sum = 0.0;
            for (double r : entry.getValue().values()) {
                sum += r;
            }
            userMeans.put(entry.getKey(), sum / entry.getValue().size());
        }

        for (Map.Entry<Integer, double[]> entry : movieAcc.entrySet()) {
            double[] acc = entry.getValue();
            // Suavizado bayesiano hacia la media global
            movieMeans.put(entry.getKey(), (acc[0] + 3.0 * globalMean) / (acc[1] + 3.0));
        }

        // Precomputar matriz simétrica de similitud usuario-usuario
        List<Integer> userIds = new ArrayList<>(userRatings.keySet());
        for (int i = 0; i < userIds.size(); i++) {
            int u1 = userIds.get(i);
            Map<Integer, Double> r1 = userRatings.get(u1);
            for (int j = i + 1; j < userIds.size(); j++) {
                int u2 = userIds.get(j);
                Map<Integer, Double> r2 = userRatings.get(u2);
                double sim = blendedUserSimilarity(r1, r2);
                if (sim > 0.0) {
                    similarityCache.computeIfAbsent(u1, k -> new HashMap<>()).put(u2, sim);
                    similarityCache.computeIfAbsent(u2, k -> new HashMap<>()).put(u1, sim);
                }
            }
        }
    }

    /**
     * Similitud del Coseno entre dos vectores dispersos de calificaciones.
     */
    public static double cosineSimilarity(Map<Integer, Double> vecA, Map<Integer, Double> vecB) {
        if (vecA == null || vecB == null || vecA.isEmpty() || vecB.isEmpty()) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (double v : vecA.values()) normA += v * v;
        for (double v : vecB.values()) normB += v * v;

        for (Map.Entry<Integer, Double> entry : vecA.entrySet()) {
            Double bVal = vecB.get(entry.getKey());
            if (bVal != null) {
                dot += entry.getValue() * bVal;
            }
        }

        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * Correlación de Pearson entre dos usuarios sobre sus películas co-calificadas.
     */
    public static double pearsonCorrelation(Map<Integer, Double> ratingsA, Map<Integer, Double> ratingsB) {
        if (ratingsA == null || ratingsB == null) {
            return 0.0;
        }
        List<Integer> common = new ArrayList<>();
        for (Integer movieId : ratingsA.keySet()) {
            if (ratingsB.containsKey(movieId)) {
                common.add(movieId);
            }
        }
        int n = common.size();
        if (n < 2) {
            return 0.0;
        }

        double meanA = 0.0;
        double meanB = 0.0;
        for (int movieId : common) {
            meanA += ratingsA.get(movieId);
            meanB += ratingsB.get(movieId);
        }
        meanA /= n;
        meanB /= n;

        double num = 0.0;
        double denA = 0.0;
        double denB = 0.0;
        for (int movieId : common) {
            double da = ratingsA.get(movieId) - meanA;
            double db = ratingsB.get(movieId) - meanB;
            num += da * db;
            denA += da * da;
            denB += db * db;
        }

        if (denA == 0.0 || denB == 0.0) {
            return 0.0;
        }
        return num / Math.sqrt(denA * denB);
    }

    /**
     * Combina Correlación de Pearson (0.65) y Similitud del Coseno (0.35) sobre ítems comunes,
     * ponderando por significancia estadística min(nComunes, 5) / 5.
     */
    private static double blendedUserSimilarity(Map<Integer, Double> r1, Map<Integer, Double> r2) {
        int common = 0;
        for (Integer mId : r1.keySet()) {
            if (r2.containsKey(mId)) common++;
        }
        if (common < 2) {
            return 0.0;
        }
        double pearson = pearsonCorrelation(r1, r2);
        double cosine = cosineSimilarity(r1, r2);
        double significance = Math.min(common, SIGNIFICANCE_THRESHOLD) / (double) SIGNIFICANCE_THRESHOLD;
        double combined = 0.65 * pearson + 0.35 * cosine;
        return Math.max(0.0, combined) * significance;
    }

    private record NeighborRating(int neighborId, double similarity, double rating) {}

    @Override
    public double predictRating(User user, Movie movie) {
        int userId = user.getId();
        int movieId = movie.getId();

        Map<Integer, Double> sims = similarityCache.get(userId);
        double userMean = userMeans.getOrDefault(userId, globalMean);
        double itemFallback = movieMeans.getOrDefault(movieId, globalMean);

        if (sims == null || sims.isEmpty()) {
            return clamp(0.5 * userMean + 0.5 * itemFallback, 1.0, 5.0);
        }

        List<NeighborRating> neighbors = new ArrayList<>();
        for (Map.Entry<Integer, Double> entry : sims.entrySet()) {
            int otherId = entry.getKey();
            Double otherRating = userRatings.getOrDefault(otherId, Map.of()).get(movieId);
            if (otherRating != null && entry.getValue() > 0.0) {
                neighbors.add(new NeighborRating(otherId, entry.getValue(), otherRating));
            }
        }

        if (neighbors.isEmpty()) {
            return clamp(0.45 * userMean + 0.55 * itemFallback, 1.0, 5.0);
        }

        neighbors.sort(Comparator.comparingDouble(NeighborRating::similarity).reversed());
        int limit = Math.min(kNeighbors, neighbors.size());

        double weightedDevSum = 0.0;
        double simSum = 0.0;
        for (int i = 0; i < limit; i++) {
            NeighborRating nr = neighbors.get(i);
            double otherMean = userMeans.getOrDefault(nr.neighborId(), globalMean);
            weightedDevSum += nr.similarity() * (nr.rating() - otherMean);
            simSum += Math.abs(nr.similarity());
        }

        if (simSum == 0.0) {
            return clamp(itemFallback, 1.0, 5.0);
        }

        // Suavizado ligero cuando hay pocos vecinos que calificaron la película
        double confidenceWeight = Math.min(1.0, limit / 3.0);
        double cfPred = userMean + (weightedDevSum / simSum);
        double blended = confidenceWeight * cfPred + (1.0 - confidenceWeight) * itemFallback;
        return clamp(blended, 1.0, 5.0);
    }

    public int countActiveNeighborsForMovie(int userId, int movieId) {
        Map<Integer, Double> sims = similarityCache.get(userId);
        if (sims == null) return 0;
        int count = 0;
        for (Map.Entry<Integer, Double> e : sims.entrySet()) {
            if (e.getValue() > 0.0 && userRatings.getOrDefault(e.getKey(), Map.of()).containsKey(movieId)) {
                count++;
            }
        }
        return Math.min(kNeighbors, count);
    }

    @Override
    public List<Recommendation> recommend(User user, List<Movie> catalog, Set<Integer> seenMovieIds, int topK) {
        List<Recommendation> candidates = new ArrayList<>();
        for (Movie movie : catalog) {
            if (seenMovieIds != null && seenMovieIds.contains(movie.getId())) {
                continue;
            }
            double pred = predictRating(user, movie);
            int neighborCount = countActiveNeighborsForMovie(user.getId(), movie.getId());
            double confidence = clamp(0.35 + 0.65 * (neighborCount / (double) kNeighbors), 0.0, 1.0);
            String explanation = String.format("Usuarios similares (k=%d vecinos activos) calificaron alto esta obra",
                    neighborCount);
            candidates.add(new Recommendation(movie, pred, confidence, explanation, getName()));
        }

        candidates.sort(Comparator.comparingDouble(Recommendation::getPredictedScore).reversed()
                .thenComparing(Comparator.comparingDouble(Recommendation::getConfidence).reversed())
                .thenComparingInt(r -> r.getMovie().getId()));

        return candidates.subList(0, Math.min(topK, candidates.size()));
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
