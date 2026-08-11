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

Utilities every tier needs, and the module that concentrates the JDK-internal
usage.

| Class | Role |
| --- | --- |
| `AudioFingerprint` | 64-bucket RMS waveform summary, digested with SHA-256 and Base64 encoded. Used for duplicate detection |
| `UnsafeSampleBuffer` | Off-heap `short` buffer backed by `sun.misc.Unsafe.allocateMemory`, used as the mix accumulator |
| `LegacyBase64` | Encoding via `sun.misc.BASE64Encoder` |
| `InternalFieldAccessor` | Reflective reads of `ArrayList.elementData` and `HashMap.table` for the capacity metrics |
| `ClasspathInspector` | Casts the system class loader to `URLClassLoader` to list jars and to hot-add adapter jars |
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

The DAOs are written against the **classic Hibernate `Criteria` API**, with one
DAO per aggregate and a generic `BaseDao<T>` for the common lookups. Sessions and
transactions are opened explicitly per method — there is no Spring transaction
manager in the picture.

```
CatalogRepository        (domain in, domain out)
   ├── ArtistDao         findByHandle, findByTier, findMonetizedArtists
   ├── TrackDao          findByFingerprint, findTrending, searchByStyleTag, incrementPlayCount
   ├── GenerationJobDao  claimNextQueued (pessimistic lock), findStale, markFailed
   └── PlayEventDao      saveAll (batch 50), countMonetizableByTrack (HQL), purgeBefore
```

`claimNextQueued` selects the oldest queued row and then locks the loaded entity
with `LockRequest(LockOptions.UPGRADE)` rather than putting the lock hint on the
criteria, because H2 cannot do `FOR UPDATE` over a join.

## suno-generation

```
Prompt
  │  PromptTemplateEngine (Nashorn)
  │    ├── prompt-templates.js :: expand(prompt, context)
  │    └── prompt-templates.js :: chooseCheckpoint(styleTags)
  v
expanded prompt + checkpoint
  │  ModelRegistry.resolveOrDefault
  v
ModelAdapter (chirp-v2 | chirp-v2-retro | chirp-v2-lofi | jar-supplied)
  │  synthesize(prompt, stem, seed, samples)  — deterministic additive synthesis
  v
Map<stem, short[]>
  │  StemMixer.mix        gain per stem, 1/sqrt(n) headroom, off-heap accumulator
  │  MasteringChain       removeDcOffset -> normalize -> limit
  │  AudioEncoder         WAV in-process, MP3/OGG by shelling out to lame/oggenc
  v
Track (+ fingerprint, storage key)
```

Prompt scripts are authored by the prompt team and evaluated inside
`ScriptSandbox`, which installs a `SecurityManager` denying file, socket and
process permissions for the duration of the call.

Stems render in parallel on a fixed pool sized from
`suno.render.maxConcurrent`; each stem gets `seed + index` so the mix is
reproducible regardless of completion order.

## suno-api

Spring Boot 1.5 with an embedded Tomcat. Hibernate is built by `StudioConfig`
rather than the JPA starter, so the DAOs keep their native sessions.

| Endpoint | Purpose |
| --- | --- |
| `POST /v1/generations` | Queue a render, or render a preview inline when `previewSeconds` is set |
| `GET /v1/generations/{jobId}` | Job status, checkpoint and — once a worker completes the job — the resulting track |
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
every 10m  StaleRenderJanitor   fail renders older than 30 minutes, stop wedged render threads
```

The statement layout (`H` header, `D` detail, `T` checksum trailer) has been
stable since 2014 and is consumed by the finance ledger, so it is covered by
tests in `RoyaltyRunTest`.

## Threading and resource ownership

- API request threads never render for longer than `GenerationService.MAX_INLINE_SECONDS`.
- Render threads are daemon threads named `suno-render-*`, created by `RenderThreadFactory`.
- Off-heap buffers are owned by `StemMixer.mix` and freed in a `finally` block; `UnsafeSampleBuffer.finalize` is only a backstop.
- `RenderWorkspace` deletes its directory on `close()`.

## Configuration

`suno-platform.properties` in `suno-common`, overridable with `-Dsuno.*`:

| Key | Meaning |
| --- | --- |
| `suno.render.maxConcurrent` | Size of the render pool |
| `suno.render.sampleRate` | Sample rate used to filter usable checkpoints |
| `suno.render.maxDurationSeconds` | Longest render `GenerationPipeline` accepts (previews are additionally capped at `GenerationService.MAX_INLINE_SECONDS`) |
| `suno.model.bucket` | Object-store bucket holding the checkpoints |
| `suno.model.adapters` | Extra adapter class names to load reflectively |
| `suno.prompt.scripting.enabled` | Whether prompt scripts are evaluated |
| `suno.prompt.maxLength` | Length `PromptSanitizer` truncates prompts to |
| `suno.royalty.outputDirectory` | Where statements are written |
| `suno.royalty.partnerEndpoint` | Collecting society SOAP endpoint |
