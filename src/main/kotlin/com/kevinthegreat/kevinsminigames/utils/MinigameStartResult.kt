package com.kevinthegreat.kevinsminigames.utils

enum class MinigameStartResult(val reason: String) {
    SUCCESS("game started successfully"),
    NOT_ENOUGH_PLAYERS("there are not enough players"),
    ALREADY_STARTED("the game has already been started"),
}
