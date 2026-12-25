package com.vijaylaxmi.shop

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/*
 * New orders on the admin's phone.  The app looks every half minute while it is open,
 * and Android wakes it about every fifteen minutes when it is not.  There is no push
 * service, so an alert with the app closed can be late.
 */

private const val CHANNEL = "orders"
private const val JOB = 1

/** The notification that was tapped says which order, or 0 for the whole list. */
const val OPEN_ORDER = "order"

private val LOOKING = Any()

/** Shows the orders not seen before. */
fun tellOfOrders(context: Context, orders: List<Order>) = synchronized(LOOKING) {
    val prefs = context.getSharedPreferences("shop", 0)
    val seen = prefs.getInt("seenOrder", -1)
    val fresh = newOrders(orders, seen)
    prefs.edit { putInt("seenOrder", maxOf(seen, orders.maxOfOrNull { it.number } ?: 0)) }
    if (fresh.isEmpty()) return@synchronized
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "New orders", NotificationManager.IMPORTANCE_HIGH))
    for (order in fresh) {
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(OPEN_ORDER, order.number)
        val how = if (order.delivery) "Home delivery" else "Store pickup"
        // Without permission to notify, Android drops this quietly.
        manager.notify(
            order.number,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_order)
                .setContentTitle("New order #${order.number}")
                .setContentText("${rupees(order.total)} · $how")
                .setContentIntent(PendingIntent.getActivity(context, order.number, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .setAutoCancel(true)
                .build(),
        )
    }
}

/** Starts the checks made while the app is closed.  They stop themselves once no admin is signed in. */
fun watchOrders(context: Context) {
    val jobs = context.getSystemService(JobScheduler::class.java)
    if (jobs.getPendingJob(JOB) != null) return
    jobs.schedule(
        JobInfo.Builder(JOB, ComponentName(context, OrderCheck::class.java))
            .setPeriodic(TimeUnit.MINUTES.toMillis(15))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true) // still there after the phone restarts
            .build(),
    )
}

class OrderCheck : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        if (!alertHours(Instant.now())) return false
        thread {
            look()
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    private fun look() {
        val prefs = getSharedPreferences("shop", 0)
        val stop = { getSystemService(JobScheduler::class.java).cancel(JOB) }
        if (prefs.getString("cookie", null) == null) return stop()
        val api = Api(
            BuildConfig.SHOP_URL,
            object : SessionStore {
                override var cookie: String?
                    get() = prefs.getString("cookie", null)
                    set(value) = prefs.edit { if (value == null) remove("cookie") else putString("cookie", value) }
            },
        )
        try {
            tellOfOrders(this, api.adminOrders())
        } catch (e: ApiError) {
            // Signed out, or a customer is using the app now.  Anything else waits for the next turn.
            if (e.status == 401 || e.status == 403) stop()
        }
    }
}
