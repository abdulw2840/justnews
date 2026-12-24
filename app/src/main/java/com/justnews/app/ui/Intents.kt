package com.justnews.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.justnews.app.data.Article

object Intents {
    fun view(context: Context, url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            // No browser installed: nothing sensible to do.
        }
    }

    fun share(context: Context, a: Article) = shareText(context, a.title, a.link)

    fun shareText(context: Context, title: String, link: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "$title\n$link")
        }
        try {
            context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }
}
