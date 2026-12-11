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
 * Motor de Recomendación Basado en Contenido (Content-Based Filtering).
 * Representa cada película como un vector ponderado de características
 * (género primario, subgénero, director, década, duración y etiquetas semánticas),
 * construye el perfil vectorial de preferencias de cada usuario a partir de sus
 * calificaciones históricas y predice mediante Similitud del Coseno.
 */
public final class ContentBasedRecommender implements Recommender {

    private static final double W_PRIMARY_GENRE = 3.2;
    private static final double W_SUB_GENRE = 2.6;
    private static final double W_DIRECTOR = 1.8;
    private static final double W_DECADE = 1.1;
    private static final double W_DURATION = 0.8;
    private static final double W_TAG = 1.0;

    private final Map<Integer, Map<String, Double>> movieVectors = new HashMap<>();
    private final Map<Integer, Map<String, Double>> userProfiles = new HashMap<>();
    private final Map<Integer, Double> userMeans = new HashMap<>();
    private final Map<Integer, Integer> userInteractionCounts = new HashMap<>();
    private double globalMean = 3.5;

    @Override
    public String getName() {
        return "Basado en Contenido";
    }

    @Override
    public void train(List<User> users, List<Movie> movies, List<Interaction> trainInteractions) {
        movieVectors.clear();
        userProfiles.clear();
        userMeans.clear();
        userInteractionCounts.clear();

        Map<Integer, Movie> movieById = new HashMap<>();
        for (Movie m : movies) {
            movieById.put(m.getId(), m);
            movieVectors.put(m.getId(), buildMovieFeatureVector(m));
        }

        // Calcular medias por usuario y media global
        Map<Integer, List<Interaction>> byUser = new HashMap<>();
        double totalSum = 0.0;
        for (Interaction inter : trainInteractions) {
            byUser.computeIfAbsent(inter.getUserId(), k -> new ArrayList<>()).add(inter);
            totalSum += inter.getRating();
        }
        globalMean = trainInteractions.isEmpty() ? 3.5 : totalSum / trainInteractions.size();

        for (User user : users) {
            List<Interaction> uInters = byUser.getOrDefault(user.getId(), List.of());
            userInteractionCounts.put(user.getId(), uInters.size());

            double uMean = globalMean;
            if (!uInters.isEmpty()) {
                double s = 0.0;
                for (Interaction i : uInters) s += i.getRating();
                uMean = s / uInters.size();
            }
            userMeans.put(user.getId(), uMean);

            Map<String, Double> profile = new HashMap<>();

            // Prior explícito del perfil de usuario (ayuda en cold-start y estabiliza)
            for (String g : user.getPreferredGenres()) {
                profile.merge("genre:" + g, 1.8, Double::sum);
            }
            profile.merge("decade:" + user.getPreferredDecade(), 0.7, Double::sum);
            profile.merge("duration:" + durationBucket((int) Math.round(user.getAvgWatchMinutes())), 0.5, Double::sum);

            // Aprendizaje del perfil desde interacciones históricas centradas respecto a la media del usuario
            for (Interaction inter : uInters) {
                Map<String, Double> mVec = movieVectors.get(inter.getMovieId());
                if (mVec == null) continue;
                double weight = inter.getRating() - uMean;
                for (Map.Entry<String, Double> feat : mVec.entrySet()) {
                    profile.merge(feat.getKey(), weight * feat.getValue(), Double::sum);
                }
            }

            userProfiles.put(user.getId(), profile);
        }
    }

    public static Map<String, Double> buildMovieFeatureVector(Movie movie) {
        Map<String, Double> vec = new HashMap<>();
        vec.put("genre:" + movie.getPrimaryGenre(), W_PRIMARY_GENRE);
        vec.put("subgenre:" + movie.getSubGenre(), W_SUB_GENRE);
        vec.put("director:" + movie.getDirector(), W_DIRECTOR);
        vec.put("decade:" + movie.getDecade(), W_DECADE);
        vec.put("duration:" + durationBucket(movie.getDurationMinutes()), W_DURATION);
        for (String tag : movie.getTags()) {
            vec.put("tag:" + tag.toLowerCase(), W_TAG);
        }
        return vec;
    }

    private static String durationBucket(int minutes) {
        if (minutes < 105) return "SHORT";
        if (minutes <= 130) return "MEDIUM";
        return "LONG";
    }

    /**
     * Similitud del Coseno entre dos vectores dispersos con claves de texto.
     */
    public static double cosineSimilarity(Map<String, Double> vecA, Map<String, Double> vecB) {
        if (vecA == null || vecB == null || vecA.isEmpty() || vecB.isEmpty()) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (double v : vecA.values()) normA += v * v;
        for (double v : vecB.values()) normB += v * v;

        for (Map.Entry<String, Double> entry : vecA.entrySet()) {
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

    public double computeAffinity(User user, Movie movie) {
        Map<String, Double> profile = userProfiles.get(user.getId());
        Map<String, Double> mVec = movieVectors.computeIfAbsent(movie.getId(), k -> buildMovieFeatureVector(movie));
        if (profile == null) {
            // Cold-start dinámico para usuarios no vistos en entrenamiento
            profile = new HashMap<>();
            for (String g : user.getPreferredGenres()) {
                profile.put("genre:" + g, 2.5);
            }
            profile.put("decade:" + user.getPreferredDecade(), 0.8);
        }
        return cosineSimilarity(profile, mVec);
    }

    @Override
    public double predictRating(User user, Movie movie) {
        double sim = computeAffinity(user, movie); // [-1.0 .. 1.0]
        double userMean = userMeans.getOrDefault(user.getId(), globalMean);
        // Proyectamos la similitud coseno alrededor de la media del usuario + ajuste de calidad intrínseca
        double qualityAdj = 0.30 * (movie.getAverageRating() - 3.9);
        double predicted = userMean + 1.95 * sim + qualityAdj;
        return clamp(predicted, 1.0, 5.0);
    }

    @Override
    public List<Recommendation> recommend(User user, List<Movie> catalog, Set<Integer> seenMovieIds, int topK) {
        List<Recommendation> candidates = new ArrayList<>();
        int histCount = userInteractionCounts.getOrDefault(user.getId(), 0);
        for (Movie movie : catalog) {
            if (seenMovieIds != null && seenMovieIds.contains(movie.getId())) {
                continue;
            }
            double sim = computeAffinity(user, movie);
            double pred = predictRating(user, movie);
            double confidence = clamp(0.40 + 0.35 * Math.min(1.0, histCount / 10.0) + 0.25 * Math.max(0.0, sim), 0.0, 1.0);
            String explanation = String.format("Afinidad de contenido %.0f%% (%s / %s, Dir: %s)",
                    Math.max(0.0, sim) * 100.0, movie.getPrimaryGenre(), movie.getSubGenre(), movie.getDirector());
            candidates.add(new Recommendation(movie, pred, confidence, explanation, getName()));
        }

        candidates.sort(Comparator.comparingDouble(Recommendation::getPredictedScore)
                .reversed()
                .thenComparingInt(r -> r.getMovie().getId()));

        return candidates.subList(0, Math.min(topK, candidates.size()));
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
