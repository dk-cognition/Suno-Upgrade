package ai.suno.studio.generation.prompt;

import java.util.List;
import java.util.Map;

import ai.suno.studio.domain.Prompt;

/**
 * Expands a user prompt into the structured instruction the model expects.
 *
 * <p>The expansion rules are implemented in Java by {@link PromptTemplateRules};
 * this class is the entry point the pipeline and the API wire in.</p>
 */
public class PromptTemplateEngine {

    public PromptTemplateEngine() {
    }

    public String expand(Prompt prompt, Map<String, Object> context) {
        return PromptTemplateRules.expand(prompt, context);
    }

    public String chooseCheckpoint(List<String> styleTags) {
        return PromptTemplateRules.chooseCheckpoint(styleTags);
    }

    /** Named rule constants ({@code CHECKPOINTS}, {@code DEFAULT_CHECKPOINT}), or {@code null}. */
    public Object globalVariable(String name) {
        if ("CHECKPOINTS".equals(name)) {
            return PromptTemplateRules.CHECKPOINTS;
        }
        if ("DEFAULT_CHECKPOINT".equals(name)) {
            return PromptTemplateRules.DEFAULT_CHECKPOINT;
        }
        return null;
    }
}
