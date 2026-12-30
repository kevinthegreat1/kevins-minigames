package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.kevinthegreat.kevinsminigames.options.OptionChoice
import com.kevinthegreat.kevinsminigames.options.OptionsGroup
import net.minecraft.network.chat.Component

class CtfOptions : OptionsGroup() {
    val map = choice(
        Component.literal("Map"),
        CtfMaps.all.first().slug,
        CtfMaps.all.map { OptionChoice(it.slug, Component.literal(it.name)) },
    )
    val timeLimit = int(Component.literal("Time limit"), 30 * 60 * 20, 20 * 60 * 20, 90 * 60 * 20, 60 * 20)
    val elimination = boolean(Component.literal("Elimination"), false)
    val pvpVersion = boolean(Component.literal("1.8 PvP"), false)
    val coinRain = boolean(Component.literal("Coin Rain"), false)
    val apocalypse = boolean(Component.literal("Apocalypse"), false)
    val luckyBlocks = boolean(Component.literal("Lucky Blocks"), false)
    val wizardBattle = boolean(Component.literal("Wizard Battle"), false)

    internal val selectedMap: CtfMap get() = CtfMaps.bySlug(map.value)
}
