# StreamFlix — Sistema de Recomendación de Películas con IA (Java 21 + React + SQLite)

Proyecto Full-Stack desarrollado para **SENATI CFP Piura** (`PIAD-428 — Artificial Intelligence with Machine Learning in Java`).

## Arquitectura
- **Frontend (`streamflix-frontend/`):** React 19, TypeScript, Tailwind CSS v4 y componentes **shadcn/ui** (Radix UI) con **60 pósters oficiales** optimizados y carga con `<Skeleton />`.
- **Backend (`streamflix-recommender/`):** API REST nativa en **Java 21** con 5 motores de recomendación:
  - **Híbrido StreamFlix IA** (`0.45·CF + 0.30·CB + 0.25·ID3` + respaldo recursivo *Cold-Start* + `recursiveMergeSort`)
  - **Baseline Actual** (popularidad global)
  - **Filtrado Colaborativo User-User** (`k=10`, Coseno + Pearson)
  - **Filtrado Basado en Contenido** (perfil vectorial ponderado + Coseno)
  - **Árbol de Decisión ID3** (Entropía de Shannon + Ganancia de Información + poda)
- **Base de Datos (`SQLite 3`):** Tablas normalizadas `users`, `movies`, `interactions` y `favorites` con persistencia real.
- **Despliegue 24/7 (`Dockerfile` + `render.yaml` + `.github/workflows/keep-alive.yml`):** Contenedor Docker multi-etapa listo para **Render.com (Free Tier)** con cron automático cada 10 minutos en GitHub Actions.

## Ejecución local rápida (Windows 11)
- Doble clic en `iniciar_fullstack.bat` → abre `http://localhost:5173`.
