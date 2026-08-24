# Java 8 → 17 migration inventory

> **Status: landed on the JDK 17 baseline.** The migration was completed in
> follow-up work on this branch: A1 replaced internal Base64 with
> `java.util.Base64`; A2/A3 moved JAXB and SAAJ to Jakarta dependencies; A4
> set the compiler release to 17. B1 replaced system-loader casting, B2
> removed inaccessible diagnostics, B3/B4 ported prompt rules to Java and
> removed Nashorn, B5 replaced Unsafe with a direct buffer, B6 made rendering
> interrupt-aware, B7 moved to `WebMvcConfigurer`, and B8 upgraded Spring Boot
> to 3.3.4 and Hibernate to 6.5.x. C1 ported the DAOs to JPA
> `CriteriaQuery`, C2 preserved royalty calculations, C3 retained the partner
> date format, C4 truncates by code point, C5 uses `ProcessBuilder`, and C6
> documents the JDK 17/G1 defaults in `docs/RUNBOOK.md` because this repository
> has no deploy scripts. The inventory below is retained as historical context.

This is the working list of everything that has to change to run Suno Studio on
JDK 17. It is grouped by failure mode, because that determines when you find out:

```
compile-time failure   ->  javac stops the build; cheapest to find
runtime failure        ->  starts fine, throws on the first request
silent behaviour change->  no error at all; caught by tests or by finance
```

Run the completed validation gate with:

```bash
./tools/verify-jdk17.sh
```

## A. Compile-time failures (build stops)

| # | Where | Symptom on 17 | Fix |
| --- | --- | --- | --- |
| A1 | `suno-common` `text/LegacyBase64.java` | `cannot find symbol: class BASE64Encoder`, `location: package sun.misc` | Replace with `java.util.Base64` (`getMimeEncoder` preserves the 76-column line wrapping the old encoder produced; `getEncoder` for `encodeSingleLine`) |
| A2 | `suno-domain` `manifest/TrackManifest.java`, `StemDescriptor.java`, `ManifestMarshaller.java` | `package javax.xml.bind does not exist` (JAXB removed in 11, JEP 320) | Add `jakarta.xml.bind:jakarta.xml.bind-api` + `org.glassfish.jaxb:jaxb-runtime` and move the imports to `jakarta.xml.bind.*` |
| A3 | `suno-generation` `royalty/RoyaltyReportingSoapClient.java` | `package javax.xml.soap does not exist` (SAAJ removed with JEP 320) | Add `com.sun.xml.messaging.saaj:saaj-impl` and move to `jakarta.xml.soap.*` |
| A4 | parent `pom.xml` | `source/target 1.8` still requested; 17 warns and keeps 8-era semantics | Set `maven.compiler.release=17` and drop `-XDignore.symbol.file` |

`-XDignore.symbol.file` in the parent POM is what lets `sun.misc` compile on 8 at
all. Once A1 lands it can go.

## B. Runtime failures (compiles, throws on first use)

| # | Where | Symptom on 17 | Fix |
| --- | --- | --- | --- |
| B1 | `suno-common` `reflect/ClasspathInspector.java` | `ClassCastException: jdk.internal.loader.ClassLoaders$AppClassLoader cannot be cast to java.net.URLClassLoader` — the app class loader stopped being a `URLClassLoader` in 9 | Read `java.class.path` for listing; for the hot-add path, load adapter jars in a purpose-built `URLClassLoader` child instead of mutating the system loader |
| B2 | `suno-common` `reflect/InternalFieldAccessor.java` | `InaccessibleObjectException: module java.base does not "opens java.util" to unnamed module` — strong encapsulation, JEP 403 | The capacity metrics are diagnostics only: delete them, or keep them behind `--add-opens java.base/java.util=ALL-UNNAMED` while they are retired |
| B3 | `suno-generation` `prompt/PromptTemplateEngine.java` | `getEngineByName("nashorn")` returns `null` → NPE; Nashorn removed in 15 (JEP 372) | Either add the standalone `org.openjdk.nashorn:nashorn-core`, or port `prompt-templates.js` to a small Java rules class. Prefer the port: the scripts are 60 lines of string building and the engine is the slowest part of prompt expansion |
| B4 | `suno-generation` `sandbox/ScriptSandbox.java` | `System.setSecurityManager` throws `UnsupportedOperationException` unless `-Djava.security.manager=allow`; deprecated for removal (JEP 411) | The sandbox exists to contain prompt scripts. If B3 is fixed by porting the scripts to Java, this class is deleted outright |
| B5 | `suno-common` `reflect/UnsafeSampleBuffer.java` | Compiles, but `sun.misc.Unsafe` memory access is deprecated for removal and warns on 17+ | Replace with `java.nio.ByteBuffer.allocateDirect` (or `MemorySegment` once the platform is on 21+). `UnsafeSampleBuffer.free()` maps onto letting the direct buffer go out of scope |
| B6 | `suno-batch` `job/StaleRenderJanitor.java` | `Thread.stop()` is a no-op-then-removal path: deprecated on 17, throws `UnsupportedOperationException` on 20+ | Make renders interrupt-aware (check `Thread.interrupted()` in the synthesis loop) and drop the force-stop |
| B7 | `suno-api` `config/WebConfig.java` | `WebMvcConfigurerAdapter` is gone in Spring 5 | Implement `WebMvcConfigurer` directly |
| B8 | all modules | Spring Boot 1.5 / Hibernate 5.2 do not support 17 at runtime (bytecode enhancement and CGLIB fail on the new class file version) | Boot 2.7 → 3.x and Hibernate 5.6 → 6.x. This is the largest single item and drags `javax.persistence` → `jakarta.persistence` with it |

## C. Silent behaviour changes (no error, wrong answer)

| # | Where | What changes | Fix |
| --- | --- | --- | --- |
| C1 | `suno-persistence` DAOs | Classic `Criteria` is removed in Hibernate 6 | Port to JPA `CriteriaQuery`; `GenerationJobDao.claimNextQueued` needs its lock re-expressed as `LockModeType.PESSIMISTIC_WRITE` on the query |
| C2 | `suno-domain` `RoyaltyLine` | `BigDecimal` rounding is unchanged, but the statement totals are compared byte-for-byte by finance; any refactor of the calculator must keep `RoyaltyRunTest`'s expected values | Keep the tests as the contract |
| C3 | `suno-common` `time/LegacyDates` | Locale/timezone data (CLDR) already changed in 9; month and day names differ from the JRE-legacy data the partner format assumed | Statement dates are numeric so they are safe, but audit any log or UI parsing before switching |
| C4 | `suno-common` `text/PromptSanitizer` | `String` is compact-strings/UTF-16 based since 9; the 400-character truncation now cuts different byte lengths for non-Latin prompts | Truncate on code points, not chars |
| C5 | `suno-generation` `encode/AudioEncoder` | `Runtime.exec(String)` command-string parsing is unchanged but `ProcessBuilder` is the supported path and avoids the space-in-path bug already latent here | Move to `ProcessBuilder` with an argument list |
| C6 | JVM flags | `-XX:+UseParNewGC`, `-XX:PermSize`, `-Xbootclasspath/p` in the deploy scripts fail outright on 17 | Re-baseline on G1 defaults and drop the permgen flags |

## Suggested order of work

```
1. parent POM: release=17 with the toolchain still on 8   (no behaviour change)
2. A1 Base64                    small, self-contained, unblocks suno-common
3. B1/B2 reflection cleanups     removes --add-opens pressure early
4. A2/A3 JAXB + SAAJ            dependency additions, mechanical import moves
5. B3/B4 Nashorn -> Java rules  deletes the sandbox with it
6. B5 Unsafe -> ByteBuffer      isolated to StemMixer's accumulator
7. B6 interrupt-aware renders
8. B7/B8/C1 framework upgrades  Boot 3 + Hibernate 6 + javax->jakarta, largest step
9. C4/C5/C6 residual behaviour and ops changes
```

Steps 1–7 are individually shippable on the current framework stack; step 8 is the
one that needs a coordinated deploy.

## What is verified on 17

The domain model, DSP code (`StemMixer`, `MasteringChain`,
`WaveformStatistics`), fingerprinting maths, Quartz scheduling, and all DAO
queries are covered by the full JDK 17 build and test suite.
