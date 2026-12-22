package io.github.ambroal.climer.timer

/** Crea ogni valore una volta sola; se la creazione fallisce restituisce null e riprova alla richiesta successiva. */
class RetryCache<K, V : Any>(private val create: (K) -> V) {
    private val values = mutableMapOf<K, V>()

    @Synchronized
    operator fun get(key: K): V? = values[key] ?: runCatching { create(key) }.getOrNull()?.also { values[key] = it }
}
