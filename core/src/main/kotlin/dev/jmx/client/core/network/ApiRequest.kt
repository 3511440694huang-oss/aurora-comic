package dev.jmx.client.core.network

import dev.jmx.client.core.protocol.ApiRoute

data class ApiRequest(
    val route: ApiRoute,
    val query: Map<String, String?> = emptyMap(),
    val form: Map<String, String?> = emptyMap(),
    val headers: Map<String, String> = emptyMap(),
    val requireSuccessCode: Boolean = true,
    val excludedEndpointUrl: String? = null,
    val forceRefresh: Boolean = false,
    /** Captured on entry, never read again after queue waits. Not itself a wire parameter. */
    val contentLanguageSnapshot: String? = null,
)

class ApiRequestBuilder(private val route: ApiRoute) {
    private val query = linkedMapOf<String, String?>()
    private val form = linkedMapOf<String, String?>()
    private val headers = linkedMapOf<String, String>()
    private var requireSuccessCode: Boolean = true
    private var excludedEndpointUrl: String? = null
    private var forceRefresh: Boolean = false

    /** Bypass fresh/stale response-cache reads without changing wire parameters. */
    fun forceRefresh(enabled: Boolean = true): ApiRequestBuilder = apply { forceRefresh = enabled }

    fun query(name: String, value: String?): ApiRequestBuilder = apply {
        putOrRemove(query, name, value)
    }

    fun query(name: String, value: Int?): ApiRequestBuilder = query(name, value?.toString())

    fun query(name: String, value: Long?): ApiRequestBuilder = query(name, value?.toString())

    fun queryAtLeast(name: String, value: Int, minimum: Int): ApiRequestBuilder {
        return query(name, value.coerceAtLeast(minimum))
    }

    fun form(name: String, value: String?): ApiRequestBuilder = apply {
        putOrRemove(form, name, value)
    }

    fun header(name: String, value: String?): ApiRequestBuilder = apply {
        if (value == null) {
            headers.remove(name)
        } else {
            headers[name] = value
        }
    }

    fun requireSuccessCode(value: Boolean): ApiRequestBuilder = apply {
        requireSuccessCode = value
    }

    fun excludeEndpointUrl(value: String?): ApiRequestBuilder = apply {
        excludedEndpointUrl = value?.takeIf { it.isNotBlank() }
    }

    fun build(): ApiRequest {
        return ApiRequest(
            route = route,
            query = query.toMap(),
            form = form.toMap(),
            headers = headers.toMap(),
            requireSuccessCode = requireSuccessCode,
            excludedEndpointUrl = excludedEndpointUrl,
            forceRefresh = forceRefresh
        )
    }

    private fun putOrRemove(target: MutableMap<String, String?>, name: String, value: String?) {
        if (value == null) {
            target.remove(name)
        } else {
            target[name] = value
        }
    }
}

fun apiRequest(route: ApiRoute, configure: ApiRequestBuilder.() -> Unit = {}): ApiRequest {
    return ApiRequestBuilder(route).apply(configure).build()
}

/**
 * 请求去重键：同一方法+路径+参数的并发请求视为同一请求。
 * 不含 headers，避免登录态恢复重放时把不同会话的请求错误合并。
 *
 * [CACHE_BUSTING_QUERY_KEYS] 里的参数不进这个键：它们只是时间戳，用来让中间层缓存别命中，
 * 不改变响应内容。而缓存键就是 `命名空间 + 这个键`——时间戳一旦进来，同一份内容每次都算新键，
 * 于是每条请求都新写一份缓存、永远读不到旧的，首屏那份"可以先拿旧内容顶一下"的兜底全部失效。
 */
fun ApiRequest.dedupKey(): String {
    fun part(values: Map<String, String?>): String = values.entries
        .filter { it.value != null && it.key !in CACHE_BUSTING_QUERY_KEYS }
        .sortedBy { it.key }
        .joinToString("&") { "${it.key.keyEncode()}=${it.value!!.keyEncode()}" }
    return "${route.method.name} ${route.path}?${part(query)}#${part(form)}"
}

/** 时间戳破缓存参数：`_` 由接口层追加，`t` 由 [buildApiUrl] 出网前追加。 */
private val CACHE_BUSTING_QUERY_KEYS = setOf("_", "t")

private fun String.keyEncode(): String = java.net.URLEncoder.encode(this, java.nio.charset.StandardCharsets.UTF_8)
