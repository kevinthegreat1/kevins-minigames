package com.kevinthegreat.kevinsminigames.options

fun interface OptionsVisitor {
    fun visitGroup(group: OptionsGroup, path: String) {}
    fun visitOption(option: Option<*>, path: String)
}
