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
import net.minecraft.server.dialog.*
import net.minecraft.server.dialog.action.Action
import net.minecraft.server.dialog.action.CommandTemplate
import net.minecraft.server.dialog.action.ParsedTemplate
import net.minecraft.server.dialog.action.StaticAction
import net.minecraft.server.level.ServerPlayer
import java.util.*

abstract class GameWithOptions<out T>(type: T, server: MinecraftServer) : Minigame<T>(type, server)
        where T : MinigameType, T : MinigameOptions<*> {
    private val optionKeys by lazy {
        IdentityHashMap<Option<*>, String>().also {
            type.options.accept { option, path -> it[option] = path }
        }
    }

    fun openOptionsDialog(players: Iterable<ServerPlayer>) {
        val title = Component.literal("${type.name} Options")
        val dialog = Holder.direct(createOptionsDialog(type.options, title))
        players.forEach { it.openDialog(dialog) }
    }

    private fun createOptionsDialog(group: OptionsGroup, title: Component): Dialog {
        val options = group.children.filterIsInstance<Option<*>>()
        val optionInputs = options.map { Input(optionKeys.getValue(it), it.createInput()) }

        val common = CommonDialogData(title, Optional.of(title), true, true, DialogAction.CLOSE, emptyList(), optionInputs)

        if (group.children.isEmpty()) {
            val ok = ActionButton(CommonButtonData(CommonComponents.GUI_OK, 150), Optional.empty())
            return NoticeDialog(common, ok)
        }

        val groups = group.children.filterIsInstance<OptionsGroup>()
        val groupButtons = groups.map { createGroupButton(it, title) }.toMutableList()
        if (groupButtons.size % 2 != 0) {
            groupButtons += ActionButton(CommonButtonData(Component.empty(), 1), Optional.empty())
        }

        groupButtons += createCancelButton()
        groupButtons += createDoneButton(options)

        return MultiActionDialog(common, groupButtons, Optional.empty(), 2)
    }

    private fun createGroupButton(group: OptionsGroup, title: Component): ActionButton {
        val label = group.label ?: Component.literal("Options")
        val childTitle = Component.empty().append(title).append(" - ").append(label)
        val childDialog = createOptionsDialog(group, childTitle)
        return ActionButton(
            CommonButtonData(label, 150),
            Optional.of(StaticAction(ClickEvent.ShowDialog(Holder.direct(childDialog)))),
        )
    }

    private fun createCancelButton() =
        ActionButton(CommonButtonData(CommonComponents.GUI_CANCEL, 150), Optional.empty())

    private fun createDoneButton(options : List<Option<*>>): ActionButton {
        val doneAction: Optional<Action> = if (options.isEmpty()) {
            Optional.empty()
        } else {
            val entries = options.joinToString(",") { option ->
                val key = optionKeys.getValue(option)
                "\"$key\":${option.templateExpression(key)}"
            }
            val template = "minigame options apply ${type.id} {$entries}"
            val parsed = ParsedTemplate.CODEC.parse(JavaOps.INSTANCE, template).getOrThrow()
            Optional.of(CommandTemplate(parsed))
        }
        return ActionButton(CommonButtonData(CommonComponents.GUI_DONE, 150), doneAction)
    }
}
