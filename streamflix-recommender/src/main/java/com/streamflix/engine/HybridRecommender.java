package com.streamflix.engine;

import com.streamflix.model.GenreNode;
import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.Recommendation;
import com.streamflix.model.User;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Motor Híbrido StreamFlix IA:
 * Combina ponderadamente tres modelos complementarios:
 * - Filtrado Colaborativo User-User (0.45)
 * - Filtrado Basado en Contenido (0.30)
 * - Árbol de Decisión ID3 (0.25)
 *
 * Además integra:
 * - Expansión recursiva por taxonomía de géneros ({@link RecursiveRecommenderUtils#collectMoviesRecursive})
 *   para mitigación de arranque en frío (cold-start).
 * - Ordenamiento recursivo Merge Sort ({@link RecursiveRecommenderUtils#recursiveMergeSort}) en O(n log n).
 */
public final class HybridRecommender implements Recommender {

    public static final double WEIGHT_CF = 0.45;
    public static final double WEIGHT_CB = 0.30;
    public static final double WEIGHT_DT = 0.25;

    private final CollaborativeFilteringRecommender cfEngine;
    private final ContentBasedRecommender cbEngine;
    private final DecisionTreeClassifier dtEngine;
    private final Map<Integer, Integer> userTrainCount = new HashMap<>();
    private GenreNode genreTaxonomyRoot;

    public HybridRecommender() {
        this.cfEngine = new CollaborativeFilteringRecommender();
        this.cbEngine = new ContentBasedRecommender();
        this.dtEngine = new DecisionTreeClassifier();
    }

    @Override
    public String getName() {
        return "Híbrido StreamFlix IA";
    }

    @Override
    public void train(List<User> users, List<Movie> movies, List<Interaction> trainInteractions) {
        userTrainCount.clear();
        for (Interaction inter : trainInteractions) {
            userTrainCount.merge(inter.getUserId(), 1, Integer::sum);
        }

        cfEngine.train(users, movies, trainInteractions);
        cbEngine.train(users, movies, trainInteractions);
        dtEngine.train(users, movies, trainInteractions);
        genreTaxonomyRoot = RecursiveRecommenderUtils.buildGenreTaxonomy(movies);
    }

    @Override
    public double predictRating(User user, Movie movie) {
        double cfScore = cfEngine.predictRating(user, movie);
        double cbScore = cbEngine.predictRating(user, movie);
        double dtScore = dtEngine.predictRating(user, movie);

        int historySize = userTrainCount.getOrDefault(user.getId(), 0);
        double hybrid;
        if (historySize == 0) {
            // Cold-start: priorizamos Contenido (0.60) + ID3 (0.40) al no haber vecinos colaborativos
            hybrid = 0.60 * cbScore + 0.40 * dtScore;
        } else {
            hybrid = WEIGHT_CF * cfScore + WEIGHT_CB * cbScore + WEIGHT_DT * dtScore;
        }
        return Math.max(1.0, Math.min(5.0, hybrid));
    }

    @Override
    public List<Recommendation> recommend(User user, List<Movie> catalog, Set<Integer> seenMovieIds, int topK) {
        int historySize = userTrainCount.getOrDefault(user.getId(), 0);
        List<Movie> candidatePool;

        if (historySize == 0 && genreTaxonomyRoot != null && !user.getPreferredGenres().isEmpty()) {
            // Arranque en frío: recuperación recursiva DFS en la taxonomía de géneros preferidos
            Set<Movie> expanded = new LinkedHashSet<>();
            for (String preferredGenre : user.getPreferredGenres()) {
                List<Movie> collected = new ArrayList<>();
                RecursiveRecommenderUtils.collectMoviesRecursive(genreTaxonomyRoot, preferredGenre, collected);
                expanded.addAll(collected);
            }
            // Complemento con resto del catálogo si el pool es menor que topK
            if (expanded.size() < topK) {
                expanded.addAll(catalog);
            }
            candidatePool = new ArrayList<>(expanded);
        } else {
            candidatePool = catalog;
        }

        List<Recommendation> scored = new ArrayList<>();
        for (Movie movie : candidatePool) {
            if (seenMovieIds != null && seenMovieIds.contains(movie.getId())) {
                continue;
            }
            double cfScore = cfEngine.predictRating(user, movie);
            double cbScore = cbEngine.predictRating(user, movie);
            double dtProb = dtEngine.classifyProbability(user, movie);
            double hybridScore = predictRating(user, movie);

            double confidence = Math.max(0.0, Math.min(1.0,
                    0.40 * Math.min(1.0, historySize / 12.0)
                            + 0.35 * dtProb
                            + 0.25 * Math.max(0.0, cbEngine.computeAffinity(user, movie))));

            String explanation = String.format(
                    "Ensamble IA: CF=%.2f + Contenido=%.2f (%s/%s) + ID3=%.0f%%",
                    cfScore, cbScore, movie.getPrimaryGenre(), movie.getSubGenre(), dtProb * 100.0);

            scored.add(new Recommendation(movie, hybridScore, confidence, explanation, getName()));
        }

        // Ordenamiento recursivo Merge Sort O(n log n)
        List<Recommendation> sorted = RecursiveRecommenderUtils.recursiveMergeSort(scored);
        return sorted.subList(0, Math.min(topK, sorted.size()));
    }

    public DecisionTreeClassifier getDecisionTree() {
        return dtEngine;
    }

    public GenreNode getGenreTaxonomyRoot() {
        return genreTaxonomyRoot;
    }
}
