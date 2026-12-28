package com.vidya.retrieval;

import com.vidya.ingest.Chunk;

/** A retrieved chunk plus why it was retrieved. */
public record ScoredChunk(Chunk chunk, double score, Integer vectorRank, Double vectorSimilarity, Integer bm25Rank) {
}
