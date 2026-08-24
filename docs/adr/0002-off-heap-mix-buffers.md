# ADR 0002 — Mix accumulation happens off-heap via sun.misc.Unsafe

- Status: superseded by the JDK 17 migration (direct `ByteBuffer`, 2026-08)
- Affects: `suno-common`, `suno-generation`

## Context

A four minute, 32 stem render at 44.1 kHz moves roughly 700 MB of `short` data
through the mixer. Doing that on the heap produced multi-second young-generation
pauses in the middle of a request, and the pause showed up directly in the p99 of
the preview endpoint.

## Historical decision

`UnsafeSampleBuffer` allocated the mix accumulator with
`sun.misc.Unsafe.allocateMemory` and frees it explicitly. `StemMixer.mix` owns the
buffer and frees it in a `finally` block; `finalize()` is only a backstop for
leaks.

`Unsafe.theUnsafe` is obtained reflectively because the field is private.

## Consequences

- Mixing no longer contributed to GC pressure.
- A missed `free()` leaked native memory that no heap dump would show.
- The current `DirectSampleBuffer` uses `ByteBuffer.allocateDirect` for the same
  off-heap behaviour with supported APIs.
