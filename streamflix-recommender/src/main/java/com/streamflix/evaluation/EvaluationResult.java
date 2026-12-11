package com.streamflix.evaluation;

/**
 * Resultados agregados (promedio de Validación Cruzada K-Fold) para un motor de recomendación,
 * incluyendo métricas de regresión, clasificación, ranking Top-5, rendimiento computacional
 * y KPIs estimados de impacto de negocio.
 */
public final class EvaluationResult {
    private final String modelName;
    private final double rmse;
    private final double mae;
    private final double precisionAt5;
    private final double recallAt5;
    private final double f1At5;
    private final double ndcgAt5;
    private final double accuracy;
    private final double trainTimeMs;
    private final double avgRecommendLatencyMs;
    private final double estimatedSatisfactionCsat;
    private final double estimatedWatchTimeMin;

    public EvaluationResult(
            String modelName,
            double rmse,
            double mae,
            double precisionAt5,
            double recallAt5,
            double f1At5,
            double ndcgAt5,
            double accuracy,
            double trainTimeMs,
            double avgRecommendLatencyMs,
            double estimatedSatisfactionCsat,
            double estimatedWatchTimeMin) {
        this.modelName = modelName;
        this.rmse = rmse;
        this.mae = mae;
        this.precisionAt5 = precisionAt5;
        this.recallAt5 = recallAt5;
        this.f1At5 = f1At5;
        this.ndcgAt5 = ndcgAt5;
        this.accuracy = accuracy;
        this.trainTimeMs = trainTimeMs;
        this.avgRecommendLatencyMs = avgRecommendLatencyMs;
        this.estimatedSatisfactionCsat = estimatedSatisfactionCsat;
        this.estimatedWatchTimeMin = estimatedWatchTimeMin;
    }

    public String getModelName() { return modelName; }
    public double getRmse() { return rmse; }
    public double getMae() { return mae; }
    public double getPrecisionAt5() { return precisionAt5; }
    public double getRecallAt5() { return recallAt5; }
    public double getF1At5() { return f1At5; }
    public double getNdcgAt5() { return ndcgAt5; }
    public double getAccuracy() { return accuracy; }
    public double getTrainTimeMs() { return trainTimeMs; }
    public double getAvgRecommendLatencyMs() { return avgRecommendLatencyMs; }
    public double getEstimatedSatisfactionCsat() { return estimatedSatisfactionCsat; }
    public double getEstimatedWatchTimeMin() { return estimatedWatchTimeMin; }

    @Override
    public String toString() {
        return String.format(
                "%-25s | RMSE: %.4f | MAE: %.4f | P@5: %.4f | R@5: %.4f | F1@5: %.4f | NDCG@5: %.4f | Acc: %.1f%% | CSAT: %.1f%% | Watch: %.1f min | Lat: %.3f ms",
                modelName, rmse, mae, precisionAt5, recallAt5, f1At5, ndcgAt5,
                accuracy * 100.0, estimatedSatisfactionCsat, estimatedWatchTimeMin, avgRecommendLatencyMs);
    }
}
