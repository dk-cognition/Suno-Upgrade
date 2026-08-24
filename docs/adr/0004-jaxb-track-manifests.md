# ADR 0004 — Track manifests and royalty statements stay XML

- Status: superseded by the JDK 17 migration (Jakarta XML APIs, 2026-08)
- Affects: `suno-domain`, `suno-generation`, `suno-batch`

## Context

Two external contracts predate the platform: the delivery CDN ingests a per-track
XML manifest, and the collecting society accepts royalty statements only over a
SOAP endpoint whose WSDL has not changed since 2011. Neither party will accept JSON.

## Decision

- `TrackManifest` / `StemDescriptor` are annotated with Jakarta XML Bind
  annotations and marshalled by `ManifestMarshaller`, using the managed JAXB
  API and runtime dependencies.
- Royalty statements are assembled as SAAJ `SOAPMessage`s in
  `RoyaltyReportingSoapClient` and posted with `SOAPConnection`.
- The finance ledger separately consumes the pipe-separated statement file, whose
  layout is fixed by `RoyaltyStatementWriter` and asserted in `RoyaltyRunTest`.

## Consequences

- The Jakarta API and implementation dependencies keep the external XML and SOAP
  contracts stable on JDK 17.
