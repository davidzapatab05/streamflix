package com.streamflix;

import com.streamflix.data.ExploratoryAnalyzer;
import com.streamflix.data.SyntheticDatasetGenerator;
import com.streamflix.engine.CollaborativeFilteringRecommender;
import com.streamflix.engine.ContentBasedRecommender;
import com.streamflix.engine.DecisionTreeClassifier;
import com.streamflix.engine.RecursiveRecommenderUtils;
import com.streamflix.evaluation.CrossValidator;
import com.streamflix.evaluation.EvaluationResult;
import com.streamflix.model.GenreNode;
import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.Recommendation;
import com.streamflix.model.User;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Suite de pruebas automatizadas en Java puro (sin dependencias externas).
 * Valida la integridad del dataset, las métricas matemáticas (Pearson, Coseno,
 * Entropía de Shannon, Information Gain), el clasificador ID3, los algoritmos
 * recursivos (Merge Sort, Taxonomía DFS, Memoización) y la superioridad del
 * Motor Híbrido frente al Baseline en Validación Cruzada 5-Fold.
 */
public final class StreamFlixTestSuite {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        System.out.println("=== EJECUTANDO STREAMFLIX AUTOMATED TEST SUITE ===\n");

        SyntheticDatasetGenerator.Dataset dataset = new SyntheticDatasetGenerator().generate();

        runTest("1. Dataset size & validity", () -> testDatasetSizeAndValidity(dataset));
        runTest("2. EDA Pearson correlation > 0.5", () -> testEdaPearsonCorrelation(dataset));
        runTest("3. Cosine similarity correctness", StreamFlixTestSuite::testCosineSimilarity);
        runTest("4. Decision Tree Entropy, IG & Accuracy > 70%", () -> testDecisionTree(dataset));
        runTest("5. Recursive Merge Sort descending order", () -> testRecursiveMergeSort(dataset.getMovies()));
        runTest("6. Recursive Taxonomy DFS collection", () -> testRecursiveTaxonomyCollection(dataset.getMovies()));
        runTest("7. Memoized Recursion uses far fewer calls than Naive", () -> testMemoizedRecursion(dataset.getMovies()));
        runTest("8. 5-Fold CV: Hybrid outperforms Baseline (RMSE & Precision@5)", () -> testCrossValidationHybridBeatsBaseline(dataset));

        System.out.printf("%n=== RESUMEN DE PRUEBAS: %d PASARON | %d FALLARON ===%n", passed, failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void runTest(String name, Runnable test) {
        try {
            test.run();
            passed++;
            System.out.println("  [PASS] " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("  [FAIL] " + name + " -> " + t.getMessage());
        }
    }

    private static void testDatasetSizeAndValidity(SyntheticDatasetGenerator.Dataset dataset) {
        assertEquals(60, dataset.getMovies().size(), "Debe generar exactamente 60 películas");
        assertEquals(50, dataset.getUsers().size(), "Debe generar exactamente 50 usuarios");
        assertTrue(dataset.getInteractions().size() >= 1000 && dataset.getInteractions().size() <= 1300,
                "Interacciones esperadas ~1,100, obtenido: " + dataset.getInteractions().size());

        for (Interaction inter : dataset.getInteractions()) {
            assertTrue(inter.getRating() >= 1.0 && inter.getRating() <= 5.0, "Rating fuera de rango");
            assertTrue(inter.getCompletionRate() >= 0.0 && inter.getCompletionRate() <= 1.0, "CompletionRate fuera de rango");
            assertTrue(inter.getWatchMinutes() > 0, "watchMinutes debe ser positivo");
        }
    }

    private static void testEdaPearsonCorrelation(SyntheticDatasetGenerator.Dataset dataset) {
        ExploratoryAnalyzer.EdaSummary eda = new ExploratoryAnalyzer()
                .analyze(dataset.getUsers(), dataset.getMovies(), dataset.getInteractions());
        assertTrue(eda.getPearsonCompletionVsRating() > 0.5,
                "Correlación de Pearson esperada > 0.5, obtenido: " + eda.getPearsonCompletionVsRating());
        assertTrue(!eda.getTopGenreCoOccurrences().isEmpty(), "Debe detectar co-ocurrencias de géneros");
    }

    private static void testCosineSimilarity() {
        Map<Integer, Double> v1 = Map.of(1, 3.0, 2, 4.0);
        Map<Integer, Double> v2 = Map.of(1, 3.0, 2, 4.0);
        Map<Integer, Double> vOrth = Map.of(3, 5.0);

        double identical = CollaborativeFilteringRecommender.cosineSimilarity(v1, v2);
        double orthogonal = CollaborativeFilteringRecommender.cosineSimilarity(v1, vOrth);
        assertApprox(1.0, identical, 1e-6, "Vectores idénticos deben tener similitud 1.0");
        assertApprox(0.0, orthogonal, 1e-6, "Vectores ortogonales deben tener similitud 0.0");

        Map<String, Double> c1 = Map.of("genre:Acción", 3.0, "tag:espías", 1.0);
        Map<String, Double> c2 = Map.of("genre:Acción", 3.0, "tag:espías", 1.0);
        assertApprox(1.0, ContentBasedRecommender.cosineSimilarity(c1, c2), 1e-6,
                "Similitud coseno de contenido idéntico debe ser 1.0");
    }

    private static void testDecisionTree(SyntheticDatasetGenerator.Dataset dataset) {
        // Verificar Entropía de Shannon: H(5, 5) = 1.0, H(10, 0) = 0.0
        assertApprox(1.0, DecisionTreeClassifier.shannonEntropy(5, 5), 1e-6, "H(5,5) debe ser 1.0 bit");
        assertApprox(0.0, DecisionTreeClassifier.shannonEntropy(10, 0), 1e-6, "H(10,0) debe ser 0.0 bits");

        // Verificar Information Gain > 0 en división perfecta
        List<DecisionTreeClassifier.FeatureRow> toy = List.of(
                new DecisionTreeClassifier.FeatureRow(Map.of("genreMatch", "EXACT"), true),
                new DecisionTreeClassifier.FeatureRow(Map.of("genreMatch", "EXACT"), true),
                new DecisionTreeClassifier.FeatureRow(Map.of("genreMatch", "NONE"), false),
                new DecisionTreeClassifier.FeatureRow(Map.of("genreMatch", "NONE"), false)
        );
        assertApprox(1.0, DecisionTreeClassifier.informationGain(toy, "genreMatch"), 1e-6,
                "IG en partición pura perfecta debe ser 1.0 bit");

        // Entrenar con 80% aleatorio determinista y evaluar precisión en 20%
        List<Interaction> shuffled = new ArrayList<>(dataset.getInteractions());
        java.util.Collections.shuffle(shuffled, new java.util.Random(42L));
        int split = (int) (shuffled.size() * 0.8);
        List<Interaction> train = shuffled.subList(0, split);
        List<Interaction> test = shuffled.subList(split, shuffled.size());

        DecisionTreeClassifier dt = new DecisionTreeClassifier();
        dt.train(dataset.getUsers(), dataset.getMovies(), train);

        Map<Integer, User> uMap = new HashMap<>();
        for (User u : dataset.getUsers()) uMap.put(u.getId(), u);
        Map<Integer, Movie> mMap = new HashMap<>();
        for (Movie m : dataset.getMovies()) mMap.put(m.getId(), m);

        int correct = 0;
        for (Interaction inter : test) {
            boolean actual = inter.getRating() >= 4.0;
            boolean pred = dt.classifyProbability(uMap.get(inter.getUserId()), mMap.get(inter.getMovieId())) >= 0.5;
            if (actual == pred) correct++;
        }
        double acc = (double) correct / test.size();
        assertTrue(acc > 0.70, "Accuracy del Árbol ID3 debe superar 70%, obtenido: " + (acc * 100.0) + "%");
        assertTrue(dt.formatTree().contains("["), "El diagrama ASCII del árbol no debe estar vacío");
    }

    private static void testRecursiveMergeSort(List<Movie> movies) {
        List<Recommendation> unsorted = List.of(
                new Recommendation(movies.get(0), 3.2, 0.7, "a", "test"),
                new Recommendation(movies.get(1), 4.8, 0.9, "b", "test"),
                new Recommendation(movies.get(2), 2.1, 0.5, "c", "test"),
                new Recommendation(movies.get(3), 4.8, 0.95, "d", "test"),
                new Recommendation(movies.get(4), 4.1, 0.8, "e", "test")
        );
        List<Recommendation> sorted = RecursiveRecommenderUtils.recursiveMergeSort(unsorted);
        assertEquals(5, sorted.size(), "Merge sort debe preservar tamaño");
        for (int i = 0; i < sorted.size() - 1; i++) {
            assertTrue(sorted.get(i).getPredictedScore() >= sorted.get(i + 1).getPredictedScore(),
                    "Merge sort debe ordenar descendentemente por predictedScore");
        }
        assertEquals(movies.get(3).getId(), sorted.get(0).getMovie().getId(),
                "En empate de score, mayor confianza debe ir primero");
    }

    private static void testRecursiveTaxonomyCollection(List<Movie> movies) {
        GenreNode root = RecursiveRecommenderUtils.buildGenreTaxonomy(movies);

        List<Movie> sciFi = new ArrayList<>();
        RecursiveRecommenderUtils.collectMoviesRecursive(root, "Ciencia Ficción", sciFi);
        assertEquals(10, sciFi.size(), "Ciencia Ficción debe contener exactamente 10 películas");

        List<Movie> cyberpunk = new ArrayList<>();
        RecursiveRecommenderUtils.collectMoviesRecursive(root, "Cyberpunk", cyberpunk);
        assertEquals(5, cyberpunk.size(), "Subgénero Cyberpunk debe contener exactamente 5 películas");

        List<Movie> allMovies = new ArrayList<>();
        RecursiveRecommenderUtils.collectMoviesRecursive(root, "Catálogo StreamFlix", allMovies);
        assertEquals(60, allMovies.size(), "La raíz debe recolectar todas las 60 películas");
    }

    private static void testMemoizedRecursion(List<Movie> movies) {
        RecursiveRecommenderUtils.RecursionBenchmarkResult bench =
                RecursiveRecommenderUtils.benchmarkRecursion(movies, 4);
        assertTrue(bench.memoizedCalls() < bench.naiveCalls(),
                String.format("Memoizada (%d) debe usar menos llamadas que Ingenua (%d)",
                        bench.memoizedCalls(), bench.naiveCalls()));
        assertTrue(bench.callReductionPercent() > 80.0,
                "Reducción de llamadas esperada > 80%, obtenido: " + bench.callReductionPercent());
    }

    private static void testCrossValidationHybridBeatsBaseline(SyntheticDatasetGenerator.Dataset dataset) {
        CrossValidator cv = new CrossValidator(5, 42L);
        List<EvaluationResult> results = cv.evaluateAllModels(
                dataset.getUsers(), dataset.getMovies(), dataset.getInteractions());

        assertEquals(5, results.size(), "Debe evaluar exactamente 5 modelos");

        EvaluationResult baseline = results.stream()
                .filter(r -> r.getModelName().contains("Baseline"))
                .findFirst().orElseThrow();
        EvaluationResult hybrid = results.stream()
                .filter(r -> r.getModelName().contains("Híbrido"))
                .findFirst().orElseThrow();

        assertTrue(hybrid.getRmse() < baseline.getRmse(),
                String.format("Hybrid RMSE (%.4f) debe ser menor que Baseline RMSE (%.4f)",
                        hybrid.getRmse(), baseline.getRmse()));
        assertTrue(hybrid.getPrecisionAt5() > baseline.getPrecisionAt5(),
                String.format("Hybrid P@5 (%.4f) debe ser mayor que Baseline P@5 (%.4f)",
                        hybrid.getPrecisionAt5(), baseline.getPrecisionAt5()));
        assertTrue(hybrid.getNdcgAt5() > baseline.getNdcgAt5(),
                String.format("Hybrid NDCG@5 (%.4f) debe ser mayor que Baseline NDCG@5 (%.4f)",
                        hybrid.getNdcgAt5(), baseline.getNdcgAt5()));
        assertTrue(hybrid.getEstimatedSatisfactionCsat() > baseline.getEstimatedSatisfactionCsat(),
                "Hybrid CSAT debe superar a Baseline CSAT");
    }

    private static void assertTrue(boolean condition, String msg) {
        if (!condition) throw new AssertionError(msg);
    }

    private static void assertEquals(int expected, int actual, String msg) {
        if (expected != actual) {
            throw new AssertionError(msg + " (esperado=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void assertApprox(double expected, double actual, double tol, String msg) {
        if (Math.abs(expected - actual) > tol) {
            throw new AssertionError(msg + " (esperado=" + expected + ", actual=" + actual + ")");
        }
    }
}
