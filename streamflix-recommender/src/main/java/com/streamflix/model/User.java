package com.streamflix.model;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Representa un perfil de usuario en la plataforma StreamFlix con preferencias
 * declaradas, segmento demográfico y hábito promedio de visualización.
 */
public final class User {
    private final int id;
    private final String name;
    private final String ageGroup;
    private final List<String> preferredGenres;
    private final int preferredDecade;
    private final String languagePreference;
    private final double avgWatchMinutes;

    public User(
            int id,
            String name,
            String ageGroup,
            List<String> preferredGenres,
            int preferredDecade,
            String languagePreference,
            double avgWatchMinutes) {
        this.id = id;
        this.name = Objects.requireNonNull(name, "name no puede ser null");
        this.ageGroup = Objects.requireNonNull(ageGroup, "ageGroup no puede ser null");
        this.preferredGenres = preferredGenres == null
                ? List.of()
                : Collections.unmodifiableList(List.copyOf(preferredGenres));
        this.preferredDecade = preferredDecade;
        this.languagePreference = Objects.requireNonNull(languagePreference, "languagePreference no puede ser null");
        this.avgWatchMinutes = avgWatchMinutes;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAgeGroup() {
        return ageGroup;
    }

    public List<String> getPreferredGenres() {
        return preferredGenres;
    }

    public int getPreferredDecade() {
        return preferredDecade;
    }

    public String getLanguagePreference() {
        return languagePreference;
    }

    public double getAvgWatchMinutes() {
        return avgWatchMinutes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User user)) return false;
        return id == user.id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return String.format("User#%d %s (%s) | Géneros: %s | Década: %ds | Idioma: %s",
                id, name, ageGroup, preferredGenres, preferredDecade, languagePreference);
    }
}
