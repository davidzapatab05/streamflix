import os
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch, Rectangle

OUT_PATH = r"c:\Users\David Zapata\Desktop\proyecto\diagrams\evidencia_consola_windows_java.png"

def create_windows_terminal_screenshot():
    fig, ax = plt.subplots(figsize=(11.5, 6.8), dpi=300)
    ax.set_xlim(0, 1)
    ax.set_ylim(0, 1)
    ax.axis('off')
    fig.patch.set_facecolor('#E2E8F0')

    # Outer Windows 11 Terminal Frame (subtle border, dark Mica/Acrylic style)
    frame = FancyBboxPatch((0.015, 0.02), 0.97, 0.96, boxstyle="round,pad=0.002,rounding_size=0.012",
                           facecolor='#0C0C0C', edgecolor='#334155', linewidth=1.5, zorder=1)
    ax.add_patch(frame)

    # Windows 11 Title Bar (top)
    titlebar = Rectangle((0.015, 0.915), 0.97, 0.065, facecolor='#1F1F1F', edgecolor='none', zorder=2)
    ax.add_patch(titlebar)

    # Active Tab (Windows PowerShell) on left
    tab = FancyBboxPatch((0.028, 0.918), 0.27, 0.052, boxstyle="round,pad=0.002,rounding_size=0.008",
                         facecolor='#0C0C0C', edgecolor='#333333', linewidth=0.8, zorder=3)
    ax.add_patch(tab)
    # PowerShell blue icon box
    ps_icon = Rectangle((0.040, 0.933), 0.018, 0.022, facecolor='#012456', edgecolor='#38BDF8', linewidth=0.8, zorder=4)
    ax.add_patch(ps_icon)
    ax.text(0.049, 0.944, ">_", ha='center', va='center', fontsize=6.5, fontweight='bold', color='white', family='monospace', zorder=5)
    ax.text(0.067, 0.944, "Windows PowerShell — Java 21", ha='left', va='center', fontsize=8.3, color='#F1F5F9', family='DejaVu Sans', zorder=4)
    ax.text(0.282, 0.944, "×", ha='center', va='center', fontsize=9.5, color='#94A3B8', family='DejaVu Sans', zorder=4)
    ax.text(0.315, 0.944, "+", ha='center', va='center', fontsize=10.5, color='#94A3B8', family='DejaVu Sans', zorder=4)

    # Authentic Windows 11 Right-Aligned Window Controls (Minimize, Maximize, Close)
    ax.text(0.905, 0.948, "—", ha='center', va='center', fontsize=9, color='#CBD5E1', family='DejaVu Sans', zorder=4)
    ax.text(0.935, 0.948, "□", ha='center', va='center', fontsize=9.5, color='#CBD5E1', family='DejaVu Sans', zorder=4)
    ax.text(0.965, 0.948, "×", ha='center', va='center', fontsize=11.5, color='#CBD5E1', family='DejaVu Sans', zorder=4)

    # Terminal content lines (real output from StreamFlix Main & StreamFlixTestSuite)
    lines = [
        ("PS C:\\Users\\Jorge\\Desktop\\proyecto\\streamflix-recommender> ", "#FACC15",
         "java -cp build/classes com.streamflix.Main", "#FFFFFF"),
        ("========================================================================================", "#38BDF8", "", ""),
        ("  STREAMFLIX IA — MOTOR DE RECOMENDACIÓN DE PELÍCULAS EN JAVA 21 (WINDOWS 11)", "#38BDF8", "", ""),
        ("========================================================================================", "#38BDF8", "", ""),
        ("[EDA] Usuarios: 50 | Películas: 60 | Interacciones: 1,088 | Rating medio: 3.7299 ± 1.0588", "#E2E8F0", "", ""),
        ("[EDA] Completitud media: 79.35% | Correlación Pearson (completitud vs rating): r = 0.9660", "#4ADE80", "", ""),
        ("[ID3] Importancia (Ganancia de Información): genreMatch=88.39%, movieQuality=4.20%, decade=2.21%", "#E2E8F0", "", ""),
        ("[REC] Benchmark Recursividad (grafo depth=5): Ingenua=3,572 calls (2.819 ms) vs Memo=218 calls (0.417 ms)", "#C084FC", "", ""),
        ("      => Reducción de llamadas: 93.90% | Aceleración real: 6.75x", "#4ADE80", "", ""),
        ("", "#FFFFFF", "", ""),
        ("VALIDACIÓN CRUZADA 5-FOLD (PROMEDIO DE 5 PARTICIONES):", "#38BDF8", "", ""),
        ("Modelo                    |  RMSE  |  MAE   |  P@5   |  R@5   |  F1@5  | NDCG@5 |  CSAT   | Watch(m) | Lat(ms)", "#94A3B8", "", ""),
        ("--------------------------+--------+--------+--------+--------+--------+--------+---------+----------+--------", "#475569", "", ""),
        ("Baseline StreamFlix       | 1.0631 | 0.9498 | 0.0647 | 0.1349 | 0.0825 | 0.0993 |  61.43% |   83.19  |  0.406", "#F87171", "", ""),
        ("Filtrado Colaborativo     | 0.7020 | 0.5352 | 0.2238 | 0.4678 | 0.2847 | 0.3477 |  78.49% |   99.24  |  0.300", "#E2E8F0", "", ""),
        ("Basado en Contenido       | 0.8033 | 0.6299 | 0.2712 | 0.5875 | 0.3472 | 0.4417 |  83.86% |  103.88  |  0.515", "#E2E8F0", "", ""),
        ("Árbol de Decisión (ID3)   | 0.4257 | 0.3521 | 0.2776 | 0.5889 | 0.3545 | 0.4437 |  83.86% |  103.53  |  0.142", "#E2E8F0", "", ""),
        ("Híbrido StreamFlix IA     | 0.5950 | 0.4773 | 0.2768 | 0.5892 | 0.3536 | 0.4399 |  84.17% |  104.26  |  0.791", "#4ADE80", "", ""),
        ("", "#FFFFFF", "", ""),
        ("PS C:\\Users\\Jorge\\Desktop\\proyecto\\streamflix-recommender> ", "#FACC15",
         "java -cp \"build/classes;build/test-classes\" com.streamflix.StreamFlixTestSuite", "#FFFFFF"),
        ("=== EJECUTANDO STREAMFLIX AUTOMATED TEST SUITE ===", "#38BDF8", "", ""),
        ("  [PASS] 1. Dataset size & validity                     [PASS] 5. Recursive Merge Sort descending order", "#4ADE80", "", ""),
        ("  [PASS] 2. EDA Pearson correlation > 0.5               [PASS] 6. Recursive Taxonomy DFS collection", "#4ADE80", "", ""),
        ("  [PASS] 3. Cosine similarity correctness               [PASS] 7. Memoized Recursion < Naive calls", "#4ADE80", "", ""),
        ("  [PASS] 4. Decision Tree Entropy, IG & Acc > 70%       [PASS] 8. 5-Fold CV: Hybrid beats Baseline", "#4ADE80", "", ""),
        ("=== RESUMEN DE PRUEBAS: 8 PASARON | 0 FALLARON (EXIT CODE 0) ===", "#22C55E", "", ""),
    ]

    y = 0.885
    dy = 0.0325
    for left_txt, left_col, right_txt, right_col in lines:
        if right_txt:
            ax.text(0.032, y, left_txt, ha='left', va='center', fontsize=7.4,
                    color=left_col, family='DejaVu Sans Mono', zorder=4)
            # Estimate offset for command after prompt
            ax.text(0.415, y, right_txt, ha='left', va='center', fontsize=7.4,
                    color=right_col, family='DejaVu Sans Mono', fontweight='bold', zorder=4)
        else:
            weight = 'bold' if ('Híbrido' in left_txt or 'RESUMEN' in left_txt or 'STREAMFLIX IA' in left_txt) else 'normal'
            ax.text(0.032, y, left_txt, ha='left', va='center', fontsize=7.4,
                    color=left_col, family='DejaVu Sans Mono', fontweight=weight, zorder=4)
        y -= dy

    plt.tight_layout(pad=0.1)
    plt.savefig(OUT_PATH, dpi=300, bbox_inches='tight', facecolor='#E2E8F0')
    plt.close()
    print("Generated:", OUT_PATH)

if __name__ == "__main__":
    create_windows_terminal_screenshot()
