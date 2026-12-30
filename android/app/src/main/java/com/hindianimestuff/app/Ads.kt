package com.hindianimestuff.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock

/** Monetag Direct Links, opened in the phone browser, with a cooldown for each. */
object Ads {
    private const val PLAY_URL = "https://uplcm.com/4/12606964"
    private const val DOWNLOAD_URL = "https://uplcm.com/4/12606967"
    private var lastPlay = 0L
    private var lastDownload = 0L

    fun onPlay(ctx: Context) {
        val now = SystemClock.elapsedRealtime()
        if (lastPlay != 0L && now - lastPlay < 3 * 60_000L) return
        if (open(ctx, PLAY_URL)) lastPlay = now
    }

    fun onDownload(ctx: Context) {
        val now = SystemClock.elapsedRealtime()
        if (lastDownload != 0L && now - lastDownload < 60_000L) return
        if (open(ctx, DOWNLOAD_URL)) lastDownload = now
    }

    private fun open(ctx: Context, url: String): Boolean = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}
