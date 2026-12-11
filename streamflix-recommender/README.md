# StreamFlix AI/ML Movie Recommendation System

Sistema completo de recomendación de películas basado en Inteligencia Artificial y Machine Learning implementado en **Java 17+ puro** (cero dependencias externas en tiempo de ejecución).

## Arquitectura de Paquetes

```
src/main/java/com/streamflix/
├── Main.java                                   # Orquestador principal y exportador JSON/TXT
├── model/
│   ├── Movie.java                              # Metadatos de película y etiquetas semánticas
│   ├── User.java                               # Perfil demográfico y preferencias de usuario
│   ├── Interaction.java                        # Historial explícito (rating) e implícito (completionRate)
│   ├── GenreNode.java                          # Nodo de taxonomía jerárquica de géneros
│   └── Recommendation.java                     # Resultado interpretable de recomendación
├── data/
│   ├── SyntheticDatasetGenerator.java          # Generador determinista (seed=42): 60 películas, 50 usuarios, ~1,100 interacciones
│   └── ExploratoryAnalyzer.java                # Estadísticas EDA, correlación Pearson y co-ocurrencias
├── engine/
│   ├── Recommender.java                        # Contrato unificado de recomendación
│   ├── BaselinePopularityRecommender.java      # Motor actual no personalizado (popularidad global)
│   ├── CollaborativeFilteringRecommender.java  # User-User CF (Cosine + Pearson, k=10, centrado por media)
│   ├── ContentBasedRecommender.java            # Vectores ponderados de atributos + Similitud del Coseno
│   ├── DecisionTreeClassifier.java             # Árbol de Decisión ID3/C4.5 desde cero (Entropía Shannon & IG)
│   ├── RecursiveRecommenderUtils.java          # Taxonomía DFS, Merge Sort recursivo, Grafo Naive vs Memoizado
│   └── HybridRecommender.java                  # Ensamble Híbrido (0.45 CF + 0.30 Contenido + 0.25 ID3)
└── evaluation/
    ├── EvaluationResult.java                   # Métricas técnicas y KPIs de negocio
    └── CrossValidator.java                     # Validación Cruzada 5-Fold sobre los 5 motores
```

## Compilación y Ejecución Offline (`javac` / `java`)

Desde la carpeta `streamflix-recommender`:

### Windows (PowerShell)
```powershell
New-Item -ItemType Directory -Force -Path build/classes, build/test-classes | Out-Null

# 1. Compilar código fuente principal (Java 17, UTF-8)
$srcFiles = Get-ChildItem -Recurse -Filter *.java src/main/java | ForEach-Object { $_.FullName }
javac --release 17 -encoding UTF-8 -d build/classes $srcFiles

# 2. Ejecutar programa principal (genera output/benchmark_results.json y output/report_summary.txt)
java "-Dfile.encoding=UTF-8" -cp build/classes com.streamflix.Main

# 3. Compilar y ejecutar la suite de pruebas automatizadas
javac --release 17 -encoding UTF-8 -cp build/classes -d build/test-classes src/test/java/com/streamflix/StreamFlixTestSuite.java
java "-Dfile.encoding=UTF-8" -cp "build/classes;build/test-classes" com.streamflix.StreamFlixTestSuite
```

### Compilación con Maven (opcional)
```bash
mvn clean compile exec:java -Dexec.mainClass="com.streamflix.Main"
```

## Archivos de Salida Generados
- `output/benchmark_results.json`: métricas EDA, resultados 5-Fold CV de los 5 modelos, importancia de características ID3, benchmark de recursividad/memoización y recomendaciones de muestra.
- `output/report_summary.txt`: reporte textual completo con diagrama ASCII del Árbol de Decisión ID3.
