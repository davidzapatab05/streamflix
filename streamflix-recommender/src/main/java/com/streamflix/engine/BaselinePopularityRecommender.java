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
 * Motor Baseline que simula el comportamiento actual no personalizado de StreamFlix:
 * ordena películas estrictamente por popularidad global y promedio general de calificaciones,
 * ignorando el perfil individual del usuario.
 */
public final class BaselinePopularityRecommender implements Recommender {

    private final Map<Integer, Double> movieGlobalScore = new HashMap<>();
    private final Map<Integer, Integer> movieTrainCounts = new HashMap<>();
    private double globalMeanRating = 3.5;

    @Override
    public String getName() {
        return "Baseline StreamFlix";
    }

    @Override
    public void train(List<User> users, List<Movie> movies, List<Interaction> trainInteractions) {
        movieGlobalScore.clear();
        movieTrainCounts.clear();

        if (trainInteractions.isEmpty()) {
            globalMeanRating = 3.5;
            for (Movie m : movies) {
                movieGlobalScore.put(m.getId(), clamp(0.6 * m.getAverageRating() + 0.4 * (1.0 + 4.0 * m.getPopularityScore()), 1.0, 5.0));
            }
            return;
        }

        double sum = 0.0;
        Map<Integer, Double> ratingSums = new HashMap<>();
        for (Interaction inter : trainInteractions) {
            sum += inter.getRating();
            ratingSums.merge(inter.getMovieId(), inter.getRating(), Double::sum);
            movieTrainCounts.merge(inter.getMovieId(), 1, Integer::sum);
        }
        globalMeanRating = sum / trainInteractions.size();

        // Suavizado bayesiano (sin personalización por usuario)
        double mPrior = 6.0;
        for (Movie movie : movies) {
            int count = movieTrainCounts.getOrDefault(movie.getId(), 0);
            double rSum = ratingSums.getOrDefault(movie.getId(), 0.0);
            double bayesianAvg = (rSum + mPrior * globalMeanRating) / (count + mPrior);
            // Combinación no personalizada con popularidad global del catálogo
            double score = 0.70 * bayesianAvg + 0.30 * (1.5 + 3.2 * movie.getPopularityScore());
            movieGlobalScore.put(movie.getId(), clamp(score, 1.0, 5.0));
        }
    }

    @Override
    public double predictRating(User user, Movie movie) {
        return movieGlobalScore.getOrDefault(movie.getId(), globalMeanRating);
    }

    @Override
    public List<Recommendation> recommend(User user, List<Movie> catalog, Set<Integer> seenMovieIds, int topK) {
        List<Recommendation> candidates = new ArrayList<>();
        for (Movie movie : catalog) {
            if (seenMovieIds != null && seenMovieIds.contains(movie.getId())) {
                continue;
            }
            double score = predictRating(user, movie);
            double rankSignal = 0.55 * movie.getPopularityScore() + 0.45 * (score / 5.0);
            double conf = clamp(0.45 + 0.35 * movie.getPopularityScore(), 0.0, 1.0);
            String explanation = String.format("Tendencia global (popularidad %.0f%%, rating medio %.2f)",
                    movie.getPopularityScore() * 100.0, movie.getAverageRating());
            // Usamos rankSignal escalado para reflejar el ranking por popularidad global
            candidates.add(new Recommendation(movie, score, conf, explanation + " | pop=" + String.format("%.2f", rankSignal), getName()));
        }

        candidates.sort(Comparator.comparingDouble((Recommendation r) ->
                        0.60 * r.getMovie().getPopularityScore() + 0.40 * (r.getPredictedScore() / 5.0))
                .reversed()
                .thenComparingInt(r -> r.getMovie().getId()));

        return candidates.subList(0, Math.min(topK, candidates.size()));
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
