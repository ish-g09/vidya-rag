package com.vidya.eval;

import java.util.List;
import java.util.Map;

public final class EvalModels {

    private EvalModels() {}

    public record ItemResult(String id, String category, String question, String expected, String answer,
                             boolean refused, String verdict, double score, double factCoverage,
                             boolean retrievalHit, List<Integer> retrievedPages, List<Integer> citedPages,
                             long latencyMs) {}

    public record Summary(int total, double accuracy, Map<String, Double> accuracyByCategory,
                          double hallucinationRate, int hallucinations, int falseRefusals,
                          double retrievalHitRate, double avgLatencyMs, long p50LatencyMs, long p95LatencyMs,
                          long peakModelMemoryMb, long peakJvmRssMb, long totalModelAndAppMb) {}

    public record Run(String id, String label, String model, String retrievalMode, int chunkSize, int topK,
                      String startedAt, long durationSec, Summary summary, List<ItemResult> items) {}

    public record RunRequest(String label, String model, String mode) {}

    public record Status(boolean running, String runId, int done, int total, String current, String error) {}
}
