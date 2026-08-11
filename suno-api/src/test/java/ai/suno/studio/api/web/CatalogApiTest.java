package ai.suno.studio.api.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ai.suno.studio.domain.Artist;
import ai.suno.studio.domain.LicenseTier;
import ai.suno.studio.persistence.CatalogRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Boots the API against the in-memory database and drives the endpoints through
 * MockMvc.
 */
@RunWith(SpringRunner.class)
@SpringBootTest
@AutoConfigureMockMvc
public class CatalogApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CatalogRepository repository;

    @Before
    public void seedArtist() {
        if (repository.findArtist("nightcoder") == null) {
            repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.STUDIO));
        }
    }

    @Test
    public void readsArtist() throws Exception {
        mockMvc.perform(get("/v1/artists/nightcoder"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.handle").value("nightcoder"))
                .andExpect(jsonPath("$.licenseTier").value("STUDIO"));
    }

    @Test
    public void unknownArtistIs404() throws Exception {
        mockMvc.perform(get("/v1/artists/ghost")).andExpect(status().isNotFound());
    }

    @Test
    public void expandsPrompt() throws Exception {
        mockMvc.perform(get("/v1/generations/expand").param("prompt", "synthwave, neon drive"))
                .andExpect(status().isOk());
    }

    @Test
    public void queuesGenerationJob() throws Exception {
        mockMvc.perform(post("/v1/generations")
                        .contentType("application/json")
                        .content("{\"artistHandle\":\"nightcoder\",\"prompt\":\"synthwave, neon drive\","
                                + "\"stems\":4,\"format\":\"MP3_320\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.modelCheckpoint").value("chirp-v2-retro"))
                .andExpect(jsonPath("$.requestedStems").value(4));
    }

    @Test
    public void rejectsTooManyStemsForTheTier() throws Exception {
        repository.saveArtist(new Artist("casual", "Casual", LicenseTier.FREE));
        mockMvc.perform(post("/v1/generations")
                        .contentType("application/json")
                        .content("{\"artistHandle\":\"casual\",\"prompt\":\"ambient\",\"stems\":16}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_request"));
    }

    @Test
    public void rendersPreviewInline() throws Exception {
        mockMvc.perform(post("/v1/generations")
                        .contentType("application/json")
                        .content("{\"artistHandle\":\"nightcoder\",\"prompt\":\"lo-fi, rainy window\","
                                + "\"previewSeconds\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.track.sampleRate").value(22050))
                .andExpect(jsonPath("$.track.format").value("MP3_128"));
    }

    @Test
    public void reportsStatusOfAQueuedJob() throws Exception {
        String queued = mockMvc.perform(post("/v1/generations")
                        .contentType("application/json")
                        .content("{\"artistHandle\":\"nightcoder\",\"prompt\":\"orchestral, wide strings\","
                                + "\"stems\":3}"))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String jobId = JsonPath.read(queued, "$.jobId");

        mockMvc.perform(get("/v1/generations/" + jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value(jobId))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.requestedStems").value(3))
                .andExpect(jsonPath("$.submittedAt").isString())
                .andExpect(jsonPath("$.track").doesNotExist());
    }

    @Test
    public void seededPreviewsCollapseOntoTheSameTrack() throws Exception {
        String body = "{\"artistHandle\":\"nightcoder\",\"prompt\":\"lo-fi, tape hiss\","
                + "\"previewSeconds\":1,\"seed\":42}";
        String first = mockMvc.perform(post("/v1/generations").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String second = mockMvc.perform(post("/v1/generations").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String firstId = JsonPath.read(first, "$.track.trackId");
        Assert.assertEquals(firstId, JsonPath.read(second, "$.track.trackId"));
        Assert.assertEquals((String) JsonPath.read(first, "$.track.fingerprint"),
                JsonPath.read(second, "$.track.fingerprint"));
    }

    @Test
    public void reportsDiagnostics() throws Exception {
        mockMvc.perform(get("/admin/diagnostics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkpoints").isArray())
                .andExpect(jsonPath("$.promptScriptingEnabled").value(true));
    }
}
