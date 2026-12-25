package com.vijaylaxmi.shop.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.vijaylaxmi.shop.ApiError
import com.vijaylaxmi.shop.Product
import com.vijaylaxmi.shop.dataUrl
import com.vijaylaxmi.shop.typedBoxes
import com.vijaylaxmi.shop.validAmount
import com.vijaylaxmi.shop.validSize
import com.vijaylaxmi.shop.namedInWords
import com.vijaylaxmi.shop.standardBoxes
import com.vijaylaxmi.shop.filledBoxes
import com.vijaylaxmi.shop.nutritionLines
import com.vijaylaxmi.shop.joinNutrition
import com.vijaylaxmi.shop.splitNutrition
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
    // The boxes start with the standard text for this oil.
    val standard = remember(product.id) { standardBoxes(store.content.info(product.id)) }
    var facts by rememberSaveable { mutableStateOf(HashMap(filledBoxes(product.info, standard))) }
    var image by rememberSaveable { mutableStateOf(product.image) }
    var photo by remember { mutableStateOf<android.graphics.Bitmap?>(null) } // new, not yet saved
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    // A new product starts in the first category the shop has.
    val inCategory = if (product.id.isEmpty() && store.categories.none { it.id == category }) store.categories.first().id else category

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
            !namedInWords(name, nameHi) -> "Name the product in words."
            !validSize(weight) -> "Give the size as a number above zero, such as 1 L or 500 g."
            rupees == null || rupees !in 1..100000 -> "Price must be 1 to 100000."
            count == null || count !in 0..100000 -> "Stock must be 0 to 100000."
            listOf("rows", "rows_hi").any { key -> nutritionLines(facts[key].orEmpty()).any { it.first.isEmpty() || it.second.isEmpty() } } ->
                "Each nutrition line needs a name and an amount."
            listOf("rows", "rows_hi").any { key -> nutritionLines(facts[key].orEmpty()).any { line -> line.first.none { it.isLetter() } || !validAmount(line.second) } } ->
                "Name each nutrient in words. An amount cannot be negative."
            listOf("points", "points_hi").any { key -> facts[key].orEmpty().lines().count { it.isNotBlank() } > 6 } ->
                "Good to know can have 6 lines at most."
            facts["source"].orEmpty().isNotBlank() && !facts["source"].orEmpty().trim().startsWith("https://") ->
                "Source link must start with https://."
            else -> ""
        }
        if (error.isNotEmpty()) return
        val edited = Product(product.id, inCategory, name, nameHi, weight, rupees!!, count!!, image, description, descriptionHi, active, typedBoxes(facts, standard))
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
            ProductPicture(image, inCategory, "Photo of this product", box)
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
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            for (c in store.categories) FilterChip(inCategory == c.id, { category = c.id }, { Text(c.name) })
            LinkButton("+ New") { adding = true }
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
            (if (standard.isNotEmpty()) "These start with the standard text for this oil. Change only what differs. " else "An empty box is not shown. ") +
                "Say what the food contains, not what it cures (FSSAI rule)."
        )
        NutritionRows(facts["rows"].orEmpty(), facts["rows_hi"].orEmpty()) { english, hindi ->
            facts = HashMap(facts).apply { put("rows", english); put("rows_hi", hindi) }
        }
        for ((end, language) in listOf("" to "", "_hi" to " (Hindi)")) {
            @Composable
            fun box(key: String, label: String, max: Int, lines: Int = 1, hint: String = "") =
                Field(label + language, facts[key + end].orEmpty(), { facts = HashMap(facts).apply { put(key + end, it) } }, max, lines = lines, hint = hint)
            box("basis", "Nutrition is per", 40, hint = "Such as Per 100 g")
            box("points", "Good to know", 600, lines = 2, hint = "One point per line")
            box("uses", "Best for", 200)
            box("note", "Please note", 400, lines = 2, hint = "Allergy or storage")
        }
        // The standard link is not offered as the source of figures the admin has changed.
        val ownFigures = typedBoxes(facts, standard).let { "rows" in it || "rows_hi" in it }
        val source = facts["source"].orEmpty().takeUnless { ownFigures && it == standard["source"] }.orEmpty()
        Field("Source link (optional)", source, { facts = HashMap(facts).apply { put("source", it) } }, 300, KeyboardType.Uri)
        ErrorText(error)
        GoButton(if (busy) "Saving…" else "Save", Modifier.fillMaxWidth(), enabled = !busy) { save() }
        if (product.ordered > 0) {
            Note("In ${product.ordered} order${if (product.ordered == 1) "" else "s"}, so it can't be deleted. Switch off \"Show in the shop\" to hide it.")
        } else if (product.id.isNotEmpty()) {
            LineButton("Delete product", Modifier.fillMaxWidth(), enabled = !busy, danger = true) { deleting = true }
        }
    }

    if (adding) NewCategoryDialog({ adding = false }) { category = it }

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

/** Nutrition: each line has its name in English and Hindi and one amount for both. */
@Composable
private fun NutritionRows(english: String, hindi: String, onChange: (String, String) -> Unit) {
    val blank = Triple("", "", "")
    var rows by rememberSaveable { mutableStateOf(ArrayList(joinNutrition(english, hindi).ifEmpty { listOf(blank) })) }

    fun set(next: List<Triple<String, String, String>>) {
        rows = ArrayList(next.ifEmpty { listOf(blank) })
        val (en, hi) = splitNutrition(rows)
        onChange(en, hi)
    }

    fun change(i: Int, row: Triple<String, String, String>) = set(rows.toMutableList().also { it[i] = row })

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Nutrition", fontWeight = FontWeight.SemiBold)
        rows.forEachIndexed { i, row ->
            val (name, nameHi, amount) = row
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.weight(1f)) { Field("Name", name, { change(i, row.copy(first = it.replace(":", ""))) }, 40) }
                Box(Modifier.weight(1f)) { Field("Hindi", nameHi, { change(i, row.copy(second = it.replace(":", ""))) }, 40) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Field("Amount", amount, { change(i, row.copy(third = it)) }, 30) }
                TextButton(
                    { set(rows.filterIndexed { at, _ -> at != i }) },
                    Modifier.semantics { contentDescription = "Remove line ${i + 1}" },
                ) { Text("Remove") }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (rows.size < 12) LinkButton("+ Add line") { rows = ArrayList(rows + blank) }
    }
}
