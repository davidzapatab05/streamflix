export interface User {
  id: number
  name: string
  ageGroup: string
  preferredGenres: string[]
  preferredDecade: number
  languagePreference: string
  avgWatchMinutes: number
  watchedCount: number
}

export interface Movie {
  id: number
  title: string
  primaryGenre: string
  subGenre: string
  director: string
  releaseYear: number
  durationMinutes: number
  ageRating: string
  language: string
  popularityScore: number
  averageRating: number
  tags: string[]
  synopsis: string
  posterUrl: string
}

export interface RecommendationItem {
  movieId: number
  predictedScore: number
  confidence: number
  matchPercent: number
  explanation: string
  engineName: string
}

export interface RecommendationResponse {
  userId: number
  engineKey: string
  engineName: string
  latencyMs: number
  isColdStart: boolean
  watchedMovieIds: number[]
  favoriteMovieIds: number[]
  userRatings: Record<string, number>
  recommendations: RecommendationItem[]
}

export interface CvModelResult {
  modelName: string
  rmse: number
  mae: number
  precisionAt5: number
  recallAt5: number
  f1At5: number
  ndcgAt5: number
  accuracy: number
  trainTimeMs: number
  avgRecommendLatencyMs: number
  estimatedSatisfactionCsat: number
  estimatedWatchTimeMin: number
}

export interface BootstrapResponse {
  database: {
    engine: string
    file: string
    tables: {
      users: number
      movies: number
      interactions: number
      favorites: number
    }
  }
  users: User[]
  movies: Movie[]
  eda: {
    userCount: number
    movieCount: number
    interactionCount: number
    meanRating: number
    stdRating: number
    positiveRate: number
    meanCompletionRate: number
    pearsonCompletionVsRating: number
  }
  featureImportances: Record<string, number>
  decisionTreeAscii: string
  recursionBenchmark: {
    maxDepth: number
    startMovieId: number
    reachableMoviesCount: number
    naiveCalls: number
    memoizedCalls: number
    naiveTimeMs: number
    memoizedTimeMs: number
    callReductionPercent: number
    speedupFactor: number
  }
  crossValidation5Fold: CvModelResult[]
}

export interface SimilarResponse {
  movieId: number
  depth: number
  memoizedCalls: number
  timeMs: number
  similarMovieIds: number[]
}
