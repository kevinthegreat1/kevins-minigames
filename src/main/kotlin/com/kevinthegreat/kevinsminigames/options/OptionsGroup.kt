package com.kevinthegreat.kevinsminigames.options

import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.dialog.input.TextInput

internal data class FlatOption(val key: String, val option: Option<*>)

open class OptionsGroup(val label: Component? = null) : OptionsNode {
    internal val children = mutableListOf<OptionsNode>()

    private fun <N : OptionsNode> add(node: N) = node.also { children += it }

    fun boolean(label: Component, initial: Boolean = false) = add(BooleanOption(label, initial))

    fun int(
        label: Component,
        initial: Int,
        min: Int,
        max: Int,
        step: Int? = null,
        width: Int = 200,
        labelFormat: String = "options.generic_value",
    ) = add(IntOption(label, initial, min, max, step, width, labelFormat))

    fun float(
        label: Component,
        initial: Float,
        min: Float,
        max: Float,
        step: Float? = null,
        width: Int = 200,
        labelFormat: String = "options.generic_value",
    ) = add(FloatOption(label, initial, min, max, step, width, labelFormat))

    fun text(
        label: Component,
        initial: String = "",
        maxLength: Int = 32,
        width: Int = 200,
        labelVisible: Boolean = true,
        multiline: TextInput.MultilineOptions? = null,
    ) = add(TextOption(label, initial, maxLength, width, labelVisible, multiline))

    fun <T> choice(
        label: Component,
        initial: T,
        choices: List<OptionChoice<T>>,
        width: Int = 200,
        labelVisible: Boolean = true,
    ) = add(ChoiceOption(label, initial, choices, width, labelVisible))

    fun group(label: Component? = null, build: OptionsGroup.() -> Unit) = add(OptionsGroup(label).apply(build))

    internal fun flatten(): List<FlatOption> {
        val result = mutableListOf<FlatOption>()

        fun visit(node: OptionsNode) {
            when (node) {
                is Option<*> -> result += FlatOption("option_${result.size}", node)
                is OptionsGroup -> node.children.forEach(::visit)
            }
        }

        children.forEach(::visit)
        return result
    }

    fun applyTag(tag: CompoundTag): Boolean {
        var success = true
        flatten().forEach { flat ->
            val valueTag = tag.get(flat.key) ?: return@forEach
            if (!flat.option.applyTag(valueTag)) {
                success = false
            }
        }
        return success
    }
}
