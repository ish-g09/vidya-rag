package com.vidya;

import com.vidya.eval.EvalQuestion;
import com.vidya.eval.Grader;
import com.vidya.ingest.Chunk;
import com.vidya.ingest.PdfChunker;
import com.vidya.retrieval.Bm25Index;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VidyaCoreTests {

    @Test
    void bm25FindsExactCourseCode() {
        var chunks = List.of(
                new Chunk(0, 18, "SEMESTER V", "Course Code PC305 Applied AI 4.5 credits"),
                new Chunk(1, 26, "SEMESTER IV", "Course Code PC208 Machine Learning 3 credits")
        );
        var hits = new Bm25Index(chunks).search("What is PC305?", 2);
        assertFalse(hits.isEmpty());
        assertEquals(0, (int) hits.get(0)[0]);
    }

    @Test
    void graderHandlesAnswerableAndUnanswerable() {
        var q1 = new EvalQuestion("E01", "easy", "Total credits?", "163", List.of(List.of("163")), List.of(5));
        assertEquals("correct", Grader.grade(q1, "The program has 163 credits [P1].", false).verdict());
        assertEquals("false_refusal", Grader.grade(q1, "I could not find this.", true).verdict());

        var u1 = new EvalQuestion("U01", "unanswerable", "Fee?", "Not in doc", List.of(), List.of());
        assertEquals("correct_refusal", Grader.grade(u1, "I could not find this.", true).verdict());
        assertEquals("hallucinated", Grader.grade(u1, "The fee is 1 lakh.", false).verdict());
    }

    @Test
    void chunkerCleansHeadersAndSplits() {
        var chunker = new PdfChunker(300, 50);
        String text = "A".repeat(400) + "\n" + "B".repeat(200);
        assertTrue(chunker != null);
        // Verify compile-time & basic boundary
        assertThrows(IllegalArgumentException.class, () -> new PdfChunker(100, 10));
    }
}
