package com.ruptr.app

/** A relapse takes visual precedence over later wins when summarising a calendar day. */
internal object DailyActivityPolicy {
    fun stateFor(results: Iterable<String>): ActivityState {
        var hasWin = false
        results.forEach { result ->
            when (result) {
                "fail" -> return ActivityState.FAIL
                "win" -> hasWin = true
            }
        }
        return if (hasWin) ActivityState.WIN else ActivityState.EMPTY
    }
}
