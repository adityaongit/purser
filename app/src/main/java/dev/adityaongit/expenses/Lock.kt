package dev.adityaongit.expenses

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.theme.fitToScreen

/** How long the app can be left before it locks again: enough to copy a number from another app. */
private const val GRACE = 60_000L

/**
 * Whether the app has to be unlocked, for the setting in Settings. It uses the phone's own lock, so
 * there is no second PIN to forget, and a phone without one is never locked out.
 */
class Lock(private val app: App) {
    private var open = false
    private var leftAt = 0L
    private val keyguard
        get() = app.getSystemService(KeyguardManager::class.java)

    /** Whether the phone has a PIN, pattern, password or fingerprint to ask for. */
    val possible: Boolean
        get() = keyguard.isDeviceSecure

    var on: Boolean
        get() = app.prefs.lock
        set(v) {
            app.prefs.lock = v
            open = true
        }

    val shut: Boolean
        get() =
            on &&
                possible &&
                (!open || leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > GRACE)

    fun opened() {
        open = true
        leftAt = 0
    }

    fun left() {
        if (open) leftAt = SystemClock.elapsedRealtime()
    }

    /** From here only [opened] opens it: coming back quickly is not enough once it has shut. */
    fun close() {
        open = false
    }

    // Deprecated for a prompt that Android 8 and 9 don't have; this one works on all of them,
    // fingerprint included.
    @Suppress("DEPRECATION")
    fun prompt(): Intent? =
        keyguard.createConfirmDeviceCredentialIntent(APP_NAME, "Unlock to see your books")
}

/** Keeps the app's content out of the recent apps list while the lock is on. */
fun Activity.hideInRecents(hide: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!hide)
    else if (hide) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
}

/**
 * Covers [MainActivity] until the phone's lock is passed. A screen of its own, so open sheets and
 * dialogs are under it too.
 */
class LockActivity : ComponentActivity() {
    private val app
        get() = application as App

    private val ask =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == RESULT_OK) unlock()
        }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        fitToScreen()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        setContent {
            Themed(app) {
                Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                    // The launcher icon's own drawing, at the size its mask would cut it to.
                    Image(
                        painterResource(R.drawable.ic_launcher_foreground),
                        null,
                        Modifier.size(88.dp)
                            .clip(CircleShape)
                            .background(colorResource(R.color.brand))
                            .wrapContentSize(unbounded = true)
                            .requiredSize(132.dp),
                    )
                    Text(
                        APP_NAME,
                        Modifier.padding(top = 20.dp, bottom = 32.dp),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Row(Modifier.widthIn(max = 200.dp)) { BigButton("Unlock") { prompt() } }
                }
            }
        }
        if (savedInstanceState == null) prompt()
    }

    private fun prompt() {
        app.lock.prompt()?.let(ask::launch) ?: unlock()
    }

    private fun unlock() {
        app.lock.opened()
        finish()
    }
}

/** Puts [LockActivity] over this one when it is time to; until then nothing of it shows. */
fun Activity.lockIfNeeded(lock: Lock) {
    val shut = lock.shut
    window.decorView.visibility = if (shut) View.INVISIBLE else View.VISIBLE
    if (shut) {
        lock.close()
        startActivity(
            Intent(this, LockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
    } else if (lock.on) lock.opened()
}
