package com.v.island.keyboard

sealed class Key(val weight: Float) {
    class Character(val text: String, val alternate: String? = null) : Key(1f)
    class Gap(weight: Float) : Key(weight)
    data object Shift : Key(1.5f)
    data object Backspace : Key(1.5f)
    data object Space : Key(5f)
    data object Enter : Key(1.5f)
    class Switch(val layer: Layer, val label: String) : Key(1.5f)
}

fun cased(text: String, isShifted: Boolean) = if (isShifted && text.uppercase().length == text.length) text.uppercase() else text

enum class Layer { Letters, Symbols }

enum class ShiftState { Off, Once, Locked }

private fun characters(row: String, alternates: String? = null) = row.mapIndexed { index, character -> Key.Character(character.toString(), alternates?.get(index)?.toString()) }

val layouts: Map<Layer, List<List<Key>>> = mapOf(
    Layer.Letters to listOf(
        characters("qwertzuiop", "123456ü8ö0"),
        listOf(Key.Gap(0.5f)) + characters("asdfghjkl", "äß@#&-()_") + Key.Gap(0.5f),
        listOf(Key.Shift) + characters("yxcvbnm", "*+:;/\"'") + Key.Backspace,
        listOf(Key.Switch(Layer.Symbols, "?123"), Key.Character(",", "?"), Key.Space, Key.Character(".", "!"), Key.Enter),
    ),
    Layer.Symbols to listOf(
        characters("1234567890"),
        characters("@#€&_-()/\""),
        listOf(Key.Character("=")) + characters("!?:;'*+") + Key.Backspace,
        listOf(Key.Switch(Layer.Letters, "ABC"), Key.Character(","), Key.Space, Key.Character("."), Key.Enter),
    ),
)
