package com.kevinthegreat.kevinsminigames.utils

enum class MinigameJoinResult(val reason: String) {
    SUCCESS("game joined successfully"),
    ALREADY_JOINED("you are already in this game"),
    IN_ANOTHER_GAME("you are in another game"),
}
