# ADR 0003 — DAOs use the classic Hibernate Criteria API

- Status: accepted (2015-06)
- Affects: `suno-persistence`

## Context

The catalog queries are built from optional filters (style tag, artist, trending
window, tier). String HQL concatenation was error prone, and JPA `CriteriaQuery`
with its metamodel was considerably more verbose for the same query.

## Decision

One DAO per aggregate, all extending a generic `BaseDao<T>`, all built on
`Session.createCriteria`. Sessions and transactions are opened explicitly inside
each DAO method; there is no Spring transaction manager, and `StudioConfig` builds
the `SessionFactory` itself rather than using Spring Boot's JPA auto-configuration.

`GenerationJobDao.claimNextQueued` selects the oldest queued row and then locks the
loaded entity with `LockRequest(LockOptions.UPGRADE)`. The lock is deliberately
*not* set on the criteria: H2 cannot execute `FOR UPDATE` over the join Hibernate
generates for the eager artist association, and the tests run on H2.

## Consequences

- Filter composition is compact and readable.
- Every DAO method manages its own transaction, so multi-DAO operations are not
  atomic. `CatalogRepository` is the facade that keeps those sequences short.
- Classic `Criteria` is deprecated in Hibernate 5.2 (the deprecation warning is in
  every build log) and removed in 6 — see `docs/MIGRATION.md` C1.
