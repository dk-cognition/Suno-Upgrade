# Architecture

## Module graph

```
suno-api ─────────┐
                  ├──> suno-generation ──> suno-persistence ──> suno-domain ──> suno-common
suno-batch ───────┘                                    │                          ^
       └───────────────────────────────────────────────┴──────────────────────────┘
```

Dependencies only ever point to the right. `suno-domain` knows nothing about
Hibernate; entities in `suno-persistence` convert to and from domain objects
through `toDomain()` / `fromDomain()`. The API and batch tiers are the only
modules with an entry point.

## suno-common

Utilities every tier needs.

| Class | Role |
| --- | --- |
| `AudioFingerprint` | 64-bucket RMS waveform summary, digested with SHA-256 and Base64 encoded. Used for duplicate detection |
| `DirectSampleBuffer` | Off-heap `short` buffer backed by a direct `ByteBuffer`, used as the mix accumulator |
| `LegacyBase64` | Encoding via `java.util.Base64` |
| `ClasspathInspector` | Reads the runtime class path and hot-adds adapter jars through a child loader |
| `LegacyDates` | `SimpleDateFormat` / `Calendar` / Joda-Time date handling, including the royalty day window |
| `RenderWorkspace` | Per-job temporary directory for stem files |
| `RenderThreadFactory` | Names render threads `suno-render-N` and raises their priority |
| `PlatformSettings` | `suno-platform.properties` plus `-Dsuno.*` overrides |

## suno-domain

```
Artist ──1:N──> Track <──N:1── Prompt
  │               │
  │               └──1:N──> PlayEvent ──rollup──> RoyaltyLine
  │
  └──1:N──> GenerationJob ──result──> Track

LicenseTier: FREE | CREATOR | STUDIO | ENTERPRISE   (price, commercial use, max stems, creator share)
AudioFormat: WAV | MP3_320 | MP3_128 | OGG          (mime type, extension, lossy)
JobStatus:   QUEUED -> RENDERING -> MASTERING -> COMPLETED
                    └──────────────┴──────────> FAILED | CANCELLED
```

`JobStatus.canTransitionTo` is the single source of truth for the lifecycle;
`GenerationJob.transitionTo` refuses an illegal move. Track manifests are the
external contract with the delivery CDN and are marshalled with JAXB
(`ManifestMarshaller`).

## suno-persistence

The DAOs use JPA's **`CriteriaQuery` API**, with one DAO per aggregate and a
generic `BaseDao<T>` for the common lookups. Sessions and
transactions are opened explicitly per method — there is no Spring transaction
manager in the picture.

```
CatalogRepository        (domain in, domain out)
   ├── ArtistDao         findByHandle, findByTier, findMonetizedArtists
   ├── TrackDao          findByFingerprint, findTrending, searchByStyleTag, incrementPlayCount
   ├── GenerationJobDao  claimNextQueued (pessimistic lock), findStale, markFailed
   └── PlayEventDao      saveAll (batch 50), countMonetizableByTrack (HQL), purgeBefore
```

`claimNextQueued` selects the oldest queued row with a
`PESSIMISTIC_WRITE` lock on the query, so the row is locked as it is selected.

## suno-generation

```
Prompt
  │  PromptTemplateEngine (Java rules)
  │    ├── expand(prompt, context)
  │    └── chooseCheckpoint(styleTags)
  v
expanded prompt + checkpoint
  │  ModelRegistry.resolveOrDefault
  v
ModelAdapter (chirp-v2 | chirp-v2-retro | chirp-v2-lofi | jar-supplied)
  │  synthesize(prompt, stem, seed, samples)  — deterministic additive synthesis
  v
Map<stem, short[]>
  │  StemMixer.mix        gain per stem, 1/sqrt(n) headroom, direct accumulator
  │  MasteringChain       removeDcOffset -> normalize -> limit
  │  AudioEncoder         WAV in-process, MP3/OGG by shelling out to lame/oggenc
  v
Track (+ fingerprint, storage key)
```

Stems render in parallel on a fixed pool sized from
`suno.render.maxConcurrent`; each stem gets `seed + index` so the mix is
reproducible regardless of completion order.

## suno-api

Spring Boot 3 with an embedded Tomcat. Hibernate is built by `StudioConfig`
rather than the JPA starter, so the DAOs keep their native sessions.

| Endpoint | Purpose |
| --- | --- |
| `POST /v1/generations` | Queue a render, or render a preview inline when `previewSeconds` is set |
| `GET /v1/generations/{jobId}` | Job progress |
| `GET /v1/generations/expand` | Show the expanded prompt (prompt-engineering aid) |
| `GET /v1/tracks/{trackId}` | Catalog read |
| `GET /v1/tracks/trending` | Trending window |
| `GET /v1/tracks/search` | Style-tag search |
| `POST /v1/tracks/{trackId}/plays` | Play-count ingest from the streaming edge |
| `GET/POST /v1/artists...` | Artist accounts and tier changes |
| `GET /admin/diagnostics` | JVM, checkpoints, queue depth, classpath |

`ApiExceptionHandler` maps `IllegalArgumentException` to 400 and
`IllegalStateException` to 409 with the platform error body.

## suno-batch

```
01:30 UTC  PlayCountRollupJob   fold yesterday's plays into track.play_count, purge past 90 days
02:15 UTC  RoyaltyStatementJob  RoyaltyCalculator -> RoyaltyStatementWriter (.psv) -> SOAP submit
every 10m  StaleRenderJanitor   fail renders older than 30 minutes, interrupt wedged render threads
```

The statement layout (`H` header, `D` detail, `T` checksum trailer) has been
stable since 2014 and is consumed by the finance ledger, so it is covered by
tests in `RoyaltyRunTest`.

## Threading and resource ownership

- API request threads never render for longer than `GenerationService.MAX_INLINE_SECONDS`.
- Render threads are daemon threads named `suno-render-*`, created by `RenderThreadFactory`.
- Direct buffers are owned by `StemMixer.mix` and released in a `finally` block; the backing storage is reclaimed by the JVM.
- `RenderWorkspace` deletes its directory on `close()`.

## Configuration

`suno-platform.properties` in `suno-common`, overridable with `-Dsuno.*`:

| Key | Meaning |
| --- | --- |
| `suno.render.maxConcurrent` | Size of the render pool |
| `suno.render.sampleRate` | Sample rate used to filter usable checkpoints |
| `suno.render.maxDurationSeconds` | Longest render the platform accepts |
| `suno.model.bucket` | Object-store bucket holding the checkpoints |
| `suno.model.adapters` | Extra adapter class names to load reflectively |
| `suno.prompt.scripting.enabled` | Whether prompt scripts are evaluated |
| `suno.prompt.maxLength` | Prompt truncation limit |
| `suno.royalty.outputDirectory` | Where statements are written |
| `suno.royalty.partnerEndpoint` | Collecting society SOAP endpoint |
