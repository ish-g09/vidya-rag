package com.vidya.ingest;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a PDF page by page and splits each page into overlapping chunks.
 * Each chunk is tagged with the latest heading ("SEMESTER IV", "Course: Applied AI")
 * so a passage that continues on the next page still knows which course it belongs to.
 */
public class PdfChunker {

    private static final Pattern COURSE_TITLE = Pattern.compile("Course Title\\s*:?\\s*(.+)");
    private static final Pattern SEMESTER = Pattern.compile("^\\s*(SEMESTER\\s+[IVX]+)\\s*$", Pattern.MULTILINE);
    private static final Pattern APPENDIX = Pattern.compile("^\\s*(Appendix\\s*[–-]\\s*[IV]+.*)$", Pattern.MULTILINE);

    private final int chunkSize;
    private final int overlap;

    public PdfChunker(int chunkSize, int overlap) {
        if (chunkSize < 200) throw new IllegalArgumentException("chunkSize must be >= 200");
        if (overlap < 0 || overlap >= chunkSize) throw new IllegalArgumentException("overlap must be in [0, chunkSize)");
        this.chunkSize = chunkSize;
        this.overlap = overlap;
    }

    public List<Chunk> chunk(File pdf) throws IOException {
        List<Chunk> chunks = new ArrayList<>();
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String semester = "";
            String course = "";
            for (int page = 1; page <= doc.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String text = clean(stripper.getText(doc));
                if (text.length() < 40) continue; // blank / header-only page

                // headings that apply from this page on
                Matcher sem = SEMESTER.matcher(text);
                if (sem.find()) semester = sem.group(1).trim();
                Matcher app = APPENDIX.matcher(text);
                if (app.find()) semester = app.group(1).trim();

                // A page can contain several courses; we track the course title in effect
                // at the start of each chunk.
                for (String piece : split(text)) {
                    String section = buildSection(semester, course);
                    Matcher ct = COURSE_TITLE.matcher(piece);
                    String firstTitleInPiece = null;
                    String lastTitleInPiece = null;
                    while (ct.find()) {
                        String t = ct.group(1).trim();
                        if (firstTitleInPiece == null) firstTitleInPiece = t;
                        lastTitleInPiece = t;
                    }
                    if (firstTitleInPiece != null && piece.indexOf("Course Title") < piece.length() / 3) {
                        section = buildSection(semester, firstTitleInPiece);
                    }
                    if (lastTitleInPiece != null) course = lastTitleInPiece;
                    chunks.add(new Chunk(chunks.size(), page, section, piece));
                }
            }
        }
        return chunks;
    }

    private static String buildSection(String semester, String course) {
        StringBuilder sb = new StringBuilder();
        if (!semester.isBlank()) sb.append(semester);
        if (!course.isBlank()) {
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append("Course: ").append(course);
        }
        return sb.toString();
    }

    /** Removes the repeated running header and the printed page number. */
    static String clean(String raw) {
        StringBuilder out = new StringBuilder();
        for (String line : raw.split("\\R")) {
            String l = line.strip();
            if (l.isEmpty()) continue;
            if (l.startsWith("AICTE Model Curriculum for UG Degree Course")) continue;
            if (l.matches("\\d{1,3}")) continue; // printed page number
            out.append(l).append('\n');
        }
        return out.toString().trim();
    }

    /** Sliding window over the page text, preferring to cut at line breaks. */
    List<String> split(String text) {
        List<String> pieces = new ArrayList<>();
        if (text.length() <= chunkSize) {
            pieces.add(text);
            return pieces;
        }
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());
            if (end < text.length()) {
                int nl = text.lastIndexOf('\n', end);
                if (nl > start + chunkSize / 2) end = nl; // cut at a line break if it is not too early
            }
            pieces.add(text.substring(start, end).trim());
            if (end >= text.length()) break;
            int next = end - overlap;
            if (next <= start) next = end; // guarantee progress
            // start the next window on a line boundary when possible
            int nl = text.indexOf('\n', next);
            if (nl > 0 && nl < end) next = nl + 1;
            start = next;
        }
        return pieces;
    }
}
