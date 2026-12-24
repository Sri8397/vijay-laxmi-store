package com.vijaylaxmi.shop.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.vijaylaxmi.shop.ApiError
import com.vijaylaxmi.shop.Product
import com.vijaylaxmi.shop.dataUrl
import com.vijaylaxmi.shop.shrink
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val NEW = Product("", "oil", "", "", "", 0, 0, "", "", "")

/** Where the camera app writes the picture it takes for us. */
private fun cameraFile(context: Context): Uri = FileProvider.getUriForFile(
    context, "${context.packageName}.photos",
    File(File(context.cacheDir, "camera").apply { mkdirs() }, "product.jpg"),
)

/** One product: its photo and details.  An empty id is a new one. */
@Composable
fun AdminProductScreen(id: String) {
    val products = rememberLoaded { adminProducts() }
    val product = if (id.isEmpty()) NEW else products.value?.find { it.id == id }
    AdminPage(if (id.isEmpty()) "New product" else "Edit product", error = products.error) {
        if (product == null) {
            if (products.error.isEmpty()) item { if (products.value == null) Loading("Loading") else Empty("No such product.") }
            return@AdminPage
        }
        item { Editor(product) }
    }
}

@Composable
private fun Editor(product: Product) {
    val store = LocalStore.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by rememberSaveable { mutableStateOf(product.name) }
    var nameHi by rememberSaveable { mutableStateOf(product.nameHi) }
    var category by rememberSaveable { mutableStateOf(product.category) }
    var weight by rememberSaveable { mutableStateOf(product.weight) }
    var price by rememberSaveable { mutableStateOf(if (product.id.isEmpty()) "" else "${product.price}") }
    var stock by rememberSaveable { mutableStateOf(if (product.id.isEmpty()) "" else "${product.stock}") }
    var description by rememberSaveable { mutableStateOf(product.description) }
    var descriptionHi by rememberSaveable { mutableStateOf(product.descriptionHi) }
    var active by rememberSaveable { mutableStateOf(product.active) }
    var facts by rememberSaveable { mutableStateOf(HashMap(product.info)) }
    var image by rememberSaveable { mutableStateOf(product.image) }
    var photo by remember { mutableStateOf<android.graphics.Bitmap?>(null) } // new, not yet saved
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    fun use(uri: Uri) = scope.launch {
        error = ""
        val made = withContext(Dispatchers.IO) { shrink(context, uri) }
        if (made == null) error = "Could not read that photo. Try another one." else photo = made
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) use(uri) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken -> if (taken) use(cameraFile(context)) }

    fun save() {
        val rupees = price.toIntOrNull()
        val count = stock.toIntOrNull()
        error = when {
            name.isBlank() -> "Give the product a name."
            weight.isBlank() -> "Give the size, such as 1 L."
            rupees == null || rupees !in 1..100000 -> "Price must be 1 to 100000."
            count == null || count !in 0..100000 -> "Stock must be 0 to 100000."
            else -> ""
        }
        if (error.isNotEmpty()) return
        val edited = Product(product.id, category, name, nameHi, weight, rupees!!, count!!, image, description, descriptionHi, active, facts)
        busy = true
        scope.launch {
            try {
                val picture = photo?.let { withContext(Dispatchers.Default) { dataUrl(it) } }
                store.io { saveProduct(edited, picture) }
                store.loadProducts()
                store.back()
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val box = Modifier.fillMaxWidth().height(220.dp)
        val fresh = photo
        if (fresh != null) {
            Image(fresh.asImageBitmap(), "New photo", box.clip(Rounded).background(Color.White), contentScale = ContentScale.Fit)
        } else {
            ProductPicture(image, category, "Photo of this product", box)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LineButton("Gallery", Modifier.weight(1f)) { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            LineButton("Take photo", Modifier.weight(1f)) {
                // A phone without a camera app says so instead of closing the shop.
                runCatching { camera.launch(cameraFile(context)) }.onFailure { error = "The camera is not available. Choose from the gallery." }
            }
        }
        if (photo != null || image.isNotEmpty()) LinkButton("Remove photo") { photo = null; image = "" }

        Field("Name", name, { name = it }, 80)
        Field("Name (Hindi)", nameHi, { nameHi = it }, 80)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((key, label) in listOf("oil" to "Oil", "flour" to "Flour", "spice" to "Spice")) {
                FilterChip(category == key, { category = key }, { Text(label) })
            }
        }
        Field("Size (1 L, 5 kg)", weight, { weight = it }, 30)
        Field("Price (₹)", price, { price = it.filter(Char::isDigit) }, 6, KeyboardType.Number)
        Field("Stock", stock, { stock = it.filter(Char::isDigit) }, 6, KeyboardType.Number)
        Field("Description", description, { description = it }, 600, lines = 3)
        Field("Description (Hindi)", descriptionHi, { descriptionHi = it }, 600, lines = 3)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Show in the shop", Modifier.weight(1f))
            Switch(active, { active = it }, Modifier.semantics { contentDescription = "Show in the shop" })
        }

        Heading("Nutrition and good to know (optional)")
        Note(
            (if (store.content.info(product.id) != null) "An empty box shows the standard text for this oil. " else "An empty box is not shown. ") +
                "Say what the food contains, not what it cures (FSSAI rule)."
        )
        for ((end, language) in listOf("" to "", "_hi" to " (Hindi)")) {
            @Composable
            fun box(key: String, label: String, max: Int, lines: Int = 1, hint: String = "") =
                Field(label + language, facts[key + end].orEmpty(), { facts = HashMap(facts).apply { put(key + end, it) } }, max, lines = lines, hint = hint)
            box("rows", "Nutrition", 600, lines = 3, hint = "One per line, such as Energy: 884 kcal")
            box("basis", "Nutrition is per", 40, hint = "Such as Per 100 g")
            box("points", "Good to know", 600, lines = 2, hint = "One point per line")
            box("uses", "Best for", 200)
            box("note", "Please note", 400, lines = 2, hint = "Allergy or storage")
        }
        Field("Source link for your figures", facts["source"].orEmpty(), { facts = HashMap(facts).apply { put("source", it) } }, 300, KeyboardType.Uri)
        ErrorText(error)
        GoButton(if (busy) "Saving…" else "Save", Modifier.fillMaxWidth(), enabled = !busy) { save() }
        if (product.id.isNotEmpty()) LineButton("Delete product", Modifier.fillMaxWidth(), enabled = !busy, danger = true) { deleting = true }
    }

    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        text = { Text("Delete ${product.name} ${product.weight} for good? Its reviews go too.") },
        confirmButton = {
            TextButton({
                deleting = false
                error = ""
                scope.launch {
                    try {
                        store.io { deleteProduct(product.id) }
                        store.loadProducts()
                        store.back()
                    } catch (e: ApiError) {
                        error = e.message.orEmpty()
                    }
                }
            }) { Text("Delete") }
        },
        dismissButton = { TextButton({ deleting = false }) { Text("Keep") } },
    )
}
