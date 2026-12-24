package com.kevinthegreat.kevinsminigames.options

import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.dialog.input.TextInput
import java.lang.reflect.Modifier

fun interface OptionsVisitor {
    fun visitGroup(group: OptionsGroup, path: String) {}
    fun visitOption(option: Option<*>, path: String)
}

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

    fun accept(path: String = "", visitor: OptionsVisitor) {
        visitor.visitGroup(this, path)
        val names = childNames()
        children.forEach { child ->
            val name = names[child] ?: error("Options in ${this::class.simpleName} must be stored in fields")
            val childPath = if (path.isEmpty()) name else "${path}_$name"
            when (child) {
                is Option<*> -> visitor.visitOption(child, childPath)
                is OptionsGroup -> child.accept(childPath, visitor)
            }
        }
    }

    private fun childNames(): Map<OptionsNode, String> {
        val names = HashMap<OptionsNode, String>()
        var type: Class<*>? = javaClass
        while (type != null && type != OptionsGroup::class.java) {
            type.declaredFields.filter { !it.isSynthetic && !Modifier.isStatic(it.modifiers) }.forEach { field ->
                field.trySetAccessible()
                val value = field.get(this)
                if (value is OptionsNode && value in children) {
                    names.putIfAbsent(value, field.name)
                }
            }
            type = type.superclass
        }
        return names
    }

    fun applyTag(tag: CompoundTag): Boolean {
        var success = true
        accept { option, path -> tag.get(path)?.let { if (!option.applyTag(it)) success = false } }
        return success
    }
}
