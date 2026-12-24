package com.kevinthegreat.kevinsminigames.options

import net.minecraft.nbt.Tag
import net.minecraft.network.chat.Component
import net.minecraft.server.dialog.input.BooleanInput
import net.minecraft.server.dialog.input.InputControl
import net.minecraft.server.dialog.input.NumberRangeInput
import net.minecraft.server.dialog.input.SingleOptionInput
import net.minecraft.server.dialog.input.TextInput
import java.util.Optional

sealed interface OptionsNode

sealed class Option<T>(val label: Component, initial: T) : OptionsNode {
    var value: T = initial

    internal abstract fun createInput(): InputControl
    internal abstract fun templateExpression(key: String): String
    internal abstract fun readTag(tag: Tag): T?

    internal fun applyTag(tag: Tag): Boolean {
        val newValue = readTag(tag) ?: return false
        value = newValue
        return true
    }

    protected fun templateVariable(key: String) = "$($key)"
}

class BooleanOption(label: Component, initial: Boolean = false) : Option<Boolean>(label, initial) {
    override fun createInput() = BooleanInput(label, value, "true", "false")
    override fun templateExpression(key: String) = templateVariable(key)
    override fun readTag(tag: Tag) = tag.asBoolean().orElse(null)
}

class IntOption(
    label: Component,
    initial: Int,
    val min: Int,
    val max: Int,
    val step: Int? = null,
    private val width: Int = 200,
    private val labelFormat: String = "options.generic_value",
) : Option<Int>(label, initial) {
    init {
        require(min <= max) { "min must be <= max" }
        require(initial in min..max) { "initial value must be within [$min, $max]" }
        require(step == null || step > 0) { "step must be positive" }
    }

    override fun createInput() = NumberRangeInput(
        width,
        label,
        labelFormat,
        NumberRangeInput.RangeInfo(
            min.toFloat(),
            max.toFloat(),
            Optional.of(value.coerceIn(min, max).toFloat()),
            Optional.ofNullable(step?.toFloat()),
        ),
    )

    override fun templateExpression(key: String) = templateVariable(key)
    override fun readTag(tag: Tag) = tag.asInt().orElse(null)?.takeIf { it in min..max }
}

class FloatOption(
    label: Component,
    initial: Float,
    val min: Float,
    val max: Float,
    val step: Float? = null,
    private val width: Int = 200,
    private val labelFormat: String = "options.generic_value",
) : Option<Float>(label, initial) {
    init {
        require(min <= max) { "min must be <= max" }
        require(initial in min..max) { "initial value must be within [$min, $max]" }
        require(step == null || step > 0f) { "step must be positive" }
    }

    override fun createInput() = NumberRangeInput(
        width,
        label,
        labelFormat,
        NumberRangeInput.RangeInfo(
            min,
            max,
            Optional.of(value.coerceIn(min, max)),
            Optional.ofNullable(step),
        ),
    )

    override fun templateExpression(key: String) = templateVariable(key)
    override fun readTag(tag: Tag) = tag.asFloat().orElse(null)?.takeIf { it in min..max }
}

class TextOption(
    label: Component,
    initial: String = "",
    val maxLength: Int = 32,
    private val width: Int = 200,
    private val labelVisible: Boolean = true,
    private val multiline: TextInput.MultilineOptions? = null,
) : Option<String>(label, initial) {
    init {
        require(maxLength > 0) { "maxLength must be positive" }
        require(initial.length <= maxLength) { "initial value exceeds maxLength" }
    }

    override fun createInput() =
        TextInput(width, label, labelVisible, value.take(maxLength), maxLength, Optional.ofNullable(multiline))

    override fun templateExpression(key: String) = "\"${templateVariable(key)}\""
    override fun readTag(tag: Tag) = tag.asString().orElse(null)?.takeIf { it.length <= maxLength }
}

data class OptionChoice<T>(val value: T, val display: Component? = null)

class ChoiceOption<T>(
    label: Component,
    initial: T,
    val choices: List<OptionChoice<T>>,
    private val width: Int = 200,
    private val labelVisible: Boolean = true,
) : Option<T>(label, initial) {
    init {
        require(choices.isNotEmpty()) { "choices must not be empty" }
        @OptIn(ExperimentalStdlibApi::class)
        require(choices.allDistinctBy { it.value }) { "choices must not contain duplicate values" }
        require(choices.any { it.value == initial }) { "initial value must be one of the choices" }
    }

    private fun entryId(index: Int) = "choice_$index"

    override fun createInput(): InputControl {
        val selected = choices.indexOfFirst { it.value == value }
        return SingleOptionInput(
            width,
            choices.mapIndexed { index, choice ->
                SingleOptionInput.Entry(
                    entryId(index),
                    Optional.of(choice.display ?: Component.literal(choice.value.toString())),
                    index == selected,
                )
            },
            label,
            labelVisible,
        )
    }

    override fun templateExpression(key: String) = "\"${templateVariable(key)}\""
    override fun readTag(tag: Tag): T? {
        val id = tag.asString().orElse(null) ?: return null
        val index = id.removePrefix("choice_").toIntOrNull() ?: return null
        return choices.getOrNull(index)?.value
    }
}
