package com.ruru.dandori.security

/** 依員工編號分開計算：連續輸錯 5 次鎖 30 秒，鎖住時次數歸零；輸對清掉（auth-design〈登入〉） */
class LoginLimiter(private val maxFailures: Int = 5, private val lockMillis: Long = 30_000) {

    private data class State(val failures: Int = 0, val lockedUntil: Long = 0)

    private val states = mutableMapOf<String, State>()

    fun remainingSeconds(key: String, now: Long): Int {
        val until = states[key]?.lockedUntil ?: return 0
        return if (until <= now) 0 else ((until - now + 999) / 1000).toInt()
    }

    fun onFailure(key: String, now: Long) {
        val failures = (states[key]?.failures ?: 0) + 1
        states[key] = if (failures >= maxFailures) State(0, now + lockMillis) else State(failures, 0)
    }

    fun onSuccess(key: String) {
        states.remove(key)
    }
}
