package ai.suno.studio.generation.prompt;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ai.suno.studio.domain.Prompt;

/**
 * Expands a user prompt into the structured instruction the model expects.
 *
 */
public class PromptTemplateEngine {

    public PromptTemplateEngine() {
    }

    public String expand(Prompt prompt, Map<String, Object> context) {
        List<String> styleTags = prompt.getStyleTags();
        StringBuilder expanded = new StringBuilder("style: ");
        if (styleTags.isEmpty()) {
            expanded.append("unspecified");
        } else {
            for (int i = 0; i < styleTags.size(); i++) {
                if (i > 0) {
                    expanded.append(", ");
                }
                expanded.append(String.valueOf(styleTags.get(i)));
            }
        }

        Integer bpm = prompt.getBpm();
        if (bpm != null && bpm.intValue() != 0) {
            expanded.append(" | tempo: ").append(renderValue(bpm)).append(" bpm");
        }
        if (prompt.getMusicalKey() != null && !prompt.getMusicalKey().isEmpty()) {
            expanded.append(" | key: ").append(prompt.getMusicalKey());
        }
        expanded.append(prompt.isInstrumental()
                ? " | arrangement: instrumental"
                : " | arrangement: vocal-led");

        Map<String, Object> values = context == null ? new HashMap<String, Object>() : context;
        Object duration = values.get("durationSeconds");
        if (isTruthy(duration)) {
            expanded.append(" | duration: ").append(renderValue(duration)).append("s");
        }
        Object mood = values.get("mood");
        if (isTruthy(mood)) {
            expanded.append(" | mood: ").append(renderValue(mood));
        }

        expanded.append(" | brief: ")
                .append(isTruthy(prompt.getText()) ? prompt.getText() : "untitled session");
        return expanded.toString();
    }

    public String chooseCheckpoint(List<String> styleTags) {
        if (styleTags != null) {
            for (int i = 0; i < styleTags.size(); i++) {
                String tag = String.valueOf(styleTags.get(i)).toLowerCase(Locale.ROOT);
                if ("synthwave".equals(tag)) {
                    return "chirp-v2-retro";
                }
                if ("lo-fi".equals(tag)) {
                    return "chirp-v2-lofi";
                }
                if ("orchestral".equals(tag)) {
                    return "chirp-v2-orch";
                }
                if ("metal".equals(tag)) {
                    return "chirp-v2-heavy";
                }
            }
        }
        return "chirp-v2";
    }

    private static boolean isTruthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return ((Boolean) value).booleanValue();
        }
        if (value instanceof Number) {
            double number = ((Number) value).doubleValue();
            return number != 0.0d && !Double.isNaN(number);
        }
        if (value instanceof CharSequence) {
            return ((CharSequence) value).length() > 0;
        }
        return true;
    }

    private static String renderValue(Object value) {
        if (value instanceof Number) {
            double number = ((Number) value).doubleValue();
            if (!Double.isNaN(number) && !Double.isInfinite(number)
                    && number == Math.rint(number)) {
                return Long.toString((long) number);
            }
        }
        return String.valueOf(value);
    }
}
