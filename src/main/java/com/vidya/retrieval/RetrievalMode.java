package com.vidya.retrieval;

import java.util.Locale;

public enum RetrievalMode {
    /** Embedding similarity only (semantic). */
    VECTOR,
    /** BM25 keyword search only. */
    BM25,
    /** Both, merged with Reciprocal Rank Fusion. */
    HYBRID;

    public static RetrievalMode parse(String s, RetrievalMode fallback) {
        if (s == null || s.isBlank()) return fallback;
        try {
            return valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
