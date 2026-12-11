package com.streamflix.evaluation;

import com.streamflix.engine.BaselinePopularityRecommender;
import com.streamflix.engine.CollaborativeFilteringRecommender;
import com.streamflix.engine.ContentBasedRecommender;
import com.streamflix.engine.DecisionTreeClassifier;
import com.streamflix.engine.HybridRecommender;
import com.streamflix.engine.Recommender;
import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.Recommendation;
import com.streamflix.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Evaluador de Validación Cruzada K-Fold (por defecto K=5 con semilla fija)
 * que compara de forma justa y reproducible los 5 motores de recomendación:
 * 1. Baseline StreamFlix
 * 2. Filtrado Colaborativo
 * 3. Basado en Contenido
 * 4. Árbol de Decisión (ID3)
 * 5. Híbrido StreamFlix IA
 */
public final class CrossValidator {

    public static final int DEFAULT_FOLDS = 5;
    public static final long DEFAULT_SEED = 42L;
    private static final double RELEVANT_RATING_THRESHOLD = 4.0;
    private static final double PREDICTED_POSITIVE_THRESHOLD = 3.55;

    private final int kFolds;
    private final long seed;

    public CrossValidator() {
        this(DEFAULT_FOLDS, DEFAULT_SEED);
    }

    public CrossValidator(int kFolds, long seed) {
        if (kFolds < 2) {
            throw new IllegalArgumentException("kFolds debe ser >= 2");
        }
        this.kFolds = kFolds;
        this.seed = seed;
    }

    /**
     * Evalúa los 5 modelos estándar de StreamFlix con las mismas particiones K-Fold.
     */
    public List<EvaluationResult> evaluateAllModels(
            List<User> users,
            List<Movie> movies,
            List<Interaction> interactions) {

        List<Supplier<Recommender>> suppliers = List.of(
                BaselinePopularityRecommender::new,
                CollaborativeFilteringRecommender::new,
                ContentBasedRecommender::new,
                DecisionTreeClassifier::new,
                HybridRecommender::new
        );

        List<List<Interaction>> folds = createFolds(interactions);
        List<EvaluationResult> results = new ArrayList<>();
        for (Supplier<Recommender> supplier : suppliers) {
            results.add(evaluateSingleModel(supplier, users, movies, folds));
        }
        return results;
    }

    private List<List<Interaction>> createFolds(List<Interaction> interactions) {
        List<Interaction> shuffled = new ArrayList<>(interactions);
        Collections.shuffle(shuffled, new Random(seed));

        List<List<Interaction>> folds = new ArrayList<>(kFolds);
        for (int i = 0; i < kFolds; i++) {
            folds.add(new ArrayList<>());
        }
        for (int i = 0; i < shuffled.size(); i++) {
            folds.get(i % kFolds).add(shuffled.get(i));
        }
        return folds;
    }

    public EvaluationResult evaluateSingleModel(
            Supplier<Recommender> modelSupplier,
            List<User> users,
            List<Movie> movies,
            List<List<Interaction>> folds) {

        Map<Integer, User> userById = new HashMap<>();
        for (User u : users) userById.put(u.getId(), u);

        Map<Integer, Movie> movieById = new HashMap<>();
        for (Movie m : movies) movieById.put(m.getId(), m);

        double sumRmse = 0.0;
        double sumMae = 0.0;
        double sumP5 = 0.0;
        double sumR5 = 0.0;
        double sumF15 = 0.0;
        double sumNdcg5 = 0.0;
        double sumAcc = 0.0;
        double sumTrainMs = 0.0;
        double sumLatencyMs = 0.0;
        double sumCsat = 0.0;
        double sumWatchMin = 0.0;

        String modelName = "";

        for (int f = 0; f < kFolds; f++) {
            List<Interaction> testSet = folds.get(f);
            List<Interaction> trainSet = new ArrayList<>();
            for (int j = 0; j < kFolds; j++) {
                if (j != f) {
                    trainSet.addAll(folds.get(j));
                }
            }

            Recommender model = modelSupplier.get();
            modelName = model.getName();

            long tTrain0 = System.nanoTime();
            model.train(users, movies, trainSet);
            long tTrain1 = System.nanoTime();
            sumTrainMs += (tTrain1 - tTrain0) / 1_000_000.0;

            // 1. Métricas de predicción de calificación (RMSE, MAE, Accuracy)
            double sqErr = 0.0;
            double absErr = 0.0;
            int correctClass = 0;

            Map<Integer, Map<Integer, Interaction>> testByUser = new HashMap<>();
            for (Interaction inter : testSet) {
                User u = userById.get(inter.getUserId());
                Movie m = movieById.get(inter.getMovieId());
                if (u == null || m == null) continue;

                double pred = model.predictRating(u, m);
                double err = pred - inter.getRating();
                sqErr += err * err;
                absErr += Math.abs(err);

                boolean actualPos = inter.getRating() >= RELEVANT_RATING_THRESHOLD;
                boolean predPos = pred >= PREDICTED_POSITIVE_THRESHOLD;
                if (actualPos == predPos) {
                    correctClass++;
                }

                testByUser.computeIfAbsent(u.getId(), k -> new HashMap<>()).put(m.getId(), inter);
            }

            int testN = Math.max(1, testSet.size());
            sumRmse += Math.sqrt(sqErr / testN);
            sumMae += absErr / testN;
            sumAcc += (double) correctClass / testN;

            // 2. Métricas de ranking Top-5 y KPIs estimados de negocio
            Map<Integer, Set<Integer>> seenTrainByUser = new HashMap<>();
            for (Interaction inter : trainSet) {
                seenTrainByUser.computeIfAbsent(inter.getUserId(), k -> new HashSet<>()).add(inter.getMovieId());
            }

            double foldP5 = 0.0;
            double foldR5 = 0.0;
            double foldF15 = 0.0;
            double foldNdcg5 = 0.0;
            double foldLatNs = 0.0;
            double foldCsatAcc = 0.0;
            double foldWatchAcc = 0.0;
            int evaluatedUsers = 0;

            for (User u : users) {
                Map<Integer, Interaction> userTestMap = testByUser.getOrDefault(u.getId(), Map.of());
                Set<Integer> relevantIds = new HashSet<>();
                for (Interaction ti : userTestMap.values()) {
                    if (ti.getRating() >= RELEVANT_RATING_THRESHOLD) {
                        relevantIds.add(ti.getMovieId());
                    }
                }
                if (relevantIds.isEmpty()) {
                    continue;
                }

                Set<Integer> seenIds = seenTrainByUser.getOrDefault(u.getId(), Set.of());
                long tRec0 = System.nanoTime();
                List<Recommendation> recs = model.recommend(u, movies, seenIds, 5);
                long tRec1 = System.nanoTime();
                foldLatNs += (tRec1 - tRec0);

                int hits = 0;
                double dcg = 0.0;
                double recRatingSum = 0.0;
                double recWatchSum = 0.0;

                for (int rank = 0; rank < recs.size(); rank++) {
                    Movie recMovie = recs.get(rank).getMovie();
                    int mId = recMovie.getId();
                    if (relevantIds.contains(mId)) {
                        hits++;
                        dcg += 1.0 / log2(rank + 2.0);
                    }

                    // Estimación transparente de satisfacción (CSAT) y tiempo de visualización
                    Interaction heldOut = userTestMap.get(mId);
                    if (heldOut != null) {
                        recRatingSum += heldOut.getRating();
                        recWatchSum += heldOut.getWatchMinutes();
                    } else {
                        boolean genreAligned = u.getPreferredGenres().contains(recMovie.getPrimaryGenre());
                        double estRating = genreAligned
                                ? Math.min(5.0, 3.85 + 0.25 * (recMovie.getAverageRating() - 3.8))
                                : Math.max(2.1, 2.55 + 0.25 * (recMovie.getAverageRating() - 3.8));
                        double estComp = Math.max(0.25, Math.min(0.98, 0.16 + 0.17 * estRating));
                        recRatingSum += estRating;
                        recWatchSum += recMovie.getDurationMinutes() * estComp;
                    }
                }

                double p5 = hits / 5.0;
                double r5 = hits / (double) relevantIds.size();
                double f15 = (p5 + r5) > 0.0 ? (2.0 * p5 * r5) / (p5 + r5) : 0.0;

                double idcg = 0.0;
                int idealHits = Math.min(5, relevantIds.size());
                for (int i = 0; i < idealHits; i++) {
                    idcg += 1.0 / log2(i + 2.0);
                }
                double ndcg5 = idcg > 0.0 ? dcg / idcg : 0.0;

                foldP5 += p5;
                foldR5 += r5;
                foldF15 += f15;
                foldNdcg5 += ndcg5;

                int recCount = Math.max(1, recs.size());
                double avgRecRating = recRatingSum / recCount;
                // CSAT (%) proyectado a partir de la calificación esperada de las recomendaciones Top-5
                foldCsatAcc += (avgRecRating / 5.0) * 100.0;
                // Minutos promedio vistos por sesión recomendada
                foldWatchAcc += recWatchSum / recCount;

                evaluatedUsers++;
            }

            int evalDiv = Math.max(1, evaluatedUsers);
            sumP5 += foldP5 / evalDiv;
            sumR5 += foldR5 / evalDiv;
            sumF15 += foldF15 / evalDiv;
            sumNdcg5 += foldNdcg5 / evalDiv;
            sumLatencyMs += (foldLatNs / evalDiv) / 1_000_000.0;
            sumCsat += foldCsatAcc / evalDiv;
            sumWatchMin += foldWatchAcc / evalDiv;
        }

        return new EvaluationResult(
                modelName,
                sumRmse / kFolds,
                sumMae / kFolds,
                sumP5 / kFolds,
                sumR5 / kFolds,
                sumF15 / kFolds,
                sumNdcg5 / kFolds,
                sumAcc / kFolds,
                sumTrainMs / kFolds,
                sumLatencyMs / kFolds,
                sumCsat / kFolds,
                sumWatchMin / kFolds
        );
    }

    private static double log2(double x) {
        return Math.log(x) / Math.log(2.0);
    }
}
