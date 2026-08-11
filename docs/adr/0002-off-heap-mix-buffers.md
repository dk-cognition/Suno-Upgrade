# ADR 0002 — Mix accumulation happens off-heap via sun.misc.Unsafe

- Status: accepted (2016-11)
- Affects: `suno-common`, `suno-generation`

## Context

A four minute, 32 stem render at 44.1 kHz moves roughly 700 MB of `short` data
through the mixer. Doing that on the heap produced multi-second young-generation
pauses in the middle of a request, and the pause showed up directly in the p99 of
the preview endpoint.

## Decision

`UnsafeSampleBuffer` allocates the mix accumulator with
`sun.misc.Unsafe.allocateMemory` and frees it explicitly. `StemMixer.mix` owns the
buffer and frees it in a `finally` block; `finalize()` is only a backstop for
leaks.

`Unsafe.theUnsafe` is obtained reflectively because the field is private.

## Consequences

- Mixing no longer contributes to GC pressure.
- A missed `free()` leaks native memory that no heap dump will show.
- `sun.misc.Unsafe` memory access is deprecated for removal. The replacement is
  `ByteBuffer.allocateDirect`, which gives the same off-heap behaviour with
  supported APIs — see `docs/MIGRATION.md` B5.
