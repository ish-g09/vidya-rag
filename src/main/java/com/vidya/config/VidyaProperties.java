package com.vidya.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * All tunable knobs in one place (see application.yml).
 */
@ConfigurationProperties(prefix = "vidya")
public record VidyaProperties(
        String documentPath,      // the PDF we answer questions about
        String indexDir,          // where computed embeddings are cached
        int chunkSize,            // characters per chunk
        int chunkOverlap,         // characters shared between neighbouring chunks
        int topK,                 // passages handed to the LLM
        String chatModel,         // default local model, e.g. llama3.2:3b
        String embeddingModel,    // local embedding model, e.g. nomic-embed-text
        String retrievalMode,     // VECTOR, BM25 or HYBRID
        String ollamaBaseUrl,
        String voskModelPath,     // offline speech-to-text model folder
        String evalQuestionsPath,
        String evalResultsDir
) {
}
