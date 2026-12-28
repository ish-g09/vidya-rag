package com.vidya.retrieval;

import com.vidya.ingest.Chunk;
import com.vidya.ingest.IndexService;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Finds the passages most relevant to a question.
 * VECTOR = meaning-based, BM25 = keyword-based, HYBRID = both fused with
 * Reciprocal Rank Fusion (score = sum of 1 / (60 + rank)).
 */
@Service
public class Retriever {

    private static final int CANDIDATES = 20;
    private static final int RRF_K = 60;

    private final IndexService index;
    private final EmbeddingModel embeddingModel;

    private volatile List<Chunk> bm25Chunks;  // the chunk list the BM25 index was built from
    private volatile Bm25Index bm25;

    public Retriever(IndexService index, EmbeddingModel embeddingModel) {
        this.index = index;
        this.embeddingModel = embeddingModel;
    }

    public List<ScoredChunk> retrieve(String question, RetrievalMode mode, int k) {
        if (!index.isReady()) throw new IllegalStateException("Index is still being built: " + index.state());
        List<Chunk> chunks = index.chunks();

        Map<Integer, Integer> vecRank = new HashMap<>();
        Map<Integer, Double> vecSim = new HashMap<>();
        Map<Integer, Integer> kwRank = new HashMap<>();

        if (mode != RetrievalMode.BM25) {
            float[] q = embeddingModel.embed("search_query: " + question);
            List<float[]> vectors = index.vectors();
            Integer[] order = new Integer[chunks.size()];
            double[] sims = new double[chunks.size()];
            for (int i = 0; i < chunks.size(); i++) {
                order[i] = i;
                sims[i] = cosine(q, vectors.get(i));
            }
            Arrays.sort(order, (a, b) -> Double.compare(sims[b], sims[a]));
            for (int r = 0; r < Math.min(CANDIDATES, order.length); r++) {
                vecRank.put(order[r], r + 1);
                vecSim.put(order[r], sims[order[r]]);
            }
        }
        if (mode != RetrievalMode.VECTOR) {
            List<double[]> hits = bm25(chunks).search(question, CANDIDATES);
            for (int r = 0; r < hits.size(); r++) kwRank.put((int) hits.get(r)[0], r + 1);
        }

        Set<Integer> candidates = new HashSet<>(vecRank.keySet());
        candidates.addAll(kwRank.keySet());
        List<ScoredChunk> out = new ArrayList<>();
        for (int id : candidates) {
            double score = 0;
            if (mode == RetrievalMode.VECTOR) score = vecSim.get(id);
            else if (mode == RetrievalMode.BM25) score = 1.0 / kwRank.get(id);
            else {
                if (vecRank.containsKey(id)) score += 1.0 / (RRF_K + vecRank.get(id));
                if (kwRank.containsKey(id)) score += 1.0 / (RRF_K + kwRank.get(id));
            }
            out.add(new ScoredChunk(chunks.get(id), score, vecRank.get(id), vecSim.get(id), kwRank.get(id)));
        }
        out.sort(Comparator.comparingDouble(ScoredChunk::score).reversed());
        return out.subList(0, Math.min(k, out.size()));
    }

    private Bm25Index bm25(List<Chunk> chunks) {
        if (bm25 == null || bm25Chunks != chunks) {
            synchronized (this) {
                if (bm25 == null || bm25Chunks != chunks) {
                    bm25 = new Bm25Index(chunks);
                    bm25Chunks = chunks;
                }
            }
        }
        return bm25;
    }

    static double cosine(float[] a, float[] b) {
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        return (na == 0 || nb == 0) ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
}
