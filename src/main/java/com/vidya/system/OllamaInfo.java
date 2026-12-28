package com.vidya.system;

import com.fasterxml.jackson.databind.JsonNode;
import com.vidya.config.VidyaProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Talks to the local Ollama server for housekeeping: which models are installed,
 * and how much memory the loaded models are using right now.
 */
@Service
public class OllamaInfo {

    private final RestClient http;

    public OllamaInfo(VidyaProperties props) {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().baseUrl(props.ollamaBaseUrl()).requestFactory(factory).build();
    }

    public boolean reachable() {
        try {
            http.get().uri("/api/version").retrieve().toBodilessEntity();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public List<String> installedModels() {
        List<String> names = new ArrayList<>();
        try {
            JsonNode tags = http.get().uri("/api/tags").retrieve().body(JsonNode.class);
            if (tags != null) for (JsonNode m : tags.path("models")) names.add(m.path("name").asText());
        } catch (Exception ignored) {
        }
        return names;
    }

    /** Memory (MB) of every model Ollama currently has loaded, e.g. {"llama3.2:3b": 3100}. */
    public Map<String, Long> loadedModelMemoryMb() {
        Map<String, Long> out = new java.util.LinkedHashMap<>();
        try {
            JsonNode ps = http.get().uri("/api/ps").retrieve().body(JsonNode.class);
            if (ps != null) for (JsonNode m : ps.path("models")) out.put(m.path("name").asText(), m.path("size").asLong() / (1024 * 1024));
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Resident memory of this Java process in MB (macOS / Linux), -1 if unknown. */
    public static long jvmRssMb() {
        try {
            Process p = new ProcessBuilder("ps", "-o", "rss=", "-p", String.valueOf(ProcessHandle.current().pid())).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line = r.readLine();
                p.waitFor(2, TimeUnit.SECONDS);
                return line == null ? -1 : Long.parseLong(line.trim()) / 1024;
            }
        } catch (Exception e) {
            Runtime rt = Runtime.getRuntime();
            return (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        }
    }
}
