# Runbook

## Health checks

```bash
curl -s localhost:8080/admin/diagnostics | jq
curl -s localhost:8080/v1/generations/queue-depth
```

`diagnostics` reports the JVM, the loaded checkpoints and the queue depth.
`/admin/diagnostics/classpath` lists the entries the system class loader exposes.
Note that under the Spring Boot fat jar this is a single entry (the boot jar
itself) — to see which adapter jars a worker picked up, read `checkpoints` from
`/admin/diagnostics` instead.

## The render queue is backing up

1. Check the depth: `GET /v1/generations/queue-depth`.
2. Check for wedged renders — jobs in `RENDERING` older than 30 minutes are what
   `StaleRenderJanitor` looks for:

   ```sql
   select job_id, status, started_at from generation_job
   where status = 'RENDERING' and started_at < dateadd('MINUTE', -30, now());
   ```

3. The janitor runs every 10 minutes and will fail those jobs. To force it, restart
   the batch node; the RAM job store re-registers the triggers on start.
4. If the depth is genuinely load, raise `-Dsuno.render.maxConcurrent`. It sizes
   the render pool per node, so it costs CPU, not memory.

## A render fails immediately

Look for the checkpoint in the log line `queued <job> ... on checkpoint <name>`.
If the checkpoint is not in `diagnostics.checkpoints`, the adapter jar is missing
and `ModelRegistry` fell back to `chirp-v2`, which will produce audio in the wrong
style rather than an error. Add the class name to `suno.model.adapters` and
restart.

## Rerunning a royalty statement

Statements are written to `suno.royalty.outputDirectory` as
`royalty-statement-YYYY-MM-DD.psv`. The partner rejects a second submission for
the same accounting day, so a rerun means:

1. Move the existing file aside (it is the audit artifact — do not delete it).
2. Trigger `RoyaltyStatementJob` with `submitToPartner=false` to regenerate the
   file locally and diff it.
3. Only submit after finance has confirmed the diff, and ask the partner to void
   the previous acknowledgement id first.

Validate a statement's totals against the detail rows:

```bash
awk -F'|' '$1=="D" {g+=$8; a+=$9} END {printf "gross=%.4f artist=%.4f\n", g, a}' \
  royalty-statement-2018-09-14.psv
head -1 royalty-statement-2018-09-14.psv
```

## Play counts look wrong

`track.play_count` is denormalised and rebuilt by `PlayCountRollupJob` from
`play_event`. Only monetizable plays (subscriber stream, ≥ 30 seconds) count.
Events older than 90 days are purged, so a rebuild can only go back that far.

## Disk filling up on a worker

`RenderWorkspace` creates a directory per job and deletes it on `close()`. A
crashed render leaves it behind. Safe to remove anything under the workspace root
older than a day.

## JVM flags

The deploy scripts still pass `-XX:+UseParNewGC` and `-XX:PermSize`. Those are
Java 8 only — see `docs/MIGRATION.md` C6 before touching the JDK on a node.
