package com.streamflix.engine;

import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.Recommendation;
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
 * Clasificador Árbol de Decisión ID3/C4.5 implementado desde cero en Java puro
 * utilizando Entropía de Shannon y Ganancia de Información (Information Gain).
 *
 * Incluye:
 * - Construcción recursiva con poda por profundidad máxima (maxDepth=5) y mínimo de muestras (minSamplesSplit=12).
 * - Ingeniería de 7 características categóricas/discretizadas por par (usuario, película)
 *   con conteo Leave-One-Out durante el entrenamiento para evitar fuga de datos (data leakage).
 * - Etiqueta binaria: RECOMENDAR (rating >= 4.0) vs NO_RECOMENDAR (< 4.0).
 * - Cálculo de probabilidad P(RECOMENDAR) con suavizado de Laplace.
 * - Cálculo de Importancia de Características (Information Gain ponderado normalizado).
 * - Visualización recursiva en diagrama ASCII.
 */
public final class DecisionTreeClassifier implements Recommender {

    public static final String LABEL_RECOMMEND = "RECOMENDAR";
    public static final String LABEL_NO_RECOMMEND = "NO_RECOMENDAR";

    public static final List<String> ALL_FEATURES = List.of(
            "genreMatch",
            "subGenreMatch",
            "directorAffinity",
            "decadeAffinity",
            "movieQuality",
            "userEngagement",
            "durationFit"
    );

    private final int maxDepth;
    private final int minSamplesSplit;
    private static final double MIN_INFO_GAIN = 1e-4;

    private Node root;
    private final Map<String, Double> featureImportances = new LinkedHashMap<>();

    // Contadores derivados exclusivamente del conjunto de entrenamiento (con soporte Leave-One-Out)
    private final Map<Integer, Map<String, Integer>> userLikedGenreCounts = new HashMap<>();
    private final Map<Integer, Map<String, Integer>> userLikedSubGenreCounts = new HashMap<>();
    private final Map<Integer, Map<String, Integer>> userLikedDirectorCounts = new HashMap<>();
    private final Map<Integer, double[]> userCompStats = new HashMap<>(); // [sumComp, count]
    private final Map<Integer, double[]> movieRatingStats = new HashMap<>(); // [sumRating, count]
    private double globalAvgCompletion = 0.72;
    private double meanPositiveRating = 4.45;
    private double meanNegativeRating = 2.65;

    /**
     * Fila de características discretizadas para un par (usuario, película).
     */
    public record FeatureRow(Map<String, String> features, boolean positive) {
        public String get(String featureName) {
            return features.getOrDefault(featureName, "UNKNOWN");
        }
    }

    /**
     * Nodo interno o hoja del árbol de decisión.
     */
    public static final class Node {
        private final boolean leaf;
        private final String splitFeature;
        private final double infoGain;
        private final Map<String, Node> children;
        private final String predictedLabel;
        private final double recommendProbability;
        private final int sampleCount;
        private final int positiveCount;

        private Node(String predictedLabel, double recommendProbability, int sampleCount, int positiveCount) {
            this.leaf = true;
            this.splitFeature = null;
            this.infoGain = 0.0;
            this.children = Map.of();
            this.predictedLabel = predictedLabel;
            this.recommendProbability = recommendProbability;
            this.sampleCount = sampleCount;
            this.positiveCount = positiveCount;
        }

        private Node(
                String splitFeature,
                double infoGain,
                Map<String, Node> children,
                String fallbackLabel,
                double fallbackProbability,
                int sampleCount,
                int positiveCount) {
            this.leaf = false;
            this.splitFeature = splitFeature;
            this.infoGain = infoGain;
            this.children = children;
            this.predictedLabel = fallbackLabel;
            this.recommendProbability = fallbackProbability;
            this.sampleCount = sampleCount;
            this.positiveCount = positiveCount;
        }

        public boolean isLeaf() { return leaf; }
        public String getSplitFeature() { return splitFeature; }
        public double getInfoGain() { return infoGain; }
        public Map<String, Node> getChildren() { return Collections.unmodifiableMap(children); }
        public String getPredictedLabel() { return predictedLabel; }
        public double getRecommendProbability() { return recommendProbability; }
        public int getSampleCount() { return sampleCount; }
        public int getPositiveCount() { return positiveCount; }
    }

    public DecisionTreeClassifier() {
        this(5, 12);
    }

    public DecisionTreeClassifier(int maxDepth, int minSamplesSplit) {
        this.maxDepth = Math.max(1, maxDepth);
        this.minSamplesSplit = Math.max(2, minSamplesSplit);
    }

    @Override
    public String getName() {
        return "Árbol de Decisión (ID3)";
    }

    /**
     * Entropía de Shannon H(S) para clasificación binaria en bits (log base 2).
     */
    public static double shannonEntropy(int positives, int negatives) {
        int total = positives + negatives;
        if (total == 0 || positives == 0 || negatives == 0) {
            return 0.0;
        }
        double pPos = (double) positives / total;
        double pNeg = (double) negatives / total;
        return -(pPos * log2(pPos) + pNeg * log2(pNeg));
    }

    /**
     * Ganancia de Información IG(S, A) = H(S) - sum(|S_v|/|S| * H(S_v)).
     */
    public static double informationGain(List<FeatureRow> data, String featureName) {
        if (data.isEmpty()) {
            return 0.0;
        }
        int totalPos = 0;
        for (FeatureRow row : data) {
            if (row.positive()) totalPos++;
        }
        double parentEntropy = shannonEntropy(totalPos, data.size() - totalPos);

        Map<String, int[]> countsByVal = new HashMap<>();
        for (FeatureRow row : data) {
            int[] c = countsByVal.computeIfAbsent(row.get(featureName), k -> new int[2]);
            if (row.positive()) c[0]++; else c[1]++;
        }

        double weightedChildEntropy = 0.0;
        double n = data.size();
        for (int[] c : countsByVal.values()) {
            int subsetSize = c[0] + c[1];
            weightedChildEntropy += (subsetSize / n) * shannonEntropy(c[0], c[1]);
        }

        return Math.max(0.0, parentEntropy - weightedChildEntropy);
    }

    private static double log2(double x) {
        return Math.log(x) / Math.log(2.0);
    }

    @Override
    public void train(List<User> users, List<Movie> movies, List<Interaction> trainInteractions) {
        userLikedGenreCounts.clear();
        userLikedSubGenreCounts.clear();
        userLikedDirectorCounts.clear();
        userCompStats.clear();
        movieRatingStats.clear();
        featureImportances.clear();

        Map<Integer, User> userById = new HashMap<>();
        for (User u : users) userById.put(u.getId(), u);

        Map<Integer, Movie> movieById = new HashMap<>();
        for (Movie m : movies) movieById.put(m.getId(), m);

        double totalComp = 0.0;
        double posRatingSum = 0.0;
        int posCount = 0;
        double negRatingSum = 0.0;
        int negCount = 0;

        for (Interaction inter : trainInteractions) {
            Movie m = movieById.get(inter.getMovieId());
            if (m == null) continue;

            if (inter.getRating() >= 4.0) {
                userLikedGenreCounts.computeIfAbsent(inter.getUserId(), k -> new HashMap<>())
                        .merge(m.getPrimaryGenre(), 1, Integer::sum);
                userLikedSubGenreCounts.computeIfAbsent(inter.getUserId(), k -> new HashMap<>())
                        .merge(m.getSubGenre(), 1, Integer::sum);
                userLikedDirectorCounts.computeIfAbsent(inter.getUserId(), k -> new HashMap<>())
                        .merge(m.getDirector(), 1, Integer::sum);
                posRatingSum += inter.getRating();
                posCount++;
            } else {
                negRatingSum += inter.getRating();
                negCount++;
            }

            double[] uc = userCompStats.computeIfAbsent(inter.getUserId(), k -> new double[2]);
            uc[0] += inter.getCompletionRate();
            uc[1] += 1.0;
            totalComp += inter.getCompletionRate();

            double[] mr = movieRatingStats.computeIfAbsent(inter.getMovieId(), k -> new double[2]);
            mr[0] += inter.getRating();
            mr[1] += 1.0;
        }

        globalAvgCompletion = trainInteractions.isEmpty() ? 0.72 : totalComp / trainInteractions.size();
        meanPositiveRating = posCount > 0 ? posRatingSum / posCount : 4.45;
        meanNegativeRating = negCount > 0 ? negRatingSum / negCount : 2.65;

        // Construir filas de entrenamiento usando Leave-One-Out para evitar fuga del objetivo
        List<FeatureRow> trainingRows = new ArrayList<>(trainInteractions.size());
        for (Interaction inter : trainInteractions) {
            User u = userById.get(inter.getUserId());
            Movie m = movieById.get(inter.getMovieId());
            if (u != null && m != null) {
                trainingRows.add(extractFeatures(u, m, inter.getRating() >= 4.0, inter));
            }
        }

        Map<String, Double> rawImportances = new LinkedHashMap<>();
        for (String feat : ALL_FEATURES) {
            rawImportances.put(feat, 0.0);
        }

        int totalSamples = Math.max(1, trainingRows.size());
        this.root = buildTree(trainingRows, new HashSet<>(ALL_FEATURES), 0, totalSamples, rawImportances);

        // Normalizar importancia de características para que sumen 1.0
        double sumImp = 0.0;
        for (double v : rawImportances.values()) sumImp += v;

        List<Map.Entry<String, Double>> sortedImp = new ArrayList<>(rawImportances.entrySet());
        sortedImp.sort(Map.Entry.<String, Double>comparingByValue().reversed());
        for (Map.Entry<String, Double> e : sortedImp) {
            featureImportances.put(e.getKey(), sumImp > 0.0 ? e.getValue() / sumImp : 0.0);
        }
    }

    /**
     * Extrae el vector de 7 atributos categóricos/discretizados para un par (usuario, película).
     * Si {@code leaveOut} es no nulo, descuenta esa interacción de los agregados del usuario/película
     * para prevenir fuga de datos (data leakage) durante el entrenamiento.
     */
    public FeatureRow extractFeatures(User user, Movie movie, boolean label) {
        return extractFeatures(user, movie, label, null);
    }

    private FeatureRow extractFeatures(User user, Movie movie, boolean label, Interaction leaveOut) {
        Map<String, String> f = new HashMap<>();
        boolean excludePos = leaveOut != null && leaveOut.getRating() >= 4.0;

        // 1. genreMatch: EXACT / NONE (perfil declarado del usuario o >= 2 likes previos en el género)
        int otherGenreLikes = userLikedGenreCounts
                .getOrDefault(user.getId(), Map.of())
                .getOrDefault(movie.getPrimaryGenre(), 0) - (excludePos ? 1 : 0);
        boolean gMatch = user.getPreferredGenres().contains(movie.getPrimaryGenre()) || otherGenreLikes >= 2;
        f.put("genreMatch", gMatch ? "EXACT" : "NONE");

        // 2. subGenreMatch: YES / NO (al menos otra película gustada del mismo subgénero)
        int otherSubGenreLikes = userLikedSubGenreCounts
                .getOrDefault(user.getId(), Map.of())
                .getOrDefault(movie.getSubGenre(), 0) - (excludePos ? 1 : 0);
        f.put("subGenreMatch", otherSubGenreLikes >= 1 ? "YES" : "NO");

        // 3. directorAffinity: HIGH / LOW (al menos otra película gustada del mismo director)
        int otherDirectorLikes = userLikedDirectorCounts
                .getOrDefault(user.getId(), Map.of())
                .getOrDefault(movie.getDirector(), 0) - (excludePos ? 1 : 0);
        f.put("directorAffinity", otherDirectorLikes >= 1 ? "HIGH" : "LOW");

        // 4. decadeAffinity: CLOSE / FAR
        boolean decClose = Math.abs(movie.getDecade() - user.getPreferredDecade()) <= 10;
        f.put("decadeAffinity", decClose ? "CLOSE" : "FAR");

        // 5. movieQuality: HIGH / MED / LOW (calidad intrínseca + promedio histórico Leave-One-Out)
        double mQuality = movie.getAverageRating();
        double[] mr = movieRatingStats.get(movie.getId());
        if (mr != null) {
            double sum = mr[0] - (leaveOut != null ? leaveOut.getRating() : 0.0);
            double cnt = mr[1] - (leaveOut != null ? 1.0 : 0.0);
            if (cnt >= 3.0) {
                mQuality = 0.5 * (sum / cnt) + 0.5 * movie.getAverageRating();
            }
        }
        String qualityBucket = mQuality >= 4.35 ? "HIGH" : (mQuality >= 3.90 ? "MED" : "LOW");
        f.put("movieQuality", qualityBucket);

        // 6. userEngagement: HIGH / MED / LOW (tasa media de finalización Leave-One-Out)
        double uComp = globalAvgCompletion;
        double[] uc = userCompStats.get(user.getId());
        if (uc != null) {
            double sum = uc[0] - (leaveOut != null ? leaveOut.getCompletionRate() : 0.0);
            double cnt = uc[1] - (leaveOut != null ? 1.0 : 0.0);
            if (cnt >= 1.0) {
                uComp = sum / cnt;
            }
        }
        String engBucket = uComp >= 0.80 ? "HIGH" : (uComp >= 0.68 ? "MED" : "LOW");
        f.put("userEngagement", engBucket);

        // 7. durationFit: IDEAL / LONG
        boolean durIdeal = Math.abs(movie.getDurationMinutes() - user.getAvgWatchMinutes()) <= 25;
        f.put("durationFit", durIdeal ? "IDEAL" : "LONG");

        return new FeatureRow(f, label);
    }

    /**
     * Construcción recursiva ID3 con poda por profundidad, tamaño mínimo de partición
     * y ganancia de información mínima.
     */
    private Node buildTree(
            List<FeatureRow> data,
            Set<String> availableFeatures,
            int depth,
            int totalSamples,
            Map<String, Double> rawImportances) {

        int total = data.size();
        int positives = 0;
        for (FeatureRow row : data) {
            if (row.positive()) positives++;
        }
        int negatives = total - positives;

        // Probabilidad suavizada de Laplace P(RECOMENDAR)
        double prob = (positives + 1.0) / (total + 2.0);
        String majorityLabel = positives >= negatives ? LABEL_RECOMMEND : LABEL_NO_RECOMMEND;

        if (positives == 0 || negatives == 0 || depth >= maxDepth || total < minSamplesSplit || availableFeatures.isEmpty()) {
            return new Node(majorityLabel, prob, total, positives);
        }

        String bestFeature = null;
        double bestGain = -1.0;
        List<String> sortedFeatures = new ArrayList<>(availableFeatures);
        Collections.sort(sortedFeatures);

        for (String feat : sortedFeatures) {
            double gain = informationGain(data, feat);
            if (gain > bestGain) {
                bestGain = gain;
                bestFeature = feat;
            }
        }

        if (bestFeature == null || bestGain < MIN_INFO_GAIN) {
            return new Node(majorityLabel, prob, total, positives);
        }

        double weightedContribution = bestGain * ((double) total / totalSamples);
        rawImportances.merge(bestFeature, weightedContribution, Double::sum);

        Map<String, List<FeatureRow>> partitions = new TreeMap<>();
        for (FeatureRow row : data) {
            partitions.computeIfAbsent(row.get(bestFeature), k -> new ArrayList<>()).add(row);
        }

        if (partitions.size() <= 1) {
            return new Node(majorityLabel, prob, total, positives);
        }

        Set<String> nextFeatures = new HashSet<>(availableFeatures);
        nextFeatures.remove(bestFeature);

        Map<String, Node> children = new TreeMap<>();
        for (Map.Entry<String, List<FeatureRow>> part : partitions.entrySet()) {
            Node child = buildTree(part.getValue(), nextFeatures, depth + 1, totalSamples, rawImportances);
            children.put(part.getKey(), child);
        }

        return new Node(bestFeature, bestGain, children, majorityLabel, prob, total, positives);
    }

    /**
     * Clasificación recursiva que devuelve P(RECOMENDAR) en [0.0, 1.0].
     */
    public double classifyProbability(FeatureRow row) {
        if (root == null) {
            return 0.5;
        }
        return classifyProbabilityRecursive(root, row);
    }

    private double classifyProbabilityRecursive(Node node, FeatureRow row) {
        if (node.isLeaf()) {
            return node.getRecommendProbability();
        }
        String value = row.get(node.getSplitFeature());
        Node child = node.getChildren().get(value);
        if (child == null) {
            return node.getRecommendProbability();
        }
        return classifyProbabilityRecursive(child, row);
    }

    public double classifyProbability(User user, Movie movie) {
        return classifyProbability(extractFeatures(user, movie, false));
    }

    public String classify(User user, Movie movie) {
        return classifyProbability(user, movie) >= 0.5 ? LABEL_RECOMMEND : LABEL_NO_RECOMMEND;
    }

    public Node getRoot() {
        return root;
    }

    public Map<String, Double> getFeatureImportances() {
        return Collections.unmodifiableMap(featureImportances);
    }

    public String formatTree() {
        if (root == null) {
            return "(Árbol no entrenado)";
        }
        return formatTree(root, "");
    }

    /**
     * Representación recursiva en texto ASCII del árbol de decisión aprendido.
     */
    public String formatTree(Node node, String indent) {
        StringBuilder sb = new StringBuilder();
        if (node.isLeaf()) {
            sb.append(String.format("%s-> [%s | P=%.1f%% | n=%d (+%d)]%n",
                    indent, node.getPredictedLabel(),
                    node.getRecommendProbability() * 100.0,
                    node.getSampleCount(), node.getPositiveCount()));
            return sb.toString();
        }
        sb.append(String.format("%s[%s?] (IG=%.4f, n=%d)%n",
                indent, node.getSplitFeature(), node.getInfoGain(), node.getSampleCount()));
        for (Map.Entry<String, Node> entry : node.getChildren().entrySet()) {
            sb.append(String.format("%s  |-- %s = %s%n", indent, node.getSplitFeature(), entry.getKey()));
            sb.append(formatTree(entry.getValue(), indent + "  |   "));
        }
        return sb.toString();
    }

    @Override
    public double predictRating(User user, Movie movie) {
        double prob = classifyProbability(user, movie);
        // Esperanza condicional calibrada: E[rating] = P * meanPos + (1 - P) * meanNeg
        double score = meanNegativeRating + (meanPositiveRating - meanNegativeRating) * prob;
        return Math.max(1.0, Math.min(5.0, score));
    }

    @Override
    public List<Recommendation> recommend(User user, List<Movie> catalog, Set<Integer> seenMovieIds, int topK) {
        List<Recommendation> candidates = new ArrayList<>();
        for (Movie movie : catalog) {
            if (seenMovieIds != null && seenMovieIds.contains(movie.getId())) {
                continue;
            }
            double prob = classifyProbability(user, movie);
            double score = predictRating(user, movie);
            double confidence = Math.max(0.30, Math.abs(prob - 0.5) * 2.0);
            String explanation = String.format("Regla ID3: %s (P=%.0f%%)",
                    prob >= 0.5 ? LABEL_RECOMMEND : LABEL_NO_RECOMMEND, prob * 100.0);
            candidates.add(new Recommendation(movie, score, confidence, explanation, getName()));
        }

        candidates.sort(Comparator.comparingDouble(Recommendation::getPredictedScore).reversed()
                .thenComparing(Comparator.comparingDouble((Recommendation r) -> r.getMovie().getAverageRating()).reversed())
                .thenComparingInt(r -> r.getMovie().getId()));

        return candidates.subList(0, Math.min(topK, candidates.size()));
    }
}
