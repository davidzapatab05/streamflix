import { useEffect, useMemo, useRef, useState } from "react"
import {
  Activity,
  Bookmark,
  CheckCircle2,
  ChevronRight,
  Clock,
  Compass,
  Cpu,
  Database,
  Film,
  GitBranch,
  Heart,
  Info,
  Layers,
  Library,
  PanelLeft,
  Search,
  Star,
  Trash2,
  UserPlus,
  X,
} from "lucide-react"
import { Button } from "@/components/ui/button"
import { Badge } from "@/components/ui/badge"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { Input } from "@/components/ui/input"
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog"
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs"
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select"
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert"
import { Separator } from "@/components/ui/separator"
import { Skeleton } from "@/components/ui/skeleton"
import { cn } from "@/lib/utils"
import type {
  BootstrapResponse,
  Movie,
  RecommendationItem,
  RecommendationResponse,
  SimilarResponse,
  User,
} from "@/types"

type ViewKey = "home" | "catalog" | "library" | "ai"
type EngineKey = "hybrid" | "baseline" | "collaborative" | "content" | "tree"

interface AlgorithmMeta {
  key: EngineKey
  label: string
  concept: string
  strength: string
  difference: string
}

const ALGORITHMS: AlgorithmMeta[] = [
  {
    key: "hybrid",
    label: "Híbrido IA",
    concept: "Combina Filtrado Colaborativo (45%), Basado en Contenido (30%) y Árbol de Decisión ID3 (25%), ordenado mediante recursiveMergeSort() O(n log n).",
    strength: "Equilibra precisión predictiva, diversidad de títulos y mayor satisfacción estimada (CSAT 84.17%, 104.3 min/sesión).",
    difference: "Supera las limitaciones individuales de cada técnica y activa respaldo recursivo sobre GenreNode para usuarios nuevos (Cold-Start).",
  },
  {
    key: "baseline",
    label: "Baseline Actual",
    concept: "Simula el sistema tradicional de StreamFlix: ordena únicamente por popularidad global y promedio general de calificaciones.",
    strength: "Latencia mínima y simplicidad operativa; sirve como línea base de referencia para medir las mejoras reales.",
    difference: "No analiza el historial individual: entrega casi las mismas películas a todos los usuarios (RMSE 1.0631, P@5 0.0647).",
  },
  {
    key: "collaborative",
    label: "Colaborativo (k=10)",
    concept: "Busca los k=10 usuarios más similares mediante Similitud Coseno y Correlación de Pearson sobre la matriz usuario-película.",
    strength: "Descubre películas nuevas que gustaron a usuarios con patrones de consumo equivalentes.",
    difference: "No depende de etiquetas ni géneros, pero pierde precisión si el usuario es nuevo y no tiene historial (Cold-Start).",
  },
  {
    key: "content",
    label: "Contenido",
    concept: "Construye un perfil vectorial ponderado por género, subgénero, director, década y etiquetas, midiendo afinidad con Similitud Coseno.",
    strength: "Funciona desde la primera interacción y permite recomendar estrenos recientes aunque nadie los haya calificado.",
    difference: "Se enfoca únicamente en los atributos de la película; puede sobre-especializarse si no se combina con otros enfoques.",
  },
  {
    key: "tree",
    label: "Árbol ID3",
    concept: "Clasificador supervisado construido recursivamente con Entropía de Shannon y Ganancia de Información (poda maxDepth=5).",
    strength: "Alta explicabilidad mediante reglas claras y cuantificación de atributos relevantes (genreMatch 88.39%, movieQuality 4.20%).",
    difference: "Toma decisiones discretas paso a paso en lugar de distancias vectoriales, logrando la menor latencia (0.142 ms).",
  },
]

const VIEW_LABELS: Record<ViewKey, string> = {
  home: "Descubrir",
  catalog: "Catálogo",
  library: "Mi Biblioteca",
  ai: "Motor IA y Base de Datos",
}

const BILLBOARD_IDS = [1, 21, 5, 11, 22, 51, 12, 52]

const TAXONOMY_NODES = [
  "Ciencia Ficción",
  "Acción",
  "Drama",
  "Comedia",
  "Terror",
  "Animación",
  "Ficción y Adrenalina",
  "Narrativa y Suspenso",
  "Entretenimiento y Familia",
]

const FEATURE_LABELS: Record<string, string> = {
  genreMatch: "Coincidencia de Género",
  movieQuality: "Calidad de Película",
  decadeAffinity: "Afinidad de Década",
  directorAffinity: "Afinidad de Director",
  durationFit: "Ajuste de Duración",
  subGenreMatch: "Coincidencia de Subgénero",
  userEngagement: "Compromiso del Usuario",
}

const ALL_GENRES = ["Ciencia Ficción", "Acción", "Drama", "Comedia", "Terror", "Animación"]

export default function App() {
  const [boot, setBoot] = useState<BootstrapResponse | null>(null)
  const [sidebarOpen, setSidebarOpen] = useState(true)
  const [activeView, setActiveView] = useState<ViewKey>("home")
  const [activeUserId, setActiveUserId] = useState<number>(1)
  const [activeEngine, setActiveEngine] = useState<EngineKey>("hybrid")
  const [searchQuery, setSearchQuery] = useState("")
  const [catalogGenre, setCatalogGenre] = useState("ALL")
  const [catalogSort, setCatalogSort] = useState<"rating" | "popularity" | "year" | "title">("rating")

  const [recData, setRecData] = useState<RecommendationResponse | null>(null)
  const [baselineTop5, setBaselineTop5] = useState<RecommendationItem[]>([])
  const [hybridTop5, setHybridTop5] = useState<RecommendationItem[]>([])

  const [activeTaxonomy, setActiveTaxonomy] = useState("Ciencia Ficción")
  const [taxonomyMovieIds, setTaxonomyMovieIds] = useState<number[]>([])
  const [libraryTab, setLibraryTab] = useState<"favorites" | "ratings">("favorites")
  const [busyMovieId, setBusyMovieId] = useState<number | null>(null)

  const [selectedMovie, setSelectedMovie] = useState<Movie | null>(null)
  const [similarData, setSimilarData] = useState<SimilarResponse | null>(null)
  const [newUserOpen, setNewUserOpen] = useState(false)

  const [nuName, setNuName] = useState("")
  const [nuAge, setNuAge] = useState("18-25")
  const [nuDecade, setNuDecade] = useState("2020")
  const [nuGenres, setNuGenres] = useState<string[]>(["Ciencia Ficción", "Acción"])

  const [toast, setToast] = useState<string | null>(null)

  const showToast = (msg: string) => {
    setToast(msg)
    window.setTimeout(() => setToast((cur) => (cur === msg ? null : cur)), 3800)
  }

  const movieById = useMemo(() => {
    const map = new Map<number, Movie>()
    boot?.movies.forEach((m) => map.set(m.id, m))
    return map
  }, [boot])

  // Only 6 representative profiles (1 per genre cluster) + newly created Cold-Start profiles
  const demoUsers: User[] = useMemo(() => {
    if (!boot) return []
    const picked: User[] = []
    const seenGenres = new Set<string>()
    for (const u of boot.users) {
      if (u.id > 50) {
        picked.push(u)
        continue
      }
      const primary = u.preferredGenres[0] || ""
      if (!seenGenres.has(primary) && picked.filter((x) => x.id <= 50).length < 6) {
        seenGenres.add(primary)
        picked.push(u)
      }
    }
    return picked
  }, [boot])

  const activeUser: User | undefined = useMemo(
    () => boot?.users.find((u) => u.id === activeUserId),
    [boot, activeUserId]
  )

  const activeAlgo = useMemo(
    () => ALGORITHMS.find((a) => a.key === activeEngine) || ALGORITHMS[0],
    [activeEngine]
  )

  const loadBootstrap = async () => {
    const res = await fetch("/api/bootstrap")
    const data: BootstrapResponse = await res.json()
    setBoot(data)
  }

  const loadRecommendations = async (uid: number, eng: EngineKey) => {
    const [activeRes, baseRes, hybRes] = await Promise.all([
      fetch(`/api/recommendations?userId=${uid}&engine=${eng}&topK=12`).then((r) => r.json()),
      fetch(`/api/recommendations?userId=${uid}&engine=baseline&topK=5`).then((r) => r.json()),
      fetch(`/api/recommendations?userId=${uid}&engine=hybrid&topK=5`).then((r) => r.json()),
    ])
    setRecData(activeRes)
    setBaselineTop5(baseRes.recommendations)
    setHybridTop5(hybRes.recommendations)
  }

  const loadTaxonomy = async (genre: string) => {
    setActiveTaxonomy(genre)
    const res = await fetch(`/api/taxonomy?genre=${encodeURIComponent(genre)}`).then((r) => r.json())
    setTaxonomyMovieIds(res.movieIds)
  }

  const isBootReady = boot !== null

  useEffect(() => {
    loadBootstrap()
    loadTaxonomy("Ciencia Ficción")
  }, [])

  useEffect(() => {
    if (isBootReady) {
      loadRecommendations(activeUserId, activeEngine)
    }
  }, [isBootReady, activeUserId, activeEngine])

  const openMovieDetail = async (movie: Movie) => {
    setSelectedMovie(movie)
    setSimilarData(null)
    const sim: SimilarResponse = await fetch(`/api/movie/similar?movieId=${movie.id}&depth=2`).then((r) => r.json())
    setSimilarData(sim)
  }

  const handleRate = async (movieId: number, rating: number) => {
    if (busyMovieId === movieId) return
    setBusyMovieId(movieId)
    // Optimistic instant update in real time
    setRecData((prev) => {
      if (!prev) return prev
      const nextFavs = rating >= 4.5 && !prev.favoriteMovieIds.includes(movieId)
        ? [...prev.favoriteMovieIds, movieId]
        : prev.favoriteMovieIds
      return {
        ...prev,
        favoriteMovieIds: nextFavs,
        userRatings: { ...prev.userRatings, [String(movieId)]: rating },
      }
    })
    try {
      const res = await fetch("/api/rate", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ userId: activeUserId, movieId, rating }),
      }).then((r) => r.json())
      if (res.ok) {
        showToast(`Nota ${rating}★ guardada en SQLite · Motor Java reentrenado en ${res.retrainMs.toFixed(2)} ms`)
        await loadRecommendations(activeUserId, activeEngine)
        await loadBootstrap()
      }
    } finally {
      setBusyMovieId(null)
    }
  }

  const handleRemoveRating = async (movieId: number) => {
    if (busyMovieId === movieId) return
    setBusyMovieId(movieId)
    setRecData((prev) => {
      if (!prev) return prev
      const nextRatings = { ...prev.userRatings }
      delete nextRatings[String(movieId)]
      return { ...prev, userRatings: nextRatings }
    })
    try {
      const res = await fetch(`/api/rate?userId=${activeUserId}&movieId=${movieId}`, {
        method: "DELETE",
      }).then((r) => r.json())
      if (res.ok) {
        showToast(`Calificación eliminada de SQLite · Motor Java actualizado (${res.retrainMs.toFixed(2)} ms)`)
        await loadRecommendations(activeUserId, activeEngine)
        await loadBootstrap()
      }
    } finally {
      setBusyMovieId(null)
    }
  }

  const handleToggleFavorite = async (movieId: number, e?: React.MouseEvent) => {
    if (e) e.stopPropagation()
    if (busyMovieId === movieId) return
    setBusyMovieId(movieId)
    // Optimistic instant UI toggle in 0ms
    setRecData((prev) => {
      if (!prev) return prev
      const exists = prev.favoriteMovieIds.includes(movieId)
      return {
        ...prev,
        favoriteMovieIds: exists
          ? prev.favoriteMovieIds.filter((id) => id !== movieId)
          : [...prev.favoriteMovieIds, movieId],
      }
    })
    try {
      const res = await fetch("/api/favorite", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ userId: activeUserId, movieId }),
      }).then((r) => r.json())
      if (res.ok) {
        showToast(
          res.isFavorite
            ? res.retrainMs > 0
              ? `Añadida a Favoritos (SQLite) · IA reentrenada en ${res.retrainMs.toFixed(2)} ms`
              : "Añadida a Favoritos (SQLite)"
            : "Quitada de Favoritos (SQLite)"
        )
        await loadRecommendations(activeUserId, activeEngine)
        await loadBootstrap()
      }
    } finally {
      setBusyMovieId(null)
    }
  }

  const handleCreateUser = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!nuName.trim()) return
    const res = await fetch("/api/users", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        name: nuName.trim(),
        ageGroup: nuAge,
        preferredDecade: Number(nuDecade),
        preferredGenres: (nuGenres.length ? nuGenres : ["Ciencia Ficción"]).join(","),
        languagePreference: "Español",
      }),
    }).then((r) => r.json())

    if (res.ok && res.user) {
      await loadBootstrap()
      setActiveUserId(res.user.id)
      setNuName("")
      setNewUserOpen(false)
      setActiveView("home")
      showToast(`Perfil "${res.user.name}" guardado en SQLite (Modo Cold-Start activo)`)
    }
  }

  const filteredCatalog = useMemo(() => {
    if (!boot) return []
    const q = searchQuery.trim().toLowerCase()
    const list = boot.movies.filter((m) => {
      const okGenre = catalogGenre === "ALL" || m.primaryGenre === catalogGenre
      const okQ =
        !q ||
        m.title.toLowerCase().includes(q) ||
        m.director.toLowerCase().includes(q) ||
        m.primaryGenre.toLowerCase().includes(q) ||
        m.subGenre.toLowerCase().includes(q) ||
        m.tags.some((t) => t.toLowerCase().includes(q))
      return okGenre && okQ
    })
    return [...list].sort((a, b) => {
      if (catalogSort === "rating") return b.averageRating - a.averageRating
      if (catalogSort === "popularity") return b.popularityScore - a.popularityScore
      if (catalogSort === "year") return b.releaseYear - a.releaseYear
      return a.title.localeCompare(b.title)
    })
  }, [boot, searchQuery, catalogGenre, catalogSort])

  const billboardMovies = useMemo(
    () => BILLBOARD_IDS.map((id) => movieById.get(id)).filter((m): m is Movie => Boolean(m)),
    [movieById]
  )

  const favoriteMovies = useMemo(() => {
    if (!recData) return []
    return recData.favoriteMovieIds
      .map((id) => movieById.get(id))
      .filter((m): m is Movie => Boolean(m))
  }, [recData, movieById])

  const ratedMovies = useMemo(() => {
    if (!recData) return []
    return Object.keys(recData.userRatings)
      .map(Number)
      .map((id) => movieById.get(id))
      .filter((m): m is Movie => Boolean(m))
  }, [recData, movieById])

  if (!boot || !recData) {
    return (
      <div className="flex min-h-screen bg-white text-zinc-950">
        <div className="hidden md:flex w-64 shrink-0 flex-col border-r border-zinc-200 bg-zinc-50/70 p-4 space-y-4">
          <Skeleton className="h-9 w-36" />
          <div className="space-y-2 pt-2">
            <Skeleton className="h-8 w-full" />
            <Skeleton className="h-8 w-full" />
            <Skeleton className="h-8 w-full" />
            <Skeleton className="h-8 w-full" />
          </div>
          <Separator />
          <div className="space-y-2">
            <Skeleton className="h-7 w-full" />
            <Skeleton className="h-7 w-full" />
            <Skeleton className="h-7 w-full" />
          </div>
        </div>
        <div className="flex-1 p-6 space-y-6">
          <Skeleton className="h-10 w-64" />
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4 lg:grid-cols-6">
            {Array.from({ length: 12 }).map((_, i) => (
              <div key={i} className="space-y-2">
                <Skeleton className="aspect-[2/3] w-full rounded-xl" />
                <Skeleton className="h-3.5 w-3/4" />
                <Skeleton className="h-3 w-1/2" />
              </div>
            ))}
          </div>
        </div>
      </div>
    )
  }

  const baseCv = boot.crossValidation5Fold[0]
  const hybCv = boot.crossValidation5Fold[boot.crossValidation5Fold.length - 1]
  const selectedRec = selectedMovie
    ? recData.recommendations.find((r) => r.movieId === selectedMovie.id)
    : undefined

  return (
    <div className="flex min-h-screen bg-white text-zinc-950">
      {/* ==================== SHADCN SIDEBAR ==================== */}
      {sidebarOpen && (
        <aside className="sticky top-0 flex h-screen w-64 shrink-0 flex-col justify-between border-r border-zinc-200 bg-zinc-50/70">
          <div className="flex flex-col overflow-y-auto p-3 space-y-5">
            {/* SidebarHeader */}
            <div className="flex items-center gap-2.5 px-2 py-1.5">
              <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-zinc-900 text-white">
                <Film className="h-4 w-4" />
              </div>
              <div className="leading-tight">
                <div className="text-sm font-semibold tracking-tight text-zinc-950">StreamFlix</div>
                <div className="text-[11px] text-zinc-500">Java 21 · SQLite 3</div>
              </div>
            </div>

            {/* SidebarGroup: Navegación */}
            <div className="space-y-1">
              <div className="px-2 text-[11px] font-medium text-zinc-500">Plataforma</div>
              <nav className="space-y-0.5">
                {(
                  [
                    ["home", "Descubrir", Compass],
                    ["catalog", "Catálogo", Film],
                    ["library", "Mi Biblioteca", Library],
                    ["ai", "Motor IA & BD", Database],
                  ] as [ViewKey, string, typeof Compass][]
                ).map(([key, label, Icon]) => (
                  <button
                    key={key}
                    onClick={() => setActiveView(key)}
                    className={cn(
                      "flex w-full items-center justify-between rounded-md px-2.5 py-2 text-xs font-medium transition-colors cursor-pointer",
                      activeView === key
                        ? "bg-zinc-200/80 text-zinc-950"
                        : "text-zinc-600 hover:bg-zinc-100 hover:text-zinc-950"
                    )}
                  >
                    <span className="flex items-center gap-2.5">
                      <Icon className="h-4 w-4 shrink-0" />
                      <span>{label}</span>
                    </span>
                    {key === "library" && (
                      <Badge variant="outline" className="h-5 px-1.5 text-[10px]">
                        {recData.favoriteMovieIds.length}
                      </Badge>
                    )}
                  </button>
                ))}
              </nav>
            </div>

            <Separator />

            {/* SidebarGroup: Algoritmo Activo */}
            <div className="space-y-1">
              <div className="px-2 text-[11px] font-medium text-zinc-500">Algoritmo activo</div>
              <div className="space-y-0.5">
                {ALGORITHMS.map((algo) => (
                  <button
                    key={algo.key}
                    onClick={() => {
                      setActiveEngine(algo.key)
                      if (activeView !== "home") setActiveView("home")
                    }}
                    className={cn(
                      "flex w-full items-center justify-between rounded-md px-2.5 py-1.5 text-xs transition-colors cursor-pointer",
                      activeEngine === algo.key
                        ? "bg-zinc-900 font-medium text-white"
                        : "text-zinc-600 hover:bg-zinc-100 hover:text-zinc-950"
                    )}
                  >
                    <span>{algo.label}</span>
                    {activeEngine === algo.key && <span className="h-1.5 w-1.5 rounded-full bg-white" />}
                  </button>
                ))}
              </div>
            </div>
          </div>

          {/* SidebarFooter: Perfil activo (solo 6 perfiles + Cold-Start) */}
          <div className="border-t border-zinc-200 p-3 space-y-2.5 bg-zinc-50">
            <div className="text-[11px] font-medium text-zinc-500">Perfil de prueba (6 arquetipos)</div>
            <Select value={String(activeUserId)} onValueChange={(v) => setActiveUserId(Number(v))}>
              <SelectTrigger className="w-full">
                <SelectValue placeholder="Seleccionar perfil" />
              </SelectTrigger>
              <SelectContent>
                {demoUsers.map((u) => (
                  <SelectItem key={u.id} value={String(u.id)}>
                    {u.name} · {u.preferredGenres[0]}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <Button variant="outline" size="sm" className="w-full" onClick={() => setNewUserOpen(true)}>
              <UserPlus className="h-3.5 w-3.5" /> Nuevo perfil (Cold-Start)
            </Button>
            <div className="pt-1 text-[10px] text-zinc-400">
              SENATI CFP Piura · PIAD-428 · J. Guerrero
            </div>
          </div>
        </aside>
      )}

      {/* ==================== MAIN PANE (SHADCN HEADER + CONTENT) ==================== */}
      <div className="flex min-w-0 flex-1 flex-col">
        {/* Official shadcn Header with SidebarTrigger + Breadcrumb + Search */}
        <header className="sticky top-0 z-30 flex h-14 items-center justify-between gap-4 border-b border-zinc-200 bg-white/95 px-4 backdrop-blur-xs sm:px-6">
          <div className="flex items-center gap-2.5">
            <Button
              variant="ghost"
              size="icon"
              onClick={() => setSidebarOpen((v) => !v)}
              aria-label="Alternar barra lateral"
            >
              <PanelLeft className="h-4 w-4" />
            </Button>
            <Separator orientation="vertical" className="h-4 w-px" />
            <div className="flex items-center gap-1.5 text-xs">
              <button
                onClick={() => setActiveView("home")}
                className="text-zinc-500 hover:text-zinc-950 cursor-pointer"
              >
                StreamFlix
              </button>
              <ChevronRight className="h-3.5 w-3.5 text-zinc-400" />
              <span className="font-medium text-zinc-950">{VIEW_LABELS[activeView]}</span>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <div className="relative hidden sm:block w-64">
              <Search className="pointer-events-none absolute left-2.5 top-2 h-4 w-4 text-zinc-400" />
              <Input
                value={searchQuery}
                onChange={(e) => {
                  setSearchQuery(e.target.value)
                  if (e.target.value.trim() && activeView !== "catalog") setActiveView("catalog")
                }}
                placeholder="Buscar película, director o género..."
                className="h-8 pl-8 pr-7 text-xs"
              />
              {searchQuery && (
                <button
                  onClick={() => setSearchQuery("")}
                  aria-label="Limpiar búsqueda"
                  className="absolute right-2 top-2 text-zinc-400 hover:text-zinc-900 cursor-pointer"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              )}
            </div>
            <Badge variant="outline" className="hidden md:inline-flex gap-1.5 font-mono text-[11px]">
              <Database className="h-3 w-3 text-zinc-500" />
              SQLite · {recData.latencyMs.toFixed(2)} ms
            </Badge>
          </div>
        </header>

        {/* Main Workspace Content */}
        <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-6 sm:px-6 space-y-8">
          {/* ==================== VIEW: DESCUBRIR ==================== */}
          {activeView === "home" && (
            <>
              {recData.isColdStart && (
                <Alert>
                  <AlertTitle className="flex items-center gap-2">
                    <Info className="h-4 w-4" /> Modo Cold-Start activo (0 vistas previas)
                  </AlertTitle>
                  <AlertDescription>
                    El motor Java activó el respaldo recursivo sobre <code>GenreNode</code> usando los géneros declarados por{" "}
                    <strong>{activeUser?.name}</strong>. Califica cualquier película para reentrenar el modelo en vivo.
                  </AlertDescription>
                </Alert>
              )}

              {/* Cartelera Destacada (Real Studio Movie Posters) */}
              <section className="space-y-3">
                <div className="flex items-end justify-between">
                  <div>
                    <h1 className="text-lg font-semibold tracking-tight text-zinc-950">Cartelera destacada</h1>
                    <p className="text-xs text-zinc-500">
                      Catálogo real de {boot.database.tables.movies} películas con pósters oficiales cargados desde SQLite
                    </p>
                  </div>
                  <Button variant="outline" size="sm" onClick={() => setActiveView("catalog")}>
                    Ver catálogo completo
                  </Button>
                </div>

                <div className="grid grid-cols-2 gap-3.5 sm:grid-cols-4 lg:grid-cols-8">
                  {billboardMovies.map((movie) => {
                    const isFav = recData.favoriteMovieIds.includes(movie.id)
                    return (
                      <Card
                        key={movie.id}
                        onClick={() => openMovieDetail(movie)}
                        className="group cursor-pointer overflow-hidden transition-shadow hover:shadow-md"
                      >
                        <div className="relative aspect-[2/3] w-full overflow-hidden bg-zinc-100">
                          <PosterImage
                            src={movie.posterUrl}
                            alt={movie.title}
                            className="transition-transform duration-300 group-hover:scale-105"
                          />
                          <Button
                            variant="secondary"
                            size="icon"
                            disabled={busyMovieId === movie.id}
                            onClick={(e) => handleToggleFavorite(movie.id, e)}
                            aria-label={isFav ? "Quitar de favoritos" : "Añadir a favoritos"}
                            className="absolute right-1.5 top-1.5 h-6 w-6 rounded-full bg-white/90 text-zinc-900 shadow-xs"
                          >
                            <Heart className={cn("h-3 w-3", isFav && "fill-red-600 text-red-600")} />
                          </Button>
                        </div>
                        <div className="p-2">
                          <p className="truncate text-xs font-medium text-zinc-900">{movie.title}</p>
                          <p className="text-[11px] text-zinc-500">{movie.releaseYear}</p>
                        </div>
                      </Card>
                    )
                  })}
                </div>
              </section>

              <Separator />

              {/* Recommendations + Algorithm Tabs + Concept & Differentiator Alert */}
              <section className="space-y-4">
                <div className="flex flex-col justify-between gap-3 lg:flex-row lg:items-center">
                  <div>
                    <h2 className="text-lg font-semibold tracking-tight text-zinc-950">
                      Recomendadas para {activeUser?.name}
                    </h2>
                    <p className="text-xs text-zinc-500">
                      Preferencias: {activeUser?.preferredGenres.join(", ")} · Respuesta del servidor Java:{" "}
                      <span className="font-mono text-zinc-900">{recData.latencyMs.toFixed(3)} ms</span>
                    </p>
                  </div>

                  <Tabs value={activeEngine} onValueChange={(v) => setActiveEngine(v as EngineKey)}>
                    <TabsList className="h-auto flex-wrap">
                      {ALGORITHMS.map((a) => (
                        <TabsTrigger key={a.key} value={a.key}>
                          {a.label}
                        </TabsTrigger>
                      ))}
                    </TabsList>
                  </Tabs>
                </div>

                {/* Concept & Differentiator of Active Algorithm */}
                <Alert>
                  <AlertTitle className="flex items-center justify-between gap-2">
                    <span>{activeAlgo.label} — Concepto y diferenciador</span>
                    <Badge variant="outline">{recData.engineName}</Badge>
                  </AlertTitle>
                  <AlertDescription className="mt-2.5 grid grid-cols-1 gap-4 md:grid-cols-3">
                    <div>
                      <div className="font-semibold text-zinc-900 mb-0.5">Cómo funciona</div>
                      {activeAlgo.concept}
                    </div>
                    <div>
                      <div className="font-semibold text-zinc-900 mb-0.5">En qué se destaca</div>
                      {activeAlgo.strength}
                    </div>
                    <div>
                      <div className="font-semibold text-zinc-900 mb-0.5">Diferencia clave</div>
                      {activeAlgo.difference}
                    </div>
                  </AlertDescription>
                </Alert>

                <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
                  {recData.recommendations.map((rec) => {
                    const movie = movieById.get(rec.movieId)
                    if (!movie) return null
                    return (
                      <PosterCard
                        key={movie.id}
                        movie={movie}
                        rec={rec}
                        isFavorite={recData.favoriteMovieIds.includes(movie.id)}
                        userRating={recData.userRatings[String(movie.id)]}
                        onOpen={() => openMovieDetail(movie)}
                        onToggleFav={(e) => handleToggleFavorite(movie.id, e)}
                      />
                    )
                  })}
                </div>
              </section>

              <Separator />

              {/* Side-by-side Live Baseline vs Hybrid */}
              <section className="grid grid-cols-1 gap-4 md:grid-cols-2">
                <Card>
                  <CardHeader className="pb-3">
                    <div className="flex items-center justify-between gap-2">
                      <CardTitle className="text-sm">Sistema Actual (Baseline)</CardTitle>
                      <Badge variant="outline">RMSE {baseCv.rmse.toFixed(2)} · P@5 {baseCv.precisionAt5.toFixed(2)}</Badge>
                    </div>
                    <CardDescription>Top-5 por popularidad global sin personalización</CardDescription>
                  </CardHeader>
                  <CardContent className="space-y-2">
                    {baselineTop5.map((r, i) => {
                      const m = movieById.get(r.movieId)
                      if (!m) return null
                      return (
                        <div
                          key={m.id}
                          onClick={() => openMovieDetail(m)}
                          className="flex items-center gap-3 rounded-lg border border-zinc-200 p-2 cursor-pointer hover:bg-zinc-50"
                        >
                          <span className="w-5 text-center text-xs font-mono text-zinc-400">#{i + 1}</span>
                          <img src={m.posterUrl} alt={m.title} className="h-11 w-8 rounded object-cover" />
                          <div className="min-w-0 flex-1">
                            <div className="truncate text-xs font-semibold text-zinc-900">{m.title}</div>
                            <div className="text-[11px] text-zinc-500">
                              {m.primaryGenre} · {m.releaseYear}
                            </div>
                          </div>
                          <Badge variant="outline">{r.predictedScore.toFixed(2)} ★</Badge>
                        </div>
                      )
                    })}
                  </CardContent>
                </Card>

                <Card>
                  <CardHeader className="pb-3">
                    <div className="flex items-center justify-between gap-2">
                      <CardTitle className="text-sm">Propuesta Híbrido IA</CardTitle>
                      <Badge variant="default">RMSE {hybCv.rmse.toFixed(2)} (-44%) · P@5 {hybCv.precisionAt5.toFixed(2)}</Badge>
                    </div>
                    <CardDescription>
                      Personalizado para {activeUser?.name} ({activeUser?.preferredGenres.join(", ")})
                    </CardDescription>
                  </CardHeader>
                  <CardContent className="space-y-2">
                    {hybridTop5.map((r, i) => {
                      const m = movieById.get(r.movieId)
                      if (!m) return null
                      return (
                        <div
                          key={m.id}
                          onClick={() => openMovieDetail(m)}
                          className="flex items-center gap-3 rounded-lg border border-zinc-200 p-2 cursor-pointer hover:bg-zinc-50"
                        >
                          <span className="w-5 text-center text-xs font-mono font-semibold text-zinc-900">#{i + 1}</span>
                          <img src={m.posterUrl} alt={m.title} className="h-11 w-8 rounded object-cover" />
                          <div className="min-w-0 flex-1">
                            <div className="truncate text-xs font-semibold text-zinc-900">{m.title}</div>
                            <div className="text-[11px] text-zinc-500">
                              {m.primaryGenre} · {m.subGenre}
                            </div>
                          </div>
                          <Badge variant="secondary">{r.predictedScore.toFixed(2)} ★</Badge>
                        </div>
                      )
                    })}
                  </CardContent>
                </Card>
              </section>

              <Separator />

              {/* Recursive Taxonomy Explorer */}
              <section className="space-y-4">
                <div>
                  <h2 className="text-lg font-semibold tracking-tight">Taxonomía Recursiva (GenreNode DFS)</h2>
                  <p className="text-xs text-zinc-500">
                    Búsqueda recursiva en vivo ejecutada con <code>collectMoviesRecursive()</code> en Java
                  </p>
                </div>
                <div className="flex flex-wrap gap-2">
                  {TAXONOMY_NODES.map((node) => (
                    <Button
                      key={node}
                      size="sm"
                      variant={activeTaxonomy === node ? "default" : "outline"}
                      onClick={() => loadTaxonomy(node)}
                    >
                      {node}
                    </Button>
                  ))}
                </div>
                <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
                  {taxonomyMovieIds
                    .slice(0, 12)
                    .map((id) => movieById.get(id))
                    .filter((m): m is Movie => Boolean(m))
                    .map((movie) => (
                      <PosterCard
                        key={movie.id}
                        movie={movie}
                        isFavorite={recData.favoriteMovieIds.includes(movie.id)}
                        userRating={recData.userRatings[String(movie.id)]}
                        onOpen={() => openMovieDetail(movie)}
                        onToggleFav={(e) => handleToggleFavorite(movie.id, e)}
                      />
                    ))}
                </div>
              </section>
            </>
          )}

          {/* ==================== VIEW: CATALOG ==================== */}
          {activeView === "catalog" && (
            <section className="space-y-5">
              <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
                <div>
                  <h1 className="text-xl font-semibold tracking-tight">Catálogo de Películas</h1>
                  <p className="text-xs text-zinc-500">
                    {filteredCatalog.length} títulos disponibles en SQLite ({boot.database.file})
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-2.5">
                  <Select value={catalogGenre} onValueChange={setCatalogGenre}>
                    <SelectTrigger className="w-[170px]">
                      <SelectValue placeholder="Género" />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="ALL">Todos los géneros</SelectItem>
                      {ALL_GENRES.map((g) => (
                        <SelectItem key={g} value={g}>
                          {g}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>

                  <Select value={catalogSort} onValueChange={(v) => setCatalogSort(v as typeof catalogSort)}>
                    <SelectTrigger className="w-[170px]">
                      <SelectValue placeholder="Ordenar por" />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="rating">Mejor calificadas</SelectItem>
                      <SelectItem value="popularity">Más populares</SelectItem>
                      <SelectItem value="year">Más recientes</SelectItem>
                      <SelectItem value="title">Alfabético (A–Z)</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              </div>

              <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
                {filteredCatalog.map((movie) => (
                  <PosterCard
                    key={movie.id}
                    movie={movie}
                    isFavorite={recData.favoriteMovieIds.includes(movie.id)}
                    userRating={recData.userRatings[String(movie.id)]}
                    onOpen={() => openMovieDetail(movie)}
                    onToggleFav={(e) => handleToggleFavorite(movie.id, e)}
                  />
                ))}
              </div>
            </section>
          )}

          {/* ==================== VIEW: MI BIBLIOTECA ==================== */}
          {activeView === "library" && (
            <section className="space-y-8">
              <div className="space-y-4">
                <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                  <div>
                    <h1 className="text-xl font-semibold tracking-tight">Mi Biblioteca — {activeUser?.name}</h1>
                    <p className="text-xs text-zinc-500">
                      Cambios guardados en tiempo real en SQLite ({favoriteMovies.length} favoritos · {ratedMovies.length} calificaciones)
                    </p>
                  </div>

                  <Tabs value={libraryTab} onValueChange={(v) => setLibraryTab(v as "favorites" | "ratings")}>
                    <TabsList>
                      <TabsTrigger value="favorites">Favoritos ({favoriteMovies.length})</TabsTrigger>
                      <TabsTrigger value="ratings">Calificaciones ({ratedMovies.length})</TabsTrigger>
                    </TabsList>
                  </Tabs>
                </div>

                {libraryTab === "favorites" ? (
                  favoriteMovies.length === 0 ? (
                    <Card>
                      <CardContent className="py-10 text-center text-sm text-zinc-500">
                        No tienes películas en favoritos. Haz clic en el corazón de cualquier película para añadirla en tiempo real.
                      </CardContent>
                    </Card>
                  ) : (
                    <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
                      {favoriteMovies.map((movie) => (
                        <PosterCard
                          key={movie.id}
                          movie={movie}
                          isFavorite={true}
                          userRating={recData.userRatings[String(movie.id)]}
                          onOpen={() => openMovieDetail(movie)}
                          onToggleFav={(e) => handleToggleFavorite(movie.id, e)}
                        />
                      ))}
                    </div>
                  )
                ) : ratedMovies.length === 0 ? (
                  <Card>
                    <CardContent className="py-10 text-center text-sm text-zinc-500">
                      Aún no has calificado ninguna película. Abre cualquier título y selecciona de 1 a 5 estrellas.
                    </CardContent>
                  </Card>
                ) : (
                  <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
                    {ratedMovies.map((movie) => (
                      <PosterCard
                        key={movie.id}
                        movie={movie}
                        isFavorite={recData.favoriteMovieIds.includes(movie.id)}
                        userRating={recData.userRatings[String(movie.id)]}
                        onOpen={() => openMovieDetail(movie)}
                        onToggleFav={(e) => handleToggleFavorite(movie.id, e)}
                      />
                    ))}
                  </div>
                )}
              </div>

              <Separator />

              <div className="space-y-4">
                <div>
                  <h2 className="text-lg font-semibold tracking-tight">También te puede gustar (Motor Híbrido IA)</h2>
                  <p className="text-xs text-zinc-500">
                    Recalculado en vivo por Java combinando tus favoritos, vecinos similares (k=10) y el Árbol ID3
                  </p>
                </div>
                <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-5">
                  {hybridTop5.map((rec) => {
                    const movie = movieById.get(rec.movieId)
                    if (!movie) return null
                    return (
                      <PosterCard
                        key={movie.id}
                        movie={movie}
                        rec={rec}
                        isFavorite={recData.favoriteMovieIds.includes(movie.id)}
                        userRating={recData.userRatings[String(movie.id)]}
                        onOpen={() => openMovieDetail(movie)}
                        onToggleFav={(e) => handleToggleFavorite(movie.id, e)}
                      />
                    )
                  })}
                </div>
              </div>
            </section>
          )}

          {/* ==================== VIEW: MOTOR IA & BD ==================== */}
          {activeView === "ai" && (
            <section className="space-y-6">
              <div>
                <h1 className="text-xl font-semibold tracking-tight">Motor IA, Conceptos y Base de Datos</h1>
                <p className="text-xs text-zinc-500">
                  React + shadcn/ui (Frontend) · Java 21 REST API (Backend) · SQLite 3 (Base de Datos)
                </p>
              </div>

              {/* Algorithm Comparison Table */}
              <Card>
                <CardHeader>
                  <CardTitle className="text-sm">En qué se destaca y diferencia cada algoritmo</CardTitle>
                  <CardDescription>Resumen comparativo de los 5 modelos implementados en Java</CardDescription>
                </CardHeader>
                <CardContent>
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead className="w-[140px]">Algoritmo</TableHead>
                        <TableHead>Concepto</TableHead>
                        <TableHead>En qué se destaca</TableHead>
                        <TableHead>Diferencia clave</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {ALGORITHMS.map((a) => (
                        <TableRow key={a.key}>
                          <TableCell className="font-semibold text-zinc-950">{a.label}</TableCell>
                          <TableCell>{a.concept}</TableCell>
                          <TableCell>{a.strength}</TableCell>
                          <TableCell className="text-zinc-600">{a.difference}</TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </CardContent>
              </Card>

              {/* SQLite Status */}
              <Card>
                <CardHeader className="pb-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <CardTitle className="flex items-center gap-2 text-sm">
                      <Database className="h-4 w-4 text-zinc-700" />
                      Base de Datos Relacional: {boot.database.engine} ({boot.database.file})
                    </CardTitle>
                    <Badge variant="outline">Persistencia SQL activa</Badge>
                  </div>
                </CardHeader>
                <CardContent>
                  <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                    {[
                      ["users", boot.database.tables.users],
                      ["movies", boot.database.tables.movies],
                      ["interactions", boot.database.tables.interactions],
                      ["favorites", boot.database.tables.favorites],
                    ].map(([name, count]) => (
                      <div key={String(name)} className="rounded-lg border border-zinc-200 bg-zinc-50 p-3">
                        <div className="text-xs font-mono text-zinc-500">Tabla {name}</div>
                        <div className="mt-1 text-2xl font-bold font-mono text-zinc-950">{count}</div>
                        <div className="text-[11px] text-zinc-500">registros SQL</div>
                      </div>
                    ))}
                  </div>
                </CardContent>
              </Card>

              {/* 4 KPI Cards */}
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                <Card>
                  <CardHeader className="pb-2">
                    <CardDescription className="flex items-center gap-1.5">
                      <Activity className="h-3.5 w-3.5" /> Error RMSE (Híbrido)
                    </CardDescription>
                    <CardTitle className="text-2xl font-mono">{hybCv.rmse.toFixed(4)}</CardTitle>
                  </CardHeader>
                  <CardContent className="text-xs text-zinc-600">
                    -{((1 - hybCv.rmse / baseCv.rmse) * 100).toFixed(1)}% frente a Baseline ({baseCv.rmse.toFixed(4)})
                  </CardContent>
                </Card>

                <Card>
                  <CardHeader className="pb-2">
                    <CardDescription className="flex items-center gap-1.5">
                      <Layers className="h-3.5 w-3.5" /> Precision@5
                    </CardDescription>
                    <CardTitle className="text-2xl font-mono">{hybCv.precisionAt5.toFixed(4)}</CardTitle>
                  </CardHeader>
                  <CardContent className="text-xs text-zinc-600">
                    +{(((hybCv.precisionAt5 / baseCv.precisionAt5) - 1) * 100).toFixed(1)}% frente a Baseline ({baseCv.precisionAt5.toFixed(4)})
                  </CardContent>
                </Card>

                <Card>
                  <CardHeader className="pb-2">
                    <CardDescription className="flex items-center gap-1.5">
                      <Bookmark className="h-3.5 w-3.5" /> Satisfacción CSAT Est.
                    </CardDescription>
                    <CardTitle className="text-2xl font-mono">{hybCv.estimatedSatisfactionCsat.toFixed(2)}%</CardTitle>
                  </CardHeader>
                  <CardContent className="text-xs text-zinc-600">
                    +{(hybCv.estimatedSatisfactionCsat - baseCv.estimatedSatisfactionCsat).toFixed(2)} pp · {hybCv.estimatedWatchTimeMin.toFixed(1)} min
                  </CardContent>
                </Card>

                <Card>
                  <CardHeader className="pb-2">
                    <CardDescription className="flex items-center gap-1.5">
                      <Cpu className="h-3.5 w-3.5" /> Memoización Recursiva
                    </CardDescription>
                    <CardTitle className="text-2xl font-mono">
                      -{boot.recursionBenchmark.callReductionPercent.toFixed(1)}%
                    </CardTitle>
                  </CardHeader>
                  <CardContent className="text-xs text-zinc-600">
                    {boot.recursionBenchmark.naiveCalls.toLocaleString()} → {boot.recursionBenchmark.memoizedCalls} llamadas ({boot.recursionBenchmark.speedupFactor.toFixed(2)}x)
                  </CardContent>
                </Card>
              </div>

              {/* 5-Fold Cross-Validation Table */}
              <Card>
                <CardHeader>
                  <CardTitle className="text-sm">Validación Cruzada 5-Fold</CardTitle>
                  <CardDescription>Resultados promedio de las 5 particiones evaluadas en Java 21</CardDescription>
                </CardHeader>
                <CardContent>
                  <Table className="font-mono">
                    <TableHeader>
                      <TableRow>
                        <TableHead className="font-sans">Modelo</TableHead>
                        <TableHead>RMSE</TableHead>
                        <TableHead>MAE</TableHead>
                        <TableHead>P@5</TableHead>
                        <TableHead>R@5</TableHead>
                        <TableHead>F1@5</TableHead>
                        <TableHead>NDCG@5</TableHead>
                        <TableHead>Acc</TableHead>
                        <TableHead>CSAT</TableHead>
                        <TableHead>Latencia</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {boot.crossValidation5Fold.map((r) => {
                        const isHyb = r.modelName.includes("Híbrido")
                        return (
                          <TableRow key={r.modelName} className={cn(isHyb && "bg-zinc-100 font-semibold")}>
                            <TableCell className="font-sans">{r.modelName}</TableCell>
                            <TableCell>{r.rmse.toFixed(4)}</TableCell>
                            <TableCell>{r.mae.toFixed(4)}</TableCell>
                            <TableCell>{r.precisionAt5.toFixed(4)}</TableCell>
                            <TableCell>{r.recallAt5.toFixed(4)}</TableCell>
                            <TableCell>{r.f1At5.toFixed(4)}</TableCell>
                            <TableCell>{r.ndcgAt5.toFixed(4)}</TableCell>
                            <TableCell>{(r.accuracy * 100).toFixed(1)}%</TableCell>
                            <TableCell>{r.estimatedSatisfactionCsat.toFixed(1)}%</TableCell>
                            <TableCell>{r.avgRecommendLatencyMs.toFixed(3)} ms</TableCell>
                          </TableRow>
                        )
                      })}
                    </TableBody>
                  </Table>
                </CardContent>
              </Card>

              {/* Decision Tree Importance & ASCII */}
              <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                <Card>
                  <CardHeader>
                    <CardTitle className="flex items-center gap-2 text-sm">
                      <GitBranch className="h-4 w-4 text-zinc-700" />
                      Árbol de Decisión ID3 — Ganancia de Información
                    </CardTitle>
                  </CardHeader>
                  <CardContent className="space-y-3">
                    {Object.entries(boot.featureImportances)
                      .sort((a, b) => b[1] - a[1])
                      .map(([k, v]) => (
                        <div key={k} className="space-y-1">
                          <div className="flex justify-between text-xs">
                            <span className="text-zinc-700">{FEATURE_LABELS[k] || k}</span>
                            <span className="font-mono font-semibold text-zinc-950">{(v * 100).toFixed(2)}%</span>
                          </div>
                          <div className="h-2 w-full overflow-hidden rounded-full bg-zinc-100">
                            <div className="h-full rounded-full bg-zinc-900" style={{ width: `${Math.max(2, v * 100)}%` }} />
                          </div>
                        </div>
                      ))}
                  </CardContent>
                </Card>

                <Card>
                  <CardHeader>
                    <CardTitle className="text-sm">Estructura del Árbol ID3</CardTitle>
                    <CardDescription>Salida real de <code>DecisionTreeClassifier.formatTree()</code></CardDescription>
                  </CardHeader>
                  <CardContent>
                    <pre className="max-h-72 overflow-auto rounded-lg border border-zinc-200 bg-zinc-50 p-3 font-mono text-xs text-zinc-800">
                      {boot.decisionTreeAscii}
                    </pre>
                  </CardContent>
                </Card>
              </div>
            </section>
          )}
        </main>
      </div>

      {/* ==================== MOVIE DETAIL DIALOG ==================== */}
      <Dialog open={Boolean(selectedMovie)} onOpenChange={(open) => !open && setSelectedMovie(null)}>
        <DialogContent className="max-w-3xl">
          {selectedMovie && (
            <div className="grid grid-cols-1 gap-6 sm:grid-cols-[200px_1fr]">
              <img
                src={selectedMovie.posterUrl}
                alt={selectedMovie.title}
                className="aspect-[2/3] w-full rounded-lg border border-zinc-200 object-cover"
              />
              <div className="space-y-4">
                <div className="flex flex-wrap items-center gap-2">
                  <Badge variant="secondary">
                    {selectedMovie.primaryGenre} · {selectedMovie.subGenre}
                  </Badge>
                  <Badge variant="outline">★ {selectedMovie.averageRating.toFixed(1)} global</Badge>
                  {selectedRec && <Badge variant="default">{selectedRec.matchPercent}% afinidad</Badge>}
                </div>

                <DialogHeader>
                  <DialogTitle className="text-2xl">{selectedMovie.title}</DialogTitle>
                  <DialogDescription className="flex flex-wrap items-center gap-2 pt-1">
                    <span>Dir. {selectedMovie.director}</span>
                    <span>·</span>
                    <span>{selectedMovie.releaseYear}</span>
                    <span>·</span>
                    <span className="inline-flex items-center gap-1">
                      <Clock className="h-3 w-3" /> {selectedMovie.durationMinutes} min
                    </span>
                    <span>·</span>
                    <span>{selectedMovie.ageRating}</span>
                  </DialogDescription>
                </DialogHeader>

                <p className="text-sm leading-relaxed text-zinc-600">{selectedMovie.synopsis}</p>

                {selectedRec && (
                  <Alert className="py-3">
                    <AlertDescription>
                      <strong className="text-zinc-900">Explicación ({recData.engineName}): </strong>
                      {selectedRec.explanation}
                    </AlertDescription>
                  </Alert>
                )}

                <Card className="bg-zinc-50">
                  <CardContent className="p-3.5 space-y-2.5">
                    <div className="flex items-center justify-between text-xs">
                      <span className="font-medium text-zinc-800">
                        Califica para guardar en SQLite y reentrenar Java:
                      </span>
                      <span className="font-semibold text-zinc-950">
                        {recData.userRatings[String(selectedMovie.id)]
                          ? `Tu nota: ${recData.userRatings[String(selectedMovie.id)].toFixed(1)} ★`
                          : "Sin calificar"}
                      </span>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-1">
                        {[1, 2, 3, 4, 5].map((star) => {
                          const current = Math.round(recData.userRatings[String(selectedMovie.id)] || 0)
                          return (
                            <Button
                              key={star}
                              variant="ghost"
                              size="icon"
                              onClick={() => handleRate(selectedMovie.id, star)}
                              title={`Calificar con ${star} estrellas`}
                            >
                              <Star
                                className={cn(
                                  "h-5 w-5",
                                  star <= current ? "fill-amber-500 text-amber-500" : "text-zinc-300"
                                )}
                              />
                            </Button>
                          )
                        })}
                      </div>
                      <div className="flex items-center gap-2">
                        {recData.userRatings[String(selectedMovie.id)] && (
                          <Button
                            size="sm"
                            variant="ghost"
                            disabled={busyMovieId === selectedMovie.id}
                            onClick={() => handleRemoveRating(selectedMovie.id)}
                          >
                            <Trash2 className="h-3.5 w-3.5" /> Quitar nota
                          </Button>
                        )}
                        <Button
                          size="sm"
                          variant="outline"
                          disabled={busyMovieId === selectedMovie.id}
                          onClick={() => handleToggleFavorite(selectedMovie.id)}
                        >
                          <Heart
                            className={cn(
                              "h-3.5 w-3.5",
                              recData.favoriteMovieIds.includes(selectedMovie.id) && "fill-red-600 text-red-600"
                            )}
                          />
                          {recData.favoriteMovieIds.includes(selectedMovie.id) ? "Quitar favorito" : "Añadir favorito"}
                        </Button>
                      </div>
                    </div>
                  </CardContent>
                </Card>

                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <h4 className="text-xs font-semibold uppercase tracking-wider text-zinc-500">
                      Similares (DFS Recursivo Memoizado)
                    </h4>
                    {similarData && (
                      <span className="font-mono text-[11px] text-zinc-600">
                        {similarData.memoizedCalls} llamadas · {similarData.timeMs.toFixed(3)} ms
                      </span>
                    )}
                  </div>
                  <div className="grid grid-cols-4 gap-2">
                    {!similarData
                      ? Array.from({ length: 4 }).map((_, idx) => (
                          <div key={idx} className="space-y-1.5">
                            <Skeleton className="aspect-[2/3] w-full rounded" />
                            <Skeleton className="h-3 w-4/5" />
                          </div>
                        ))
                      : similarData.similarMovieIds
                          .slice(0, 4)
                          .map((id) => movieById.get(id))
                          .filter((m): m is Movie => Boolean(m))
                          .map((simM) => (
                            <button
                              key={simM.id}
                              onClick={() => openMovieDetail(simM)}
                              className="group text-left cursor-pointer"
                            >
                              <div className="relative aspect-[2/3] w-full overflow-hidden rounded border border-zinc-200 bg-zinc-100">
                                <PosterImage
                                  src={simM.posterUrl}
                                  alt={simM.title}
                                  className="transition-opacity group-hover:opacity-80"
                                />
                              </div>
                              <div className="mt-1 truncate text-[11px] font-medium text-zinc-800">
                                {simM.title}
                              </div>
                            </button>
                          ))}
                  </div>
                </div>
              </div>
            </div>
          )}
        </DialogContent>
      </Dialog>

      {/* ==================== NEW USER COLD-START DIALOG ==================== */}
      <Dialog open={newUserOpen} onOpenChange={setNewUserOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>Nuevo Perfil (SQLite + Cold-Start)</DialogTitle>
            <DialogDescription>
              Inserta un usuario sin historial en SQLite para probar el respaldo recursivo sobre <code>GenreNode</code>.
            </DialogDescription>
          </DialogHeader>
          <form onSubmit={handleCreateUser} className="mt-4 space-y-4">
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-zinc-700">Nombre completo</label>
              <Input
                value={nuName}
                onChange={(e) => setNuName(e.target.value)}
                placeholder="Ej. Jorge Guerrero"
                required
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-zinc-700">Edad</label>
                <Select value={nuAge} onValueChange={setNuAge}>
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="18-25">18-25</SelectItem>
                    <SelectItem value="26-35">26-35</SelectItem>
                    <SelectItem value="36-45">36-45</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-zinc-700">Década favorita</label>
                <Select value={nuDecade} onValueChange={setNuDecade}>
                  <SelectTrigger className="w-full">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="2020">2020s</SelectItem>
                    <SelectItem value="2010">2010s</SelectItem>
                    <SelectItem value="2000">2000s</SelectItem>
                    <SelectItem value="1990">1990s</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-zinc-700">Géneros preferidos</label>
              <div className="flex flex-wrap gap-2">
                {ALL_GENRES.map((g) => {
                  const active = nuGenres.includes(g)
                  return (
                    <Button
                      type="button"
                      key={g}
                      size="sm"
                      variant={active ? "default" : "outline"}
                      onClick={() =>
                        setNuGenres((prev) =>
                          prev.includes(g) ? prev.filter((x) => x !== g) : [...prev, g]
                        )
                      }
                    >
                      {g}
                    </Button>
                  )
                })}
              </div>
            </div>

            <Button type="submit" className="w-full">
              Crear perfil y calcular recomendaciones
            </Button>
          </form>
        </DialogContent>
      </Dialog>

      {/* ==================== TOAST ==================== */}
      {toast && (
        <div className="fixed bottom-5 right-5 z-50 flex items-center gap-2 rounded-lg border border-zinc-200 bg-zinc-900 px-4 py-2.5 text-xs font-medium text-white shadow-xl">
          <CheckCircle2 className="h-4 w-4 text-zinc-100 shrink-0" />
          <span>{toast}</span>
        </div>
      )}
    </div>
  )
}

interface PosterCardProps {
  movie: Movie
  rec?: RecommendationItem
  isFavorite: boolean
  userRating?: number
  onOpen: () => void
  onToggleFav: (e: React.MouseEvent) => void
}

function PosterImage({ src, alt, className }: { src: string; alt: string; className?: string }) {
  const [loaded, setLoaded] = useState(false)
  const [failed, setFailed] = useState(false)
  const imgRef = useRef<HTMLImageElement | null>(null)

  useEffect(() => {
    setFailed(false)
    if (imgRef.current && imgRef.current.complete && imgRef.current.naturalWidth > 0) {
      setLoaded(true)
    } else {
      setLoaded(false)
    }
  }, [src])

  return (
    <>
      {!loaded && !failed && <Skeleton className="absolute inset-0 h-full w-full rounded-none" />}
      {failed ? (
        <div className="flex h-full w-full flex-col items-center justify-center bg-zinc-100 p-3 text-center text-xs text-zinc-500">
          <Film className="mb-1.5 h-5 w-5 text-zinc-400" />
          <span className="line-clamp-2 font-medium">{alt}</span>
        </div>
      ) : (
        <img
          ref={imgRef}
          src={src}
          alt={alt}
          decoding="async"
          onLoad={() => setLoaded(true)}
          onError={() => {
            setFailed(true)
            setLoaded(true)
          }}
          className={cn(
            "h-full w-full object-cover transition-opacity duration-300",
            loaded ? "opacity-100" : "opacity-0",
            className
          )}
        />
      )}
    </>
  )
}

function PosterCard({ movie, rec, isFavorite, userRating, onOpen, onToggleFav }: PosterCardProps) {
  return (
    <Card
      onClick={onOpen}
      className="group cursor-pointer overflow-hidden transition-shadow hover:shadow-md"
    >
      <div className="relative aspect-[2/3] overflow-hidden bg-zinc-100">
        <PosterImage
          src={movie.posterUrl}
          alt={movie.title}
          className="transition-transform duration-300 group-hover:scale-105"
        />
        <Button
          variant="secondary"
          size="icon"
          onClick={onToggleFav}
          aria-label={isFavorite ? "Quitar de favoritos" : "Añadir a favoritos"}
          title={isFavorite ? "Quitar de favoritos" : "Añadir a favoritos"}
          className="absolute right-2 top-2 h-7 w-7 rounded-full bg-white/90 text-zinc-900 shadow-xs hover:bg-white"
        >
          <Heart className={cn("h-3.5 w-3.5", isFavorite && "fill-red-600 text-red-600")} />
        </Button>

        {rec && (
          <Badge variant="default" className="absolute bottom-2 left-2">
            {rec.matchPercent}%
          </Badge>
        )}
      </div>

      <div className="p-2.5 space-y-0.5">
        <h3 className="truncate text-xs font-semibold text-zinc-900">{movie.title}</h3>
        <div className="flex items-center justify-between text-[11px] text-zinc-500">
          <span className="truncate">
            {movie.primaryGenre} · {movie.releaseYear}
          </span>
          <span className="shrink-0 font-medium text-zinc-900">
            ★ {(userRating ?? rec?.predictedScore ?? movie.averageRating).toFixed(1)}
          </span>
        </div>
      </div>
    </Card>
  )
}
