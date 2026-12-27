package com.vpn13.vpn13_client.engine

import org.junit.Assert.*
import org.junit.Test

/** VLESS + WebSocket + TLS share link (placeholder values only; never real credentials). */
class VlessWsTlsTest {
    private val uuid = "00000000-0000-4000-8000-000000000000"
    private val host = "edge.example.com"
    private val link = "vless://$uuid@188.114.99.0:443?path=%2Fabc123&security=tls&dialMode=Decoy.example.com" +
        "&encryption=none&insecure=0&host=$host&fp=chrome&type=ws&allowInsecure=0&sni=$host#Worker7"

    private fun proxy(): JMap {
        val c = JsonAny.decode(EngineRouter.toXrayConfiguration(link)).asJMap()!!
        return (c["outbounds"] as List<*>).map { it.asJMap()!! }.first { it["protocol"] == "vless" }
    }

    @Test fun parsesNameAndEndpoint() {
        val p = XrayProfileParser.parse(link)
        assertEquals("Worker7", p.remark)
        assertEquals("188.114.99.0", p.address)
        assertEquals(443, p.port)
    }

    @Test fun convertsToXrayOutbound() {
        val o = proxy()
        val vnext = ((o["settings"].asJMap()!!["vnext"]) as List<*>).single().asJMap()!!
        assertEquals("188.114.99.0", vnext["address"])
        assertEquals(443L, (vnext["port"] as Number).toLong())
        val user = (vnext["users"] as List<*>).single().asJMap()!!
        assertEquals(uuid, user["id"])
        assertEquals("none", user["encryption"])
        val st = o["streamSettings"].asJMap()!!
        assertEquals("ws", st["network"])
        assertEquals("tls", st["security"])
        val tls = st["tlsSettings"].asJMap()!!
        assertEquals(host, tls["serverName"])
        assertEquals("chrome", tls["fingerprint"])
        assertNotEquals(true, tls["allowInsecure"])
        val ws = JsonAny.encode(st["wsSettings"])
        assertTrue(ws, ws.contains("/abc123"))
        assertTrue(ws, ws.contains(host))
        assertFalse("unknown param must not leak", JsonAny.encode(o).contains("dialMode"))
    }
}
