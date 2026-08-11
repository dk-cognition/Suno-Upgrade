package ai.suno.studio.api.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import ai.suno.studio.api.service.GenerationService;
import ai.suno.studio.common.config.PlatformSettings;
import ai.suno.studio.common.reflect.ClasspathInspector;
import ai.suno.studio.generation.model.ModelRegistry;

/**
 * Support endpoints used by on-call engineers: which JVM is this, which model
 * adapters did it load, and how deep is the queue.
 */
@RestController
@RequestMapping("/admin/diagnostics")
public class DiagnosticsController {

    private final ModelRegistry registry;
    private final GenerationService generationService;
    private final PlatformSettings settings;
    private final ClasspathInspector classpathInspector = new ClasspathInspector();

    @Autowired
    public DiagnosticsController(ModelRegistry registry, GenerationService generationService,
                                 PlatformSettings settings) {
        this.registry = registry;
        this.generationService = generationService;
        this.settings = settings;
    }

    @RequestMapping(method = RequestMethod.GET)
    public Map<String, Object> diagnostics() {
        Map<String, Object> report = new LinkedHashMap<String, Object>();
        report.put("javaVersion", System.getProperty("java.version"));
        report.put("javaVendor", System.getProperty("java.vendor"));
        report.put("availableProcessors", Integer.valueOf(Runtime.getRuntime().availableProcessors()));
        report.put("maxHeapBytes", Long.valueOf(Runtime.getRuntime().maxMemory()));
        report.put("modelBucket", settings.modelBucket());
        report.put("checkpoints", registry.checkpointNames());
        report.put("queueDepth", Long.valueOf(generationService.queueDepth()));
        report.put("promptScriptingEnabled", Boolean.valueOf(settings.nashornPromptTemplatesEnabled()));
        return report;
    }

    /** Full classpath, for confirming which adapter jars a worker picked up. */
    @RequestMapping(value = "/classpath", method = RequestMethod.GET)
    public List<String> classpath() {
        return classpathInspector.listClasspathEntries();
    }

    @RequestMapping(value = "/adapters", method = RequestMethod.GET)
    public Map<String, Object> adapters() {
        Map<String, Object> report = new LinkedHashMap<String, Object>();
        report.put("registered", registry.checkpointNames());
        report.put("jars", new ArrayList<String>(classpathInspector.listModelAdapterJars()));
        return report;
    }
}
