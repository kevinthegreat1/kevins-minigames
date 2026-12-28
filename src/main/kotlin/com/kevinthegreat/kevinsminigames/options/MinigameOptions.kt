package com.kevinthegreat.kevinsminigames.options

import com.kevinthegreat.kevinsminigames.MinigameType

interface MinigameOptions<out O : OptionsGroup> : MinigameType {
    val options: O
}
