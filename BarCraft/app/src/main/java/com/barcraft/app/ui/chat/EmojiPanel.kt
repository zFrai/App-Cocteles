@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.barcraft.app.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

/** Emojis del selector del chat (#202), por categorías. La pestaña muestra el primero de cada una. */
private val EMOJI_CATEGORIES: List<List<String>> = listOf(
    // Caras
    "😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 😚 😙 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 🤡 👻 👽 🤖",
    // Gestos y personas
    "👋 🤚 ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 💪 🫶 👀 🧑‍🍳 🤵 💃 🕺 👯 🧑‍🤝‍🧑",
    // Bebidas y comida
    "🍸 🍹 🍷 🍺 🍻 🥂 🥃 🍾 🧉 🍶 🥤 🧋 ☕ 🍵 🧊 🍋 🍊 🍓 🍒 🍑 🍍 🥭 🍉 🍇 🍌 🍎 🍏 🥥 🥝 🫐 🌿 🌶️ 🧂 🍯 🥚 🥛 🍫 🍬 🍰 🧁 🍕 🍔 🍟 🌮 🍣 🧀",
    // Fiesta y objetos
    "🎉 🎊 🥳 🎈 🎂 🎁 🎶 🎵 🎤 🎧 🪩 🔥 ✨ ⭐ 🌟 💫 ⚡ 🌈 ☀️ 🌙 🌊 🏆 🥇 🎯 🎲 🎮 📸 📍 🕒 💡 💸 🧾",
    // Corazones y símbolos
    "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💯 💢 💥 💦 💨 ✅ ❌ ❓ ❗ ‼️ ⚠️ 🚫 🆗 🆒 🆕 🔝"
).map { it.split(' ') }

/**
 * Panel de emojis que sustituye al teclado mientras está abierto (#202).
 * Inserta el emoji donde está el cursor de [value] (o reemplaza lo seleccionado).
 */
@Composable
fun EmojiPanel(value: TextFieldValue, onValueChange: (TextFieldValue) -> Unit, modifier: Modifier = Modifier) {
    var category by rememberSaveable { mutableIntStateOf(0) }
    val gridState = rememberLazyGridState()
    LaunchedEffect(category) { gridState.scrollToItem(0) }
    Surface(modifier.fillMaxWidth(), tonalElevation = 2.dp) {
        Column {
            PrimaryScrollableTabRow(selectedTabIndex = category, edgePadding = 8.dp) {
                EMOJI_CATEGORIES.forEachIndexed { i, emojis ->
                    Tab(selected = category == i, onClick = { category = i }) {
                        Text(emojis.first(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(10.dp))
                    }
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(44.dp),
                state = gridState,
                modifier = Modifier.fillMaxWidth().height(240.dp).padding(horizontal = 6.dp)
            ) {
                items(EMOJI_CATEGORIES[category]) { emoji ->
                    Box(
                        Modifier
                            .height(44.dp)
                            .clip(CircleShape)
                            .clickable { onValueChange(value.insert(emoji)) },
                        contentAlignment = Alignment.Center
                    ) { Text(emoji, style = MaterialTheme.typography.titleLarge) }
                }
            }
        }
    }
}

/** Pone [s] en el cursor (o en lugar de lo seleccionado) y deja el cursor detrás. */
private fun TextFieldValue.insert(s: String): TextFieldValue {
    val start = selection.min.coerceIn(0, text.length)
    val end = selection.max.coerceIn(0, text.length)
    val newText = text.substring(0, start) + s + text.substring(end)
    return TextFieldValue(newText, TextRange(start + s.length))
}
