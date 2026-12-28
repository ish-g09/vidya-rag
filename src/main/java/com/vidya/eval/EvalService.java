package com.vidya.eval;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.vidya.config.VidyaProperties;
import com.vidya.eval.EvalModels.*;
import com.vidya.qa.AnswerResponse;
import com.vidya.qa.AnswerService;
import com.vidya.retrieval.RetrievalMode;
import com.vidya.system.OllamaInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Runs the 25 test questions against the live assistant and writes
 * eval-results/&lt;run&gt;.json and .csv so every number in the README can be reproduced.
 */
@Service
public class EvalService {

    private static final Logger log = LoggerFactory.getLogger(EvalService.class);

    private final AnswerService answers;
    private final OllamaInfo ollama;
    private final VidyaProperties props;
    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "eval-runner");
        t.setDaemon(true);
        return t;
    });

    private volatile Status status = new Status(false, null, 0, 0, null, null);

    public EvalService(AnswerService answers, OllamaInfo ollama, VidyaProperties props) {
        this.answers = answers;
        this.ollama = ollama;
        this.props = props;
    }

    public List<EvalQuestion> questions() throws IOException {
        return mapper.readValue(new File(props.evalQuestionsPath()), new TypeReference<>() {});
    }

    public Status status() {
        return status;
    }

    public synchronized String start(RunRequest req) throws IOException {
        if (status.running()) throw new IllegalStateException("An evaluation is already running: " + status.runId());
        List<EvalQuestion> qs = questions();
        String model = (req.model() == null || req.model().isBlank()) ? props.chatModel() : req.model().strip();
        RetrievalMode mode = RetrievalMode.parse(req.mode(), RetrievalMode.parse(props.retrievalMode(), RetrievalMode.HYBRID));
        String label = (req.label() == null || req.label().isBlank()) ? model + " " + mode : req.label().strip();
        String id = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-"
                + label.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        status = new Status(true, id, 0, qs.size(), null, null);
        worker.submit(() -> run(id, label, model, mode, qs));
        return id;
    }

    private void run(String id, String label, String model, RetrievalMode mode, List<EvalQuestion> qs) {
        long start = System.currentTimeMillis();
        String startedAt = LocalDateTime.now().toString();
        List<ItemResult> items = new ArrayList<>();
        long peakModelMb = 0, peakJvmMb = 0;
        try {
            // Warm-up call so model loading time is not counted against the first question.
            answers.ask("What is the total number of credits?", model, mode);

            for (int i = 0; i < qs.size(); i++) {
                EvalQuestion q = qs.get(i);
                status = new Status(true, id, i, qs.size(), q.id() + ": " + q.question(), null);
                AnswerResponse r = answers.ask(q.question(), model, mode);
                Grader.Grade g = Grader.grade(q, r.answer(), r.refused());

                List<Integer> retrieved = r.sources().stream().map(AnswerResponse.Citation::page).distinct().toList();
                List<Integer> cited = r.sources().stream().filter(AnswerResponse.Citation::cited)
                        .map(AnswerResponse.Citation::page).distinct().toList();
                boolean hit = q.pages() == null || q.pages().isEmpty() || retrieved.stream().anyMatch(q.pages()::contains);

                items.add(new ItemResult(q.id(), q.category(), q.question(), q.expected(), r.answer(), r.refused(),
                        g.verdict(), g.score(), g.coverage(), hit, retrieved, cited, r.totalMs()));

                long modelMb = ollama.loadedModelMemoryMb().values().stream().mapToLong(Long::longValue).sum();
                peakModelMb = Math.max(peakModelMb, modelMb);
                peakJvmMb = Math.max(peakJvmMb, OllamaInfo.jvmRssMb());
                log.info("[{}/{}] {} -> {} ({} ms)", i + 1, qs.size(), q.id(), g.verdict(), r.totalMs());
            }
            Run run = new Run(id, label, model, mode.name(), props.chunkSize(), props.topK(), startedAt,
                    (System.currentTimeMillis() - start) / 1000, summarize(items, peakModelMb, peakJvmMb), items);
            save(run);
            status = new Status(false, id, qs.size(), qs.size(), null, null);
        } catch (Exception e) {
            log.error("Evaluation failed", e);
            status = new Status(false, id, items.size(), qs.size(), null, e.getMessage());
        }
    }

    static Summary summarize(List<ItemResult> items, long peakModelMb, long peakJvmMb) {
        int n = items.size();
        double acc = items.stream().mapToDouble(ItemResult::score).sum() / Math.max(1, n);
        Map<String, Double> byCat = new LinkedHashMap<>();
        for (String c : List.of("easy", "hard", "unanswerable")) {
            List<ItemResult> sub = items.stream().filter(i -> i.category().equals(c)).toList();
            if (!sub.isEmpty()) byCat.put(c, sub.stream().mapToDouble(ItemResult::score).sum() / sub.size());
        }
        int halluc = (int) items.stream().filter(i -> i.verdict().equals("hallucinated")).count();
        int falseRef = (int) items.stream().filter(i -> i.verdict().equals("false_refusal")).count();
        List<ItemResult> answerable = items.stream().filter(i -> !i.category().equals("unanswerable")).toList();
        double hitRate = answerable.stream().filter(ItemResult::retrievalHit).count() / (double) Math.max(1, answerable.size());
        long[] lat = items.stream().mapToLong(ItemResult::latencyMs).sorted().toArray();
        double avg = Arrays.stream(lat).average().orElse(0);
        long p50 = lat.length == 0 ? 0 : lat[(int) Math.floor(0.5 * (lat.length - 1))];
        long p95 = lat.length == 0 ? 0 : lat[(int) Math.ceil(0.95 * (lat.length - 1))];
        return new Summary(n, round(acc), byCat.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> round(e.getValue()), (a, b) -> a, LinkedHashMap::new)),
                round(halluc / (double) Math.max(1, n)), halluc, falseRef, round(hitRate),
                Math.round(avg), p50, p95, peakModelMb, peakJvmMb, peakModelMb + peakJvmMb);
    }

    private static double round(double v) {
        return Math.round(v * 1000) / 1000.0;
    }

    private void save(Run run) throws IOException {
        Path dir = Path.of(props.evalResultsDir());
        Files.createDirectories(dir);
        mapper.writeValue(dir.resolve(run.id() + ".json").toFile(), run);
        try (PrintWriter w = new PrintWriter(dir.resolve(run.id() + ".csv").toFile(), StandardCharsets.UTF_8)) {
            w.println("id,category,question,expected,answer,verdict,score,fact_coverage,refused,retrieval_hit,retrieved_pages,cited_pages,latency_ms");
            for (ItemResult i : run.items()) {
                w.println(String.join(",", csv(i.id()), csv(i.category()), csv(i.question()), csv(i.expected()),
                        csv(i.answer()), csv(i.verdict()), String.valueOf(i.score()), String.valueOf(i.factCoverage()),
                        String.valueOf(i.refused()), String.valueOf(i.retrievalHit()), csv(join(i.retrievedPages())),
                        csv(join(i.citedPages())), String.valueOf(i.latencyMs())));
            }
        }
        log.info("Saved evaluation {} (accuracy {})", run.id(), run.summary().accuracy());
    }

    private static String join(List<Integer> pages) {
        return pages.stream().map(String::valueOf).collect(Collectors.joining(" "));
    }

    private static String csv(String s) {
        if (s == null) return "";
        return "\"" + s.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ") + "\"";
    }

    public List<Run> runs() {
        File dir = new File(props.evalResultsDir());
        File[] files = dir.listFiles((d, n) -> n.endsWith(".json"));
        if (files == null) return List.of();
        List<Run> out = new ArrayList<>();
        for (File f : files) {
            try {
                out.add(mapper.readValue(f, Run.class));
            } catch (IOException e) {
                log.warn("Skipping unreadable result file {}", f);
            }
        }
        out.sort(Comparator.comparing(Run::id));
        return out;
    }
}
