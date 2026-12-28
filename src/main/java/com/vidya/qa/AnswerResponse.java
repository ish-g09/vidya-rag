package com.vidya.qa;

import java.util.List;

public record AnswerResponse(
        String question,
        String answer,
        boolean refused,          // true when the model said the answer is not in the document
        List<Citation> sources,   // passages given to the model, cited ones flagged
        String model,
        String retrievalMode,
        long retrievalMs,
        long generationMs,
        long totalMs
) {
    public record Citation(int passage, int page, String section, String text, boolean cited,
                           double score, Integer vectorRank, Integer bm25Rank) {}
}
