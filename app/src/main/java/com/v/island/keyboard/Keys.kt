package com.v.island.keyboard

sealed class Key(val weight: Float) {
    class Character(val text: String, val alternate: String? = null) : Key(1f)
    class Gap(weight: Float) : Key(weight)
    data object Shift : Key(2f)
    data object Backspace : Key(2f)
    data object Space : Key(6f)
    data object Enter : Key(1.5f)
    class Switch(val layer: Layer, val label: String) : Key(1.5f)
}

fun cased(text: String, isShifted: Boolean) = if (isShifted && text.uppercase().length == text.length) text.uppercase() else text

enum class Layer { Letters, Symbols, MoreSymbols }

enum class ShiftState { Off, Once, Locked }

private fun characters(row: String, alternates: String? = null) = row.mapIndexed { index, character -> Key.Character(character.toString(), alternates?.get(index)?.takeIf { it != ' ' }?.toString()) }

val layouts: Map<Layer, List<List<Key>>> = mapOf(
    Layer.Letters to listOf(
        characters("qwertzuiopü", "1234567890~"),
        characters("asdfghjklöä", "/@#$%+&*()!"),
        listOf(Key.Shift) + characters("yxcvbnm", "-';:.,?") + Key.Backspace,
        listOf(Key.Switch(Layer.Symbols, "?123"), Key.Character(",", "?"), Key.Space, Key.Character(".", "!"), Key.Enter),
    ),
    Layer.Symbols to listOf(
        characters("1234567890"),
        characters("@#€&_-()/\""),
        listOf(Key.Switch(Layer.MoreSymbols, "1/2")) + characters("!?:;'*+") + Key.Backspace,
        listOf(Key.Switch(Layer.Letters, "ABC"), Key.Character(","), Key.Space, Key.Character("."), Key.Enter),
    ),
)

fun moreSymbolsLayout(rows: List<String>): List<List<Key>> {
    fun keysOf(row: String) = row.codePoints().toArray().map { Key.Character(String(Character.toChars(it))) }
    return listOf(
        keysOf(rows.getOrElse(0) { "" }),
        keysOf(rows.getOrElse(1) { "" }),
        listOf(Key.Switch(Layer.Symbols, "2/2")) + keysOf(rows.getOrElse(2) { "" }) + Key.Backspace,
        listOf(Key.Switch(Layer.Letters, "ABC"), Key.Character(","), Key.Space, Key.Character("."), Key.Enter),
    )
}
