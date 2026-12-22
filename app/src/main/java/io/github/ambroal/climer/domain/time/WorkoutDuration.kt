package io.github.ambroal.climer.domain.time

private const val MAX_WORKOUT_MS = 12 * 60 * 60 * 1_000L

/** Durata di una seduta; null se è aperta o è stata chiusa così tardi da non dire quanto è durata. */
fun plausibleDurationMs(startedAt: Long, endedAt: Long?): Long? = endedAt?.let { it - startedAt }?.takeIf { it <= MAX_WORKOUT_MS }
