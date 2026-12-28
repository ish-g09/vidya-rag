package com.vidya.qa;

import com.vidya.config.VidyaProperties;
import com.vidya.retrieval.RetrievalMode;
import com.vidya.retrieval.Retriever;
import com.vidya.retrieval.ScoredChunk;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Retrieval-augmented answering: fetch passages, ask the local model to answer
 * ONLY from them, and return the answer with the exact pages it used.
 */
@Service
public class AnswerService {

    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String REFUSAL_TEXT = "I could not find this in the curriculum document.";
    private static final Pattern CITE = Pattern.compile("\\[P(\\d+)]");

    static final String SYSTEM_PROMPT = """
            You are Vidya, an assistant that answers questions about the AICTE Model Curriculum \
            for B.Tech Computer Science and Engineering (Artificial Intelligence and Data Science).

            Rules:
            1. Use ONLY the numbered passages provided. Never use outside knowledge.
            2. If the passages do not contain the answer, reply with exactly: NOT_FOUND
            3. Answer in 1 to 4 short sentences or a short list. Quote numbers exactly as written.
            4. After every fact, cite the passage it came from, like [P2].
            """;

    private final Retriever retriever;
    private final ChatModel chatModel;
    private final VidyaProperties props;

    public AnswerService(Retriever retriever, ChatModel chatModel, VidyaProperties props) {
        this.retriever = retriever;
        this.chatModel = chatModel;
        this.props = props;
    }

    public AnswerResponse ask(String question, String model, RetrievalMode mode) {
        String q = question.strip();
        String useModel = (model == null || model.isBlank()) ? props.chatModel() : model.strip();
        long t0 = System.nanoTime();

        List<ScoredChunk> passages = retriever.retrieve(q, mode, props.topK());
        long t1 = System.nanoTime();

        String raw = generate(q, passages, useModel);
        long t2 = System.nanoTime();

        boolean refused = isRefusal(raw);
        Set<Integer> cited = new HashSet<>();
        Matcher m = CITE.matcher(raw);
        while (m.find()) cited.add(Integer.parseInt(m.group(1)));

        List<AnswerResponse.Citation> sources = new ArrayList<>();
        for (int i = 0; i < passages.size(); i++) {
            ScoredChunk sc = passages.get(i);
            sources.add(new AnswerResponse.Citation(i + 1, sc.chunk().page(), sc.chunk().section(), sc.chunk().text(),
                    !refused && cited.contains(i + 1), sc.score(), sc.vectorRank(), sc.bm25Rank()));
        }

        return new AnswerResponse(q, refused ? REFUSAL_TEXT : raw.strip(), refused, sources, useModel, mode.name(),
                ms(t1 - t0), ms(t2 - t1), ms(t2 - t0));
    }

    private String generate(String question, List<ScoredChunk> passages, String model) {
        StringBuilder ctx = new StringBuilder();
        for (int i = 0; i < passages.size(); i++) {
            var c = passages.get(i).chunk();
            ctx.append("[P").append(i + 1).append("] (page ").append(c.page());
            if (c.section() != null && !c.section().isBlank()) ctx.append(", ").append(c.section());
            ctx.append(")\n").append(c.text()).append("\n\n");
        }
        String user = "Passages:\n\n" + ctx + "Question: " + question + "\nAnswer:";

        OllamaChatOptions options = OllamaChatOptions.builder()
                .model(model)
                .temperature(0.0)   // deterministic: same question -> same answer
                .numCtx(4096)
                .build();
        ChatResponse response = chatModel.call(new Prompt(List.of(new SystemMessage(SYSTEM_PROMPT), new UserMessage(user)), options));
        String text = response.getResult() == null ? null : response.getResult().getOutput().getText();
        return text == null ? NOT_FOUND : text;
    }

    /** Small models sometimes add words around NOT_FOUND, so we are a bit lenient. */
    static boolean isRefusal(String raw) {
        String t = raw.strip();
        if (t.isEmpty()) return true;
        if (t.startsWith(NOT_FOUND)) return true;
        String lower = t.toLowerCase(Locale.ROOT);
        return (t.contains(NOT_FOUND) && t.length() < 160)
                || (t.length() < 160 && (lower.contains("passages do not contain") || lower.contains("not mentioned in the passages")
                || lower.contains("does not contain the answer") || lower.contains("not provided in the passages")));
    }

    private static long ms(long nanos) {
        return nanos / 1_000_000;
    }
}
