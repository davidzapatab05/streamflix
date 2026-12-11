package com.streamflix;

import com.streamflix.data.ExploratoryAnalyzer;
import com.streamflix.data.SyntheticDatasetGenerator;
import com.streamflix.engine.BaselinePopularityRecommender;
import com.streamflix.engine.DecisionTreeClassifier;
import com.streamflix.engine.HybridRecommender;
import com.streamflix.engine.RecursiveRecommenderUtils;
import com.streamflix.evaluation.CrossValidator;
import com.streamflix.evaluation.EvaluationResult;
import com.streamflix.model.GenreNode;
import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.Recommendation;
import com.streamflix.model.User;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Punto de entrada principal del Sistema de Recomendación de Películas con IA/ML de StreamFlix.
 * Ejecuta:
 * 1. Generación determinista del dataset sintético (60 películas, 50 usuarios, ~1,100 interacciones).
 * 2. Análisis Exploratorio de Datos (EDA).
 * 3. Entrenamiento e inspección del Árbol de Decisión ID3 (diagrama ASCII e importancia de atributos).
 * 4. Benchmark de Recursividad: Búsqueda DFS Ingenua vs Memoizada sobre el grafo de similitud.
 * 5. Comparación de recomendaciones Top-5 para un usuario de muestra (Baseline vs Híbrido IA).
 * 6. Validación Cruzada 5-Fold sobre los 5 motores de recomendación.
 * 7. Exportación de resultados en JSON y reporte de texto legible.
 */
public final class Main {

    public static void main(String[] args) throws IOException {
        Path outputDir = args.length > 0 ? Path.of(args[0]) : Path.of("output");
        Files.createDirectories(outputDir);

        StringBuilder report = new StringBuilder();
        appendLine(report, "==========================================================================");
        appendLine(report, "   STREAMFLIX AI/ML MOVIE RECOMMENDATION SYSTEM — BENCHMARK & REPORT");
        appendLine(report, "==========================================================================\n");

        // 1. Generación de dataset sintético
        SyntheticDatasetGenerator generator = new SyntheticDatasetGenerator();
        SyntheticDatasetGenerator.Dataset dataset = generator.generate();
        List<User> users = dataset.getUsers();
        List<Movie> movies = dataset.getMovies();
        List<Interaction> interactions = dataset.getInteractions();

        // 2. Análisis Exploratorio (EDA)
        ExploratoryAnalyzer analyzer = new ExploratoryAnalyzer();
        ExploratoryAnalyzer.EdaSummary eda = analyzer.analyze(users, movies, interactions);
        appendLine(report, eda.formatReport());

        // 3. Árbol de Decisión ID3 e Importancia de Características
        DecisionTreeClassifier decisionTree = new DecisionTreeClassifier();
        decisionTree.train(users, movies, interactions);
        appendLine(report, "=== ÁRBOL DE DECISIÓN ID3 (ENTROPÍA DE SHANNON & INFORMATION GAIN) ===");
        appendLine(report, decisionTree.formatTree());
        appendLine(report, "Importancia de Características (Information Gain normalizado):");
        for (Map.Entry<String, Double> e : decisionTree.getFeatureImportances().entrySet()) {
            appendLine(report, String.format(Locale.US, "  - %-18s: %6.2f%%", e.getKey(), e.getValue() * 100.0));
        }
        appendLine(report, "");

        // 4. Taxonomía Recursiva y Benchmark de Recursión (Ingenua vs Memoizada)
        GenreNode taxonomyRoot = RecursiveRecommenderUtils.buildGenreTaxonomy(movies);
        RecursiveRecommenderUtils.RecursionBenchmarkResult recBench =
                RecursiveRecommenderUtils.benchmarkRecursion(movies, 5);
        appendLine(report, "=== ALGORITMOS RECURSIVOS & BENCHMARK DE MEMOIZACIÓN ===");
        appendLine(report, String.format(Locale.US,
                "Taxonomía jerárquica construida: raíz='%s' (%d macro-categorías)",
                taxonomyRoot.getName(), taxonomyRoot.getChildren().size()));
        appendLine(report, String.format(Locale.US,
                "Búsqueda en Grafo de Similitud (profundidad=%d, película inicial=#%d, alcanzables=%d):",
                recBench.maxDepth(), recBench.startMovieId(), recBench.reachableMoviesCount()));
        appendLine(report, String.format(Locale.US,
                "  - Recursión Ingenua   : %,d llamadas | %.3f ms",
                recBench.naiveCalls(), recBench.naiveTimeMs()));
        appendLine(report, String.format(Locale.US,
                "  - Recursión Memoizada : %,d llamadas | %.3f ms",
                recBench.memoizedCalls(), recBench.memoizedTimeMs()));
        appendLine(report, String.format(Locale.US,
                "  - Reducción de llamadas: %.2f%% | Aceleración: %.2fx%n",
                recBench.callReductionPercent(), recBench.speedupFactor()));

        // 5. Recomendaciones Top-5 de muestra (Usuario #1: Baseline vs Híbrido IA)
        User sampleUser = users.get(0);
        Set<Integer> seenBySample = new HashSet<>();
        for (Interaction inter : interactions) {
            if (inter.getUserId() == sampleUser.getId()) {
                seenBySample.add(inter.getMovieId());
            }
        }

        BaselinePopularityRecommender baseline = new BaselinePopularityRecommender();
        baseline.train(users, movies, interactions);
        List<Recommendation> baselineRecs = baseline.recommend(sampleUser, movies, seenBySample, 5);

        HybridRecommender hybrid = new HybridRecommender();
        hybrid.train(users, movies, interactions);
        List<Recommendation> hybridRecs = hybrid.recommend(sampleUser, movies, seenBySample, 5);

        appendLine(report, "=== EJEMPLO DE RECOMENDACIONES TOP-5 PARA USUARIO DE MUESTRA ===");
        appendLine(report, "Perfil: " + sampleUser);
        appendLine(report, "\n[A] Baseline StreamFlix (No personalizado):");
        for (int i = 0; i < baselineRecs.size(); i++) {
            appendLine(report, String.format(Locale.US, "  %d. %s", i + 1, baselineRecs.get(i)));
        }
        appendLine(report, "\n[B] Híbrido StreamFlix IA (CF 0.45 + Contenido 0.30 + ID3 0.25):");
        for (int i = 0; i < hybridRecs.size(); i++) {
            appendLine(report, String.format(Locale.US, "  %d. %s", i + 1, hybridRecs.get(i)));
        }
        appendLine(report, "");

        // 6. Validación Cruzada 5-Fold para los 5 modelos
        CrossValidator cv = new CrossValidator(5, 42L);
        List<EvaluationResult> cvResults = cv.evaluateAllModels(users, movies, interactions);

        appendLine(report, "=== VALIDACIÓN CRUZADA 5-FOLD (PROMEDIO DE 5 PARTICIONES) ===");
        for (EvaluationResult r : cvResults) {
            appendLine(report, "  " + r);
        }
        appendLine(report, "");

        // 7. Exportar archivos de salida
        Path reportPath = outputDir.resolve("report_summary.txt");
        Files.writeString(reportPath, report.toString(), StandardCharsets.UTF_8);

        Path jsonPath = outputDir.resolve("benchmark_results.json");
        String json = buildJsonReport(eda, decisionTree.getFeatureImportances(), recBench,
                sampleUser, baselineRecs, hybridRecs, cvResults);
        Files.writeString(jsonPath, json, StandardCharsets.UTF_8);

        System.out.println(report);
        System.out.println("Archivos generados exitosamente:");
        System.out.println("  - " + jsonPath.toAbsolutePath());
        System.out.println("  - " + reportPath.toAbsolutePath());
    }

    private static void appendLine(StringBuilder sb, String line) {
        sb.append(line).append('\n');
    }

    private static String buildJsonReport(
            ExploratoryAnalyzer.EdaSummary eda,
            Map<String, Double> featureImportances,
            RecursiveRecommenderUtils.RecursionBenchmarkResult recBench,
            User sampleUser,
            List<Recommendation> baselineRecs,
            List<Recommendation> hybridRecs,
            List<EvaluationResult> cvResults) {

        StringBuilder j = new StringBuilder();
        j.append("{\n");

        // EDA
        j.append("  \"eda\": {\n");
        j.append(String.format(Locale.US, "    \"userCount\": %d,%n", eda.getUserCount()));
        j.append(String.format(Locale.US, "    \"movieCount\": %d,%n", eda.getMovieCount()));
        j.append(String.format(Locale.US, "    \"interactionCount\": %d,%n", eda.getInteractionCount()));
        j.append(String.format(Locale.US, "    \"meanRating\": %.4f,%n", eda.getMeanRating()));
        j.append(String.format(Locale.US, "    \"stdRating\": %.4f,%n", eda.getStdRating()));
        j.append(String.format(Locale.US, "    \"positiveRate\": %.4f,%n", eda.getPositiveRate()));
        j.append(String.format(Locale.US, "    \"meanCompletionRate\": %.4f,%n", eda.getMeanCompletionRate()));
        j.append(String.format(Locale.US, "    \"pearsonCompletionVsRating\": %.4f,%n", eda.getPearsonCompletionVsRating()));

        j.append("    \"avgWatchMinutesByAgeGroup\": {\n");
        int idx = 0;
        for (Map.Entry<String, Double> e : eda.getAvgWatchMinutesByAgeGroup().entrySet()) {
            j.append(String.format(Locale.US, "      \"%s\": %.2f%s%n",
                    escapeJson(e.getKey()), e.getValue(),
                    (++idx < eda.getAvgWatchMinutesByAgeGroup().size()) ? "," : ""));
        }
        j.append("    },\n");

        j.append("    \"topGenreCoOccurrences\": [\n");
        for (int i = 0; i < eda.getTopGenreCoOccurrences().size(); i++) {
            ExploratoryAnalyzer.GenrePairCount p = eda.getTopGenreCoOccurrences().get(i);
            j.append(String.format(Locale.US,
                    "      {\"genreA\": \"%s\", \"genreB\": \"%s\", \"sharedUsers\": %d}%s%n",
                    escapeJson(p.genreA()), escapeJson(p.genreB()), p.sharedUsers(),
                    (i + 1 < eda.getTopGenreCoOccurrences().size()) ? "," : ""));
        }
        j.append("    ]\n");
        j.append("  },\n");

        // Feature Importances
        j.append("  \"featureImportances\": {\n");
        idx = 0;
        for (Map.Entry<String, Double> e : featureImportances.entrySet()) {
            j.append(String.format(Locale.US, "    \"%s\": %.4f%s%n",
                    escapeJson(e.getKey()), e.getValue(),
                    (++idx < featureImportances.size()) ? "," : ""));
        }
        j.append("  },\n");

        // Recursion Benchmark
        j.append("  \"recursionBenchmark\": {\n");
        j.append(String.format(Locale.US, "    \"maxDepth\": %d,%n", recBench.maxDepth()));
        j.append(String.format(Locale.US, "    \"startMovieId\": %d,%n", recBench.startMovieId()));
        j.append(String.format(Locale.US, "    \"reachableMoviesCount\": %d,%n", recBench.reachableMoviesCount()));
        j.append(String.format(Locale.US, "    \"naiveCalls\": %d,%n", recBench.naiveCalls()));
        j.append(String.format(Locale.US, "    \"memoizedCalls\": %d,%n", recBench.memoizedCalls()));
        j.append(String.format(Locale.US, "    \"naiveTimeMs\": %.4f,%n", recBench.naiveTimeMs()));
        j.append(String.format(Locale.US, "    \"memoizedTimeMs\": %.4f,%n", recBench.memoizedTimeMs()));
        j.append(String.format(Locale.US, "    \"callReductionPercent\": %.2f,%n", recBench.callReductionPercent()));
        j.append(String.format(Locale.US, "    \"speedupFactor\": %.2f%n", recBench.speedupFactor()));
        j.append("  },\n");

        // Cross-Validation Results
        j.append("  \"crossValidation5Fold\": [\n");
        for (int i = 0; i < cvResults.size(); i++) {
            EvaluationResult r = cvResults.get(i);
            j.append("    {\n");
            j.append(String.format(Locale.US, "      \"modelName\": \"%s\",%n", escapeJson(r.getModelName())));
            j.append(String.format(Locale.US, "      \"rmse\": %.4f,%n", r.getRmse()));
            j.append(String.format(Locale.US, "      \"mae\": %.4f,%n", r.getMae()));
            j.append(String.format(Locale.US, "      \"precisionAt5\": %.4f,%n", r.getPrecisionAt5()));
            j.append(String.format(Locale.US, "      \"recallAt5\": %.4f,%n", r.getRecallAt5()));
            j.append(String.format(Locale.US, "      \"f1At5\": %.4f,%n", r.getF1At5()));
            j.append(String.format(Locale.US, "      \"ndcgAt5\": %.4f,%n", r.getNdcgAt5()));
            j.append(String.format(Locale.US, "      \"accuracy\": %.4f,%n", r.getAccuracy()));
            j.append(String.format(Locale.US, "      \"trainTimeMs\": %.3f,%n", r.getTrainTimeMs()));
            j.append(String.format(Locale.US, "      \"avgRecommendLatencyMs\": %.4f,%n", r.getAvgRecommendLatencyMs()));
            j.append(String.format(Locale.US, "      \"estimatedSatisfactionCsat\": %.2f,%n", r.getEstimatedSatisfactionCsat()));
            j.append(String.format(Locale.US, "      \"estimatedWatchTimeMin\": %.2f%n", r.getEstimatedWatchTimeMin()));
            j.append(String.format(Locale.US, "    }%s%n", (i + 1 < cvResults.size()) ? "," : ""));
        }
        j.append("  ],\n");

        // Sample Recommendations
        j.append("  \"sampleRecommendations\": {\n");
        j.append(String.format(Locale.US, "    \"userId\": %d,%n", sampleUser.getId()));
        j.append(String.format(Locale.US, "    \"userName\": \"%s\",%n", escapeJson(sampleUser.getName())));
        j.append("    \"preferredGenres\": [");
        for (int i = 0; i < sampleUser.getPreferredGenres().size(); i++) {
            j.append("\"").append(escapeJson(sampleUser.getPreferredGenres().get(i))).append("\"");
            if (i + 1 < sampleUser.getPreferredGenres().size()) j.append(", ");
        }
        j.append("],\n");
        j.append("    \"baselineTop5\": ");
        appendRecsJson(j, baselineRecs);
        j.append(",\n");
        j.append("    \"hybridTop5\": ");
        appendRecsJson(j, hybridRecs);
        j.append("\n  }\n");

        j.append("}\n");
        return j.toString();
    }

    private static void appendRecsJson(StringBuilder j, List<Recommendation> recs) {
        j.append("[\n");
        for (int i = 0; i < recs.size(); i++) {
            Recommendation r = recs.get(i);
            j.append(String.format(Locale.US,
                    "      {\"movieId\": %d, \"title\": \"%s\", \"genre\": \"%s\", \"subGenre\": \"%s\", \"predictedScore\": %.4f, \"confidence\": %.4f, \"explanation\": \"%s\"}%s%n",
                    r.getMovie().getId(),
                    escapeJson(r.getMovie().getTitle()),
                    escapeJson(r.getMovie().getPrimaryGenre()),
                    escapeJson(r.getMovie().getSubGenre()),
                    r.getPredictedScore(),
                    r.getConfidence(),
                    escapeJson(r.getExplanation()),
                    (i + 1 < recs.size()) ? "," : ""));
        }
        j.append("    ]");
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
