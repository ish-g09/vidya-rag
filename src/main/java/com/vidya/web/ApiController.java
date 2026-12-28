package com.vidya.web;

import com.vidya.config.VidyaProperties;
import com.vidya.eval.EvalModels;
import com.vidya.eval.EvalQuestion;
import com.vidya.eval.EvalService;
import com.vidya.ingest.IndexService;
import com.vidya.qa.AnswerResponse;
import com.vidya.qa.AnswerService;
import com.vidya.retrieval.RetrievalMode;
import com.vidya.system.OllamaInfo;
import com.vidya.voice.VoiceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class ApiController {

    private final AnswerService answers;
    private final IndexService index;
    private final OllamaInfo ollama;
    private final VoiceService voice;
    private final EvalService eval;
    private final VidyaProperties props;

    public ApiController(AnswerService answers, IndexService index, OllamaInfo ollama, VoiceService voice,
                         EvalService eval, VidyaProperties props) {
        this.answers = answers;
        this.index = index;
        this.ollama = ollama;
        this.voice = voice;
        this.eval = eval;
        this.props = props;
    }

    public record AskRequest(@NotBlank @Size(max = 1000) String question, String model, String mode) {}

    @PostMapping("/api/ask")
    public AnswerResponse ask(@Valid @RequestBody AskRequest req) {
        if (!index.isReady()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Still indexing the document: " + index.state());
        RetrievalMode mode = RetrievalMode.parse(req.mode(), RetrievalMode.parse(props.retrievalMode(), RetrievalMode.HYBRID));
        return answers.ask(req.question(), req.model(), mode);
    }

    @GetMapping("/api/status")
    public Map<String, Object> status() {
        Map<String, Object> s = new LinkedHashMap<>();
        boolean up = ollama.reachable();
        List<String> installed = up ? ollama.installedModels() : List.of();
        s.put("ready", index.isReady());
        s.put("state", index.state());
        s.put("progressDone", index.progressDone());
        s.put("progressTotal", index.progressTotal());
        s.put("document", new File(props.documentPath()).getName());
        s.put("pages", index.pageCount());
        s.put("chunks", index.chunks().size());
        s.put("ollamaReachable", up);
        s.put("installedModels", installed);
        s.put("defaultModel", props.chatModel());
        s.put("defaultModelInstalled", installed.stream().anyMatch(m -> m.equals(props.chatModel()) || m.equals(props.chatModel() + ":latest")));
        s.put("defaultMode", props.retrievalMode());
        s.put("voiceAvailable", voice.available());
        s.put("loadedModelMemoryMb", up ? ollama.loadedModelMemoryMb() : Map.of());
        s.put("appMemoryMb", OllamaInfo.jvmRssMb());
        return s;
    }

    /** Serves the source PDF so the UI can open the exact cited page (#page=N). */
    @GetMapping("/document.pdf")
    public ResponseEntity<FileSystemResource> document() {
        File f = new File(props.documentPath());
        if (!f.isFile()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + f.getName() + "\"")
                .body(new FileSystemResource(f));
    }

    @PostMapping(value = "/api/voice", consumes = {"audio/wav", "audio/x-wav", MediaType.APPLICATION_OCTET_STREAM_VALUE})
    public Map<String, Object> transcribe(@RequestBody byte[] wav) {
        if (wav == null || wav.length < 1000) throw new ApiException(HttpStatus.BAD_REQUEST, "No audio received.");
        if (wav.length > 10 * 1024 * 1024) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Recording too long (max ~5 minutes).");
        long t0 = System.currentTimeMillis();
        try {
            String text = voice.transcribe(wav);
            return Map.of("text", text, "ms", System.currentTimeMillis() - t0);
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Transcription failed: " + e.getMessage());
        }
    }

    // ---------- evaluation ----------

    @GetMapping("/api/eval/questions")
    public List<EvalQuestion> questions() throws IOException {
        return eval.questions();
    }

    @PostMapping("/api/eval/run")
    public Map<String, String> runEval(@RequestBody(required = false) EvalModels.RunRequest req) throws IOException {
        if (!index.isReady()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Still indexing the document.");
        try {
            return Map.of("runId", eval.start(req == null ? new EvalModels.RunRequest(null, null, null) : req));
        } catch (IllegalStateException e) {
            throw new ApiException(HttpStatus.CONFLICT, e.getMessage());
        }
    }

    @GetMapping("/api/eval/status")
    public EvalModels.Status evalStatus() {
        return eval.status();
    }

    @GetMapping("/api/eval/runs")
    public List<EvalModels.Run> runs() {
        return eval.runs();
    }
}
