package com.kevinthegreat.kevinsminigames.utils

enum class MinigameJoinResult(override val reason: String) : Result {
    SUCCESS("game joined successfully"),
    ALREADY_JOINED("you are already in this game"),
    IN_ANOTHER_GAME("you are in another game"),
}
