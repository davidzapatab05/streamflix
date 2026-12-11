import json
import os
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
import matplotlib.patches as mpatches
from matplotlib.patches import FancyBboxPatch, FancyArrowPatch
import numpy as np

# Load real benchmark results
RESULTS_PATH = r"c:\Users\David Zapata\Desktop\proyecto\streamflix-recommender\output\benchmark_results.json"
OUT_DIR = r"c:\Users\David Zapata\Desktop\proyecto\diagrams"
os.makedirs(OUT_DIR, exist_ok=True)

with open(RESULTS_PATH, "r", encoding="utf-8") as f:
    data = json.load(f)

plt.rcParams['font.family'] = 'DejaVu Sans'
plt.rcParams['axes.edgecolor'] = '#CBD5E1'
plt.rcParams['axes.linewidth'] = 0.8

# Color palette (SENATI institutional blue + clean engineering accents)
SENATI_BLUE = '#003399'
DARK_SLATE = '#0F172A'
MED_SLATE = '#334155'
LIGHT_BG = '#F8FAFC'
ACCENT_BLUE = '#0284C7'
ACCENT_TEAL = '#0D9488'
ACCENT_AMBER = '#D97706'
ACCENT_GREEN = '#16A34A'
ACCENT_RED = '#DC2626'
BORDER_GRAY = '#94A3B8'


def draw_box(ax, x, y, w, h, title, subtitle="", facecolor='#FFFFFF', edgecolor=SENATI_BLUE,
             title_color=DARK_SLATE, sub_color=MED_SLATE, title_size=9.5, sub_size=7.5, lw=1.4):
    box = FancyBboxPatch(
        (x, y), w, h,
        boxstyle="round,pad=0.004,rounding_size=0.014",
        facecolor=facecolor, edgecolor=edgecolor, linewidth=lw, zorder=3
    )
    ax.add_patch(box)
    if subtitle:
        ax.text(x + w / 2, y + h * 0.67, title, ha='center', va='center',
                fontsize=title_size, fontweight='bold', color=title_color, zorder=4)
        ax.text(x + w / 2, y + h * 0.30, subtitle, ha='center', va='center',
                fontsize=sub_size, color=sub_color, zorder=4)
    else:
        ax.text(x + w / 2, y + h / 2, title, ha='center', va='center',
                fontsize=title_size, fontweight='bold', color=title_color, zorder=4)


def draw_arrow(ax, x1, y1, x2, y2, color=MED_SLATE, lw=1.5):
    arrow = FancyArrowPatch(
        (x1, y1), (x2, y2),
        arrowstyle='-|>,head_length=6,head_width=3.5',
        color=color, linewidth=lw, zorder=5
    )
    ax.add_patch(arrow)


# ==============================================================================
# DIAGRAM 1: Arquitectura del Sistema de Recomendacion Hibrido StreamFlix IA
# ==============================================================================
def create_diagram_1():
    fig, ax = plt.subplots(figsize=(12, 7.2), dpi=300)
    ax.set_xlim(0, 1)
    ax.set_ylim(0, 1)
    ax.axis('off')
    fig.patch.set_facecolor('white')

    # Header banner
    header = FancyBboxPatch((0.02, 0.90), 0.96, 0.08, boxstyle="round,pad=0.005,rounding_size=0.012",
                            facecolor=SENATI_BLUE, edgecolor=SENATI_BLUE, zorder=2)
    ax.add_patch(header)
    ax.text(0.50, 0.953, "ARQUITECTURA DEL SISTEMA DE RECOMENDACIÓN HÍBRIDO — STREAMFLIX IA (JAVA 17/21)",
            ha='center', va='center', fontsize=11.5, fontweight='bold', color='white', zorder=3)
    ax.text(0.50, 0.920, "Pipeline End-to-End: Ingesta de Datos → Feature Engineering → Motores IA → Fusión Híbrida Recursiva → Validación 5-Fold",
            ha='center', va='center', fontsize=8.5, color='#DBEAFE', zorder=3)

    # Layer 1: Data Sources (top)
    ax.text(0.03, 0.873, "1. CAPA DE DATOS Y TELEMETRÍA", fontsize=8.3, fontweight='bold', color=SENATI_BLUE)
    draw_box(ax, 0.03, 0.768, 0.215, 0.092, "Perfiles de Usuarios", "50 usuarios | 6 segmentos\nEdad, géneros, idioma", '#EFF6FF', ACCENT_BLUE)
    draw_box(ax, 0.27, 0.768, 0.215, 0.092, "Catálogo de Películas", "60 títulos | 6 géneros\n12 subgéneros, director, tags", '#EFF6FF', ACCENT_BLUE)
    draw_box(ax, 0.51, 0.768, 0.215, 0.092, "Historial de Interacciones", "1,088 eventos | Rating 1-5\nCompletitud (r=0.9660)", '#EFF6FF', ACCENT_BLUE)
    draw_box(ax, 0.75, 0.768, 0.22, 0.092, "Taxonomía Recursiva", "Árbol GenreNode (3 niveles)\nMacro → Género → Subgénero", '#EFF6FF', ACCENT_BLUE)

    # Layer 2: Preprocessing & Feature Store
    ax.text(0.03, 0.722, "2. PREPROCESAMIENTO, EDA Y FEATURE STORE", fontsize=8.3, fontweight='bold', color=SENATI_BLUE)
    draw_box(ax, 0.03, 0.625, 0.94, 0.082,
             "ExploratoryAnalyzer & Feature Engineering (Java)",
             "Matriz Usuario-Ítem (Cosine/Pearson)  |  Vectores de Contenido (Género, Subgénero, Director, Década, Tags)  |  Atributos Discretizados ID3  |  Grafo de Similitud",
             '#F1F5F9', MED_SLATE, title_size=9.5, sub_size=7.7)

    for cx in [0.137, 0.377, 0.617, 0.86]:
        draw_arrow(ax, cx, 0.764, cx, 0.713, ACCENT_BLUE)

    # Layer 3: AI/ML Engines
    ax.text(0.03, 0.580, "3. MOTORES DE INTELIGENCIA ARTIFICIAL Y RECURSIVIDAD", fontsize=8.3, fontweight='bold', color=SENATI_BLUE)
    draw_box(ax, 0.03, 0.425, 0.215, 0.140,
             "Filtrado Colaborativo\n(Peso: 45%)",
             "User-User k-NN (k=10)\nSimilitud Coseno + Pearson\nRMSE: 0.7020 | P@5: 0.2238",
             '#ECFDF5', ACCENT_TEAL, title_size=9.0, sub_size=7.3)
    draw_box(ax, 0.27, 0.425, 0.215, 0.140,
             "Basado en Contenido\n(Peso: 30%)",
             "Perfil Vectorial + Coseno\nGénero, Director, Tags\nRMSE: 0.8033 | P@5: 0.2712",
             '#ECFDF5', ACCENT_TEAL, title_size=9.0, sub_size=7.3)
    draw_box(ax, 0.51, 0.425, 0.215, 0.140,
             "Árbol de Decisión ID3\n(Peso: 25%)",
             "Entropía Shannon & IG\nPoda: maxDepth=5\nAcc: 91.08% | RMSE: 0.4257",
             '#FEF3C7', ACCENT_AMBER, title_size=9.0, sub_size=7.3)
    draw_box(ax, 0.75, 0.425, 0.22, 0.140,
             "Módulo Recursivo\n(Optimizado)",
             "DFS Taxonomía + Cold-Start\nMergeSort Recursivo O(n log n)\nMemoización: -93.9% llamadas",
             '#F3E8FF', '#7C3AED', title_size=9.0, sub_size=7.3)

    for cx in [0.137, 0.377, 0.617, 0.86]:
        draw_arrow(ax, cx, 0.621, cx, 0.571, MED_SLATE)

    # Layer 4: Hybrid Fusion & Ranking
    ax.text(0.03, 0.378, "4. FUSIÓN HÍBRIDA, RANKING Y VALIDACIÓN", fontsize=8.3, fontweight='bold', color=SENATI_BLUE)
    draw_box(ax, 0.03, 0.250, 0.45, 0.112,
             "HybridRecommender (Fusión Ponderada + Ranking)",
             "Score = 0.45·CF + 0.30·CB + 0.25·DT  |  Ordenamiento: recursiveMergeSort()\nFallback recursivo en GenreNode para usuarios nuevos (Cold-Start)",
             '#DBEAFE', SENATI_BLUE, title_size=9.2, sub_size=7.5, lw=1.8)
    draw_box(ax, 0.52, 0.250, 0.45, 0.112,
             "CrossValidator (Validación Cruzada 5-Fold)",
             "RMSE: 0.5950 (-44.0%) | P@5: 0.2768 (+327.8%) | NDCG@5: 0.4399 (+343.0%)\nLatencia: 0.79 ms/consulta | Pruebas automatizadas: 8/8 PASS",
             '#DCFCE7', ACCENT_GREEN, title_size=9.2, sub_size=7.5, lw=1.8)

    for cx, tx in [(0.137, 0.18), (0.377, 0.28), (0.617, 0.37), (0.86, 0.44)]:
        draw_arrow(ax, cx, 0.421, tx, 0.368, SENATI_BLUE)
    draw_arrow(ax, 0.484, 0.306, 0.516, 0.306, ACCENT_GREEN, lw=1.8)

    # Layer 5: Delivery & Business Impact
    ax.text(0.03, 0.203, "5. DESPLIEGUE EN PRODUCCIÓN Y MEDICIÓN DE IMPACTO (15M+ SUSCRIPTORES)", fontsize=8.3, fontweight='bold', color=SENATI_BLUE)
    draw_box(ax, 0.03, 0.055, 0.295, 0.132,
             "API REST & Microservicios",
             "Java Spring Boot / JVM 21\nRedis Cache (Top-N) + Kafka\nPostgreSQL + Feature Store",
             '#F8FAFC', DARK_SLATE, title_size=9.0, sub_size=7.4)
    draw_box(ax, 0.352, 0.055, 0.295, 0.132,
             "App StreamFlix (Web / TV / Móvil)",
             "Carruseles personalizados Top-K\nExplicabilidad por recomendación\nRegistro de telemetría en tiempo real",
             '#F8FAFC', DARK_SLATE, title_size=9.0, sub_size=7.4)
    draw_box(ax, 0.675, 0.055, 0.295, 0.132,
             "Monitoreo CSAT / NPS & A/B Test",
             "CSAT estimado: 84.17% (+22.74 pp)\nVisualización: 104.26 min (+21.07 min)\nReentrenamiento continuo (MLOps)",
             '#FEF2F2', ACCENT_RED, title_size=9.0, sub_size=7.4)

    draw_arrow(ax, 0.255, 0.246, 0.177, 0.193, DARK_SLATE)
    draw_arrow(ax, 0.745, 0.246, 0.822, 0.193, DARK_SLATE)
    draw_arrow(ax, 0.329, 0.121, 0.348, 0.121, DARK_SLATE)
    draw_arrow(ax, 0.651, 0.121, 0.671, 0.121, DARK_SLATE)

    # Footer note
    ax.text(0.50, 0.018, "Fuente: Elaboración propia — Implementación verificada en Java 21 (StreamFlix AI Recommender) | SENATI CFP Piura",
            ha='center', va='center', fontsize=7.5, style='italic', color='#64748B')

    plt.tight_layout(pad=0.3)
    plt.savefig(os.path.join(OUT_DIR, "diagrama_1_arquitectura_streamflix.png"), dpi=300, bbox_inches='tight', facecolor='white')
    plt.close()


# ==============================================================================
# DIAGRAM 2: Arbol de Decision ID3 (Feature Importance) & Recursion Benchmark
# ==============================================================================
def create_diagram_2():
    fig = plt.figure(figsize=(12, 6.2), dpi=300)
    fig.patch.set_facecolor('white')
    fig.suptitle("ÁRBOL DE DECISIÓN ID3 (GANANCIA DE INFORMACIÓN) Y OPTIMIZACIÓN RECURSIVA",
                 fontsize=12.5, fontweight='bold', color=SENATI_BLUE, y=0.98)

    gs = fig.add_gridspec(2, 2, width_ratios=[1.25, 1.0], height_ratios=[1.15, 1.0], wspace=0.28, hspace=0.38)

    # Panel A (Top-Left): Simplified Decision Tree visual
    ax_tree = fig.add_subplot(gs[0, 0])
    ax_tree.set_xlim(0, 1)
    ax_tree.set_ylim(0, 1)
    ax_tree.axis('off')
    ax_tree.set_title("Estructura del Árbol de Decisión (ID3 / Entropía de Shannon)", fontsize=9.8, fontweight='bold', color=DARK_SLATE, pad=6)

    # Root
    draw_box(ax_tree, 0.31, 0.77, 0.38, 0.20, "RAÍZ: genreMatch", "IG Relativa: 88.39%", '#DBEAFE', SENATI_BLUE, title_size=8.8, sub_size=7.5)
    # Level 1
    draw_box(ax_tree, 0.04, 0.42, 0.38, 0.20, "movieQuality", "IG Relativa: 4.20%", '#FEF3C7', ACCENT_AMBER, title_size=8.5, sub_size=7.2)
    draw_box(ax_tree, 0.58, 0.42, 0.38, 0.20, "decadeAffinity", "IG Relativa: 2.21%", '#FEF3C7', ACCENT_AMBER, title_size=8.5, sub_size=7.2)
    # Leaves
    draw_box(ax_tree, 0.01, 0.04, 0.21, 0.22, "RECOMENDAR", "P ≥ 0.85\n(Alta afinidad)", '#DCFCE7', ACCENT_GREEN, title_size=7.8, sub_size=6.8)
    draw_box(ax_tree, 0.24, 0.04, 0.21, 0.22, "EVALUAR", "directorAffinity\n(P ≈ 0.55)", '#E0F2FE', ACCENT_BLUE, title_size=7.8, sub_size=6.8)
    draw_box(ax_tree, 0.55, 0.04, 0.20, 0.22, "EVALUAR", "subGenreMatch\n(P ≈ 0.40)", '#E0F2FE', ACCENT_BLUE, title_size=7.8, sub_size=6.8)
    draw_box(ax_tree, 0.77, 0.04, 0.22, 0.22, "NO RECOMENDAR", "P ≤ 0.15\n(Baja afinidad)", '#FEE2E2', ACCENT_RED, title_size=7.4, sub_size=6.8)

    draw_arrow(ax_tree, 0.42, 0.77, 0.23, 0.63, ACCENT_GREEN)
    ax_tree.text(0.24, 0.71, "EXACT", fontsize=7.5, fontweight='bold', color=ACCENT_GREEN)
    draw_arrow(ax_tree, 0.58, 0.77, 0.77, 0.63, ACCENT_RED)
    ax_tree.text(0.71, 0.71, "NONE", fontsize=7.5, fontweight='bold', color=ACCENT_RED)

    draw_arrow(ax_tree, 0.18, 0.42, 0.115, 0.27, ACCENT_GREEN)
    ax_tree.text(0.06, 0.33, "HIGH", fontsize=7, color=MED_SLATE, fontweight='bold')
    draw_arrow(ax_tree, 0.28, 0.42, 0.345, 0.27, ACCENT_BLUE)
    ax_tree.text(0.32, 0.33, "MED/LOW", fontsize=7, color=MED_SLATE, fontweight='bold')

    draw_arrow(ax_tree, 0.71, 0.42, 0.65, 0.27, ACCENT_BLUE)
    ax_tree.text(0.59, 0.33, "CLOSE", fontsize=7, color=MED_SLATE, fontweight='bold')
    draw_arrow(ax_tree, 0.82, 0.42, 0.88, 0.27, ACCENT_RED)
    ax_tree.text(0.86, 0.33, "FAR", fontsize=7, color=MED_SLATE, fontweight='bold')

    # Panel B (Bottom-Left): Feature Importance bar chart (real data)
    ax_fi = fig.add_subplot(gs[1, 0])
    fi = data["featureImportances"]
    labels_map = {
        "genreMatch": "Coincidencia Género",
        "movieQuality": "Calidad Película",
        "decadeAffinity": "Afinidad Década",
        "directorAffinity": "Afinidad Director",
        "durationFit": "Ajuste Duración",
        "subGenreMatch": "Coincidencia Subgénero",
        "userEngagement": "Compromiso Usuario"
    }
    items = sorted(fi.items(), key=lambda kv: kv[1])
    y_labels = [labels_map.get(k, k) for k, _ in items]
    vals = [v * 100.0 for _, v in items]
    colors_fi = [ACCENT_BLUE if v < 50 else SENATI_BLUE for v in vals]

    bars = ax_fi.barh(y_labels, vals, color=colors_fi, height=0.62, edgecolor='none')
    ax_fi.set_xlim(0, 105)
    ax_fi.set_xlabel("Importancia Normalizada por Ganancia de Información (%)", fontsize=8.5, color=DARK_SLATE)
    ax_fi.set_title("Relevancia de Características (Árbol ID3)", fontsize=9.8, fontweight='bold', color=DARK_SLATE, pad=6)
    ax_fi.grid(axis='x', linestyle='--', alpha=0.4)
    ax_fi.tick_params(axis='both', labelsize=8)
    for bar, val in zip(bars, vals):
        ax_fi.text(val + 1.5, bar.get_y() + bar.get_height() / 2, f"{val:.2f}%",
                   va='center', fontsize=8, fontweight='bold', color=DARK_SLATE)

    # Panel C (Top-Right): Recursion Calls comparison (Naive vs Memoized)
    ax_calls = fig.add_subplot(gs[0, 1])
    rec = data["recursionBenchmark"]
    methods = ["Recursión\nIngenua (DFS)", "Recursión con\nMemoización"]
    calls = [rec["naiveCalls"], rec["memoizedCalls"]]
    bars_c = ax_calls.bar(methods, calls, color=[ACCENT_RED, ACCENT_GREEN], width=0.52)
    ax_calls.set_ylim(0, max(calls) * 1.22)
    ax_calls.set_ylabel("Número de Llamadas Recursivas", fontsize=8.5, color=DARK_SLATE)
    ax_calls.set_title(f"Reducción de Llamadas Recursivas (-{rec['callReductionPercent']:.2f}%)", fontsize=9.8, fontweight='bold', color=DARK_SLATE, pad=6)
    ax_calls.grid(axis='y', linestyle='--', alpha=0.4)
    ax_calls.tick_params(axis='both', labelsize=8.5)
    for bar, val in zip(bars_c, calls):
        ax_calls.text(bar.get_x() + bar.get_width() / 2, val + max(calls) * 0.04, f"{val:,}",
                      ha='center', fontsize=9.5, fontweight='bold', color=DARK_SLATE)

    # Panel D (Bottom-Right): Execution Time comparison (ms)
    ax_time = fig.add_subplot(gs[1, 1])
    times = [rec["naiveTimeMs"], rec["memoizedTimeMs"]]
    bars_t = ax_time.bar(methods, times, color=[ACCENT_AMBER, ACCENT_TEAL], width=0.52)
    ax_time.set_ylim(0, max(times) * 1.25)
    ax_time.set_ylabel("Tiempo de Ejecución (ms)", fontsize=8.5, color=DARK_SLATE)
    ax_time.set_title(f"Aceleración con Memoización ({rec['speedupFactor']:.2f}x más rápido)", fontsize=9.8, fontweight='bold', color=DARK_SLATE, pad=6)
    ax_time.grid(axis='y', linestyle='--', alpha=0.4)
    ax_time.tick_params(axis='both', labelsize=8.5)
    for bar, val in zip(bars_t, times):
        ax_time.text(bar.get_x() + bar.get_width() / 2, val + max(times) * 0.04, f"{val:.3f} ms",
                     ha='center', fontsize=9.5, fontweight='bold', color=DARK_SLATE)

    fig.text(0.5, 0.01, "Fuente: Resultados reales de ejecución en Java 21 (DecisionTreeClassifier y RecursiveRecommenderUtils) | Profundidad máxima grafo = 5",
             ha='center', fontsize=7.5, style='italic', color='#64748B')

    plt.subplots_adjust(top=0.89, bottom=0.09, left=0.08, right=0.97)
    plt.savefig(os.path.join(OUT_DIR, "diagrama_2_arbol_decision_recursividad.png"), dpi=300, bbox_inches='tight', facecolor='white')
    plt.close()


# ==============================================================================
# DIAGRAM 3: Benchmark 5-Fold Cross-Validation & Business Impact
# ==============================================================================
def create_diagram_3():
    models = data["crossValidation5Fold"]
    short_names = [
        "Baseline\nStreamFlix",
        "Filtrado\nColaborativo",
        "Basado en\nContenido",
        "Árbol de\nDecisión ID3",
        "Híbrido\nStreamFlix IA"
    ]

    rmse = [m["rmse"] for m in models]
    mae = [m["mae"] for m in models]
    p5 = [m["precisionAt5"] for m in models]
    r5 = [m["recallAt5"] for m in models]
    f1 = [m["f1At5"] for m in models]
    ndcg = [m["ndcgAt5"] for m in models]
    csat = [m["estimatedSatisfactionCsat"] for m in models]
    watch = [m["estimatedWatchTimeMin"] for m in models]
    latency = [m["avgRecommendLatencyMs"] for m in models]

    fig, axes = plt.subplots(2, 2, figsize=(12.2, 7.6), dpi=300)
    fig.patch.set_facecolor('white')
    fig.suptitle("EVALUACIÓN COMPARATIVA: VALIDACIÓN CRUZADA 5-FOLD E IMPACTO EN STREAMFLIX",
                 fontsize=12.5, fontweight='bold', color=SENATI_BLUE, y=0.98)

    x = np.arange(len(short_names))
    w = 0.35

    # 1. RMSE & MAE (lower is better)
    ax = axes[0, 0]
    b1 = ax.bar(x - w / 2, rmse, w, label='RMSE', color=SENATI_BLUE)
    b2 = ax.bar(x + w / 2, mae, w, label='MAE', color=ACCENT_BLUE)
    ax.set_title("Error Predictivo (Menor es Mejor)", fontsize=10, fontweight='bold', color=DARK_SLATE)
    ax.set_xticks(x)
    ax.set_xticklabels(short_names, fontsize=8)
    ax.set_ylim(0, 1.25)
    ax.set_ylabel("Error en Escala 1-5", fontsize=8.5)
    ax.grid(axis='y', linestyle='--', alpha=0.4)
    ax.legend(fontsize=8, frameon=True)
    for bar in b1:
        ax.text(bar.get_x() + bar.get_width() / 2, bar.get_height() + 0.025, f"{bar.get_height():.2f}", ha='center', fontsize=7.2, fontweight='bold')
    for bar in b2:
        ax.text(bar.get_x() + bar.get_width() / 2, bar.get_height() + 0.025, f"{bar.get_height():.2f}", ha='center', fontsize=7.2)

    # 2. Ranking Top-5 Metrics (higher is better)
    ax = axes[0, 1]
    w4 = 0.20
    ax.bar(x - 1.5 * w4, p5, w4, label='Precision@5', color=SENATI_BLUE)
    ax.bar(x - 0.5 * w4, r5, w4, label='Recall@5', color=ACCENT_TEAL)
    ax.bar(x + 0.5 * w4, f1, w4, label='F1@5', color=ACCENT_AMBER)
    ax.bar(x + 1.5 * w4, ndcg, w4, label='NDCG@5', color=ACCENT_GREEN)
    ax.set_title("Calidad de Ranking Top-5 (Mayor es Mejor)", fontsize=10, fontweight='bold', color=DARK_SLATE)
    ax.set_xticks(x)
    ax.set_xticklabels(short_names, fontsize=8)
    ax.set_ylim(0, 0.72)
    ax.set_ylabel("Puntaje (0.0 - 1.0)", fontsize=8.5)
    ax.grid(axis='y', linestyle='--', alpha=0.4)
    ax.legend(fontsize=7.5, ncol=2, loc='upper left', frameon=True)

    # 3. Business Impact: CSAT & Watch Time
    ax = axes[1, 0]
    ax2 = ax.twinx()
    b_csat = ax.bar(x - w / 2, csat, w, label='Satisfacción CSAT (%)', color=ACCENT_GREEN, alpha=0.9)
    b_wt = ax2.bar(x + w / 2, watch, w, label='Visualización (min/sesión)', color=ACCENT_AMBER, alpha=0.9)
    ax.set_title("Impacto en Negocio: Satisfacción y Tiempo de Visualización", fontsize=10, fontweight='bold', color=DARK_SLATE)
    ax.set_xticks(x)
    ax.set_xticklabels(short_names, fontsize=8)
    ax.set_ylim(0, 105)
    ax2.set_ylim(0, 130)
    ax.set_ylabel("Satisfacción CSAT (%)", fontsize=8.5, color=ACCENT_GREEN)
    ax2.set_ylabel("Tiempo (min/sesión)", fontsize=8.5, color=ACCENT_AMBER)
    ax.grid(axis='y', linestyle='--', alpha=0.4)
    for bar in b_csat:
        ax.text(bar.get_x() + bar.get_width() / 2 - 0.04, bar.get_height() + 1.8, f"{bar.get_height():.1f}%", ha='center', fontsize=6.5, fontweight='bold', color=ACCENT_GREEN)
    for bar in b_wt:
        ax2.text(bar.get_x() + bar.get_width() / 2 + 0.04, bar.get_height() + 2.2, f"{bar.get_height():.0f}m", ha='center', fontsize=6.5, fontweight='bold', color=ACCENT_AMBER)
    lines1, labels1 = ax.get_legend_handles_labels()
    lines2, labels2 = ax2.get_legend_handles_labels()
    ax.legend(lines1 + lines2, labels1 + labels2, fontsize=7.5, loc='upper left', frameon=True)

    # 4. Inference Latency (ms)
    ax = axes[1, 1]
    colors_lat = ['#94A3B8', ACCENT_BLUE, ACCENT_TEAL, ACCENT_GREEN, SENATI_BLUE]
    b_lat = ax.bar(short_names, latency, color=colors_lat, width=0.52)
    ax.set_title("Latencia Promedio por Recomendación (ms)", fontsize=10, fontweight='bold', color=DARK_SLATE)
    ax.set_ylim(0, max(latency) * 1.28)
    ax.set_ylabel("Milisegundos (ms)", fontsize=8.5)
    ax.tick_params(axis='x', labelsize=8)
    ax.grid(axis='y', linestyle='--', alpha=0.4)
    ax.axhline(1.0, color=ACCENT_RED, linestyle=':', linewidth=1.2, label='Umbral SLA (< 1.0 ms)')
    ax.legend(fontsize=7.8, loc='upper left')
    for bar, val in zip(b_lat, latency):
        ax.text(bar.get_x() + bar.get_width() / 2, val + 0.025, f"{val:.3f} ms", ha='center', fontsize=8, fontweight='bold', color=DARK_SLATE)

    fig.text(0.5, 0.01, "Fuente: Benchmark 5-Fold Cross-Validation ejecutado en Java 21 sobre 1,088 interacciones sintéticas (Seed=42) | Windows 11",
             ha='center', fontsize=7.5, style='italic', color='#64748B')

    plt.subplots_adjust(top=0.90, bottom=0.09, left=0.07, right=0.94, wspace=0.25, hspace=0.35)
    plt.savefig(os.path.join(OUT_DIR, "diagrama_3_metricas_cross_validation.png"), dpi=300, bbox_inches='tight', facecolor='white')
    plt.close()


if __name__ == "__main__":
    create_diagram_1()
    create_diagram_2()
    create_diagram_3()
    print("All 3 diagrams generated successfully in:", OUT_DIR)
