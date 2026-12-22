package com.example.um_aquamate;

import com.google.mlkit.vision.label.ImageLabel;
import java.util.List;
import java.util.Locale;

/**
 * Turns ML Kit's general image labels into one of the app's issue categories.
 *
 * ML Kit's base model recognises general objects (e.g. "Water", "Plumbing fixture"), not
 * "broken dispenser", so this maps keywords to categories. It only suggests a category;
 * the student can always change it before submitting.
 */
public final class IssueClassifier {

    public static final int NONE = 0;
    public static final int LEAK = 1;
    public static final int DIRTY = 2;

    private static final String[] LEAK_WORDS = {
            "water", "liquid", "puddle", "pipe", "plumbing", "tap", "faucet", "sink", "wet", "drip", "flood"};
    private static final String[] DIRTY_WORDS = {
            "dirt", "dirty", "trash", "garbage", "waste", "litter", "rust", "mold", "mould", "stain", "dust", "insect"};

    private IssueClassifier() { }

    /** Returns LEAK, DIRTY or NONE for the highest-confidence label that matches a keyword. */
    public static int classify(List<ImageLabel> labels) {
        for (ImageLabel label : labels) { // ML Kit returns labels sorted by confidence
            String text = label.getText().toLowerCase(Locale.ROOT);
            if (containsAny(text, DIRTY_WORDS)) return DIRTY;
            if (containsAny(text, LEAK_WORDS)) return LEAK;
        }
        return NONE;
    }

    /** "Water (82%), Tap (64%)" for the top labels, for display and for the saved report. */
    public static String describe(List<ImageLabel> labels, int max) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < labels.size() && i < max; i++) {
            if (i > 0) sb.append(", ");
            ImageLabel l = labels.get(i);
            sb.append(l.getText()).append(" (")
              .append(Math.round(l.getConfidence() * 100)).append("%)");
        }
        return sb.toString();
    }

    private static boolean containsAny(String text, String[] words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }
}
