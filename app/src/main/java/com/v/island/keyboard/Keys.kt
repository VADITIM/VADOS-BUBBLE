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
)

/* The third is the first page once a symbol has been typed on it: the same keys, with its switch going back to the letters. */
fun symbolPagesOf(pages: List<List<String>>): List<List<List<Key>>> {
    val first = symbolsLayout(pages[0], Layer.MoreSymbols, "1/2")
    return listOf(
        first,
        symbolsLayout(pages[1], Layer.Letters, "ABC"),
        first.dropLast(1) + listOf(listOf(Key.Switch(Layer.Letters, "ABC")) + first.last().drop(1)),
    )
}

fun symbolsLayout(rows: List<String>, next: Layer, label: String): List<List<Key>> {
    fun keysOf(row: String) = row.codePoints().toArray().map { Key.Character(String(Character.toChars(it))) }
    return listOf(
        keysOf(rows.getOrElse(0) { "" }),
        keysOf(rows.getOrElse(1) { "" }),
        keysOf(rows.getOrElse(2) { "" }) + Key.Backspace,
        listOf(Key.Switch(next, label), Key.Character(","), Key.Space, Key.Character("."), Key.Enter),
    )
}
