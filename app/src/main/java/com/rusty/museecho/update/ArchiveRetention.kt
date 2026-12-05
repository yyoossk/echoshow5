package com.rusty.museecho.update

/**
 * Round-10 lightweighting (item 22): which old export/backup
 * archives in a folder to delete so only the newest few stay.
 *
 * One policy for every feature that writes timestamped archives
 * into a folder (pre-update backups, scheduled exports): given the
 * folder's files as (name, last-modified) pairs and a predicate
 * recognising the feature's OWN archive names, return the names to
 * delete so the newest [keep] archives remain.
 *
 * Safety rules, by construction:
 *  - files the predicate does not recognise are never returned —
 *    a folder that mixes archives with anything else (including
 *    pairing/identity material, which no archive predicate matches)
 *    only ever loses archives;
 *  - the newest archive is never returned, even for keep = 0
 *    (keep is floored at 1);
 *  - ordering is by modification time, newest first, with the name
 *    as a deterministic tiebreak (archives written inside the same
 *    millisecond still prune stably).
 *
 * Pure and unit-tested.
 */
object ArchiveRetention {
    /** How many archives of a kind stay in their folder. */
    const val KEEP = 3

    /** One folder entry: its [name] and last-modified time in epoch ms. */
    data class Entry(val name: String, val modifiedMs: Long)

    /**
     * The names to delete from [entries] so the newest [keep]
     * archives (per [isArchive]) remain. Non-archives are ignored.
     */
    fun toDelete(entries: List<Entry>, keep: Int = KEEP, isArchive: (String) -> Boolean): List<String> {
        val archives = entries.filter { isArchive(it.name) }
            .sortedWith(compareByDescending<Entry> { it.modifiedMs }.thenByDescending { it.name })
        return archives.drop(keep.coerceAtLeast(1)).map { it.name }
    }
}
