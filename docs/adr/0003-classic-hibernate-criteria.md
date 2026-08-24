# ADR 0003 — DAOs use the classic Hibernate Criteria API

- Status: superseded by the JDK 17 migration (JPA `CriteriaQuery`, 2026-08)
- Affects: `suno-persistence`

## Context

The catalog queries are built from optional filters (style tag, artist, trending
window, tier). String HQL concatenation was error prone, and JPA `CriteriaQuery`
with its metamodel was considerably more verbose for the same query.

## Historical decision

One DAO per aggregate, all extending a generic `BaseDao<T>`, all built on
`Session.createCriteria`. Sessions and transactions are opened explicitly inside
each DAO method; there is no Spring transaction manager, and `StudioConfig` builds
the `SessionFactory` itself rather than using Spring Boot's JPA auto-configuration.

`GenerationJobDao.claimNextQueued` selected the oldest queued row and then locked
the loaded entity with `LockRequest(LockOptions.UPGRADE)`. The lock was
deliberately *not* set on the criteria because H2 could not execute `FOR UPDATE`
over the join Hibernate generated for the eager artist association.

## Consequences

- Filter composition was compact and readable.
- Every DAO method manages its own transaction, so multi-DAO operations were not
  atomic. `CatalogRepository` kept those sequences short.
- The current DAOs use JPA `CriteriaQuery`; the claim query applies
  `PESSIMISTIC_WRITE` while selecting the row.
