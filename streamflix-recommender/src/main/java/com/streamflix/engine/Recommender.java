package com.streamflix.engine;

import com.streamflix.model.Interaction;
import com.streamflix.model.Movie;
import com.streamflix.model.Recommendation;
import com.streamflix.model.User;

import java.util.List;
import java.util.Set;

/**
 * Contrato común para todos los motores de recomendación de StreamFlix.
 * Permite entrenamiento supervisado, predicción de calificación (1.0..5.0)
 * y generación de ranking Top-K sobre películas no vistas.
 */
public interface Recommender {

    /**
     * @return Nombre legible del modelo o motor de recomendación.
     */
    String getName();

    /**
     * Entrena el modelo utilizando exclusivamente el subconjunto de interacciones de entrenamiento.
     */
    void train(List<User> users, List<Movie> movies, List<Interaction> trainInteractions);

    /**
     * Predice la calificación esperada (en escala 1.0..5.0) que el usuario asignaría a la película.
     */
    double predictRating(User user, Movie movie);

    /**
     * Genera las mejores {@code topK} recomendaciones del catálogo excluyendo las películas ya vistas.
     */
    List<Recommendation> recommend(User user, List<Movie> catalog, Set<Integer> seenMovieIds, int topK);
}
