# Suno Studio (legacy platform)

Suno Studio is the music generation backend: an artist submits a text prompt, the
platform expands it into a model instruction, renders the stems, masters a
mixdown, publishes the track to the catalog, and pays the artist for the streams
it earns.

This repository runs on **Java 17** with Spring Boot 3 and Hibernate 6. The
migration inventory and its resolution are recorded in
[docs/MIGRATION.md](docs/MIGRATION.md).

```
        prompt                                                    statement
          |                                                           ^
          v                                                           |
  +---------------+     +----------------+     +---------------+   +--------+
  |   suno-api    |---->|   suno-domain  |<----| suno-batch    |-->| finance|
  | Spring Boot 3 |     | model + JAXB   |     | Quartz nightly|   | ledger |
  +-------+-------+     +--------+-------+     +-------+-------+   +--------+
          |                      ^                     |
          v                      |                     v
  +---------------+     +--------+-------+     +---------------+
  |suno-generation|---->| suno-persistence|--->|  H2 / Postgres|
  | Java rules + DSP |   | Hibernate 6     |    |    catalog    |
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
| `suno-common` | Cross-cutting utilities: audio fingerprinting, direct sample buffers, Base64, date handling, render workspaces, platform settings |
| `suno-domain` | Prompts, tracks, artists, jobs, play events, royalty lines, and the JAXB track manifest |
| `suno-persistence` | Hibernate entities, JPA Criteria DAOs, and the `CatalogRepository` facade |
| `suno-generation` | Java prompt templating, model adapters, stem mixing, mastering, encoding, royalty SOAP client |
| `suno-api` | Spring Boot 3 REST tier: catalog, generation, artists, diagnostics |
| `suno-batch` | Quartz jobs: play-count rollup, nightly royalty statement, stale render janitor |

## Request flow

```
POST /v1/generations
    |
    | 1. PromptSanitizer.sanitize        (suno-common)
    | 2. PromptTemplateEngine.expand     (suno-generation, Java rules)
    | 3. chooseCheckpoint(styleTags)     -> chirp-v2 | chirp-v2-retro | chirp-v2-lofi
    | 4. CatalogRepository.enqueue       (suno-persistence, generation_job row)
    v
GenerationPipeline.render(job, seconds)
    |
    | 5. ModelAdapter.synthesize per stem, on the render pool
    | 6. StemMixer.mix                   (off-heap accumulation via direct ByteBuffer)
    | 7. MasteringChain.master           (DC removal -> normalise -> limit to -1 dBFS)
    | 8. AudioFingerprint.fingerprint    (64-bucket RMS summary, Java Base64)
    | 9. AudioEncoder.encode             (Java Sound WAV, then lame/oggenc)
    v
Track persisted, TrackManifest marshalled, job COMPLETED
```

Renders are deterministic: the same prompt, seed and checkpoint always produce
the same samples, which is what makes the pipeline testable and lets the
duplicate-detection path work on fingerprints.

## Royalties

Plays are ingested as `PlayEvent` rows. A play counts as monetizable when it is a
subscriber stream of at least `PlayEvent.MONETIZABLE_SECONDS` (30) seconds. The
nightly batch converts a day of events into `RoyaltyLine`s at
`RoyaltyLine.RATE_PER_STREAM` (0.0042 per stream), splits it by the artist's
`LicenseTier.creatorShare()`, writes a pipe-separated statement, and submits it
to the collecting society over SOAP.

## Building

The baseline build requires **JDK 17** and Maven 3.

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
mvn clean install
```

Run the API:

```bash
java -jar suno-api/target/suno-api-1.8.0-SNAPSHOT.jar
```

Run the batch scheduler:

```bash
java -cp "suno-batch/target/suno-batch-1.8.0-SNAPSHOT.jar:suno-batch/target/dependency/*" \
  ai.suno.studio.batch.BatchLauncher
```

Run the Java 17 validation gate:

```bash
./tools/verify-jdk17.sh
```

## Documentation

- [ARCHITECTURE.md](ARCHITECTURE.md) — module boundaries, data model, threading
- [docs/MIGRATION.md](docs/MIGRATION.md) — Java 8 → 17 blocker inventory and resolution status
- [docs/RUNBOOK.md](docs/RUNBOOK.md) — operating the platform: queues, stuck renders, statement reruns
- [docs/adr](docs/adr) — why the legacy choices were made
