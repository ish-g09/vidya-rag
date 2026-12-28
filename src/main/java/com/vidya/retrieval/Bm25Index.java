package com.vidya.retrieval;

import com.vidya.ingest.Chunk;

import java.util.*;

/**
 * Classic Okapi BM25 keyword search, written from scratch (no library).
 * Good at exact terms that embeddings blur: course codes (PC305), numbers (163), names.
 */
public class Bm25Index {

    private static final double K1 = 1.2;
    private static final double B = 0.75;
    private static final Set<String> STOP = Set.of(
            "the", "a", "an", "of", "and", "or", "in", "on", "to", "for", "is", "are", "was", "be", "by",
            "with", "what", "which", "who", "how", "many", "much", "does", "do", "this", "that", "it", "as",
            "at", "from", "under", "per", "its", "there", "their", "can", "should", "will", "into", "about");

    private final List<Map<String, Integer>> termFreqs = new ArrayList<>();
    private final int[] docLengths;
    private final Map<String, Integer> docFreq = new HashMap<>();
    private final double avgDocLength;

    public Bm25Index(List<Chunk> chunks) {
        docLengths = new int[chunks.size()];
        long total = 0;
        for (int i = 0; i < chunks.size(); i++) {
            List<String> tokens = tokenize(chunks.get(i).indexText());
            Map<String, Integer> tf = new HashMap<>();
            for (String t : tokens) tf.merge(t, 1, Integer::sum);
            termFreqs.add(tf);
            for (String t : tf.keySet()) docFreq.merge(t, 1, Integer::sum);
            docLengths[i] = tokens.size();
            total += tokens.size();
        }
        avgDocLength = chunks.isEmpty() ? 1 : (double) total / chunks.size();
    }

    public static List<String> tokenize(String text) {
        List<String> out = new ArrayList<>();
        for (String raw : text.toLowerCase(Locale.ROOT).split("[^a-z0-9.]+")) {
            String t = raw.replaceAll("^\\.+|\\.+$", ""); // keep 5.5 but drop trailing dots
            if (t.isEmpty() || STOP.contains(t)) continue;
            out.add(t);
        }
        return out;
    }

    /** Returns chunk indices with scores, best first. */
    public List<double[]> search(String query, int limit) {
        List<String> q = tokenize(query);
        int n = docLengths.length;
        double[] scores = new double[n];
        for (String term : new LinkedHashSet<>(q)) {
            Integer df = docFreq.get(term);
            if (df == null) continue;
            double idf = Math.log(1 + (n - df + 0.5) / (df + 0.5));
            for (int i = 0; i < n; i++) {
                Integer f = termFreqs.get(i).get(term);
                if (f == null) continue;
                double norm = f * (K1 + 1) / (f + K1 * (1 - B + B * docLengths[i] / avgDocLength));
                scores[i] += idf * norm;
            }
        }
        List<double[]> ranked = new ArrayList<>();
        for (int i = 0; i < n; i++) if (scores[i] > 0) ranked.add(new double[]{i, scores[i]});
        ranked.sort((a, b) -> Double.compare(b[1], a[1]));
        return ranked.subList(0, Math.min(limit, ranked.size()));
    }
}
