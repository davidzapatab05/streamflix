package com.streamflix.model;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Representa una película dentro del catálogo de StreamFlix con metadatos
 * descriptivos, métricas globales y etiquetas semánticas para recomendación.
 */
public final class Movie {
    private final int id;
    private final String title;
    private final String primaryGenre;
    private final String subGenre;
    private final String director;
    private final int releaseYear;
    private final int durationMinutes;
    private final String ageRating;
    private final String language;
    private final double popularityScore;
    private final double averageRating;
    private final List<String> tags;

    public Movie(
            int id,
            String title,
            String primaryGenre,
            String subGenre,
            String director,
            int releaseYear,
            int durationMinutes,
            String ageRating,
            String language,
            double popularityScore,
            double averageRating,
            List<String> tags) {
        this.id = id;
        this.title = Objects.requireNonNull(title, "title no puede ser null");
        this.primaryGenre = Objects.requireNonNull(primaryGenre, "primaryGenre no puede ser null");
        this.subGenre = Objects.requireNonNull(subGenre, "subGenre no puede ser null");
        this.director = Objects.requireNonNull(director, "director no puede ser null");
        this.releaseYear = releaseYear;
        this.durationMinutes = durationMinutes;
        this.ageRating = Objects.requireNonNull(ageRating, "ageRating no puede ser null");
        this.language = Objects.requireNonNull(language, "language no puede ser null");
        this.popularityScore = popularityScore;
        this.averageRating = averageRating;
        this.tags = tags == null ? List.of() : Collections.unmodifiableList(List.copyOf(tags));
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getPrimaryGenre() {
        return primaryGenre;
    }

    public String getSubGenre() {
        return subGenre;
    }

    public String getDirector() {
        return director;
    }

    public int getReleaseYear() {
        return releaseYear;
    }

    public int getDecade() {
        return (releaseYear / 10) * 10;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public String getAgeRating() {
        return ageRating;
    }

    public String getLanguage() {
        return language;
    }

    public double getPopularityScore() {
        return popularityScore;
    }

    public double getAverageRating() {
        return averageRating;
    }

    public List<String> getTags() {
        return tags;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Movie movie)) return false;
        return id == movie.id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return String.format("%s (%d) [%s / %s] - Dir: %s | %d min | ★%.2f",
                title, releaseYear, primaryGenre, subGenre, director, durationMinutes, averageRating);
    }
}
