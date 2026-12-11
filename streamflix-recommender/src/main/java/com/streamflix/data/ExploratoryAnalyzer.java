package com.streamflix.data;

import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Realiza Análisis Exploratorio de Datos (EDA) sobre el dataset de StreamFlix:
 * estadísticas descriptivas, correlación de Pearson entre completionRate y rating,
 * co-ocurrencias principales de géneros gustados por usuario y tiempo de visualización por segmento.
 */
public final class ExploratoryAnalyzer {

    public record GenrePairCount(String genreA, String genreB, int sharedUsers) {}

    public static final class EdaSummary {
        private final int userCount;
        private final int movieCount;
        private final int interactionCount;
        private final double meanRating;
        private final double stdRating;
        private final double positiveRate;
        private final double meanCompletionRate;
        private final double pearsonCompletionVsRating;
        private final Map<String, Double> avgWatchMinutesByAgeGroup;
        private final Map<String, Integer> movieCountByGenre;
        private final List<GenrePairCount> topGenreCoOccurrences;

        public EdaSummary(
                int userCount,
                int movieCount,
                int interactionCount,
                double meanRating,
                double stdRating,
                double positiveRate,
                double meanCompletionRate,
                double pearsonCompletionVsRating,
                Map<String, Double> avgWatchMinutesByAgeGroup,
                Map<String, Integer> movieCountByGenre,
                List<GenrePairCount> topGenreCoOccurrences) {
            this.userCount = userCount;
            this.movieCount = movieCount;
            this.interactionCount = interactionCount;
            this.meanRating = meanRating;
            this.stdRating = stdRating;
            this.positiveRate = positiveRate;
            this.meanCompletionRate = meanCompletionRate;
            this.pearsonCompletionVsRating = pearsonCompletionVsRating;
            this.avgWatchMinutesByAgeGroup = Collections.unmodifiableMap(avgWatchMinutesByAgeGroup);
            this.movieCountByGenre = Collections.unmodifiableMap(movieCountByGenre);
            this.topGenreCoOccurrences = Collections.unmodifiableList(topGenreCoOccurrences);
        }

        public int getUserCount() { return userCount; }
        public int getMovieCount() { return movieCount; }
        public int getInteractionCount() { return interactionCount; }
        public double getMeanRating() { return meanRating; }
        public double getStdRating() { return stdRating; }
        public double getPositiveRate() { return positiveRate; }
        public double getMeanCompletionRate() { return meanCompletionRate; }
        public double getPearsonCompletionVsRating() { return pearsonCompletionVsRating; }
        public Map<String, Double> getAvgWatchMinutesByAgeGroup() { return avgWatchMinutesByAgeGroup; }
        public Map<String, Integer> getMovieCountByGenre() { return movieCountByGenre; }
        public List<GenrePairCount> getTopGenreCoOccurrences() { return topGenreCoOccurrences; }

        public String formatReport() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== ANÁLISIS EXPLORATORIO DE DATOS (EDA) — STREAMFLIX ===\n");
            sb.append(String.format("Usuarios: %d | Películas: %d | Interacciones: %d%n",
                    userCount, movieCount, interactionCount));
            sb.append(String.format("Rating promedio: %.3f ± %.3f | Tasa positiva (>=4.0): %.1f%%%n",
                    meanRating, stdRating, positiveRate * 100.0));
            sb.append(String.format("Tasa promedio de finalización: %.1f%% | Correlación Pearson (completion vs rating): %.4f%n",
                    meanCompletionRate * 100.0, pearsonCompletionVsRating));
            sb.append("Tiempo promedio visto por segmento etario:\n");
            for (Map.Entry<String, Double> entry : avgWatchMinutesByAgeGroup.entrySet()) {
                sb.append(String.format("  - %s años: %.1f min/película%n", entry.getKey(), entry.getValue()));
            }
            sb.append("Top co-ocurrencias de géneros favoritos (usuarios que calificaron >= 4.0 ambos):\n");
            for (GenrePairCount pair : topGenreCoOccurrences) {
                sb.append(String.format("  - %s + %s: %d usuarios%n",
                        pair.genreA(), pair.genreB(), pair.sharedUsers()));
            }
            return sb.toString();
        }
    }

    public EdaSummary analyze(List<User> users, List<Movie> movies, List<Interaction> interactions) {
        int n = interactions.size();
        if (n == 0) {
            throw new IllegalArgumentException("El conjunto de interacciones no puede estar vacío.");
        }

        Map<Integer, User> userById = new HashMap<>();
        for (User u : users) userById.put(u.getId(), u);

        Map<Integer, Movie> movieById = new HashMap<>();
        Map<String, Integer> movieCountByGenre = new TreeMap<>();
        for (Movie m : movies) {
            movieById.put(m.getId(), m);
            movieCountByGenre.merge(m.getPrimaryGenre(), 1, Integer::sum);
        }

        double sumRating = 0.0;
        double sumComp = 0.0;
        int positiveCount = 0;

        for (Interaction inter : interactions) {
            sumRating += inter.getRating();
            sumComp += inter.getCompletionRate();
            if (inter.getRating() >= 4.0) {
                positiveCount++;
            }
        }

        double meanRating = sumRating / n;
        double meanComp = sumComp / n;

        double varRating = 0.0;
        double covNum = 0.0;
        double sumSqComp = 0.0;

        for (Interaction inter : interactions) {
            double dr = inter.getRating() - meanRating;
            double dc = inter.getCompletionRate() - meanComp;
            varRating += dr * dr;
            covNum += dr * dc;
            sumSqComp += dc * dc;
        }

        double stdRating = Math.sqrt(varRating / n);
        double pearson = (varRating > 0 && sumSqComp > 0)
                ? covNum / Math.sqrt(varRating * sumSqComp)
                : 0.0;

        // Tiempo promedio visto por segmento etario
        Map<String, double[]> watchBySegmentAcc = new TreeMap<>();
        for (Interaction inter : interactions) {
            User u = userById.get(inter.getUserId());
            if (u != null) {
                double[] acc = watchBySegmentAcc.computeIfAbsent(u.getAgeGroup(), k -> new double[2]);
                acc[0] += inter.getWatchMinutes();
                acc[1] += 1.0;
            }
        }
        Map<String, Double> avgWatchBySegment = new LinkedHashMap<>();
        for (Map.Entry<String, double[]> e : watchBySegmentAcc.entrySet()) {
            avgWatchBySegment.put(e.getKey(), e.getValue()[0] / e.getValue()[1]);
        }

        // Co-ocurrencia de géneros en películas gustadas por el mismo usuario
        Map<Integer, Set<String>> likedGenresByUser = new HashMap<>();
        for (Interaction inter : interactions) {
            if (inter.getRating() >= 4.0) {
                Movie m = movieById.get(inter.getMovieId());
                if (m != null) {
                    likedGenresByUser.computeIfAbsent(inter.getUserId(), k -> new HashSet<>())
                            .add(m.getPrimaryGenre());
                }
            }
        }

        Map<String, Integer> pairCounts = new HashMap<>();
        for (Set<String> genres : likedGenresByUser.values()) {
            List<String> sorted = new ArrayList<>(genres);
            Collections.sort(sorted);
            for (int i = 0; i < sorted.size(); i++) {
                for (int j = i + 1; j < sorted.size(); j++) {
                    String key = sorted.get(i) + "||" + sorted.get(j);
                    pairCounts.merge(key, 1, Integer::sum);
                }
            }
        }

        List<GenrePairCount> coOccurrences = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : pairCounts.entrySet()) {
            String[] parts = entry.getKey().split("\\|\\|");
            coOccurrences.add(new GenrePairCount(parts[0], parts[1], entry.getValue()));
        }
        coOccurrences.sort(Comparator.comparingInt(GenrePairCount::sharedUsers).reversed()
                .thenComparing(GenrePairCount::genreA));
        List<GenrePairCount> topPairs = coOccurrences.subList(0, Math.min(5, coOccurrences.size()));

        return new EdaSummary(
                users.size(),
                movies.size(),
                interactions.size(),
                meanRating,
                stdRating,
                (double) positiveCount / n,
                meanComp,
                pearson,
                avgWatchBySegment,
                movieCountByGenre,
                topPairs
        );
    }
}
