package com.vijaylaxmi.shop.ui

import androidx.compose.foundation.layout.statusBarsPadding
import android.content.Context
import com.vijaylaxmi.shop.rupees
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.net.toUri
import com.vijaylaxmi.shop.BuildConfig
import com.vijaylaxmi.shop.Store
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request

val LocalStore = staticCompositionLocalOf<Store> { error("no store") }

@Composable
fun t(key: String) = LocalStore.current.t(key)

val Mustard = Color(0xFFF2B705)

private val Light = lightColorScheme(
    primary = Color(0xFF221B16), onPrimary = Color.White,
    secondary = Mustard, onSecondary = Color(0xFF221B16),
    secondaryContainer = Color(0xFFFFF1C7), onSecondaryContainer = Color(0xFF221B16),
    background = Color.White, onBackground = Color(0xFF221B16),
    surface = Color.White, onSurface = Color(0xFF221B16),
    surfaceVariant = Color(0xFFF6F4F0), onSurfaceVariant = Color(0xFF6E655E),
    surfaceContainer = Color(0xFFF6F4F0), surfaceContainerHigh = Color.White,
    outline = Color(0xFFCFC9C1), outlineVariant = Color(0xFFE7E3DD),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFEEEAE6), onPrimary = Color(0xFF121110),
    secondary = Mustard, onSecondary = Color(0xFF221B16),
    secondaryContainer = Color(0xFF2B200B), onSecondaryContainer = Color(0xFFEEEAE6),
    background = Color(0xFF121110), onBackground = Color(0xFFEEEAE6),
    surface = Color(0xFF121110), onSurface = Color(0xFFEEEAE6),
    surfaceVariant = Color(0xFF201E1C), onSurfaceVariant = Color(0xFFA39C95),
    surfaceContainer = Color(0xFF191716), surfaceContainerHigh = Color(0xFF191716),
    outline = Color(0xFF4A453F), outlineVariant = Color(0xFF2E2B28),
    error = Color(0xFFFF8A7D),
)

@Composable
fun isDark() = LocalStore.current.dark ?: isSystemInDarkTheme()

@Composable
fun ShopTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isDark()) Dark else Light, content = content)

val Rounded = RoundedCornerShape(10.dp)

/** A scrolling screen with the same margins and spacing everywhere. */
@Composable
fun Page(content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    content = content,
)

@Composable
fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)

/** Smaller text for the contact and shop screens, which hold a lot on one phone screen. */
@Composable
fun SmallTitle(text: String) = Text(text, fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold)

@Composable
fun Label(text: String) = Text(text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)

@Composable
fun Line(text: String) = Text(text, fontSize = 14.sp, lineHeight = 20.sp)

@Composable
fun Note(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp, textAlign = align)

@Composable
fun ErrorText(text: String) {
    if (text.isNotEmpty()) Text(text, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
}

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val colour = MaterialTheme.colorScheme.surfaceContainerHigh
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
    if (onClick == null) {
        Surface(modifier.fillMaxWidth(), Rounded, colour, border = border, content = body)
    } else {
        Surface(onClick, modifier.fillMaxWidth(), shape = Rounded, color = colour, border = border, content = body)
    }
}

/** A name on the left and an amount on the right. */
@Composable
fun SumRow(left: String, right: String, bold: Boolean = false) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Text(left, Modifier.weight(1f), fontWeight = weight)
    Text(right, fontWeight = weight)
}

/** The lines between the items and the total.  Older orders have neither. */
@Composable
fun ChargeRows(fee: Int, discount: Int, feeLabel: String, discountLabel: String) {
    if (discount > 0) SumRow(discountLabel, "−${rupees(discount)}")
    if (fee > 0) SumRow(feeLabel, rupees(fee))
}

/** The shop's offer, a thin strip above the header on every screen. */
@Composable
fun Offer() = Surface(Modifier.fillMaxWidth(), color = Mustard, contentColor = Color(0xFF221B16)) {
    Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t("offerTitle"), fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
        Text(t("offerSub"), fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun Pill(text: String) = Surface(shape = RoundedCornerShape(50), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Text(text, Modifier.padding(horizontal = 10.dp, vertical = 2.dp), fontSize = 13.sp)
}

@Composable
fun GoButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.heightIn(min = 48.dp), enabled, Rounded) { Text(text, fontWeight = FontWeight.SemiBold) }

@Composable
fun LineButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) =
    OutlinedButton(
        onClick, modifier.heightIn(min = 48.dp), enabled, Rounded,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        ),
    ) { Text(text, fontWeight = FontWeight.SemiBold) }

@Composable
fun LinkButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    TextButton(onClick, modifier) { Text(text, fontWeight = FontWeight.SemiBold) }

/** What a phone number can be typed with; letters and other signs do not go in. */
fun phoneChars(typed: String) = typed.filter { it.isDigit() || it in "+- " }

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    max: Int,
    type: KeyboardType = KeyboardType.Text,
    lines: Int = 1,
    hint: String = "",
    enabled: Boolean = true,
    error: String = "",
) {
    val secret = type == KeyboardType.Password
    var shown by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(max)) },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        // A box of several lines also counts, so its limit is not a surprise.
        supportingText = error.ifEmpty { hint }.ifEmpty { if (lines > 1) "${value.length} / $max" else "" }
            .takeIf { it.isNotEmpty() }?.let { { Text(it) } },
        isError = error.isNotEmpty(),
        singleLine = lines == 1,
        minLines = lines,
        shape = Rounded,
        visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        trailingIcon = if (!secret) null else { ->
            IconButton({ shown = !shown }) { Icon(if (shown) EyeOff else Eye, t(if (shown) "hidePassword" else "showPassword")) }
        },
    )
}

private const val EYE = "M2,12C2,12 5.5,5.5 12,5.5S22,12 22,12S18.5,18.5 12,18.5S2,12 2,12ZM15,12A3,3 0 1,1 9,12A3,3 0 1,1 15,12Z"

/** Drawn here, as the small icon set the app carries has no eye. */
private fun lineIcon(name: String, d: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
    pathData = PathParser().parsePathString(d).toNodes(),
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 1.8f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
).build()

val RefreshArrow = lineIcon("refresh", "M20 11a8 8 0 1 0-2.3 5.7M20 4v7h-7")
private val Eye = lineIcon("eye", EYE)
private val EyeOff = lineIcon("eye-off", "$EYE M4,4L20,20")

@Composable
fun Stepper(qty: Int, max: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) = Surface(
    modifier.heightIn(min = 48.dp), Rounded, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton({ onChange(qty - 1) }, Modifier.semantics { contentDescription = "−1" }) { Text("−", fontSize = 22.sp) }
        Text("$qty", Modifier.padding(horizontal = 8.dp), fontWeight = FontWeight.Bold)
        TextButton({ onChange(qty + 1) }, Modifier.semantics { contentDescription = "+1" }, enabled = qty < max) { Text("+", fontSize = 22.sp) }
    }
}

@Composable
fun Loading(text: String) = Column(
    Modifier.fillMaxWidth().padding(32.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
) {
    CircularProgressIndicator(color = Mustard)
    Note(text)
}

@Composable
fun Empty(text: String, action: String? = null, onAction: () -> Unit = {}) = Column(
    Modifier.fillMaxWidth().padding(32.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally,
) {
    Text(text, textAlign = TextAlign.Center)
    if (action != null) GoButton(action, onClick = onAction)
}

/** Opens a dialler, map or web page in whatever the phone uses for it. */
fun Context.view(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
}

/* ── Pictures from the web ─────────────────────────────────────────── */

private val pictures = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

private var pictureClient: OkHttpClient? = null

private fun client(context: Context) = pictureClient
    ?: OkHttpClient.Builder().cache(Cache(File(context.cacheDir, "pictures"), 20L * 1024 * 1024)).build().also { pictureClient = it }

private fun load(context: Context, url: String): Bitmap? = runCatching {
    client(context).newCall(Request.Builder().url(url).build()).execute().use { response ->
        if (!response.isSuccessful) return null
        val bytes = response.body.bytes()
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
        var sample = 1
        while (maxOf(size.outWidth, size.outHeight) / sample > 1200) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}.getOrNull()

@Composable
fun rememberPicture(url: String): Bitmap? {
    val context = LocalContext.current.applicationContext
    val full = if (url.startsWith("/")) BuildConfig.SHOP_URL + url else url
    val picture by produceState(pictures.get(full), full) {
        if (value == null && full.isNotEmpty()) {
            value = withContext(Dispatchers.IO) { load(context, full) }?.also { pictures.put(full, it) }
        }
    }
    return picture
}

private val ART = mapOf(
    "oil" to "M22 4h16v12l8 12v64a6 6 0 0 1-6 6H20a6 6 0 0 1-6-6V28l8-12Z",
    "flour" to "M18 8h24l-5 14c14 8 21 34 18 62q-1 12-12 12H17Q6 96 5 84C2 56 9 30 23 22Z",
    "spice" to "M5 50h50c0 24-9 40-25 40S5 74 5 50Zm9-4c2-20 30-20 32 0Z",
)

/** A product photo, with a drawing when there is none or it will not load. */
@Composable
fun ProductPicture(url: String, category: String, name: String, modifier: Modifier = Modifier, padding: Dp = 8.dp) {
    val picture = rememberPicture(url)
    // Bottle shots are shown whole on white, as on the website; wider photos fill the box.
    val whole = url.startsWith("/") || url.startsWith("data:") || "emergentagent" in url
    Box(modifier.clip(Rounded).background(Color.White).semantics { contentDescription = name }) {
        if (picture != null) {
            Image(
                picture.asImageBitmap(), null, Modifier.fillMaxSize().padding(if (whole) padding else 0.dp),
                contentScale = if (whole) ContentScale.Fit else ContentScale.Crop,
            )
        } else {
            val path = PathParser().parsePathString(ART[category] ?: ART.getValue("oil")).toPath()
            Canvas(Modifier.fillMaxSize().padding(padding)) {
                val unit = minOf(size.width / 60, size.height / 100)
                translate((size.width - 60 * unit) / 2, (size.height - 100 * unit) / 2) {
                    scale(unit, pivot = Offset.Zero) {
                        drawPath(path, Color(0xFFFFC813))
                        drawPath(path, Color(0xFF3A1410), style = Stroke(3f))
                    }
                }
            }
        }
    }
}

@Composable
fun Avatar(name: String, size: Dp = 64.dp) = Box(Modifier.size(size).clip(RoundedCornerShape(50)).background(Mustard), Alignment.Center) {
    // The whole first character, so Hindi letters are not split.
    val first = name.trim().takeIf { it.isNotEmpty() }?.let { String(Character.toChars(it.codePointAt(0))) }.orEmpty()
    Text(first.uppercase(), color = Color(0xFF221B16), fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Bold)
}
