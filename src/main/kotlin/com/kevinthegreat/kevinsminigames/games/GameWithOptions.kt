package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.options.MinigameOptions
import com.kevinthegreat.kevinsminigames.options.Option
import com.kevinthegreat.kevinsminigames.options.OptionsGroup
import com.mojang.serialization.JavaOps
import net.minecraft.core.Holder
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.dialog.ActionButton
import net.minecraft.server.dialog.CommonButtonData
import net.minecraft.server.dialog.CommonDialogData
import net.minecraft.server.dialog.Dialog
import net.minecraft.server.dialog.DialogAction
import net.minecraft.server.dialog.Input
import net.minecraft.server.dialog.MultiActionDialog
import net.minecraft.server.dialog.NoticeDialog
import net.minecraft.server.dialog.action.CommandTemplate
import net.minecraft.server.dialog.action.ParsedTemplate
import net.minecraft.server.dialog.action.StaticAction
import net.minecraft.server.level.ServerPlayer
import java.util.Optional

abstract class GameWithOptions<out T>(type: T, server: MinecraftServer) : Minigame<T>(type, server)
        where T : MinigameType, T : MinigameOptions<*> {
    private val optionKeys by lazy { type.options.flatten().associate { it.option to it.key } }

    fun openOptionsDialog(players: Iterable<ServerPlayer>) {
        val title = Component.literal("${type.name} Options")
        val dialog = Holder.direct(createOptionsDialog(type.options, title))
        players.forEach { it.openDialog(dialog) }
    }

    private fun createOptionsDialog(group: OptionsGroup, title: Component): Dialog {
        val options = group.children.filterIsInstance<Option<*>>()
        val groups = group.children.filterIsInstance<OptionsGroup>()
        val inputs = options.map { Input(optionKeys.getValue(it), it.createInput()) }

        val actions = mutableListOf<ActionButton>()
        groups.forEach { child ->
            val childTitle = Component.empty().append(title).append(" - ").append(child.label ?: Component.literal("Options"))
            val childDialog = createOptionsDialog(child, childTitle)
            val button = ActionButton(
                CommonButtonData(child.label ?: Component.literal("Options"), 150),
                Optional.of(StaticAction(ClickEvent.ShowDialog(Holder.direct(childDialog)))),
            )
            actions += button
        }

        if (options.isNotEmpty()) {
            val entries = options.joinToString(",") { option ->
                val key = optionKeys.getValue(option)
                "\"$key\":${option.templateExpression(key)}"
            }
            val template = "minigame options apply ${type.id} {$entries}"
            val parsed = ParsedTemplate.CODEC.parse(JavaOps.INSTANCE, template).getOrThrow()
            actions += ActionButton(
                CommonButtonData(CommonComponents.GUI_DONE, 150),
                Optional.of(CommandTemplate(parsed))
            )
        }

        val common = CommonDialogData(title, Optional.of(title), true, true, DialogAction.CLOSE, emptyList(), inputs)

        if (actions.isEmpty()) {
            val ok = ActionButton(CommonButtonData(CommonComponents.GUI_OK, 150), Optional.empty())
            return NoticeDialog(common, ok)
        }

        val cancel = ActionButton(CommonButtonData(CommonComponents.GUI_CANCEL, 150), Optional.empty())
        return MultiActionDialog(common, actions, Optional.of(cancel), 1)
    }
}
