package net.yupol.transmissionremote.app.webdav

import android.util.Xml
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

/** One file or folder returned by a WebDAV server. */
data class WebDavEntry(
    val name: String,
    val url: String,
    val isDirectory: Boolean,
    val size: Long
)

/** Minimal read-only WebDAV client: lists the content of a folder (PROPFIND, depth 1). */
class WebDavClient(private val username: String, private val password: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    @Throws(IOException::class)
    fun list(folderUrl: String): List<WebDavEntry> {
        val requested = folderUrl.toHttpUrlOrNull() ?: throw IOException("Invalid address")
        val body = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/><d:getcontentlength/></d:prop></d:propfind>"""
        val request = Request.Builder()
            .url(requested)
            .method("PROPFIND", body.toRequestBody("application/xml".toMediaType()))
            .header("Depth", "1")
            .apply {
                if (username.isNotEmpty()) header("Authorization", Credentials.basic(username, password, Charsets.UTF_8))
            }
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code != 207 && response.code != 200) throw IOException("HTTP ${response.code}")
            val stream = response.body?.byteStream() ?: throw IOException("Empty answer")
            return parse(stream, requested)
        }
    }

    private fun parse(stream: InputStream, requested: HttpUrl): List<WebDavEntry> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(stream, null)

        val entries = mutableListOf<WebDavEntry>()
        var href: String? = null
        var isDirectory = false
        var size = 0L

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "response" -> { href = null; isDirectory = false; size = 0L }
                    "href" -> href = parser.nextText().trim()
                    "collection" -> isDirectory = true
                    "getcontentlength" -> size = parser.nextText().trim().toLongOrNull() ?: 0L
                }
            } else if (event == XmlPullParser.END_TAG && parser.name == "response") {
                val resolved = href?.let { requested.resolve(it) }
                if (resolved != null && !samePlace(resolved, requested)) {
                    val name = resolved.pathSegments.lastOrNull { it.isNotEmpty() }.orEmpty()
                    if (name.isNotEmpty() && !name.startsWith(".")) {
                        var url = resolved.toString()
                        if (isDirectory && !url.endsWith("/")) url += "/"
                        entries.add(WebDavEntry(name, url, isDirectory, size))
                    }
                }
            }
            event = parser.next()
        }
        return entries.sortedWith(compareBy<WebDavEntry>({ !it.isDirectory }, { it.name.lowercase() }))
    }

    private fun samePlace(a: HttpUrl, b: HttpUrl): Boolean =
        a.encodedPath.trimEnd('/') == b.encodedPath.trimEnd('/')
}
