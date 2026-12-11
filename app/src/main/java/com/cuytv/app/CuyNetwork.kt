package com.cuytv.app

import android.content.Context
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

internal enum class DnsMode(val title: String, val host: String = "", val bootstrap: List<String> = emptyList()) {
    AUTO("Automático"),
    CLOUDFLARE("Cloudflare", "cloudflare-dns.com", listOf("1.1.1.1","1.0.0.1")),
    GOOGLE("Google", "dns.google", listOf("8.8.8.8","8.8.4.4")),
    QUAD9("Quad9", "dns.quad9.net", listOf("9.9.9.9","149.112.112.112")),
    OPENDNS("OpenDNS", "doh.opendns.com", listOf("208.67.222.222","208.67.220.220")),
    ADGUARD("AdGuard", "dns.adguard-dns.com", listOf("94.140.14.14","94.140.15.15")),
    SYSTEM("Del dispositivo")
}

internal object CuyNetwork {
    private val transport = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS).build()
    private var cached: Pair<DnsMode, OkHttpClient>? = null
    private fun prefs(context: Context) = context.getSharedPreferences("network", Context.MODE_PRIVATE)
    fun mode(context: Context) = DnsMode.entries.find { it.name == prefs(context).getString("dns", null) } ?: DnsMode.AUTO

    @Synchronized fun select(context: Context, mode: DnsMode) {
        prefs(context).edit().putString("dns", mode.name).apply()
        cached = null
    }

    private fun doh(mode: DnsMode): Dns = DnsOverHttps.Builder().client(transport)
        .url(("https://" + mode.host + "/dns-query").toHttpUrl())
        .bootstrapDnsHosts(mode.bootstrap.map(InetAddress::getByName))
        .post(true).build()

    private fun local(host: String) = !host.contains('.') || host.endsWith(".local", true) ||
        host.endsWith(".localhost", true) || host.endsWith(".home.arpa", true)

    @Synchronized fun client(context: Context): OkHttpClient {
        val mode = mode(context)
        cached?.takeIf { it.first == mode }?.let { return it.second }
        val resolver = when (mode) {
            DnsMode.SYSTEM -> Dns.SYSTEM
            DnsMode.AUTO -> {
                val first = doh(DnsMode.CLOUDFLARE)
                val next = doh(DnsMode.GOOGLE)
                object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> {
                        if (local(hostname)) return Dns.SYSTEM.lookup(hostname)
                        return try { first.lookup(hostname) } catch (_: UnknownHostException) { next.lookup(hostname) }
                    }
                }
            }
            else -> doh(mode)
        }
        return OkHttpClient.Builder().dns(resolver).connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS).followSslRedirects(false).build().also { cached = mode to it }
    }
}

