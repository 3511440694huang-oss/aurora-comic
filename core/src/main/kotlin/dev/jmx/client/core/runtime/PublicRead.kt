package dev.jmx.client.core.runtime

import dev.jmx.client.core.result.JmxError
import dev.jmx.client.core.result.JmxResult
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Public content can use persisted/default endpoints immediately; maintenance is not a prerequisite.
 * On a failed first attempt, one bounded bootstrap recovery is allowed only after a real protocol/
 * endpoint-list change. Authentication and business writes keep their own stricter workflow.
 *
 * 冷启动的两处补强（这两条合起来才是"第一次打开必失败"的根治）：
 * 1. 内存里一台"成功过"的主机都没有时，先等一次域名刷新再发第一个内容请求。此刻手里的表
 *    只是候选，真正的可用性来自域名服务器下发的表；先拿表再打，比先打一轮内置表再返工便宜。
 * 2. 首次失败后**无条件**重试一次。原来的判据要求 version 或主机列表变化，但真实变化往往是
 *    内存里的健康度降级（坏主机被标成不可用），列表本身一模一样——判据把恢复的路堵死了。
 */
suspend fun <T> JmxCore.publicRead(block: suspend () -> JmxResult<T>): JmxResult<T> {
    val bootstrap = initializer.refreshInBackground()
    if (bootstrap != null && endpointManager.all().none { it.successCount > 0 }) {
        withTimeoutOrNull(COLD_START_BOOTSTRAP_TIMEOUT_MILLIS) { bootstrap.await() }
    }
    val first = withTimeoutOrNull(FIRST_ATTEMPT_TIMEOUT_MILLIS) { block() }
        ?: JmxResult.Failure(JmxError.Network("内容请求超时，请重试或切换线路"))
    if (first is JmxResult.Success) return first
    val failure = (first as JmxResult.Failure).error
    if (failure !is JmxError.Network && failure !is JmxError.Domain && failure !is JmxError.Decode) return first
    if (bootstrap != null) {
        withTimeoutOrNull(RECOVERY_BOOTSTRAP_TIMEOUT_MILLIS) { bootstrap.await() }
    }
    return withTimeoutOrNull(SECOND_ATTEMPT_TIMEOUT_MILLIS) { block() } ?: first
}

/** 冷启动预热域名表的上限：等不到就照旧打，不把首屏拖死。域名刷新是并发跑的，通常 1~2s。 */
private const val COLD_START_BOOTSTRAP_TIMEOUT_MILLIS = 4_000L

/** 第一次内容请求的预算。 */
private const val FIRST_ATTEMPT_TIMEOUT_MILLIS = 20_000L

/** 失败后补等 bootstrap 的上限。 */
private const val RECOVERY_BOOTSTRAP_TIMEOUT_MILLIS = 6_000L

/** 重试一次的预算。比首次短：此时该换的机器已经换过了。 */
private const val SECOND_ATTEMPT_TIMEOUT_MILLIS = 15_000L
