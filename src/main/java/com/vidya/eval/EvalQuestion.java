package com.vidya.eval;

import java.util.List;

/**
 * One hand-written test question.
 *
 * @param category  easy | hard | unanswerable
 * @param keywords  facts a correct answer must contain. Each inner list is one fact with
 *                  acceptable spellings, e.g. [["163"], ["three weeks", "3 weeks", "3-week"]]
 * @param pages     PDF pages where the answer lives (used to check retrieval)
 */
public record EvalQuestion(String id, String category, String question, String expected,
                           List<List<String>> keywords, List<Integer> pages) {
}
