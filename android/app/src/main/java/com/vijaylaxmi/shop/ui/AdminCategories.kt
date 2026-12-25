package com.vijaylaxmi.shop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vijaylaxmi.shop.Api
import com.vijaylaxmi.shop.ApiError
import com.vijaylaxmi.shop.Category
import com.vijaylaxmi.shop.namedInWords
import kotlinx.coroutines.launch

private const val MOST = 12
private const val LETTERS = 30
private const val IN_WORDS = "Name the category in words."

/** Add a category, rename it, or delete it once nothing is in it. */
@Composable
fun AdminCategoriesScreen() {
    val store = LocalStore.current
    val scope = rememberCoroutineScope()
    val categories = rememberLoaded { categories() }
    val products = rememberLoaded { adminProducts() }
    var name by rememberSaveable { mutableStateOf("") }
    var nameHi by rememberSaveable { mutableStateOf("") }
    var deleting by remember { mutableStateOf<Category?>(null) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val all = categories.value

    fun run(after: () -> Unit = {}, call: Api.() -> Unit) {
        busy = true
        error = ""
        scope.launch {
            try {
                store.io(call)
                after()
                store.loadProducts()
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            categories.reload()
            products.reload()
            busy = false
        }
    }

    AdminPage("Categories", error = categories.error.ifEmpty { products.error }) {
        if (all == null) {
            if (categories.error.isEmpty()) item { Loading("Loading") }
            return@AdminPage
        }
        items(all, key = { it.id }) { c ->
            var english by rememberSaveable(c.name) { mutableStateOf(c.name) }
            var hindi by rememberSaveable(c.nameHi) { mutableStateOf(c.nameHi) }
            // Unknown until the products are in, so nothing can be deleted before then.
            val count = products.value?.count { it.category == c.id }
            Panel {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { Field("Name", english, { english = it }, LETTERS) }
                    Box(Modifier.weight(1f)) { Field("Hindi", hindi, { hindi = it }, LETTERS) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Note(if (count == null) "" else "$count product${if (count == 1) "" else "s"}", Modifier.weight(1f))
                    if (english != c.name || hindi != c.nameHi) {
                        GoButton("Save", enabled = !busy && english.isNotBlank()) {
                            if (namedInWords(english, hindi)) run { saveCategory(c.id, english, hindi) } else error = IN_WORDS
                        }
                    } else {
                        LineButton("Delete", enabled = !busy && count == 0 && all.size > 1, danger = true) { deleting = c }
                    }
                }
            }
        }
        if (error.isNotEmpty()) item { ErrorText(error) }
        item { Note("A category can be deleted once no product is in it.") }
        item {
            if (all.size >= MOST) {
                Note("The shop can have $MOST categories at most.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading("New category")
                    Field("Name", name, { name = it }, LETTERS)
                    Field("Name (Hindi)", nameHi, { nameHi = it }, LETTERS)
                    GoButton("Add", Modifier.fillMaxWidth(), enabled = !busy && name.isNotBlank()) {
                        if (namedInWords(name, nameHi)) run(after = { name = ""; nameHi = "" }) { addCategory(name, nameHi) } else error = IN_WORDS
                    }
                }
            }
        }
    }

    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            text = { Text("Delete \"${c.name}\" for good?") },
            confirmButton = { TextButton({ deleting = null; run { deleteCategory(c.id) } }) { Text("Delete") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Keep") } },
        )
    }
}

/** Adding one without leaving the product being edited. */
@Composable
fun NewCategoryDialog(onClose: () -> Unit, onAdded: (String) -> Unit) {
    val store = LocalStore.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var nameHi by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun add() {
        if (!namedInWords(name, nameHi)) {
            error = IN_WORDS
            return
        }
        busy = true
        error = ""
        scope.launch {
            try {
                val made = store.io { addCategory(name, nameHi) }
                store.loadProducts().join() // so that it is there to be chosen
                onAdded(made.id)
                onClose()
            } catch (e: ApiError) {
                error = e.message.orEmpty()
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("New category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Name", name, { name = it }, LETTERS)
                Field("Name (Hindi)", nameHi, { nameHi = it }, LETTERS)
                ErrorText(error)
            }
        },
        confirmButton = { TextButton({ add() }, enabled = !busy && name.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}
