package com.streamflix.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Nodo de un árbol jerárquico de taxonomía de géneros cinematográficos
 * (Catálogo -> Macro-Categoría -> Género -> Subgénero -> Películas).
 * Se utiliza para recorridos DFS recursivos y expansión en escenarios de arranque en frío.
 */
public final class GenreNode {
    private final String name;
    private final List<GenreNode> children;
    private final List<Movie> movies;

    public GenreNode(String name) {
        this.name = Objects.requireNonNull(name, "name no puede ser null");
        this.children = new ArrayList<>();
        this.movies = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public List<GenreNode> getChildren() {
        return Collections.unmodifiableList(children);
    }

    public List<Movie> getMovies() {
        return Collections.unmodifiableList(movies);
    }

    public void addChild(GenreNode child) {
        Objects.requireNonNull(child, "child no puede ser null");
        this.children.add(child);
    }

    public GenreNode findOrCreateChild(String childName) {
        for (GenreNode child : children) {
            if (child.getName().equalsIgnoreCase(childName)) {
                return child;
            }
        }
        GenreNode created = new GenreNode(childName);
        children.add(created);
        return created;
    }

    public void addMovie(Movie movie) {
        Objects.requireNonNull(movie, "movie no puede ser null");
        this.movies.add(movie);
    }

    @Override
    public String toString() {
        return String.format("GenreNode[%s, children=%d, movies=%d]", name, children.size(), movies.size());
    }
}
