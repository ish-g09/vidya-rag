package com.vidya.ingest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidya.config.VidyaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds (or loads from cache) the searchable index: chunks + one embedding per chunk.
 * Runs in the background at startup so the UI can show progress instead of hanging.
 */
@Service
public class IndexService {

    private static final Logger log = LoggerFactory.getLogger(IndexService.class);
    private static final int BATCH = 16;

    private final VidyaProperties props;
    private final EmbeddingModel embeddingModel;
    private final ObjectMapper mapper = new ObjectMapper();

    private volatile List<Chunk> chunks = List.of();
    private volatile List<float[]> vectors = List.of();
    private volatile boolean ready = false;
    private volatile String state = "starting";
    private volatile int progressDone = 0;
    private volatile int progressTotal = 0;
    private volatile int pageCount = 0;

    /** On-disk cache format. */
    public record CachedIndex(String key, List<Chunk> chunks, List<float[]> vectors) {}

    public IndexService(VidyaProperties props, EmbeddingModel embeddingModel) {
        this.props = props;
        this.embeddingModel = embeddingModel;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void buildInBackground() {
        Thread t = new Thread(this::build, "index-builder");
        t.setDaemon(true);
        t.start();
    }

    private void build() {
        try {
            File pdf = new File(props.documentPath());
            if (!pdf.isFile()) {
                state = "error: document not found at " + pdf.getAbsolutePath();
                log.error(state);
                return;
            }
            state = "reading PDF";
            List<Chunk> fresh = new PdfChunker(props.chunkSize(), props.chunkOverlap()).chunk(pdf);
            pageCount = fresh.isEmpty() ? 0 : fresh.get(fresh.size() - 1).page();

            String key = "%s-%d-%d-%d-%s".formatted(pdf.getName(), pdf.length(), props.chunkSize(),
                    props.chunkOverlap(), props.embeddingModel()).replaceAll("[^A-Za-z0-9._-]", "_");
            Path cache = Path.of(props.indexDir(), "index-" + key + ".json");

            if (Files.exists(cache)) {
                CachedIndex cached = mapper.readValue(cache.toFile(), CachedIndex.class);
                if (cached.chunks().size() == fresh.size() && cached.vectors().size() == fresh.size()) {
                    publish(cached.chunks(), cached.vectors());
                    log.info("Loaded cached index: {} chunks from {}", fresh.size(), cache);
                    return;
                }
            }

            state = "embedding chunks (one-time, cached afterwards)";
            progressTotal = fresh.size();
            List<float[]> vecs = new ArrayList<>(fresh.size());
            for (int i = 0; i < fresh.size(); i += BATCH) {
                List<String> batch = fresh.subList(i, Math.min(i + BATCH, fresh.size())).stream()
                        // nomic-embed-text is trained with task prefixes
                        .map(c -> "search_document: " + c.indexText())
                        .toList();
                vecs.addAll(embeddingModel.embed(batch));
                progressDone = vecs.size();
            }
            Files.createDirectories(cache.getParent());
            mapper.writeValue(cache.toFile(), new CachedIndex(key, fresh, vecs));
            publish(fresh, vecs);
            log.info("Built index: {} chunks over {} pages, cached at {}", fresh.size(), pageCount, cache);
        } catch (Exception e) {
            state = "error: " + e.getMessage() + " (is Ollama running? try: ollama serve)";
            log.error("Index build failed", e);
        }
    }

    private void publish(List<Chunk> c, List<float[]> v) {
        chunks = List.copyOf(c);
        vectors = List.copyOf(v);
        pageCount = chunks.isEmpty() ? 0 : chunks.get(chunks.size() - 1).page();
        progressDone = progressTotal = chunks.size();
        state = "ready";
        ready = true;
    }

    public boolean isReady() { return ready; }
    public String state() { return state; }
    public int progressDone() { return progressDone; }
    public int progressTotal() { return progressTotal; }
    public int pageCount() { return pageCount; }
    public List<Chunk> chunks() { return chunks; }
    public List<float[]> vectors() { return vectors; }
}
