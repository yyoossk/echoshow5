package com.rusty.museecho.gadget

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Bounded IO parallelism for store / display-copy work
 * (round-11 lightweighting, item 6).
 *
 * [Dispatchers.IO] will happily run 64 threads at once; on the
 * Echo that is pure resident cost and I/O contention for work
 * that is neither urgent nor parallel-friendly — decoding the
 * slideshow's display copy, reading a store's file back. Those
 * call sites now share [storeIo]: a view of the IO dispatcher
 * capped at [PARALLELISM] concurrent coroutines.
 *
 * The JSON stores' own writes need no dispatcher at all: they run
 * through the ONE [WriteCoalescer] flush on [AppExecutors]' shared
 * pool, whose floor is the same 2 threads (see AppExecutorPolicy) —
 * that is the AppExecutors equivalent of this cap, already in
 * place since rounds 8/10.
 *
 * Deliberately NOT capped: the segmented model download
 * (SenseVoiceModel / WakeModel via DownloadSegments) keeps its
 * adaptive concurrency — parallelism is its whole point — and the
 * network fetches keep plain IO, as before.
 */
object StoreDispatchers {
    /** Concurrent store/copy coroutines at most. */
    const val PARALLELISM = 2

    /** The shared capped IO dispatcher for store reads and display-copy work. */
    val storeIo: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(PARALLELISM)
}
