package com.vpn13.vpn13_client.engine

/**
 * Xray v26.12.x (and PattNG's core built on it) removed the nested outbound
 * formats `settings.vnext[].users[]` and `settings.servers[]`. This rewrites
 * every outbound to the flat form (`address`, `port`, user fields directly in
 * `settings`), so links, subscriptions and raw JSON configs keep working.
 * Null-valued keys in `settings` are dropped: the core treats a present
 * `"vnext": null` as the removed legacy field.
 */
object XrayFlat {
    fun migrate(config: String): String {
        val root = JsonAny.tryDecode(config).asJMap() ?: return config
        migrateConfig(root)
        return JsonAny.encode(root)
    }

    @Suppress("UNCHECKED_CAST")
    fun migrateConfig(root: JMap) {
        val outbounds = root["outbounds"] as? List<Any?> ?: return
        for (o in outbounds) {
            val ob = o.asJMap() ?: continue
            val s = ob["settings"].asJMap() ?: continue
            flattenSettings(s)
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun flattenSettings(s: JMap) {
        val vnext = (s["vnext"] as? List<Any?>)?.firstOrNull().asJMap()
        val server = (s["servers"] as? List<Any?>)?.firstOrNull().asJMap()
        if (vnext != null) {
            putIfAbsent(s, "address", vnext["address"]); putIfAbsent(s, "port", vnext["port"])
            val user = (vnext["users"] as? List<Any?>)?.firstOrNull().asJMap()
            user?.forEach { (k, v) -> if (k != "alterId") putIfAbsent(s, k, v) }
        } else if (server != null) {
            server.forEach { (k, v) -> if (k != "users") putIfAbsent(s, k, v) }
            val user = (server["users"] as? List<Any?>)?.firstOrNull().asJMap()
            user?.forEach { (k, v) -> putIfAbsent(s, k, v) }
        }
        s.remove("vnext"); s.remove("servers")
        s.entries.removeAll { it.value == null }
    }

    private fun putIfAbsent(s: JMap, k: String, v: Any?) { if (v != null && s[k] == null) s[k] = v }
}
