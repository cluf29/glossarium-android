package ch.cluf.glossarium.core

/**
 * Deterministic message picking for Coco and feedback titles (client-side,
 * no server): the seed (word id, counters) picks a phrase modulo the list
 * size, so screens and tests stay stable.
 */
enum class MascotMood {
    HOME,
    SESSION,
    CORRECT,
    WRONG,
    SUMMARY_PERFECT,
    SUMMARY_NORMAL,
    EXAM_PASSED,
    EXAM_FAILED,
}

fun pickIndex(seed: Int, size: Int): Int = if (size <= 0) 0 else Math.floorMod(seed, size)
