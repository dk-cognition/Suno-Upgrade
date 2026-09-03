package ai.suno.studio.generation.prompt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import ai.suno.studio.domain.Prompt;
import org.junit.Test;

public class PromptTemplateEngineTest {

    private final PromptTemplateEngine engine = new PromptTemplateEngine();

    @Test
    public void expandsPromptWithStyleAndArrangement() {
        Prompt prompt = new Prompt("late night drive through a neon city");
        prompt.addStyleTag("synthwave");
        prompt.addStyleTag("retro");
        prompt.setBpm(Integer.valueOf(110));
        prompt.setMusicalKey("A minor");

        Map<String, Object> context = new HashMap<String, Object>();
        context.put("durationSeconds", Integer.valueOf(180));
        context.put("mood", "wistful");

        String expanded = engine.expand(prompt, context);
        assertTrue(expanded.contains("style: synthwave, retro"));
        assertTrue(expanded.contains("tempo: 110 bpm"));
        assertTrue(expanded.contains("key: A minor"));
        assertTrue(expanded.contains("arrangement: instrumental"));
        assertTrue(expanded.contains("duration: 180s"));
        assertTrue(expanded.contains("mood: wistful"));
        assertTrue(expanded.contains("brief: late night drive through a neon city"));
    }

    @Test
    public void promptWithLyricsIsVocalLed() {
        Prompt prompt = new Prompt("indie ballad");
        prompt.setLyrics("we drove until the morning came");
        assertTrue(engine.expand(prompt, null).contains("arrangement: vocal-led"));
    }

    @Test
    public void checkpointFollowsStyleTags() {
        assertEquals("chirp-v2-retro", engine.chooseCheckpoint(Arrays.asList("synthwave", "retro")));
        assertEquals("chirp-v2-lofi", engine.chooseCheckpoint(Arrays.asList("lo-fi")));
        assertEquals("chirp-v2", engine.chooseCheckpoint(Arrays.asList("polka")));
        assertEquals("chirp-v2-orch", engine.chooseCheckpoint(Arrays.asList("Orchestral")));
        assertEquals("chirp-v2-heavy", engine.chooseCheckpoint(Arrays.asList("metal")));
    }

    @Test
    public void expandsMinimalPrompt() {
        assertEquals("style: unspecified | arrangement: instrumental | brief: untitled session",
                engine.expand(new Prompt(""), null));
    }

    @Test
    public void exposesScriptGlobals() {
        assertTrue(engine.globalVariable("CHECKPOINTS") != null);
    }
}
