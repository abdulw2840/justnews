package com.justnews.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.justnews.app.ui.AppRoot
import com.justnews.app.ui.AppViewModel

class MainActivity : ComponentActivity() {
    private lateinit var vm: AppViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        vm = ViewModelProvider(this)[AppViewModel::class.java]
        if (savedInstanceState == null) handle(intent)
        setContent { AppRoot(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Lets other apps hand over a feed address: share a link to Just News, or open a feed with it. */
    private fun handle(i: Intent?) {
        if (i?.action == com.justnews.app.widget.Widgets.ACTION_OPEN_ARTICLE) {
            val id = i.getLongExtra(com.justnews.app.widget.Widgets.EXTRA_ARTICLE_ID, 0L)
            if (id != 0L) vm.openFromWidget(id)
            setIntent(Intent())
            return
        }
        val raw = when (i?.action) {
            Intent.ACTION_SEND -> i.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> i.dataString
            else -> null
        } ?: return
        val url = Regex("(?:https?|feed|rss)://\\S+").find(raw)?.value ?: return
        vm.requestAddSource(url)
        setIntent(Intent())
    }
}
