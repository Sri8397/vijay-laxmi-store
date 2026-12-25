package com.vijaylaxmi.shop.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.vijaylaxmi.shop.PHONE
import com.vijaylaxmi.shop.TEL

@Composable
fun ContactScreen() {
    val context = LocalContext.current
    Page {
        item { SmallTitle(t("visit")) }
        item {
            Panel {
                Label(t("address"))
                Line(t("addressLine"))
                Label(t("phone"))
                Line("$PHONE · ${t("owner")}")
                Label(t("timings"))
                Line(t("hours"))
                Label(t("licence"))
                Line("21126182000029")
                GoButton(PHONE, Modifier.fillMaxWidth()) { context.view(TEL) }
                LineButton(t("directions"), Modifier.fillMaxWidth()) { context.view(MAP) }
            }
        }
        item {
            Panel {
                Label(t("delivery"))
                Line(t("freeDelivery"))
                Line(t("slot"))
                Note(t("cutoff"))
            }
        }
        item {
            Panel {
                Label(t("storyTitle"))
                Note(t("story1"))
                Note(t("story2"))
            }
        }
    }
}

@Composable
fun PrivacyScreen() {
    val store = LocalStore.current
    val context = LocalContext.current
    Page {
        item { Title(t("privacy")) }
        items(store.content.privacy(store.hindi)) { (title, body) ->
            Heading(title)
            Note(body)
        }
        item { LinkButton(PHONE) { context.view(TEL) } }
    }
}
