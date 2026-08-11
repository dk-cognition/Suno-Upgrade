# Suno Studio (legacy platform)

Suno Studio is the music generation backend: an artist submits a text prompt, the
platform expands it into a model instruction, renders the stems, masters a
mixdown, publishes the track to the catalog, and pays the artist for the streams
it earns.

This repository is the **Java 8 era** implementation of that platform, frozen
before the Java 17 migration. Everything here builds and passes its tests on JDK
8 and is expected to break on JDK 17 — see [docs/MIGRATION.md](docs/MIGRATION.md)
for the inventory of what breaks and why.

```
        prompt                                                    statement
          |                                                           ^
          v                                                           |
  +---------------+     +----------------+     +---------------+   +--------+
  |   suno-api    |---->|   suno-domain  |<----| suno-batch    |-->| finance|
  | Spring Boot 1 |     | model + JAXB   |     | Quartz nightly|   | ledger |
  +-------+-------+     +--------+-------+     +-------+-------+   +--------+
          |                      ^                     |
          v                      |                     v
  +---------------+     +--------+-------+     +---------------+
  |suno-generation|---->| suno-persistence|--->|  H2 / Postgres|
  | Nashorn + DSP |     | Hibernate 5.2   |    |    catalog    |
  +-------+-------+     +----------------+     +---------------+
          |
          v
  +---------------+
  |  suno-common  |  base64, fingerprints, off-heap buffers, reflection
  +---------------+
```

## Modules

| Module | What lives there |
| --- | --- |
| `suno-common` | Cross-cutting utilities: audio fingerprinting, off-heap sample buffers, Base64, date handling, render workspaces, platform settings |
| `suno-domain` | Prompts, tracks, artists, jobs, play events, royalty lines, and the JAXB track manifest |
| `suno-persistence` | Hibernate entities, classic `Criteria` DAOs, and the `CatalogRepository` facade |
| `suno-generation` | Nashorn prompt templating, model adapters, stem mixing, mastering, encoding, royalty SOAP client |
| `suno-api` | Spring Boot 1.5 REST tier: catalog, generation, artists, diagnostics |
| `suno-batch` | Quartz jobs: play-count rollup, nightly royalty statement, stale render janitor |

## Request flow

```
POST /v1/generations
    |
    | 1. PromptSanitizer.sanitize        (suno-common)
    | 2. PromptTemplateEngine.expand     (suno-generation, Nashorn/prompt-templates.js)
    | 3. chooseCheckpoint(styleTags)     -> chirp-v2 | chirp-v2-retro | chirp-v2-lofi
    | 4. CatalogRepository.enqueue       (suno-persistence, generation_job row)
    v
GenerationPipeline.render(job, seconds)
    |
    | 5. ModelAdapter.synthesize per stem, on the render pool
    | 6. StemMixer.mix                   (off-heap accumulation via sun.misc.Unsafe)
    | 7. MasteringChain.master           (DC removal -> normalise -> limit to -1 dBFS)
    | 8. AudioFingerprint.fingerprint    (64-bucket RMS summary, sun.misc Base64)
    | 9. AudioEncoder.encode             (javax.sound WAV, then lame/oggenc)
    v
Track persisted, TrackManifest marshalled, job COMPLETED
```

Renders are deterministic in `(prompt, seed, checkpoint)`: the same three inputs
always produce the same samples, which is what makes the pipeline testable and
lets the duplicate-detection path work on fingerprints. The seed is optional on
the wire — omit `seed` and the pipeline takes one from the clock, so every call
renders a fresh track and the fingerprint never matches:

```bash
# same seed twice -> the second call returns the first call's trackId
curl -XPOST localhost:8080/v1/generations -H 'Content-Type: application/json' \
  -d '{"artistHandle":"nightcoder","prompt":"lo-fi, rainy window","previewSeconds":1,"seed":42}'
```

## Royalties

Plays are ingested as `PlayEvent` rows. A play counts as monetizable when it is a
subscriber stream of at least `PlayEvent.MONETIZABLE_SECONDS` (30) seconds. The
nightly batch converts a day of events into `RoyaltyLine`s at
`RoyaltyLine.RATE_PER_STREAM` (0.0042 per stream), splits it by the artist's
`LicenseTier.creatorShare()`, writes a pipe-separated statement, and submits it
to the collecting society over SOAP.

## Building

The baseline build requires **JDK 8** and Maven 3.

```bash
export JAVA_HOME=/usr/lib/jvm/java-8-openjdk-amd64
mvn clean install
```

Run the API:

```bash
java -jar suno-api/target/suno-api-1.8.0-SNAPSHOT.jar
```

Run the batch scheduler:

```bash
java -cp "suno-batch/target/classes:suno-batch/target/dependency/*" \
  ai.suno.studio.batch.BatchLauncher
```

Reproduce the Java 17 failures:

```bash
./tools/verify-jdk17.sh
```

## Documentation

- [ARCHITECTURE.md](ARCHITECTURE.md) — module boundaries, data model, threading
- [docs/MIGRATION.md](docs/MIGRATION.md) — Java 8 → 17 blocker inventory with a suggested order of work
- [docs/RUNBOOK.md](docs/RUNBOOK.md) — operating the platform: queues, stuck renders, statement reruns
- [docs/adr](docs/adr) — why the legacy choices were made
