# ADR 0001 — Prompt templates run on Nashorn

- Status: superseded by the JDK 17 migration (Java prompt rules, 2026-08)
- Affects: `suno-generation`

## Context

Prompt expansion rules change several times a week. Every change used to require a
backend release, and the prompt team could not iterate at the speed the model
launches needed.

## Historical decision

Prompt rules live in `prompt-templates.js` and are evaluated by the JDK's built-in
Nashorn engine via `ScriptEngineManager.getEngineByName("nashorn")`. The engine
exposes two entry points, `expand(prompt, context)` and
`chooseCheckpoint(styleTags)`, invoked through `Invocable`.

Scripts were written to ECMAScript 5.1 because that is what Nashorn supported.
Because the scripts ship without a backend code review, they are evaluated inside
`ScriptSandbox`, which installs a `SecurityManager` denying file, socket and
process access.

## Consequences

- Prompt rules shipped without a Java release.
- The scripting engine was the slowest step of prompt expansion.
- Nashorn is a JDK internal component: it is deprecated in 11 and removed in 15.
  Both this decision and ADR 0002's sandbox are tied to that lifetime — see
  `docs/MIGRATION.md` B3/B4.

The current implementation keeps the same expansion contract in Java rules in
`PromptTemplateEngine`.
