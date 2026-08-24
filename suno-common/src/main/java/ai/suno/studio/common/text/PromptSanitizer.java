package ai.suno.studio.common.text;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.apache.commons.lang.StringEscapeUtils;
import org.apache.commons.lang.StringUtils;
import org.apache.commons.lang.WordUtils;

/**
 * Normalises user supplied prompts before they reach the generation pipeline.
 *
 * <p>Prompts arrive from the web client, the public API and a handful of
 * partner integrations, so the rules here are deliberately conservative: strip
 * control characters, collapse whitespace, cap the length and drop banned
 * style tokens.</p>
 */
public class PromptSanitizer {

    public static final int MAX_PROMPT_LENGTH = 400;

    private static final String[] BANNED_TOKENS = {
            "explicit", "copyright", "masterrecording", "acapella-of"
    };

    private final int maxLength;

    public PromptSanitizer() {
        this(MAX_PROMPT_LENGTH);
    }

    public PromptSanitizer(int maxLength) {
        this.maxLength = maxLength;
    }

    public String sanitize(String rawPrompt) {
        if (StringUtils.isBlank(rawPrompt)) {
            return "";
        }
        String work = StringEscapeUtils.unescapeHtml(rawPrompt);
        work = work.replaceAll("[\\p{Cntrl}]", " ");
        work = work.replaceAll("\\s+", " ");
        work = abbreviateCodePoints(work, maxLength);
        return work.trim();
    }

    /** Splits a prompt into the style tags used to select a model checkpoint. */
    public List<String> extractStyleTags(String rawPrompt) {
        List<String> tags = new ArrayList<String>();
        String sanitized = sanitize(rawPrompt);
        if (StringUtils.isEmpty(sanitized)) {
            return tags;
        }
        String[] parts = StringUtils.split(sanitized.toLowerCase(), ",;|");
        for (int i = 0; i < parts.length; i++) {
            String candidate = parts[i].trim();
            if (candidate.length() < 3) {
                continue;
            }
            if (isBanned(candidate)) {
                continue;
            }
            if (!tags.contains(candidate)) {
                tags.add(candidate);
            }
        }
        return tags;
    }

    public boolean isBanned(String token) {
        String flattened = StringUtils.deleteWhitespace(token).toLowerCase();
        for (int i = 0; i < BANNED_TOKENS.length; i++) {
            if (flattened.indexOf(BANNED_TOKENS[i]) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** Builds the human readable title we display in the catalog. */
    public String toDisplayTitle(String rawPrompt) {
        List<String> tags = extractStyleTags(rawPrompt);
        if (tags.isEmpty()) {
            return "Untitled Session";
        }
        StringBuffer title = new StringBuffer();
        Iterator<String> it = tags.iterator();
        while (it.hasNext()) {
            title.append(WordUtils.capitalizeFully(it.next()));
            if (it.hasNext()) {
                title.append(" / ");
            }
        }
        return abbreviateCodePoints(title.toString(), 80);
    }

    private static String abbreviateCodePoints(String value, int maxLength) {
        if (maxLength < 4) {
            throw new IllegalArgumentException("Minimum abbreviation width is 4");
        }
        if (value.codePointCount(0, value.length()) <= maxLength) {
            return value;
        }
        int end = value.offsetByCodePoints(0, maxLength - 3);
        return value.substring(0, end) + "...";
    }
}
