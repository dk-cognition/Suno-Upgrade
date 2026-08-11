package ai.suno.studio.common.text;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Before;
import org.junit.Test;

public class PromptSanitizerTest {

    private PromptSanitizer sanitizer;

    @Before
    public void setUp() {
        sanitizer = new PromptSanitizer();
    }

    @Test
    public void collapsesWhitespaceAndUnescapesHtml() {
        assertEquals("lo-fi & chill", sanitizer.sanitize("  lo-fi  &amp;\tchill\n"));
    }

    @Test
    public void blankPromptBecomesEmptyString() {
        assertEquals("", sanitizer.sanitize(null));
        assertEquals("", sanitizer.sanitize("   "));
    }

    @Test
    public void extractsUniqueStyleTags() {
        List<String> tags = sanitizer.extractStyleTags("Synthwave, retro , synthwave; Neon Drive");
        assertEquals(3, tags.size());
        assertEquals("synthwave", tags.get(0));
        assertEquals("retro", tags.get(1));
        assertEquals("neon drive", tags.get(2));
    }

    @Test
    public void dropsBannedTokens() {
        List<String> tags = sanitizer.extractStyleTags("dream pop, master recording, acapella-of taylor");
        assertEquals(1, tags.size());
        assertEquals("dream pop", tags.get(0));
        assertTrue(sanitizer.isBanned("Master Recording"));
        assertFalse(sanitizer.isBanned("dream pop"));
    }

    @Test
    public void buildsDisplayTitle() {
        assertEquals("Synthwave / Neon Drive", sanitizer.toDisplayTitle("synthwave, neon drive"));
        assertEquals("Untitled Session", sanitizer.toDisplayTitle(""));
    }
}
