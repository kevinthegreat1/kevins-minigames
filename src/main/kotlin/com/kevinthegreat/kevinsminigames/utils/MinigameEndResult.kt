package com.kevinthegreat.kevinsminigames.utils

enum class MinigameEndResult(override val reason: String) : Result {
    SUCCESS("game ended successfully"),
    NOT_STARTED("game has not been started"),
}
