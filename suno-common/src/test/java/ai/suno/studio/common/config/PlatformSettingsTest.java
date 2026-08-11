package ai.suno.studio.common.config;

import static org.junit.Assert.assertEquals;

import java.util.HashMap;
import java.util.Map;

import ai.suno.studio.common.text.PromptSanitizer;
import org.junit.Test;

public class PlatformSettingsTest {

    @Test
    public void fallsBackWhenKeysAreAbsent() {
        PlatformSettings settings = new PlatformSettings(new HashMap<String, String>());
        assertEquals(240, settings.maxRenderDurationSeconds());
        assertEquals(PromptSanitizer.MAX_PROMPT_LENGTH, settings.maxPromptLength());
    }

    @Test
    public void promptLengthDrivesTheSanitizer() {
        Map<String, String> values = new HashMap<String, String>();
        values.put("suno.prompt.maxLength", "20");
        values.put("suno.render.maxDurationSeconds", "90");
        PlatformSettings settings = new PlatformSettings(values);

        assertEquals(90, settings.maxRenderDurationSeconds());
        assertEquals(20, settings.maxPromptLength());
        assertEquals("synthwave, neon d...",
                new PromptSanitizer(settings.maxPromptLength()).sanitize("synthwave, neon drive at midnight"));
    }
}
