package ai.suno.studio.generation.prompt;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.script.Bindings;
import javax.script.Invocable;
import javax.script.ScriptContext;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import javax.script.SimpleBindings;

import org.apache.commons.io.IOUtils;
import org.apache.log4j.Logger;

import ai.suno.studio.domain.Prompt;

/**
 * Expands a user prompt into the structured instruction the model expects.
 *
 * <p>The expansion rules change often (they are tuned by the prompt team without
 * a deploy), so they live in JavaScript and are evaluated by the JDK's Nashorn
 * engine. {@code prompt-templates.js} must define:</p>
 *
 * <pre>
 *   function expand(prompt, context) { ... return string ... }
 *   function chooseCheckpoint(styleTags) { ... return string ... }
 * </pre>
 */
public class PromptTemplateEngine {

    private static final Logger LOG = Logger.getLogger(PromptTemplateEngine.class);

    public static final String DEFAULT_SCRIPT = "prompt-templates.js";

    private final ScriptEngine engine;

    public PromptTemplateEngine() {
        this(DEFAULT_SCRIPT);
    }

    public PromptTemplateEngine(String scriptResource) {
        ScriptEngineManager manager = new ScriptEngineManager();
        this.engine = manager.getEngineByName("nashorn");
        if (engine == null) {
            throw new IllegalStateException("the nashorn script engine is not available in this JVM");
        }
        evaluate(scriptResource);
    }

    private void evaluate(String scriptResource) {
        InputStream stream = getClass().getClassLoader().getResourceAsStream(scriptResource);
        if (stream == null) {
            throw new IllegalArgumentException("no such prompt script on the classpath: " + scriptResource);
        }
        Reader reader = new InputStreamReader(stream);
        try {
            engine.eval(reader);
            LOG.info("loaded prompt template script " + scriptResource);
        } catch (ScriptException e) {
            throw new IllegalStateException("cannot evaluate " + scriptResource, e);
        } finally {
            IOUtils.closeQuietly(reader);
            closeQuietly(stream);
        }
    }

    /** Runs {@code expand(prompt, context)} from the script. */
    public String expand(Prompt prompt, Map<String, Object> context) {
        Map<String, Object> promptView = new HashMap<String, Object>();
        promptView.put("text", prompt.getText());
        promptView.put("styleTags", prompt.getStyleTags().toArray(new String[0]));
        promptView.put("instrumental", Boolean.valueOf(prompt.isInstrumental()));
        promptView.put("bpm", prompt.getBpm());
        promptView.put("key", prompt.getMusicalKey());
        promptView.put("lyrics", prompt.getLyrics());

        Object expanded = invoke("expand", new Object[] { promptView, context == null
                ? new HashMap<String, Object>()
                : context });
        return expanded == null ? prompt.getText() : String.valueOf(expanded);
    }

    /** Runs {@code chooseCheckpoint(styleTags)} from the script. */
    public String chooseCheckpoint(List<String> styleTags) {
        Object checkpoint = invoke("chooseCheckpoint", new Object[] { styleTags.toArray(new String[0]) });
        return checkpoint == null ? "chirp-v2" : String.valueOf(checkpoint);
    }

    /** Evaluates an ad-hoc expression, used by the prompt playground screen. */
    public Object evaluateExpression(String expression, Map<String, Object> variables) {
        Bindings bindings = new SimpleBindings(variables == null
                ? new HashMap<String, Object>()
                : variables);
        try {
            return engine.eval(expression, bindings);
        } catch (ScriptException e) {
            throw new IllegalArgumentException("bad prompt expression: " + expression, e);
        }
    }

    public Object globalVariable(String name) {
        return engine.getBindings(ScriptContext.ENGINE_SCOPE).get(name);
    }

    private Object invoke(String function, Object[] args) {
        try {
            return ((Invocable) engine).invokeFunction(function, args);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("prompt script does not define " + function + "()", e);
        } catch (ScriptException e) {
            throw new IllegalStateException("prompt script failed in " + function + "()", e);
        }
    }

    private static void closeQuietly(InputStream stream) {
        try {
            stream.close();
        } catch (IOException e) {
            LOG.debug("cannot close prompt script stream", e);
        }
    }
}
