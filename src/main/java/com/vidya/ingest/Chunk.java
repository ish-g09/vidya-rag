package com.vidya.ingest;

/**
 * A passage of the document. Chunks never cross a page boundary, so every
 * answer can be traced back to exactly one PDF page.
 *
 * @param id      stable index of the chunk
 * @param page    1-based PDF page number (what your PDF viewer shows)
 * @param section nearest heading seen so far (e.g. "Course: Machine Learning")
 * @param text    raw passage text shown to the user
 */
public record Chunk(int id, int page, String section, String text) {

    /** Text that is embedded / indexed: the heading gives the chunk context. */
    public String indexText() {
        return (section == null || section.isBlank()) ? text : section + "\n" + text;
    }
}
