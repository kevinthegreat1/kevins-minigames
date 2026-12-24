package com.kevinthegreat.kevinsminigames.options

interface MinigameOptions<out O : OptionsGroup> {
    val options: O
}
