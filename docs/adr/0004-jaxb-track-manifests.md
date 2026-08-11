# ADR 0004 — Track manifests and royalty statements stay XML

- Status: accepted (2014-09, revisited 2018-02)
- Affects: `suno-domain`, `suno-generation`, `suno-batch`

## Context

Two external contracts predate the platform: the delivery CDN ingests a per-track
XML manifest, and the collecting society accepts royalty statements only over a
SOAP endpoint whose WSDL has not changed since 2011. Neither party will accept JSON.

## Decision

- `TrackManifest` / `StemDescriptor` are annotated with `javax.xml.bind`
  annotations and marshalled by `ManifestMarshaller`, using the JAXB implementation
  bundled with the JDK (no dependency needed on Java 8).
- Royalty statements are assembled as SAAJ `SOAPMessage`s in
  `RoyaltyReportingSoapClient` and posted with `SOAPConnection`.
- The finance ledger separately consumes the pipe-separated statement file, whose
  layout is fixed by `RoyaltyStatementWriter` and asserted in `RoyaltyRunTest`.

## Consequences

- No third-party XML dependency on Java 8.
- That is exactly why it breaks later: JAXB and SAAJ were removed from the JDK in
  11 (JEP 320), so the migration has to add the Jakarta artifacts explicitly and
  move the imports — see `docs/MIGRATION.md` A2/A3.
