package com.streamflix.model;

import java.util.Objects;

/**
 * Resultado de una recomendación generada por un motor de StreamFlix,
 * incluyendo puntaje predicho, nivel de confianza, explicación interpretable
 * y el nombre del motor emisor.
 */
public final class Recommendation {
    private final Movie movie;
    private final double predictedScore;
    private final double confidence;
    private final String explanation;
    private final String engineName;

    public Recommendation(
            Movie movie,
            double predictedScore,
            double confidence,
            String explanation,
            String engineName) {
        this.movie = Objects.requireNonNull(movie, "movie no puede ser null");
        this.predictedScore = predictedScore;
        this.confidence = Math.max(0.0, Math.min(1.0, confidence));
        this.explanation = Objects.requireNonNull(explanation, "explanation no puede ser null");
        this.engineName = Objects.requireNonNull(engineName, "engineName no puede ser null");
    }

    public Movie getMovie() {
        return movie;
    }

    public double getPredictedScore() {
        return predictedScore;
    }

    public double getConfidence() {
        return confidence;
    }

    public String getExplanation() {
        return explanation;
    }

    public String getEngineName() {
        return engineName;
    }

    @Override
    public String toString() {
        return String.format("[%.2f ★ | conf %.0f%%] %s (%s/%s) — %s",
                predictedScore, confidence * 100.0,
                movie.getTitle(), movie.getPrimaryGenre(), movie.getSubGenre(), explanation);
    }
}
