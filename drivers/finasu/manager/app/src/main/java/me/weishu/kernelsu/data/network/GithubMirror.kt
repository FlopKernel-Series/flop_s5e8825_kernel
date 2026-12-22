package me.weishu.kernelsu.data.network

import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Free public GitHub proxies, in the order they are used.
 *
 * Each of them takes the whole GitHub URL as a suffix, so the original link is never rewritten and
 * the mirror serves the same bytes under its own host. They need no key and no account.
 *
 * Measured 2026-12-11 from a mainland connection: gh-proxy.com answered in 0.5s and
 * hk.gh-proxy.com in 1.7s, while ghfast.top, ghproxy.net and gh.llkk.cc timed out. These services
 * come and go, so re-measure before trusting this order.
 */
object GithubMirror {

    val PREFIXES: List<String> = listOf(
        "https://gh-proxy.com/",
        "https://hk.gh-proxy.com/",
    )

    private val GITHUB_HOSTS = setOf("github.com", "raw.githubusercontent.com")

    /** The mirror URL for [url] under [prefix], or null when [url] is not an https GitHub link. */
    fun wrap(prefix: String, url: String): String? {
        val parsed = url.toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "https") return null
        if (parsed.host.lowercase() !in GITHUB_HOSTS) return null
        return prefix.trimEnd('/') + "/" + url
    }

    /**
     * [url] behind the configured mirror.
     *
     * A link on any other host is returned untouched on purpose: the theme store and self-hosted
     * module sources can proxy GitHub on their own side, and wrapping an already proxied link
     * would break it.
     */
    fun mirrorOrOriginal(url: String): String {
        if (!SettingsRepositoryImpl().githubMirror) return url
        val prefix = PREFIXES.firstOrNull() ?: return url
        return wrap(prefix, url) ?: url
    }
}
