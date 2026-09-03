package ai.suno.studio.generation.prompt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ai.suno.studio.domain.Prompt;

/**
 * Prompt expansion and checkpoint selection rules.
 *
 * <p>Java port of the former {@code prompt-templates.js} Nashorn script. The
 * output format is part of the model contract: sections are joined with
 * {@code " | "} in the order style, tempo, key, arrangement, duration, mood,
 * brief.</p>
 */
public final class PromptTemplateRules {

    public static final String DEFAULT_CHECKPOINT = "chirp-v2";

    public static final Map<String, String> CHECKPOINTS;

    static {
        Map<String, String> checkpoints = new LinkedHashMap<String, String>();
        checkpoints.put("synthwave", "chirp-v2-retro");
        checkpoints.put("lo-fi", "chirp-v2-lofi");
        checkpoints.put("orchestral", "chirp-v2-orch");
        checkpoints.put("metal", "chirp-v2-heavy");
        CHECKPOINTS = Collections.unmodifiableMap(checkpoints);
    }

    private static final String SEPARATOR = " | ";

    private PromptTemplateRules() {
    }

    /** First style tag (case-insensitive) with a dedicated checkpoint wins. */
    public static String chooseCheckpoint(List<String> styleTags) {
        if (styleTags == null) {
            return DEFAULT_CHECKPOINT;
        }
        for (String tag : styleTags) {
            String checkpoint = CHECKPOINTS.get(String.valueOf(tag).toLowerCase());
            if (checkpoint != null) {
                return checkpoint;
            }
        }
        return DEFAULT_CHECKPOINT;
    }

    public static String expand(Prompt prompt, Map<String, Object> context) {
        List<String> parts = new ArrayList<String>();
        parts.add("style: " + joinTags(prompt.getStyleTags()));

        Integer bpm = prompt.getBpm();
        if (bpm != null && bpm.intValue() != 0) {
            parts.add("tempo: " + bpm + " bpm");
        }
        String key = prompt.getMusicalKey();
        if (key != null && !key.isEmpty()) {
            parts.add("key: " + key);
        }
        parts.add(prompt.isInstrumental() ? "arrangement: instrumental" : "arrangement: vocal-led");

        if (context != null) {
            Object duration = context.get("durationSeconds");
            if (isTruthy(duration)) {
                parts.add("duration: " + duration + "s");
            }
            Object mood = context.get("mood");
            if (isTruthy(mood)) {
                parts.add("mood: " + mood);
            }
        }

        String text = prompt.getText();
        parts.add("brief: " + (text == null || text.isEmpty() ? "untitled session" : text));
        return String.join(SEPARATOR, parts);
    }

    private static String joinTags(List<String> styleTags) {
        if (styleTags == null || styleTags.isEmpty()) {
            return "unspecified";
        }
        List<String> out = new ArrayList<String>(styleTags.size());
        for (String tag : styleTags) {
            out.add(String.valueOf(tag));
        }
        return String.join(", ", out);
    }

    /** Mirrors JavaScript truthiness for the context values the script accepted. */
    private static boolean isTruthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return ((Boolean) value).booleanValue();
        }
        if (value instanceof Number) {
            return ((Number) value).doubleValue() != 0;
        }
        if (value instanceof CharSequence) {
            return ((CharSequence) value).length() > 0;
        }
        return true;
    }
}
