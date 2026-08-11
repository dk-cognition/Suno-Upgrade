# ADR 0001 — Prompt templates run on Nashorn

- Status: accepted (2017-04)
- Affects: `suno-generation`

## Context

Prompt expansion rules change several times a week. Every change used to require a
backend release, and the prompt team could not iterate at the speed the model
launches needed.

## Decision

Prompt rules live in `prompt-templates.js` and are evaluated by the JDK's built-in
Nashorn engine via `ScriptEngineManager.getEngineByName("nashorn")`. The engine
exposes two entry points, `expand(prompt, context)` and
`chooseCheckpoint(styleTags)`, invoked through `Invocable`.

Scripts are written to ECMAScript 5.1 because that is what Nashorn supports.
Because the scripts ship without a backend code review, they are evaluated inside
`ScriptSandbox`, which installs a `SecurityManager` denying file, socket and
process access.

## Consequences

- Prompt rules ship without a Java release.
- The scripting engine is the slowest step of prompt expansion.
- Nashorn is a JDK internal component: it is deprecated in 11 and removed in 15.
  Both this decision and ADR 0002's sandbox are tied to that lifetime — see
  `docs/MIGRATION.md` B3/B4.
