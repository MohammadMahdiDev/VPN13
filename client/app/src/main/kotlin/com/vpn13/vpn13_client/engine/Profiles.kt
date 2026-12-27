package com.vpn13.vpn13_client.engine

/** Mutable transport settings assembled while parsing a share link. */
class StreamSettingsBuilder(var network: String) {
    var security: String = ""
    var rawSettings: JMap? = null
    var tcpSettings: JMap? = null
    var kcpSettings: JMap? = null
    var wsSettings: JMap? = null
    var httpSettings: JMap? = null
    var h2Settings: JMap? = null
    var tlsSettings: JMap? = null
    var quicSettings: JMap? = null
    var realitySettings: JMap? = null
    var grpcSettings: JMap? = null
    var xhttpSettings: JMap? = null
    var httpupgradeSettings: JMap? = null
    var hysteriaSettings: JMap? = null
    var dsSettings: JMap? = null
    var sockopt: JMap? = null

    val tlsFingerprint: String? get() = tlsSettings?.get("fingerprint") as? String

    fun toJson(): JMap {
        check(network.isNotEmpty()) { "Xray streamSettings.network must not be empty" }
        return jmap(
            "network" to network, "security" to security,
            "rawSettings" to rawSettings, "tcpSettings" to tcpSettings, "kcpSettings" to kcpSettings,
            "wsSettings" to wsSettings, "httpSettings" to httpSettings, "h2Setting" to h2Settings,
            "tlsSettings" to tlsSettings, "quicSettings" to quicSettings, "realitySettings" to realitySettings,
            "grpcSettings" to grpcSettings, "xhttpSettings" to xhttpSettings,
            "httpupgradeSettings" to httpupgradeSettings, "hysteriaSettings" to hysteriaSettings,
            "dsSettings" to dsSettings, "sockopt" to sockopt,
        )
    }
}

/** A parsed share link or imported Xray configuration (port of `FlutterVlessURL`). */
abstract class ProfileUrl(val url: String) {
    open val allowInsecure: Boolean get() = false
    open val security: String get() = "auto"
    open val level: Int get() = 8
    open val port: Int get() = 443
    open val network: String get() = "tcp"
    open val address: String get() = ""
    open val remark: String get() = ""
    abstract val outbound1: JMap

    val streamSettingsBuilder: StreamSettingsBuilder by lazy { StreamSettingsBuilder(network) }

    open val fullConfiguration: JMap
        get() {
            val proxy = outbound1
            val doc = jmap(
                "log" to jmap("access" to "", "error" to "", "loglevel" to "error", "dnsLog" to false),
                "inbounds" to jlist(
                    jmap(
                        "tag" to "in_proxy", "port" to 10807, "protocol" to "socks", "listen" to "127.0.0.1",
                        "settings" to jmap("auth" to "noauth", "udp" to true, "userLevel" to level, "address" to null, "port" to null, "network" to null),
                        "sniffing" to jmap("enabled" to true, "destOverride" to jlist("http", "tls", "quic"), "metadataOnly" to false),
                        "streamSettings" to null, "allocate" to null,
                    )
                ),
                "outbounds" to jlist(
                    jmap(
                        "tag" to ((proxy["tag"] as? String) ?: "proxy"),
                        "protocol" to ((proxy["protocol"] as? String) ?: ""),
                        "settings" to proxy["settings"],
                        "streamSettings" to proxy["streamSettings"],
                        "proxySettings" to proxy["proxySettings"],
                        "sendThrough" to proxy["sendThrough"],
                        "mux" to proxy["mux"],
                    ),
                    jmap("tag" to "direct", "protocol" to "freedom", "settings" to jmap("domainStrategy" to "AsIs")),
                    jmap("tag" to "blackhole", "protocol" to "blackhole", "settings" to jmap()),
                ),
                "routing" to jmap("domainStrategy" to "AsIs", "domainMatcher" to null, "rules" to jlist(), "balancers" to jlist()),
            )
            return sanitizeXrayJson(doc).asJMap()!!
        }

    open fun getFullConfiguration(): String = JsonAny.encode(fullConfiguration)

    fun populateTransportSettings(
        transport: String, headerType: String?, host: String?, path: String?, seed: String?,
        quicSecurity: String?, key: String?, mode: String?, serviceName: String?, extra: String? = null,
    ): String {
        var sni = ""
        val t = transport.lowercase()
        val b = streamSettingsBuilder
        b.network = t
        when (t) {
            "tcp" -> {
                val header = jmap("type" to "none", "request" to null)
                b.tcpSettings = jmap("header" to header, "acceptProxyProtocol" to null)
                if (headerType == "http") {
                    header["type"] = "http"
                    if (host != "" || path != "") {
                        val hosts: Any = host?.split(",")?.toMutableList() ?: ""
                        val request = jmap(
                            "path" to (path?.split(",")?.toMutableList() ?: jlist("/")),
                            "headers" to jmap(
                                "Host" to hosts,
                                "User-Agent" to jlist(
                                    "Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/53.0.2785.143 Safari/537.36",
                                    "Mozilla/5.0 (iPhone; CPU iPhone OS 10_0_2 like Mac OS X) AppleWebKit/601.1 (KHTML, like Gecko) CriOS/53.0.2785.109 Mobile/14A456 Safari/601.1.46",
                                ),
                                "Accept-Encoding" to jlist("gzip, deflate"),
                                "Connection" to jlist("keep-alive"),
                                "Pragma" to "no-cache",
                            ),
                            "version" to "1.1",
                            "method" to "GET",
                        )
                        header["request"] = request
                        if (hosts is List<*> && hosts.isNotEmpty()) sni = hosts.first() as String
                    }
                } else {
                    header["type"] = "none"
                    sni = if (host != "") host ?: "" else ""
                }
            }
            "raw" -> {
                b.rawSettings = jmap("header" to jmap("type" to (headerType ?: "none")), "acceptProxyProtocol" to null)
                sni = if (host != "") host ?: "" else ""
            }
            "kcp", "mkcp" -> {
                b.network = "kcp"
                b.kcpSettings = jmap(
                    "mtu" to 1350, "tti" to 50, "uplinkCapacity" to 12, "downlinkCapacity" to 100, "congestion" to false,
                    "readBufferSize" to 1, "writeBufferSize" to 1, "header" to jmap("type" to (headerType ?: "none")),
                    "seed" to (if (seed.isNullOrEmpty()) null else seed),
                )
            }
            "ws", "websocket" -> {
                b.network = "ws"
                val headers = jmap("Host" to (host ?: ""))
                b.wsSettings = jmap("path" to (path ?: jlist("/")), "headers" to headers, "maxEarlyData" to null, "useBrowserForwarding" to null, "acceptProxyProtocol" to null)
                sni = host ?: ""
            }
            "h2", "http" -> {
                b.network = "h2"
                val hosts: Any = host?.split(",")?.toMutableList() ?: ""
                b.h2Settings = jmap("host" to hosts, "path" to (path ?: jlist("/")))
                if (hosts is List<*> && hosts.isNotEmpty()) sni = hosts.first() as String
            }
            "quic" -> b.quicSettings = jmap("security" to (quicSecurity ?: "none"), "key" to (key ?: ""), "header" to jmap("type" to (headerType ?: "none")))
            "grpc" -> {
                b.grpcSettings = jmap("serviceName" to (serviceName ?: ""), "multiMode" to (mode == "multi"))
                sni = host ?: ""
            }
            "xhttp" -> {
                b.network = "xhttp"
                val x = decodeXhttpExtra(extra)
                b.xhttpSettings = jmap("host" to (host ?: ""), "mode" to (mode ?: "auto"), "path" to (if (path.isNullOrEmpty()) "/" else path)).also { if (x != null) it["extra"] = x }
                sni = host ?: ""
            }
            "httpupgrade", "http_upgrade" -> {
                b.network = "httpupgrade"
                val x = decodeXhttpExtra(extra)
                b.httpupgradeSettings = jmap("path" to (if (path.isNullOrEmpty()) "/" else path), "host" to (host ?: ""), "headers" to stringMap(x?.get("headers")), "acceptProxyProtocol" to null)
                sni = host ?: ""
            }
        }
        return sni
    }

    fun decodeXhttpExtra(extra: String?): JMap? {
        if (extra.isNullOrEmpty()) return null
        var candidate: String = extra
        repeat(3) {
            val decoded = ShareUri.percentDecode(candidate)
            if (decoded == candidate) return@repeat
            candidate = decoded
        }
        return JsonAny.tryDecode(candidate).asJMap()
    }

    private fun stringMap(value: Any?): JMap? {
        if (value !is Map<*, *>) return null
        val r = jmap()
        value.forEach { (k, v) -> val t = v?.dartString(); if (!t.isNullOrEmpty()) r[k.toString()] = t }
        return r.ifEmpty { null }
    }

    fun populateTlsSettings(
        streamSecurity: String?, allowInsecure: Boolean, sni: String?, fingerprint: String?, alpns: String?,
        publicKey: String?, shortId: String?, spiderX: String?, pinnedPeerCertSha256: String? = null, verifyPeerCertByName: String? = null,
    ) {
        val b = streamSettingsBuilder
        b.security = streamSecurity ?: ""
        val tls = jmap(
            "serverName" to sni,
            "alpn" to (if (alpns == "") null else alpns?.split(",")?.toMutableList()),
            "minVersion" to null, "maxVersion" to null, "preferServerCipherSuites" to null, "cipherSuites" to null,
            "fingerprint" to fingerprint, "certificates" to null, "disableSystemRoot" to null, "enableSessionResumption" to null,
            "show" to false, "publicKey" to publicKey, "shortId" to shortId, "spiderX" to spiderX,
            "pinnedPeerCertSha256" to pinnedPeerCertSha256?.ifEmpty { null },
            "verifyPeerCertByName" to verifyPeerCertByName?.ifEmpty { null },
        )
        if (streamSecurity == "tls") { b.realitySettings = null; b.tlsSettings = tls }
        else if (streamSecurity == "reality") { b.tlsSettings = null; b.realitySettings = tls }
    }

    fun buildProxyOutbound(protocol: String, settings: JMap): JMap = jmap(
        "tag" to "proxy", "protocol" to protocol, "settings" to settings,
        "streamSettings" to streamSettingsBuilder.toJson(),
        "proxySettings" to null, "sendThrough" to null,
        "mux" to jmap("enabled" to false, "concurrency" to 8),
    )

    /**
     * PattNG link params: `dialMode` (e.g. Decoy222...) and `tcpUserTimeout` (ms) go to
     * streamSettings.sockopt. Decoy222 embed needs a uTLS fingerprint, so a TLS link
     * without `fp` gets chrome.
     */
    protected fun applyPattSockopt(q: Map<String, String>) {
        val dial = q["dialMode"]?.trim().orEmpty()
        val tut = q["tcpUserTimeout"]?.trim()?.toIntOrNull()
        if (dial.isEmpty() && tut == null) return
        val so = streamSettingsBuilder.sockopt ?: jmap().also { streamSettingsBuilder.sockopt = it }
        if (dial.isNotEmpty()) so["dialMode"] = dial
        if (tut != null && tut > 0) so["tcpUserTimeout"] = tut
        if (dial.isNotEmpty()) streamSettingsBuilder.tlsSettings?.let { if ((it["fingerprint"] as? String).isNullOrEmpty()) it["fingerprint"] = "chrome" }
    }

    protected fun nullSettings(vararg pairs: Pair<String, Any?>): JMap {
        val base = jmap("vnext" to null, "servers" to null, "response" to null, "network" to null, "address" to null, "port" to null,
            "domainStrategy" to null, "redirect" to null, "userLevel" to null, "inboundTag" to null, "secretKey" to null, "peers" to null)
        pairs.forEach { base[it.first] = it.second }
        return base
    }
}

fun fragmentRemark(uri: ShareUri) = ShareUri.percentDecode(uri.fragment.replace("+", "%20"))

fun stripIpv6Brackets(host: String): String {
    val v = host.trim()
    return if (v.length > 2 && v.startsWith("[") && v.endsWith("]")) v.substring(1, v.length - 1) else v
}

private fun invalid(): Nothing = throw IllegalArgumentException("url is invalid")

class VlessUrl(url: String) : ProfileUrl(url) {
    val uri: ShareUri
    init {
        if (!url.startsWith("vless://")) invalid()
        uri = ShareUri.tryParse(url) ?: invalid()
        val q = uri.queryParameters
        val sni = populateTransportSettings(q["type"] ?: "tcp", q["headerType"], q["host"], q["path"], q["seed"], q["quicSecurity"], q["key"], q["mode"], q["serviceName"], q["extra"])
        populateTlsSettings(q["security"] ?: "", allowInsecure, q["sni"] ?: sni, q["fp"] ?: streamSettingsBuilder.tlsFingerprint, q["alpn"],
            q["pbk"] ?: "", q["sid"] ?: "", q["spx"] ?: "", q["pcs"] ?: q["pinnedPeerCertSha256"], q["vcn"] ?: q["verifyPeerCertByName"])
        applyPattSockopt(q)
    }
    override val address get() = uri.host
    override val port get() = if (uri.hasPort) uri.port else 443
    override val remark get() = fragmentRemark(uri)
    val encryption get() = uri.queryParameters["encryption"] ?: "none"
    override val outbound1: JMap
        get() = buildProxyOutbound("vless", nullSettings("vnext" to jlist(jmap(
            "address" to address, "port" to port,
            "users" to jlist(jmap("id" to ShareUri.percentDecode(uri.userInfo), "alterId" to null, "security" to security, "level" to level,
                "encryption" to encryption, "flow" to (uri.queryParameters["flow"] ?: ""))),
        ))))
}

class VmessUrl(url: String) : ProfileUrl(url) {
    val rawConfig: JMap
    init {
        if (!url.startsWith("vmess://")) invalid()
        var raw = url.substring(8)
        if (raw.length % 4 > 0) raw += "=".repeat(4 - raw.length % 4)
        rawConfig = dartBase64Utf8(raw)?.let { JsonAny.tryDecode(it).asJMap() } ?: invalid()
        fun s(k: String) = rawConfig[k] as? String
        val sni = populateTransportSettings(s("net") ?: "tcp", s("type"), s("host"), s("path"), s("path"), s("host"), s("path"), s("type"), s("path"), s("extra"))
        val fp = if (!s("fp").isNullOrEmpty()) s("fp") else streamSettingsBuilder.tlsFingerprint
        val configuredSni = s("sni")
        populateTlsSettings(s("tls"), allowInsecure, if (configuredSni.isNullOrEmpty()) sni else configuredSni, fp, s("alpn"), null, null, null,
            s("pcs") ?: s("pinnedPeerCertSha256"), s("vcn") ?: s("verifyPeerCertByName"))
    }
    override val remark get() = (rawConfig["ps"] as? String) ?: ""
    override val address get() = stripIpv6Brackets(rawConfig["add"]?.dartString() ?: "")
    override val port get() = rawConfig["port"].dartString().toIntOrNull() ?: 443
    override val outbound1: JMap
        get() {
            val scy = rawConfig["scy"] as? String
            return buildProxyOutbound("vmess", nullSettings("vnext" to jlist(jmap(
                "address" to address, "port" to port,
                "users" to jlist(jmap("id" to (rawConfig["id"] ?: ""), "alterId" to (rawConfig["aid"].dartString().toIntOrNull() ?: 0),
                    "security" to (if (scy.isNullOrEmpty()) security else scy), "level" to level, "encryption" to "", "flow" to "")),
            ))))
        }
}

class TrojanUrl(url: String) : ProfileUrl(url) {
    val uri: ShareUri
    var flow = ""
    init {
        if (!url.startsWith("trojan://")) invalid()
        uri = ShareUri.tryParse(url) ?: invalid()
        val q = uri.queryParameters
        if (q.isNotEmpty()) {
            val sni = populateTransportSettings(q["type"] ?: "tcp", q["headerType"], q["host"], q["path"], q["seed"], q["quicSecurity"], q["key"], q["mode"], q["serviceName"], q["extra"])
            populateTlsSettings(q["security"] ?: "tls", allowInsecure, q["sni"] ?: sni, streamSettingsBuilder.tlsFingerprint ?: "randomized", q["alpn"], null, null, null,
                q["pcs"] ?: q["pinnedPeerCertSha256"], q["vcn"] ?: q["verifyPeerCertByName"])
            applyPattSockopt(q)
            flow = q["flow"] ?: ""
        } else {
            populateTlsSettings("tls", allowInsecure, "", streamSettingsBuilder.tlsFingerprint ?: "randomized", null, null, null, null)
        }
    }
    override val address get() = uri.host
    override val port get() = if (uri.hasPort) uri.port else 443
    override val remark get() = fragmentRemark(uri)
    override val outbound1: JMap
        get() = buildProxyOutbound("trojan", nullSettings("servers" to jlist(jmap(
            "address" to address, "method" to "chacha20-poly1305", "ota" to false, "password" to ShareUri.percentDecode(uri.userInfo),
            "port" to port, "level" to level, "email" to null, "flow" to flow, "ivCheck" to null, "users" to null,
        ))))
}

private fun tryDecodeBase64Info(value: String): String? {
    var raw = ShareUri.percentDecode(value)
    if (raw.length % 4 > 0) raw += "=".repeat(4 - raw.length % 4)
    return dartBase64Utf8(raw)
}

private fun legacyEncoded(url: String, prefix: String): String {
    val ends = listOf(url.indexOf('#'), url.indexOf('?')).filter { it > -1 }
    val end = (ends + url.length).min()
    return url.substring(prefix.length, end)
}

class ShadowsocksUrl(url: String) : ProfileUrl(url) {
    val uri: ShareUri
    private var parsedAddress: String? = null
    private var parsedPort: Int? = null
    private var credentialsParsed = false
    var method = "none"
    var password = ""

    init {
        if (!url.startsWith("ss://")) invalid()
        uri = ShareUri.tryParse(normalizeShareLink(url)) ?: invalid()
        parsedAddress = uri.host
        parsedPort = if (uri.hasPort) uri.port else null
        if (uri.userInfo.isNotEmpty()) parseMethodPassword(tryDecodeBase64Info(uri.userInfo) ?: ShareUri.percentDecode(uri.userInfo))
        else parseLegacy()
        if (address.isEmpty()) throw IllegalArgumentException("Shadowsocks link has no server address")
        if (!credentialsParsed) throw IllegalArgumentException("Shadowsocks method/password could not be decoded")
        val q = uri.queryParameters
        if (q.isNotEmpty()) {
            val sni = populateTransportSettings(q["type"] ?: "tcp", q["headerType"], q["host"], q["path"], q["seed"], q["quicSecurity"], q["key"], q["mode"], q["serviceName"], q["extra"])
            populateTlsSettings(q["security"] ?: "", allowInsecure, q["sni"] ?: sni, streamSettingsBuilder.tlsFingerprint, q["alpn"], null, null, null,
                q["pcs"] ?: q["pinnedPeerCertSha256"], q["vcn"] ?: q["verifyPeerCertByName"])
        }
    }

    override val address get() = stripIpv6Brackets(parsedAddress ?: uri.host)
    override val port get() = parsedPort ?: if (uri.hasPort) uri.port else 443
    override val remark get() = fragmentRemark(uri)

    private fun parseMethodPassword(value: String) {
        val sep = value.indexOf(':')
        if (sep <= 0) return
        method = value.substring(0, sep)
        password = value.substring(sep + 1)
        credentialsParsed = true
    }

    private fun parseLegacy() {
        val decoded = tryDecodeBase64Info(legacyEncoded(url, "ss://")) ?: return
        val at = decoded.lastIndexOf('@')
        if (at <= 0 || at == decoded.length - 1) return
        parseMethodPassword(decoded.substring(0, at))
        val value = decoded.substring(at + 1)
        val bracketEnd = value.indexOf(']')
        if (value.startsWith("[") && bracketEnd > 0) {
            parsedAddress = value.substring(1, bracketEnd)
            val rest = value.substring(bracketEnd + 1)
            if (rest.startsWith(":")) parsedPort = rest.substring(1).toIntOrNull() ?: parsedPort
            return
        }
        val ps = value.lastIndexOf(':')
        if (ps <= 0 || ps == value.length - 1) { parsedAddress = value; return }
        parsedAddress = value.substring(0, ps)
        parsedPort = value.substring(ps + 1).toIntOrNull() ?: parsedPort
    }

    override val outbound1: JMap
        get() = buildProxyOutbound("shadowsocks", nullSettings("servers" to jlist(jmap(
            "address" to address, "method" to method, "ota" to false, "password" to password, "port" to port, "level" to level,
            "email" to null, "flow" to null, "ivCheck" to null, "users" to null,
        ))))

    companion object {
        /** Rewrites raw SIP002 userinfo and unbracketed IPv6 hosts into a parseable link. */
        fun normalizeShareLink(url: String): String {
            val scheme = "ss://"
            if (!url.startsWith(scheme)) return url
            val body = url.substring(scheme.length)
            val hash = body.indexOf('#')
            val main = if (hash >= 0) body.substring(0, hash) else body
            val fragment = if (hash >= 0) body.substring(hash) else ""
            val query = main.indexOf('?')
            var at = (if (query >= 0) main.substring(0, query) else main).lastIndexOf('@')
            if (at < 0) at = main.lastIndexOf('@')
            if (at <= 0) return url
            val rawUserInfo = main.substring(0, at)
            val rest = main.substring(at + 1)
            var hostEnd = rest.length
            for (s in listOf('/', '?')) { val i = rest.indexOf(s); if (i in 0 until hostEnd) hostEnd = i }
            var hostPort = rest.substring(0, hostEnd)
            val tail = rest.substring(hostEnd)
            if (!hostPort.startsWith("[") && hostPort.count { it == ':' } > 1) {
                val last = hostPort.lastIndexOf(':')
                val candHost = hostPort.substring(0, last)
                val candPort = hostPort.substring(last + 1)
                if (candPort.toIntOrNull() != null && ShareUri.isIpv6Literal(candHost)) hostPort = "[$candHost]:$candPort"
                else if (ShareUri.isIpv6Literal(hostPort)) hostPort = "[$hostPort]"
            }
            val decoded = ShareUri.percentDecode(rawUserInfo)
            return "$scheme${ShareUri.encodeComponent(decoded)}@$hostPort$tail$fragment"
        }
    }
}

class SocksUrl(url: String) : ProfileUrl(url) {
    val uri: ShareUri
    private var parsedAddress: String? = null
    private var parsedPort: Int? = null
    var username: String? = null
    var password: String? = null

    init {
        if (!url.startsWith("socks://")) invalid()
        uri = ShareUri.tryParse(url) ?: invalid()
        parsedAddress = uri.host
        parsedPort = if (uri.hasPort) uri.port else null
        if (uri.userInfo.isNotEmpty()) parseUserPassword(tryDecodeBase64Info(uri.userInfo) ?: ShareUri.percentDecode(uri.userInfo))
        else {
            val decoded = tryDecodeBase64Info(legacyEncoded(url, "socks://"))
            if (decoded != null) {
                val at = decoded.lastIndexOf('@')
                if (at > 0 && at < decoded.length - 1) { parseUserPassword(decoded.substring(0, at)); parseHostPort(decoded.substring(at + 1)) }
                else parseHostPort(decoded)
            }
        }
    }

    private fun parseUserPassword(value: String) {
        val sep = value.indexOf(':')
        if (sep < 0) { username = value.ifEmpty { null }; password = null; return }
        username = value.substring(0, sep)
        password = value.substring(sep + 1)
    }

    private fun parseHostPort(value: String) {
        val ps = value.lastIndexOf(':')
        if (ps <= 0 || ps == value.length - 1) { parsedAddress = value; return }
        parsedAddress = value.substring(0, ps)
        parsedPort = value.substring(ps + 1).toIntOrNull() ?: parsedPort
    }

    override val address get() = stripIpv6Brackets(parsedAddress ?: uri.host)
    override val port get() = parsedPort ?: if (uri.hasPort) uri.port else 443
    override val remark get() = fragmentRemark(uri)
    override val outbound1: JMap
        get() = buildProxyOutbound("socks", jmap("servers" to jlist(jmap(
            "address" to address, "level" to level, "method" to "chacha20-poly1305", "ota" to false, "password" to "", "port" to port,
            "users" to jlist(jmap("level" to level, "user" to username, "pass" to password)),
        ))))
}

class Hysteria2Url(url: String) : ProfileUrl(url) {
    val uri: ShareUri
    init {
        if (!url.startsWith("hysteria2://") && !url.startsWith("hy2://")) invalid()
        uri = ShareUri.tryParse(url) ?: invalid()
        val q = uri.queryParameters
        streamSettingsBuilder.network = "hysteria"
        streamSettingsBuilder.hysteriaSettings = jmap("version" to 2, "auth" to auth).also { m -> udpIdleTimeout?.let { m["udpIdleTimeout"] = it } }
        populateTlsSettings("tls", boolQuery("insecure") ?: boolQuery("allowInsecure") ?: boolQuery("skip-cert-verify") ?: false,
            q["sni"] ?: q["peer"] ?: q["serverName"] ?: address, q["fp"], q["alpn"], null, null, null,
            q["pcs"] ?: q["pinnedPeerCertSha256"], q["vcn"] ?: q["verifyPeerCertByName"])
    }
    override val address get() = uri.host
    override val port get() = if (uri.hasPort) uri.port else 443
    val auth get() = ShareUri.percentDecode(uri.userInfo)
    val udpIdleTimeout: Int? get() = (uri.queryParameters["udpIdleTimeout"] ?: uri.queryParameters["udp-idle-timeout"] ?: "").toIntOrNull()
    override val remark get() = fragmentRemark(uri)
    override val outbound1: JMap
        get() = jmap("tag" to "proxy", "protocol" to "hysteria", "settings" to jmap("version" to 2, "address" to address, "port" to port),
            "streamSettings" to streamSettingsBuilder.toJson())
    private fun boolQuery(key: String): Boolean? {
        val v = uri.queryParameters[key]
        if (v.isNullOrEmpty()) return null
        return v.lowercase() == "1" || v.lowercase() == "true"
    }
}

/** Full-profile Xray JSON import with limited compatibility normalization. */
class XrayJsonConfig(url: String) : ProfileUrl(url) {
    val rawConfig: JMap
    init {
        val decoded = try { decodeXrayJson(url) } catch (_: Exception) { throw IllegalArgumentException("JSON config is invalid") }
        val cfg = decoded.asJMap() ?: (decoded as? List<*>)?.firstOrNull().asJMap() ?: throw IllegalArgumentException("JSON config is invalid")
        XrayConfigValidator.validate(cfg)
        rawConfig = sanitizeXrayJson(cfg, preserveStructure = true).asJMap()!!
    }
    override val remark: String
        get() = (rawConfig["remarks"] as? String)?.ifEmpty { null } ?: (rawConfig["remark"] as? String)?.ifEmpty { null }
            ?: (rawConfig["ps"] as? String)?.ifEmpty { null } ?: "Xray JSON"
    override val fullConfiguration: JMap get() = rawConfig
    override val outbound1: JMap
        get() = (readXraySchemaField(rawConfig, "outbounds") as? List<*>)?.firstOrNull().asJMap() ?: jmap()
    override fun getFullConfiguration(): String = JsonAny.encode(rawConfig)
}

/** Parser for supported proxy links and Xray / sing-box / Clash profiles. */
object XrayProfileParser {
    private val schemes = setOf("vmess", "vless", "trojan", "ss", "socks", "hysteria2", "hy2")

    fun parse(input: String): ProfileUrl {
        val trimmed = input.trim()
        return if (isSingleShareLink(trimmed)) parseFromUrl(trimmed) else parseMany(trimmed).first()
    }

    fun parseMany(input: String): List<ProfileUrl> = SubscriptionParser.parseMany(input, ::parseFromUrl) { XrayJsonConfig(it) }

    fun parseFromUrl(url: String): ProfileUrl {
        val sep = url.indexOf("://")
        if (sep <= 0) invalid()
        val scheme = url.substring(0, sep).lowercase()
        val normalized = scheme + url.substring(sep)
        return when (scheme) {
            "vmess" -> VmessUrl(normalized)
            "vless" -> VlessUrl(normalized)
            "trojan" -> TrojanUrl(normalized)
            "ss" -> ShadowsocksUrl(normalized)
            "socks" -> SocksUrl(normalized)
            "hysteria2", "hy2" -> Hysteria2Url(normalized)
            else -> invalid()
        }
    }

    private fun isSingleShareLink(input: String): Boolean {
        if (input.contains('\n') || input.contains('\r')) return false
        val sep = input.indexOf("://")
        return sep > 0 && input.substring(0, sep).lowercase() in schemes
    }
}
