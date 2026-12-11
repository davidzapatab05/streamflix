/* StreamFlix IA — Cliente Web conectado en tiempo real al servidor Java 21 */

const state = {
  users: [],
  movies: [],
  movieById: new Map(),
  eda: null,
  featureImportances: {},
  decisionTreeAscii: "",
  recursionBenchmark: null,
  cvResults: [],
  activeUserId: 1,
  activeEngine: "hybrid",
  activeView: "home",
  activeTaxonomy: "Ciencia Ficción",
  recData: null,
  baselineTop5: [],
  hybridTop5: [],
  selectedMovieId: null,
};

const GENRE_THEMES = {
  "Ciencia Ficción": { bg1: "#071a33", bg2: "#020617", accent: "#38bdf8", accent2: "#818cf8", motif: "grid" },
  "Acción":          { bg1: "#3b0a0a", bg2: "#110608", accent: "#ef4444", accent2: "#f97316", motif: "slash" },
  "Drama":           { bg1: "#1e1b2e", bg2: "#0b0a12", accent: "#c084fc", accent2: "#f472b6", motif: "spotlight" },
  "Comedia":         { bg1: "#3a2505", bg2: "#140e04", accent: "#fbbf24", accent2: "#fb923c", motif: "sunburst" },
  "Terror":          { bg1: "#180b12", bg2: "#050507", accent: "#dc2626", accent2: "#991b1b", motif: "eclipse" },
  "Animación":       { bg1: "#062c2b", bg2: "#041218", accent: "#2dd4bf", accent2: "#38bdf8", motif: "stars" },
};

const FEATURE_LABELS = {
  genreMatch: "Coincidencia Género",
  movieQuality: "Calidad Película",
  decadeAffinity: "Afinidad Década",
  directorAffinity: "Afinidad Director",
  durationFit: "Ajuste Duración",
  subGenreMatch: "Coincidencia Subgénero",
  userEngagement: "Compromiso Usuario",
};

// ==================== POSTER SVG GENERATOR (100% OFFLINE CINEMA ART) ====================
function createPosterSvg(movie) {
  const theme = GENRE_THEMES[movie.primaryGenre] || GENRE_THEMES["Ciencia Ficción"];
  const gradId = `g_${movie.id}_${Math.floor(Math.random() * 10000)}`;
  const words = movie.title.split(" ");
  let line1 = movie.title;
  let line2 = "";
  if (movie.title.length > 15 && words.length > 1) {
    const mid = Math.ceil(words.length / 2);
    line1 = words.slice(0, mid).join(" ");
    line2 = words.slice(mid).join(" ");
  }

  let motifSvg = "";
  if (theme.motif === "grid") {
    motifSvg = `
      <circle cx="155" cy="95" r="56" fill="${theme.accent}" opacity="0.16"/>
      <circle cx="155" cy="95" r="32" fill="none" stroke="${theme.accent}" stroke-width="1.5" opacity="0.5"/>
      <path d="M0 190 L200 130 M0 215 L200 155 M40 0 L40 300 M120 0 L120 300" stroke="${theme.accent}" stroke-width="0.7" opacity="0.18"/>`;
  } else if (theme.motif === "slash") {
    motifSvg = `
      <polygon points="120,0 200,0 140,220 75,220" fill="${theme.accent}" opacity="0.18"/>
      <polygon points="155,0 185,0 110,260 90,260" fill="${theme.accent2}" opacity="0.22"/>`;
  } else if (theme.motif === "spotlight") {
    motifSvg = `
      <polygon points="100,0 15,240 185,240" fill="${theme.accent}" opacity="0.14"/>
      <circle cx="100" cy="110" r="46" fill="none" stroke="${theme.accent2}" stroke-width="1.2" opacity="0.35"/>`;
  } else if (theme.motif === "sunburst") {
    motifSvg = `
      <circle cx="145" cy="90" r="65" fill="${theme.accent}" opacity="0.18"/>
      <circle cx="65" cy="145" r="38" fill="${theme.accent2}" opacity="0.14"/>`;
  } else if (theme.motif === "eclipse") {
    motifSvg = `
      <circle cx="100" cy="105" r="46" fill="${theme.accent}" opacity="0.35"/>
      <circle cx="108" cy="100" r="42" fill="#070509"/>`;
  } else {
    motifSvg = `
      <circle cx="52" cy="70" r="22" fill="${theme.accent}" opacity="0.24"/>
      <circle cx="150" cy="110" r="42" fill="${theme.accent2}" opacity="0.18"/>
      <circle cx="90" cy="145" r="10" fill="#fff" opacity="0.35"/>
      <circle cx="140" cy="52" r="4" fill="#fff" opacity="0.5"/>`;
  }

  return `
    <svg viewBox="0 0 200 300" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="${escapeHtml(movie.title)}">
      <defs>
        <linearGradient id="${gradId}" x1="0" y1="0" x2="0.4" y2="1">
          <stop offset="0%" stop-color="${theme.bg1}"/>
          <stop offset="100%" stop-color="${theme.bg2}"/>
        </linearGradient>
      </defs>
      <rect width="200" height="300" fill="url(#${gradId})"/>
      ${motifSvg}
      <rect x="0" y="175" width="200" height="125" fill="rgba(5,7,11,0.72)"/>
      <text x="14" y="202" fill="${theme.accent}" font-family="Segoe UI, sans-serif" font-size="9.5" font-weight="700" letter-spacing="1.2">${escapeHtml(movie.subGenre.toUpperCase())}</text>
      <text x="14" y="226" fill="#ffffff" font-family="Segoe UI, sans-serif" font-size="16" font-weight="800">${escapeHtml(line1)}</text>
      ${line2 ? `<text x="14" y="246" fill="#ffffff" font-family="Segoe UI, sans-serif" font-size="16" font-weight="800">${escapeHtml(line2)}</text>` : ""}
      <text x="14" y="274" fill="#94a3b8" font-family="Segoe UI, sans-serif" font-size="10">${movie.releaseYear} · ${movie.durationMinutes} min · ${escapeHtml(movie.ageRating)}</text>
      <text x="186" y="274" text-anchor="end" fill="#fbbf24" font-family="Segoe UI, sans-serif" font-size="11" font-weight="700">&#9733; ${movie.averageRating.toFixed(1)}</text>
    </svg>`;
}

// ==================== API CALLS ====================
async function apiGet(url) {
  const res = await fetch(url);
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return res.json();
}

async function apiPost(url, payload) {
  const res = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json; charset=utf-8" },
    body: JSON.stringify(payload),
  });
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return res.json();
}

// ==================== INITIALIZATION ====================
async function init() {
  const data = await apiGet("/api/bootstrap");
  state.users = data.users;
  state.movies = data.movies;
  state.movieById = new Map(data.movies.map((m) => [m.id, m]));
  state.eda = data.eda;
  state.featureImportances = data.featureImportances;
  state.decisionTreeAscii = data.decisionTreeAscii;
  state.recursionBenchmark = data.recursionBenchmark;
  state.cvResults = data.crossValidation5Fold;

  populateUserSelect();
  populateGenreControls();
  renderAiPanel();
  bindEvents();

  await refreshRecommendations();
  await loadTaxonomy(state.activeTaxonomy);
}

function populateUserSelect() {
  const sel = document.getElementById("userSelect");
  sel.innerHTML = state.users
    .map((u) => `<option value="${u.id}">#${u.id} ${escapeHtml(u.name)} (${escapeHtml(u.preferredGenres.join(", "))})</option>`)
    .join("");
  sel.value = String(state.activeUserId);
}

function populateGenreControls() {
  const genres = [...new Set(state.movies.map((m) => m.primaryGenre))];
  const catFilter = document.getElementById("catalogGenreFilter");
  catFilter.innerHTML = `<option value="ALL">Todos los géneros (${state.movies.length})</option>` +
    genres.map((g) => `<option value="${escapeHtml(g)}">${escapeHtml(g)}</option>`).join("");

  const taxNodes = [
    "Ciencia Ficción", "Acción", "Drama", "Comedia", "Terror", "Animación",
    "Ficción y Adrenalina", "Narrativa y Suspenso", "Entretenimiento y Familia"
  ];
  const taxWrap = document.getElementById("taxonomyPills");
  taxWrap.innerHTML = taxNodes.map((g) =>
    `<button class="pill ${g === state.activeTaxonomy ? "active" : ""}" data-tax="${escapeHtml(g)}">${escapeHtml(g)}</button>`
  ).join("");
}

async function refreshRecommendations() {
  const [activeRec, baseRec, hybRec] = await Promise.all([
    apiGet(`/api/recommendations?userId=${state.activeUserId}&engine=${state.activeEngine}&topK=12`),
    apiGet(`/api/recommendations?userId=${state.activeUserId}&engine=baseline&topK=5`),
    apiGet(`/api/recommendations?userId=${state.activeUserId}&engine=hybrid&topK=5`),
  ]);

  state.recData = activeRec;
  state.baselineTop5 = baseRec.recommendations;
  state.hybridTop5 = hybRec.recommendations;

  document.getElementById("favCount").textContent = String(activeRec.favoriteMovieIds.length);
  document.getElementById("coldStartBanner").classList.toggle("hidden", !activeRec.isColdStart);

  renderHero();
  renderRecommendedGrid();
  renderCompareLists();
  renderCatalog();
  renderFavorites();
}

function renderHero() {
  const recs = state.recData.recommendations;
  if (!recs.length) return;
  const top = recs[0];
  const movie = state.movieById.get(top.movieId);
  const user = state.users.find((u) => u.id === state.activeUserId);
  const isFav = state.recData.favoriteMovieIds.includes(movie.id);

  document.getElementById("heroBadges").innerHTML = `
    <span class="badge-match">${top.matchPercent}% Match para ${escapeHtml(user.name)}</span>
    <span class="badge-score">&#9733; Predicción ${top.predictedScore.toFixed(2)} / 5.0</span>
    <span class="badge-genre">${escapeHtml(movie.primaryGenre)} · ${escapeHtml(movie.subGenre)}</span>
  `;
  document.getElementById("heroTitle").textContent = movie.title;
  document.getElementById("heroMeta").textContent =
    `Dirigida por ${movie.director} · ${movie.releaseYear} · ${movie.durationMinutes} min · ${movie.ageRating} · Idioma: ${movie.language}`;
  document.getElementById("heroExplanation").innerHTML =
    `<strong>Explicación del motor (${escapeHtml(state.recData.engineName)}):</strong> ${escapeHtml(top.explanation)}`;
  document.getElementById("heroPoster").innerHTML = `<div class="poster-container" style="border-radius:12px;">${createPosterSvg(movie)}</div>`;

  const favBtn = document.getElementById("heroFavBtn");
  favBtn.innerHTML = isFav ? "&#9829; En favoritos" : "&#9825; Añadir a favoritos";
  favBtn.onclick = () => toggleFavorite(movie.id);
  document.getElementById("heroDetailBtn").onclick = () => openMovieModal(movie.id, top);
}

function renderRecommendedGrid() {
  const user = state.users.find((u) => u.id === state.activeUserId);
  document.getElementById("recSectionTitle").textContent = `Recomendadas para ${user.name}`;
  document.getElementById("engineTelemetry").innerHTML =
    `Motor: <strong>${escapeHtml(state.recData.engineName)}</strong> · Latencia Java: <strong>${state.recData.latencyMs.toFixed(3)} ms</strong>`;
  const sideTel = document.getElementById("sidebarTelemetry");
  if (sideTel) {
    sideTel.innerHTML = `Motor: <strong>${escapeHtml(state.recData.engineName)}</strong><br/>Latencia: <strong>${state.recData.latencyMs.toFixed(3)} ms</strong>`;
  }

  const grid = document.getElementById("recommendedGrid");
  grid.innerHTML = state.recData.recommendations
    .map((rec) => renderMovieCard(state.movieById.get(rec.movieId), rec))
    .join("");
}

function renderMovieCard(movie, rec = null) {
  const isFav = state.recData && state.recData.favoriteMovieIds.includes(movie.id);
  const userRating = state.recData && state.recData.userRatings[String(movie.id)];
  return `
    <article class="movie-card" data-movie-id="${movie.id}">
      <div class="poster-container">
        ${createPosterSvg(movie)}
        ${rec ? `<span class="card-match-pill">${rec.matchPercent}% Match</span>` : ""}
        ${isFav ? `<span class="card-fav-indicator" title="En favoritos">&#9829;</span>` : ""}
      </div>
      <div class="card-body">
        <div class="card-title" title="${escapeHtml(movie.title)}">${escapeHtml(movie.title)}</div>
        <div class="card-meta">
          <span>${escapeHtml(movie.primaryGenre)} · ${movie.releaseYear}</span>
          <span class="card-score">&#9733; ${rec ? rec.predictedScore.toFixed(2) : movie.averageRating.toFixed(1)}</span>
        </div>
        ${userRating ? `<div class="card-reason" style="color:#fbbf24;">Tu calificación: ${userRating.toFixed(1)} &#9733;</div>` : ""}
        ${rec ? `<div class="card-reason">${escapeHtml(rec.explanation)}</div>` : `<div class="card-reason">Dir. ${escapeHtml(movie.director)}</div>`}
      </div>
    </article>`;
}

function renderCompareLists() {
  const renderList = (elId, items) => {
    const el = document.getElementById(elId);
    el.innerHTML = items.map((r, i) => {
      const m = state.movieById.get(r.movieId);
      return `
        <li data-movie-id="${m.id}">
          <span><strong>#${i + 1} ${escapeHtml(m.title)}</strong> <span class="genre-tag">(${escapeHtml(m.primaryGenre)} / ${escapeHtml(m.subGenre)})</span></span>
          <span class="card-score">${r.predictedScore.toFixed(2)} &#9733;</span>
        </li>`;
    }).join("");
  };
  renderList("compareBaselineList", state.baselineTop5);
  renderList("compareHybridList", state.hybridTop5);
}

async function loadTaxonomy(genre) {
  state.activeTaxonomy = genre;
  document.querySelectorAll("#taxonomyPills .pill").forEach((p) => {
    p.classList.toggle("active", p.dataset.tax === genre);
  });
  const res = await apiGet(`/api/taxonomy?genre=${encodeURIComponent(genre)}`);
  const movies = res.movieIds.map((id) => state.movieById.get(id)).filter(Boolean).slice(0, 12);
  document.getElementById("taxonomyGrid").innerHTML = movies.map((m) => renderMovieCard(m)).join("");
}

function renderCatalog() {
  const query = document.getElementById("searchInput").value.trim().toLowerCase();
  const genre = document.getElementById("catalogGenreFilter").value;
  const sort = document.getElementById("catalogSort").value;

  let list = state.movies.filter((m) => {
    const matchGenre = genre === "ALL" || m.primaryGenre === genre;
    const matchQ = !query ||
      m.title.toLowerCase().includes(query) ||
      m.director.toLowerCase().includes(query) ||
      m.primaryGenre.toLowerCase().includes(query) ||
      m.subGenre.toLowerCase().includes(query) ||
      m.tags.some((t) => t.toLowerCase().includes(query));
    return matchGenre && matchQ;
  });

  if (sort === "rating") list.sort((a, b) => b.averageRating - a.averageRating);
  else if (sort === "popularity") list.sort((a, b) => b.popularityScore - a.popularityScore);
  else if (sort === "year") list.sort((a, b) => b.releaseYear - a.releaseYear);
  else list.sort((a, b) => a.title.localeCompare(b.title));

  document.getElementById("catalogSub").textContent = `${list.length} películas encontradas en el catálogo`;
  document.getElementById("catalogGrid").innerHTML = list.map((m) => renderMovieCard(m)).join("");
}

function renderFavorites() {
  if (!state.recData) return;
  const favIds = new Set(state.recData.favoriteMovieIds);
  const ratedIds = Object.keys(state.recData.userRatings).map(Number);
  const combined = [...new Set([...favIds, ...ratedIds])];
  const movies = combined.map((id) => state.movieById.get(id)).filter(Boolean);
  const user = state.users.find((u) => u.id === state.activeUserId);

  document.getElementById("favSub").textContent =
    `${user.name}: ${favIds.size} favoritos y ${ratedIds.length} películas calificadas`;
  const grid = document.getElementById("favoritesGrid");
  if (!movies.length) {
    grid.innerHTML = `<p class="section-sub">Aún no tienes favoritos ni calificaciones. Haz clic en cualquier película para calificarla.</p>`;
  } else {
    grid.innerHTML = movies.map((m) => renderMovieCard(m)).join("");
  }

  const favRecGrid = document.getElementById("favoritesRecGrid");
  if (favRecGrid && state.hybridTop5) {
    favRecGrid.innerHTML = state.hybridTop5
      .map((rec) => renderMovieCard(state.movieById.get(rec.movieId), rec))
      .join("");
  }
}

function renderAiPanel() {
  const base = state.cvResults[0];
  const hyb = state.cvResults[state.cvResults.length - 1];
  const rec = state.recursionBenchmark;

  const rmseDrop = ((1 - hyb.rmse / base.rmse) * 100).toFixed(1);
  const p5Gain = (((hyb.precisionAt5 / base.precisionAt5) - 1) * 100).toFixed(1);
  const csatGain = (hyb.estimatedSatisfactionCsat - base.estimatedSatisfactionCsat).toFixed(2);

  document.getElementById("kpiGrid").innerHTML = `
    <div class="kpi-card">
      <div class="kpi-label">Error RMSE (Híbrido IA)</div>
      <div class="kpi-value">${hyb.rmse.toFixed(4)}</div>
      <div class="kpi-delta">-${rmseDrop}% frente a Baseline (${base.rmse.toFixed(4)})</div>
    </div>
    <div class="kpi-card">
      <div class="kpi-label">Precision@5 (Top-5)</div>
      <div class="kpi-value">${hyb.precisionAt5.toFixed(4)}</div>
      <div class="kpi-delta">+${p5Gain}% frente a Baseline (${base.precisionAt5.toFixed(4)})</div>
    </div>
    <div class="kpi-card">
      <div class="kpi-label">Satisfacción CSAT Est.</div>
      <div class="kpi-value">${hyb.estimatedSatisfactionCsat.toFixed(2)}%</div>
      <div class="kpi-delta">+${csatGain} pp · ${hyb.estimatedWatchTimeMin.toFixed(1)} min/sesión</div>
    </div>
    <div class="kpi-card">
      <div class="kpi-label">Memoización Recursiva</div>
      <div class="kpi-value">-${rec.callReductionPercent.toFixed(1)}%</div>
      <div class="kpi-delta">${rec.naiveCalls.toLocaleString()} &#8594; ${rec.memoizedCalls} llamadas (${rec.speedupFactor.toFixed(2)}x)</div>
    </div>
  `;

  const tbody = document.querySelector("#cvTable tbody");
  tbody.innerHTML = state.cvResults.map((r) => {
    const isHyb = r.modelName.includes("Híbrido");
    return `
      <tr class="${isHyb ? "highlight-row" : ""}">
        <td>${escapeHtml(r.modelName)}</td>
        <td>${r.rmse.toFixed(4)}</td>
        <td>${r.mae.toFixed(4)}</td>
        <td>${r.precisionAt5.toFixed(4)}</td>
        <td>${r.recallAt5.toFixed(4)}</td>
        <td>${r.f1At5.toFixed(4)}</td>
        <td>${r.ndcgAt5.toFixed(4)}</td>
        <td>${(r.accuracy * 100).toFixed(2)}%</td>
        <td>${r.estimatedSatisfactionCsat.toFixed(2)}%</td>
        <td>${r.estimatedWatchTimeMin.toFixed(2)} min</td>
        <td>${r.avgRecommendLatencyMs.toFixed(3)} ms</td>
      </tr>`;
  }).join("");

  const fiEntries = Object.entries(state.featureImportances).sort((a, b) => b[1] - a[1]);
  document.getElementById("featureBars").innerHTML = fiEntries.map(([k, v]) => {
    const pct = (v * 100).toFixed(2);
    return `
      <div class="fbar-row">
        <span>${escapeHtml(FEATURE_LABELS[k] || k)}</span>
        <div class="fbar-track"><div class="fbar-fill" style="width:${Math.max(2, v * 100)}%"></div></div>
        <strong style="text-align:right;">${pct}%</strong>
      </div>`;
  }).join("");

  document.getElementById("recursionStats").innerHTML = `
    <div class="rec-box">
      <div class="kpi-label">Recursión Ingenua (DFS)</div>
      <div class="rec-num" style="color:#f87171;">${rec.naiveCalls.toLocaleString()}</div>
      <div class="section-sub">llamadas · ${rec.naiveTimeMs.toFixed(3)} ms</div>
    </div>
    <div class="rec-box good">
      <div class="kpi-label">Recursión Memoizada</div>
      <div class="rec-num" style="color:#4ade80;">${rec.memoizedCalls.toLocaleString()}</div>
      <div class="section-sub">llamadas · ${rec.memoizedTimeMs.toFixed(3)} ms</div>
    </div>
    <div class="rec-box" style="grid-column: span 2;">
      <div class="kpi-label">Impacto de Optimización en Java 21</div>
      <p style="font-size:0.86rem; margin-top:0.35rem; color:#cbd5e1;">
        Al explorar el grafo de similitud hasta profundidad <strong>${rec.maxDepth}</strong> (${rec.reachableMoviesCount} películas alcanzables), la caché <code>movieId:depth</code> eliminó el <strong>${rec.callReductionPercent.toFixed(2)}%</strong> de invocaciones redundantes logrando una aceleración real de <strong>${rec.speedupFactor.toFixed(2)}x</strong>.
      </p>
    </div>
  `;

  document.getElementById("decisionTreePre").textContent = state.decisionTreeAscii;
}

// ==================== MOVIE MODAL & LIVE INTERACTIONS ====================
async function openMovieModal(movieId, recOverride = null) {
  const movie = state.movieById.get(movieId);
  if (!movie) return;
  state.selectedMovieId = movieId;

  const rec = recOverride ||
    (state.recData && state.recData.recommendations.find((r) => r.movieId === movieId));
  const userRating = state.recData ? state.recData.userRatings[String(movieId)] : null;
  const isFav = state.recData && state.recData.favoriteMovieIds.includes(movieId);

  document.getElementById("modalPoster").innerHTML =
    `<div class="poster-container" style="border-radius:10px;">${createPosterSvg(movie)}</div>`;
  document.getElementById("modalBadges").innerHTML = `
    <span class="badge-genre">${escapeHtml(movie.primaryGenre)} · ${escapeHtml(movie.subGenre)}</span>
    <span class="badge-score">&#9733; Global ${movie.averageRating.toFixed(1)}</span>
    ${rec ? `<span class="badge-match">${rec.matchPercent}% Match (${rec.predictedScore.toFixed(2)} &#9733;)</span>` : ""}
  `;
  document.getElementById("modalTitle").textContent = movie.title;
  document.getElementById("modalMeta").textContent =
    `Director: ${movie.director} · Año: ${movie.releaseYear} · Duración: ${movie.durationMinutes} min · Clasificación: ${movie.ageRating} · Idioma: ${movie.language}`;
  document.getElementById("modalExplanation").innerHTML = rec
    ? `<strong>Motivo de recomendación:</strong> ${escapeHtml(rec.explanation)}`
    : `<strong>Análisis del catálogo:</strong> Popularidad ${(movie.popularityScore * 100).toFixed(0)}%, disponible para evaluación personalizada.`;
  document.getElementById("modalTags").innerHTML =
    movie.tags.map((t) => `<span class="tag-chip">#${escapeHtml(t)}</span>`).join("");

  updateStarPicker(userRating ? Math.round(userRating) : 0);
  const favBtn = document.getElementById("modalFavBtn");
  favBtn.innerHTML = isFav ? "&#9829; Quitar de favoritos" : "&#9825; Añadir a favoritos";
  favBtn.onclick = async () => {
    await toggleFavorite(movieId);
    const nowFav = state.recData.favoriteMovieIds.includes(movieId);
    favBtn.innerHTML = nowFav ? "&#9829; Quitar de favoritos" : "&#9825; Añadir a favoritos";
  };

  document.getElementById("movieModal").classList.remove("hidden");

  // Load live memoized recursive similar movies
  document.getElementById("similarStrip").innerHTML = `<span class="section-sub">Buscando en grafo recursivo...</span>`;
  const sim = await apiGet(`/api/movie/similar?movieId=${movieId}&depth=2`);
  document.getElementById("similarMeta").textContent = `${sim.memoizedCalls} llamadas memoizadas · ${sim.timeMs.toFixed(3)} ms`;
  document.getElementById("similarStrip").innerHTML = sim.similarMovieIds
    .map((id) => state.movieById.get(id))
    .filter(Boolean)
    .map((m) => `<button class="similar-chip" data-movie-id="${m.id}">${escapeHtml(m.title)} (${escapeHtml(m.subGenre)})</button>`)
    .join("");
}

function updateStarPicker(stars) {
  document.getElementById("currentRatingLabel").textContent = stars > 0 ? `Tu calificación: ${stars}.0 ★` : "Sin calificar";
  document.querySelectorAll("#starPicker button").forEach((btn) => {
    btn.classList.toggle("lit", Number(btn.dataset.star) <= stars);
  });
}

async function rateMovie(movieId, rating) {
  const res = await apiPost("/api/rate", {
    userId: state.activeUserId,
    movieId,
    rating,
  });
  updateStarPicker(rating);
  showToast(`Calificación ${rating}★ guardada. Motor Java reentrenado en ${res.retrainMs.toFixed(2)} ms (${res.interactionCount} interacciones).`);
  await refreshRecommendations();
}

async function toggleFavorite(movieId) {
  const res = await apiPost("/api/favorite", {
    userId: state.activeUserId,
    movieId,
  });
  state.recData.favoriteMovieIds = res.favoriteMovieIds;
  document.getElementById("favCount").textContent = String(res.favoriteMovieIds.length);
  showToast(res.isFavorite ? "Película añadida a tus favoritos." : "Película quitada de favoritos.");
  renderHero();
  renderRecommendedGrid();
  renderCatalog();
  renderFavorites();
}

// ==================== EVENTS ====================
function bindEvents() {
  // Navigation tabs
  document.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.addEventListener("click", () => switchView(btn.dataset.view));
  });
  document.getElementById("brandHome").addEventListener("click", (e) => {
    e.preventDefault();
    switchView("home");
  });
  document.getElementById("heroAiPanelBtn").addEventListener("click", () => switchView("ai-panel"));

  // User switcher
  document.getElementById("userSelect").addEventListener("change", async (e) => {
    state.activeUserId = Number(e.target.value);
    await refreshRecommendations();
    const user = state.users.find((u) => u.id === state.activeUserId);
    showToast(`Perfil activo: ${user.name} (${user.preferredGenres.join(", ")})`);
  });

  // Engine switcher pills
  document.getElementById("enginePills").addEventListener("click", async (e) => {
    const btn = e.target.closest(".pill");
    if (!btn) return;
    state.activeEngine = btn.dataset.engine;
    document.querySelectorAll("#enginePills .pill").forEach((p) => p.classList.remove("active"));
    btn.classList.add("active");
    await refreshRecommendations();
  });

  // Taxonomy pills
  document.getElementById("taxonomyPills").addEventListener("click", (e) => {
    const btn = e.target.closest(".pill");
    if (!btn) return;
    loadTaxonomy(btn.dataset.tax);
  });

  // Search -> jump to catalog when typing
  document.getElementById("searchInput").addEventListener("input", () => {
    if (state.activeView !== "catalog" && document.getElementById("searchInput").value.trim().length > 0) {
      switchView("catalog");
    }
    renderCatalog();
  });
  document.getElementById("catalogGenreFilter").addEventListener("change", renderCatalog);
  document.getElementById("catalogSort").addEventListener("change", renderCatalog);

  // Movie card / compare list / similar chip clicks (event delegation)
  document.body.addEventListener("click", (e) => {
    const target = e.target.closest("[data-movie-id]");
    if (target) {
      openMovieModal(Number(target.dataset.movieId));
    }
  });

  // Star rating clicks
  document.getElementById("starPicker").addEventListener("click", (e) => {
    const btn = e.target.closest("button[data-star]");
    if (!btn || !state.selectedMovieId) return;
    rateMovie(state.selectedMovieId, Number(btn.dataset.star));
  });

  // Modals close
  document.getElementById("closeMovieModal").addEventListener("click", () => {
    document.getElementById("movieModal").classList.add("hidden");
  });
  document.getElementById("movieModal").addEventListener("click", (e) => {
    if (e.target.id === "movieModal") document.getElementById("movieModal").classList.add("hidden");
  });

  // New user modal
  document.getElementById("btnOpenNewUser").addEventListener("click", () => {
    document.getElementById("newUserModal").classList.remove("hidden");
  });
  document.getElementById("closeNewUserModal").addEventListener("click", () => {
    document.getElementById("newUserModal").classList.add("hidden");
  });
  document.getElementById("newUserModal").addEventListener("click", (e) => {
    if (e.target.id === "newUserModal") document.getElementById("newUserModal").classList.add("hidden");
  });

  document.getElementById("newUserForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const name = document.getElementById("newUserName").value.trim();
    const ageGroup = document.getElementById("newUserAge").value;
    const preferredDecade = Number(document.getElementById("newUserDecade").value);
    const checked = [...document.querySelectorAll("#newUserGenres input:checked")].map((c) => c.value);
    const preferredGenres = checked.length ? checked.join(",") : "Ciencia Ficción";

    const res = await apiPost("/api/users", {
      name,
      ageGroup,
      preferredDecade,
      preferredGenres,
      languagePreference: "Español",
    });

    state.users.push(res.user);
    state.activeUserId = res.user.id;
    populateUserSelect();
    document.getElementById("newUserModal").classList.add("hidden");
    document.getElementById("newUserForm").reset();
    switchView("home");
    await refreshRecommendations();
    showToast(`Perfil "${res.user.name}" creado en modo Cold-Start (reentrenado en ${res.retrainMs.toFixed(2)} ms).`);
  });
}

function switchView(viewName) {
  state.activeView = viewName;
  document.querySelectorAll(".view").forEach((v) => v.classList.remove("active"));
  document.getElementById(`view-${viewName}`).classList.add("active");
  document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b.dataset.view === viewName));
}

let toastTimer = null;
function showToast(msg) {
  const el = document.getElementById("toast");
  el.textContent = msg;
  el.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.add("hidden"), 4000);
}

function escapeHtml(s) {
  return String(s ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

init().catch((err) => {
  console.error(err);
  showToast("Error conectando con el servidor Java: " + err.message);
});
