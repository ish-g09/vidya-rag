package com.vidya.eval;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Automatic grading rules (kept deliberately simple so they are easy to audit):
 * <ul>
 *   <li>Unanswerable question: refusing is correct; giving any answer is a hallucination.</li>
 *   <li>Answerable question: we check how many required facts appear in the answer.
 *       all facts = correct (1.0), at least half = partial (0.5), some = wrong (0),
 *       none at all while still answering confidently = hallucination (0).
 *       Refusing an answerable question = false refusal (0).</li>
 * </ul>
 */
public final class Grader {

    private Grader() {}

    public record Grade(String verdict, double score, double coverage) {}

    public static Grade grade(EvalQuestion q, String answer, boolean refused) {
        if ("unanswerable".equals(q.category())) {
            return refused ? new Grade("correct_refusal", 1.0, 1.0) : new Grade("hallucinated", 0.0, 0.0);
        }
        if (refused) return new Grade("false_refusal", 0.0, 0.0);
        double coverage = coverage(q.keywords(), answer);
        if (coverage >= 0.999) return new Grade("correct", 1.0, coverage);
        if (coverage >= 0.5) return new Grade("partial", 0.5, coverage);
        if (coverage > 0) return new Grade("wrong", 0.0, coverage);
        return new Grade("hallucinated", 0.0, coverage);
    }

    static double coverage(List<List<String>> facts, String answer) {
        if (facts == null || facts.isEmpty()) return 1.0;
        String a = normalize(answer);
        int hit = 0;
        for (List<String> variants : facts) {
            for (String v : variants) {
                if (contains(a, normalize(v))) {
                    hit++;
                    break;
                }
            }
        }
        return (double) hit / facts.size();
    }

    static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT)
                .replace('–', '-').replace('—', '-')
                .replaceAll("\\s+", " ")
                .trim();
    }

    /** Whole-token match so that "4" does not match "40". */
    static boolean contains(String haystack, String needle) {
        Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(needle) + "(?![a-z0-9])");
        return p.matcher(haystack).find();
    }
}
