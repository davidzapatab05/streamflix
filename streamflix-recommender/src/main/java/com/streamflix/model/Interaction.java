package com.streamflix.model;

/**
 * Representa una interacción histórica usuario-película en StreamFlix,
 * incluyendo calificación explícita (1.0 a 5.0) y señales implícitas
 * (tasa de finalización, minutos vistos, indicador de "me gusta" y marca temporal).
 */
public final class Interaction {
    private final int userId;
    private final int movieId;
    private final double rating;
    private final double completionRate;
    private final int watchMinutes;
    private final boolean liked;
    private final int dayTimestamp;

    public Interaction(
            int userId,
            int movieId,
            double rating,
            double completionRate,
            int watchMinutes,
            boolean liked,
            int dayTimestamp) {
        if (rating < 1.0 || rating > 5.0) {
            throw new IllegalArgumentException("rating debe estar en [1.0, 5.0], recibido: " + rating);
        }
        if (completionRate < 0.0 || completionRate > 1.0) {
            throw new IllegalArgumentException("completionRate debe estar en [0.0, 1.0], recibido: " + completionRate);
        }
        this.userId = userId;
        this.movieId = movieId;
        this.rating = rating;
        this.completionRate = completionRate;
        this.watchMinutes = Math.max(0, watchMinutes);
        this.liked = liked;
        this.dayTimestamp = dayTimestamp;
    }

    public int getUserId() {
        return userId;
    }

    public int getMovieId() {
        return movieId;
    }

    public double getRating() {
        return rating;
    }

    public double getCompletionRate() {
        return completionRate;
    }

    public int getWatchMinutes() {
        return watchMinutes;
    }

    public boolean isLiked() {
        return liked;
    }

    public int getDayTimestamp() {
        return dayTimestamp;
    }

    @Override
    public String toString() {
        return String.format("Interaction[u=%d, m=%d, rating=%.1f, comp=%.2f, min=%d, liked=%s, day=%d]",
                userId, movieId, rating, completionRate, watchMinutes, liked, dayTimestamp);
    }
}
