package net.yupol.transmissionremote.app.webdav

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.yupol.transmissionremote.app.R
import net.yupol.transmissionremote.app.TransmissionRemote
import net.yupol.transmissionremote.app.preferences.WebDavPreferencesActivity
import net.yupol.transmissionremote.app.utils.DividerItemDecoration

/** Read-only browser of everything stored on the WebDAV account; a tap on a file plays it. */
class WebDavBrowserActivity : AppCompatActivity() {

    private lateinit var settings: WebDavSettings.Resolved
    private lateinit var client: WebDavClient
    private lateinit var progress: ProgressBar
    private lateinit var message: TextView
    private lateinit var list: RecyclerView
    private val adapter = EntryAdapter { entry -> onEntryClick(entry) }

    private lateinit var rootUrl: String
    private val folders = ArrayDeque<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val server = TransmissionRemote.getApplication(this).getActiveServer()
        settings = WebDavSettings(this).resolve(server)
        if (!settings.isConfigured) {
            Toast.makeText(this, R.string.webdav_not_configured, Toast.LENGTH_LONG).show()
            startActivity(Intent(this, WebDavPreferencesActivity::class.java))
            finish()
            return
        }
        client = WebDavClient(settings.username, settings.password)
        // Start in the Seedbox folder (WebDAV root of the downloads); account root if none is known
        val start = settings.webDavRoot.trim('/').split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/") { Uri.encode(it) }
        rootUrl = settings.baseUrl.trimEnd('/') + "/" + if (start.isEmpty()) "" else "$start/"

        setContentView(R.layout.webdav_browser_activity)
        progress = findViewById(R.id.webdav_progress)
        message = findViewById(R.id.webdav_message)
        list = findViewById(R.id.webdav_list)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter
        list.addItemDecoration(DividerItemDecoration(this))

        supportActionBar?.apply {
            setTitle(R.string.webdav_browser_title)
            setDisplayHomeAsUpEnabled(true)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goUp()
        })

        open(rootUrl)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            goUp()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun goUp() {
        if (folders.size > 1) {
            folders.removeLast()
            load(folders.last())
        } else {
            finish()
        }
    }

    private fun open(url: String) {
        folders.addLast(url)
        load(url)
    }

    private fun load(url: String) {
        progress.visibility = View.VISIBLE
        message.visibility = View.GONE
        adapter.submit(emptyList())
        supportActionBar?.subtitle = if (url == rootUrl) null else folderName(url)

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { client.list(url) } }
            progress.visibility = View.GONE
            result.onSuccess { entries ->
                adapter.submit(entries)
                if (entries.isEmpty()) showMessage(getString(R.string.webdav_browser_empty))
            }.onFailure { error ->
                showMessage(getString(R.string.webdav_browser_error, error.message.orEmpty()))
            }
        }
    }

    private fun showMessage(text: String) {
        message.text = text
        message.visibility = View.VISIBLE
    }

    private fun folderName(url: String): String =
        Uri.decode(url.trimEnd('/').substringAfterLast('/'))

    private fun onEntryClick(entry: WebDavEntry) {
        if (entry.isDirectory) open(entry.url) else WebDavPlayer.playUrl(this, entry.url, entry.name)
    }

    private class EntryAdapter(private val onClick: (WebDavEntry) -> Unit) :
        RecyclerView.Adapter<EntryAdapter.Holder>() {

        private var items: List<WebDavEntry> = emptyList()

        fun submit(newItems: List<WebDavEntry>) {
            items = newItems
            notifyDataSetChanged()
        }

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val icon: View = view.findViewById(R.id.webdav_item_icon)
            val title: TextView = view.findViewById(R.id.webdav_item_title)
            val subtitle: TextView = view.findViewById(R.id.webdav_item_subtitle)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.webdav_browser_item, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val entry = items[position]
            holder.title.text = entry.name
            if (entry.isDirectory) {
                holder.icon.visibility = View.VISIBLE
                holder.subtitle.visibility = View.GONE
            } else {
                holder.icon.visibility = View.GONE
                holder.subtitle.visibility = View.VISIBLE
                holder.subtitle.text = Formatter.formatFileSize(holder.itemView.context, entry.size)
            }
            holder.itemView.setOnClickListener { onClick(entry) }
        }

        override fun getItemCount() = items.size
    }
}
