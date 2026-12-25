package com.vijaylaxmi.shop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vijaylaxmi.shop.Account
import com.vijaylaxmi.shop.Address
import com.vijaylaxmi.shop.MAX_ACCOUNTS
import com.vijaylaxmi.shop.ApiError
import com.vijaylaxmi.shop.PHONE
import com.vijaylaxmi.shop.Screen
import com.vijaylaxmi.shop.TEL
import com.vijaylaxmi.shop.User
import com.vijaylaxmi.shop.validName
import com.vijaylaxmi.shop.validPhone
import kotlinx.coroutines.launch

/** Sign in, or create an account, with a phone number and password. */
@Composable
fun AuthScreen(screen: Screen.Auth) {
    val store = LocalStore.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var joining by rememberSaveable { mutableStateOf(screen.joining) }
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf(screen.phone ?: if (screen.joining) "" else store.lastPhone) }
    var password by remember { mutableStateOf("") } // never written to saved state
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        error = when {
            joining && !validName(name) -> store.t("nameRule")
            !validPhone(phone) -> store.t("phoneRule")
            joining && password.length < 8 -> store.t("passwordHint")
            password.isEmpty() -> store.t("password")
            else -> ""
        }
        if (error.isNotEmpty()) return
        busy = true
        scope.launch {
            try {
                store.signIn { if (joining) register(name, phone, password) else login(phone, password) }
                store.back()
                screen.next?.let { next -> if (!(store.user?.isAdmin == true && next == Screen.Checkout)) store.open(next) }
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            busy = false
        }
    }

    Page {
        item {
            Title(t(if (joining) "create" else "welcome"))
            Note(t(if (joining) "createSub" else "welcomeSub"))
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (joining) Field(t("name"), name, { name = it }, 80)
                Field(t("phone"), phone, { phone = phoneChars(it) }, 20, KeyboardType.Phone, hint = if (joining) t("phoneLogin") else "")
                Field(t("password"), password, { password = it }, 200, KeyboardType.Password, hint = if (joining) t("passwordHint") else "")
                ErrorText(error)
                GoButton(t(if (joining) "createBtn" else "signIn"), Modifier.fillMaxWidth(), enabled = !busy) { submit() }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Note(t(if (joining) "haveAccount" else "newHere"))
                LinkButton(t(if (joining) "signIn" else "createLink")) {
                    joining = !joining
                    // The remembered number already has an account.
                    val known = screen.phone ?: store.lastPhone
                    if (joining && phone == known) phone = "" else if (!joining && phone.isEmpty()) phone = known
                    error = ""
                }
            }
        }
        if (!joining) item {
            Note(t("forgot"))
            LinkButton(PHONE) { context.view(TEL) }
        }
    }
}

@Composable
fun AccountScreen() {
    val store = LocalStore.current
    val context = LocalContext.current
    val user = store.user
    if (user == null) {
        Page {
            item { Empty(t("signInFirst"), t("signIn")) { store.open(Screen.Auth()) } }
            item { LineButton(t("createLink"), Modifier.fillMaxWidth()) { store.open(Screen.Auth(joining = true)) } }
            if (store.accounts.isNotEmpty()) item { Accounts(store.accounts, canAdd = false) }
            item { LinkButton(t("privacy"), Modifier.fillMaxWidth()) { store.open(Screen.Privacy) } }
        }
        return
    }
    var leaving by rememberSaveable { mutableStateOf(false) }
    // One stray tap should not end the session.
    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false },
        text = { Text(t("signOutAsk")) },
        confirmButton = { TextButton({ leaving = false; store.signOut() }) { Text(t("yesSignOut")) } },
        dismissButton = { TextButton({ leaving = false }) { Text(t("staySignedIn")) } },
    )

    Page {
        item {
            Row(
                Modifier.padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(user.name)
                Column {
                    Heading(user.name)
                    Note(user.phone)
                }
            }
        }
        item { Accounts(store.accounts.filter { it.id != user.id }, canAdd = store.accounts.size < MAX_ACCOUNTS) }
        item {
            Group {
                if (user.isAdmin) {
                    MenuRow(Icons.AutoMirrored.Filled.List, "Orders") { store.open(Screen.AdminOrders) }
                    Line()
                    MenuRow(Icons.Filled.ShoppingCart, "Products") { store.open(Screen.AdminProducts) }
                    Line()
                    MenuRow(Icons.Filled.Face, "Customers") { store.open(Screen.AdminCustomers) }
                } else {
                    MenuRow(Icons.AutoMirrored.Filled.List, t("myOrders")) { store.open(Screen.Orders) }
                }
                Line()
                MenuRow(Icons.Filled.Person, t("yourDetails"), user.address) { store.open(Screen.Details) }
                if (!user.isAdmin) {
                    Line()
                    MenuRow(Icons.Filled.Lock, t("changePassword")) { store.open(Screen.Password) }
                }
            }
        }
        item {
            Group {
                MenuRow(Icons.Filled.Info, t("privacy")) { store.open(Screen.Privacy) }
                Line()
                MenuRow(Icons.AutoMirrored.Filled.ExitToApp, t("signOut"), opens = false) { leaving = true }
                if (!user.isAdmin) {
                    Line()
                    MenuRow(Icons.Filled.Delete, t("deleteAccount"), danger = true) { store.open(Screen.DeleteAccount) }
                }
            }
        }
    }
}

/** The other accounts kept on this phone: tap one to change to it. */
@Composable
private fun Accounts(others: List<Account>, canAdd: Boolean) {
    val store = LocalStore.current
    var removing by remember { mutableStateOf<Account?>(null) }
    removing?.let { account ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(account.name) },
            text = { Text(t("removeAsk")) },
            confirmButton = { TextButton({ removing = null; store.removeAccount(account) }) { Text(t("removeAccount")) } },
            dismissButton = { TextButton({ removing = null }) { Text(t("keepIt")) } },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Note(t("accounts"))
        Group {
            others.forEachIndexed { i, account ->
                if (i > 0) Line()
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !store.switching) { store.switchTo(account) }
                        .heightIn(min = 60.dp).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(account.name, 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(account.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (account.cookie.isEmpty()) "${account.phone} · ${t("passwordNeeded")}" else account.phone,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp,
                        )
                    }
                    TextButton({ removing = account }) { Text(t("removeAccount")) }
                }
            }
            if (canAdd) {
                if (others.isNotEmpty()) Line()
                MenuRow(Icons.Filled.Add, t("addAccount")) { store.open(Screen.Auth(phone = "")) }
            }
        }
        ErrorText(store.switchError)
    }
}

/** Rows that belong together, in one box. */
@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) = Surface(
    shape = Rounded,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) { Column(Modifier.fillMaxWidth(), content = content) }

@Composable
private fun Line() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    danger: Boolean = false,
    opens: Boolean = true,
    onClick: () -> Unit,
) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val colours = MaterialTheme.colorScheme
    Box(
        Modifier.size(36.dp).background(if (danger) colours.error.copy(alpha = 0.12f) else colours.secondaryContainer, Rounded),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(20.dp), tint = if (danger) colours.error else colours.onSecondaryContainer) }
    Column(Modifier.weight(1f)) {
        Text(title, fontWeight = FontWeight.SemiBold, color = if (danger) colours.error else Color.Unspecified)
        if (subtitle.isNotEmpty()) Text(
            subtitle, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = colours.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp,
        )
    }
    if (opens) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colours.onSurfaceVariant)
}

/** One of the pages behind an Account row: a title and a form. */
@Composable
private fun AccountPage(title: String, form: @Composable ColumnScope.(User) -> Unit) {
    val store = LocalStore.current
    val user = store.user
    Page {
        if (user == null) {
            item { Empty(t("signInFirst"), t("signIn")) { store.open(Screen.Auth()) } }
        } else {
            item { Title(title) }
            item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { form(user) } }
        }
    }
}

@Composable
fun DetailsScreen() = AccountPage(t("yourDetails")) { user ->
    val store = LocalStore.current
    val scope = rememberCoroutineScope()
    var name by remember(user) { mutableStateOf(user.name) }
    var phone by remember(user) { mutableStateOf(user.phone) }
    var address by remember(user) { mutableStateOf(Address.parse(user.address)) }
    var error by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun save() {
        done = false
        error = when {
            !validName(name) -> store.t("nameRule")
            !validPhone(phone) -> store.t("phoneRule")
            // The address is optional here, but not half of one.
            address.join().isNotEmpty() && !address.complete ->
                "${store.t("address")}: ${store.t("house")}, ${store.t("area")}, ${store.t("pincode")}"
            else -> ""
        }
        if (error.isNotEmpty()) return
        busy = true
        scope.launch {
            try {
                store.user = store.io { saveProfile(name, phone, address.join()) }
                done = true
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            busy = false
        }
    }

    Field(t("name"), name, { name = it }, 80)
    Field(t("phone"), phone, { phone = phoneChars(it) }, 20, KeyboardType.Phone, hint = t("phoneLogin"), enabled = !user.isAdmin)
    AddressFields(address, { address = it })
    ErrorText(error)
    GoButton(t("save"), Modifier.fillMaxWidth(), enabled = !busy) { save() }
    if (done) Text("✓ ${t("saved")}", fontWeight = FontWeight.SemiBold)
}

@Composable
fun PasswordScreen() = AccountPage(t("changePassword")) {
    val store = LocalStore.current
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun change() {
        done = false
        error = when {
            current.isEmpty() -> store.t("currentPassword")
            next.length < 8 -> store.t("passwordHint")
            next != again -> store.t("passwordMismatch")
            else -> ""
        }
        if (error.isNotEmpty()) return
        busy = true
        scope.launch {
            try {
                store.io { changePassword(current, next) }
                current = ""
                next = ""
                again = ""
                done = true
            } catch (e: ApiError) {
                error = e.message.orEmpty()
            }
            busy = false
        }
    }

    Field(t("currentPassword"), current, { current = it }, 200, KeyboardType.Password)
    Field(t("newPassword"), next, { next = it }, 200, KeyboardType.Password, hint = t("passwordHint"))
    Field(t("confirmPassword"), again, { again = it }, 200, KeyboardType.Password)
    ErrorText(error)
    GoButton(t("changePassword"), Modifier.fillMaxWidth(), enabled = !busy) { change() }
    if (done) Text("✓ ${t("passwordChanged")}", fontWeight = FontWeight.SemiBold)
}

/** Play Store requires that an account can be deleted from inside the app. */
@Composable
fun DeleteAccountScreen() = AccountPage(t("deleteAccount")) {
    val store = LocalStore.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Note(t("deleteText"))
    Field(t("password"), password, { password = it }, 200, KeyboardType.Password)
    ErrorText(error)
    LineButton(t("deleteAccount"), Modifier.fillMaxWidth(), enabled = password.isNotEmpty(), danger = true) { asking = true }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        text = { Text(t("deleteConfirm")) },
        confirmButton = {
            TextButton({
                asking = false
                error = ""
                scope.launch {
                    try {
                        store.io { deleteAccount(password) }
                        store.forgetPhone()
                        store.user?.let { store.forgetAccount(it.id) }
                        store.tab(Screen.Shop)
                        store.user = null
                    } catch (e: ApiError) {
                        error = e.message.orEmpty()
                    }
                }
            }) { Text(t("deleteAccount")) }
        },
        dismissButton = { TextButton({ asking = false }) { Text(t("prevStep")) } },
    )
}
