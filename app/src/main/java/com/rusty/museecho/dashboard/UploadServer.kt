package com.rusty.museecho.dashboard

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

/**
 * Tiny LAN HTTP server that lets a phone add music files to this device.
 * Kotlin port of the standalone Echo Show app's UploadServer (same wire
 * behavior, so the dashboard page works unchanged).
 *
 * Endpoints (all require ?k=<token>):
 *   GET  /            upload page for the phone browser
 *   POST /up?name=..  raw file body -> saved into the tracks dir
 *   GET  /tracks      JSON [{id, name, size}]
 *   GET  /f/<id>      stream a saved track (Range supported)
 */
class UploadServer(
    private val port: Int,
    private val token: String,
    private val dir: File,
) {
    private var server: ServerSocket? = null

    @Volatile
    private var running = false
    private var acceptThread: Thread? = null

    @Synchronized
    fun start(): Boolean {
        if (running) return true
        return try {
            if (!dir.exists()) dir.mkdirs()
            server = ServerSocket(port)
            running = true
            acceptThread = Thread({ loop() }, "upload-server").apply {
                isDaemon = true
                start()
            }
            true
        } catch (e: Exception) {
            running = false
            false
        }
    }

    @Synchronized
    fun stop() {
        running = false
        try {
            server?.close()
        } catch (ignored: Exception) {
        }
        server = null
    }

    fun isRunning(): Boolean = running

    private fun loop() {
        while (running) {
            try {
                val s = server!!.accept()
                Thread({ handle(s) }, "upload-conn").apply {
                    isDaemon = true
                    start()
                }
            } catch (e: Exception) {
                if (!running) return
            }
        }
    }

    // ----- track store -----

    class Track(val id: String, val name: String, val size: Long)

    fun listTracks(): List<Track> {
        val out = ArrayList<Track>()
        val fs = dir.listFiles()
        if (fs != null) {
            for (f in fs) {
                if (f.isFile) out.add(Track(f.name, displayName(f.name), f.length()))
            }
        }
        out.sortWith { a, b -> a.id.compareTo(b.id) }
        return out
    }

    fun deleteTrack(id: String?): Boolean {
        val f = trackFile(dir, id) ?: return false
        return f.exists() && f.delete()
    }

    fun tracksJson(): String {
        val sb = StringBuilder("[")
        val ts = listTracks()
        for (i in ts.indices) {
            val t = ts[i]
            if (i > 0) sb.append(',')
            sb.append("{\"id\":\"").append(jsonEsc(t.id))
                .append("\",\"name\":\"").append(jsonEsc(t.name))
                .append("\",\"size\":").append(t.size).append('}')
        }
        return sb.append(']').toString()
    }

    // ----- HTTP -----

    private fun handle(s: Socket) {
        try {
            val input = BufferedInputStream(s.getInputStream())
            val out = s.getOutputStream()
            val head = readHead(input)
            if (head == null) {
                s.close()
                return
            }
            val lines = head.split("\r\n")
            val req = lines[0].split(" ")
            if (req.size < 2) {
                s.close()
                return
            }
            val method = req[0]
            var target = req[1]
            val hdr = HashMap<String, String>()
            for (i in 1 until lines.size) {
                val c = lines[i].indexOf(':')
                if (c > 0) {
                    hdr[lines[i].substring(0, c).trim().lowercase()] =
                        lines[i].substring(c + 1).trim()
                }
            }
            var path = target
            var query = ""
            val q = target.indexOf('?')
            if (q >= 0) {
                path = target.substring(0, q)
                query = target.substring(q + 1)
            }
            val qs = parseQuery(query)
            path = URLDecoder.decode(path, "UTF-8")

            if (token != qs["k"]) {
                sendText(out, 403, "text/plain; charset=utf-8", "forbidden")
                s.close()
                return
            }
            if (method == "GET" && path == "/") {
                sendText(out, 200, "text/html; charset=utf-8", uploadPage())
            } else if (method == "POST" && path == "/up") {
                handleUpload(input, out, hdr, qs)
            } else if (method == "GET" && path == "/tracks") {
                sendText(out, 200, "application/json; charset=utf-8", tracksJson())
            } else if (method == "GET" && path.startsWith("/f/")) {
                handleFile(out, hdr, path.substring(3))
            } else {
                sendText(out, 404, "text/plain; charset=utf-8", "not found")
            }
            s.close()
        } catch (e: Exception) {
            try {
                s.close()
            } catch (ignored: Exception) {
            }
        }
    }

    private fun handleUpload(
        input: InputStream,
        out: OutputStream,
        hdr: Map<String, String>,
        qs: Map<String, String>,
    ) {
        var len: Long = -1
        try {
            len = hdr["content-length"]!!.toLong()
        } catch (ignored: Exception) {
        }
        if (len < 0) {
            sendText(out, 411, "text/plain; charset=utf-8", "length required")
            return
        }
        val name = sanitize(qs["name"])
        var id = System.currentTimeMillis().toString() + "_" + name
        var f = File(dir, id)
        var dup = 1
        while (f.exists()) {
            id = System.currentTimeMillis().toString() + "_" + (dup++) + "_" + name
            f = File(dir, id)
        }
        // The stream must close even when the read dies mid-body
        // (a phone dropping off the LAN): an unclosed stream leaks
        // the handle, and the partial file it leaves behind would
        // sit in the track list as a corrupt track — the short-body
        // path below deletes its partial for the same reason, so a
        // failed copy does the same on its way to handle()'s catch.
        try {
            FileOutputStream(f).use { fos ->
                val buf = ByteArray(65536)
                var left = len
                while (left > 0) {
                    val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                    if (n < 0) break
                    fos.write(buf, 0, n)
                    left -= n
                }
                if (left > 0) {
                    f.delete()
                    sendText(out, 400, "text/plain; charset=utf-8", "short body")
                    return
                }
            }
        } catch (e: Exception) {
            f.delete()
            throw e
        }
        sendText(
            out, 200, "application/json; charset=utf-8",
            "{\"ok\":true,\"id\":\"" + jsonEsc(id) + "\"}",
        )
    }

    private fun handleFile(out: OutputStream, hdr: Map<String, String>, id: String) {
        val f = trackFile(dir, id)
        if (f == null || !f.exists() || !f.isFile) {
            sendText(out, 404, "text/plain; charset=utf-8", "not found")
            return
        }
        val total = f.length()
        var start: Long = 0
        var end = total - 1
        var partial = false
        val range = hdr["range"]
        if (range != null && range.startsWith("bytes=")) {
            try {
                val r = range.substring(6)
                val dash = r.indexOf('-')
                val a = r.substring(0, dash)
                val b = r.substring(dash + 1)
                if (a.isEmpty()) {
                    start = maxOf(0, total - b.toLong())
                } else {
                    start = a.toLong()
                    if (b.isNotEmpty()) end = minOf(b.toLong(), total - 1)
                }
                if (start <= end && start < total) {
                    partial = true
                } else {
                    start = 0
                    end = total - 1
                }
            } catch (ignored: Exception) {
                start = 0
                end = total - 1
                partial = false
            }
        }
        val count = end - start + 1
        val h = StringBuilder()
        h.append("HTTP/1.1 ").append(if (partial) "206 Partial Content" else "200 OK").append("\r\n")
        h.append("Content-Type: ").append(contentType(id)).append("\r\n")
        h.append("Content-Length: ").append(count).append("\r\n")
        h.append("Accept-Ranges: bytes\r\n")
        if (partial) {
            h.append("Content-Range: bytes ").append(start).append('-').append(end)
                .append('/').append(total).append("\r\n")
        }
        h.append("Access-Control-Allow-Origin: *\r\n")
        h.append("Connection: close\r\n\r\n")
        out.write(h.toString().toByteArray(Charsets.ISO_8859_1))
        val fis = FileInputStream(f)
        try {
            var skipped: Long = 0
            while (skipped < start) {
                val n = fis.skip(start - skipped)
                if (n <= 0) break
                skipped += n
            }
            val buf = ByteArray(65536)
            var left = count
            while (left > 0) {
                val n = fis.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (n < 0) break
                out.write(buf, 0, n)
                left -= n
            }
        } finally {
            fis.close()
        }
        out.flush()
    }

    private fun sendText(out: OutputStream, code: Int, type: String, body: String) {
        val b = body.toByteArray(Charsets.UTF_8)
        val status = when (code) {
            200 -> "200 OK"
            403 -> "403 Forbidden"
            404 -> "404 Not Found"
            400 -> "400 Bad Request"
            411 -> "411 Length Required"
            else -> code.toString()
        }
        val h = "HTTP/1.1 " + status + "\r\n" +
            "Content-Type: " + type + "\r\n" +
            "Content-Length: " + b.size + "\r\n" +
            "Access-Control-Allow-Origin: *\r\n" +
            "Connection: close\r\n\r\n"
        out.write(h.toByteArray(Charsets.ISO_8859_1))
        out.write(b)
        out.flush()
    }

    private fun uploadPage(): String {
        return "<!DOCTYPE html><html lang=\"ja\"><head><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
            "<title>音楽ファイルを追加</title>" +
            "<style>body{font-family:sans-serif;background:#0b1530;color:#e8eefc;margin:0;padding:22px}" +
            "h1{font-size:20px}button{background:#2e7d68;color:#fff;border:0;border-radius:999px;" +
            "padding:14px 22px;font-size:16px;width:100%;margin-top:14px}" +
            ".st{margin-top:16px;font-size:14px;line-height:1.7;white-space:pre-wrap}</style></head>" +
            "<body><h1>音楽ファイルを追加</h1>" +
            "<p>このスマホの中の音楽ファイルを、表示中の機器へ送ります。</p>" +
            "<input id=\"f\" type=\"file\" accept=\"audio/*\" multiple style=\"font-size:16px;width:100%\">" +
            "<button id=\"b\" type=\"button\">送信する</button>" +
            "<div class=\"st\" id=\"st\"></div>" +
            "<script>" +
            "var k=new URLSearchParams(location.search).get('k')||'';" +
            "document.getElementById('b').addEventListener('click',function(){" +
            "var fs=document.getElementById('f').files,st=document.getElementById('st');" +
            "if(!fs.length){st.textContent='ファイルを選んでください';return;}" +
            "st.textContent='';var i=0;" +
            "function next(){" +
            "if(i>=fs.length){st.textContent+='\\n完了しました。機器の画面に曲が追加されます。';return;}" +
            "var f=fs[i];st.textContent+='送信中: '+f.name+'\\n';" +
            "fetch('/up?k='+encodeURIComponent(k)+'&name='+encodeURIComponent(f.name)," +
            "{method:'POST',body:f}).then(function(r){" +
            "st.textContent+= (r.ok?'追加しました: ':'失敗しました: ')+f.name+'\\n';i++;next();" +
            "}).catch(function(e){st.textContent+='失敗しました: '+f.name+'\\n';i++;next();});" +
            "}next();});" +
            "</script></body></html>"
    }

    companion object {
        /**
         * Resolves a track id to the file it names inside [dir], or
         * null when the id is not a plain direct-child file name.
         * Ids are server-generated ("<millis>_<original name>"); the
         * original name may legitimately contain consecutive dots
         * ("God knows....mp3"), so only path separators and the exact
         * "." / ".." names are refused, with a canonical-parent check
         * as a backstop. Round 85: the earlier blanket ".."
         * substring check also refused such legitimate names, which
         * made those tracks unplayable (the /f/ handler answered
         * 404) and their deletes silently fail — the entry then
         * resurrected on the next merge, and sending the file again
         * produced a duplicate list entry. The empty id resolved to
         * the directory itself, whose delete() could even succeed.
         */
        fun trackFile(dir: File, id: String?): File? {
            if (id.isNullOrEmpty()) return null
            if (id.contains("/") || id.contains("\\")) return null
            if (id == "." || id == "..") return null
            val f = File(dir, id)
            return try {
                if (f.canonicalFile.parentFile == dir.canonicalFile) f else null
            } catch (e: Exception) {
                null
            }
        }

        fun displayName(id: String): String {
            val u = id.indexOf('_')
            return if (u >= 0 && u + 1 < id.length) id.substring(u + 1) else id
        }

        fun jsonEsc(s: String): String {
            val sb = StringBuilder()
            for (c in s) {
                when {
                    c == '"' -> sb.append("\\\"")
                    c == '\\' -> sb.append("\\\\")
                    c.code < 0x20 -> sb.append(String.format("\\u%04x", c.code))
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }

        fun sanitize(name: String?): String {
            if (name == null) return "track"
            var n = name.replace('\\', '/')
            val sl = n.lastIndexOf('/')
            if (sl >= 0) n = n.substring(sl + 1)
            val sb = StringBuilder()
            for (c in n) {
                if (c.code >= 0x20 && c.code != 0x7f) sb.append(c)
            }
            n = sb.toString().trim()
            if (n.isEmpty() || n == "." || n == "..") n = "track"
            if (n.length > 120) n = n.substring(n.length - 120)
            return n
        }

        fun contentType(name: String): String {
            val n = name.lowercase()
            return when {
                n.endsWith(".mp3") -> "audio/mpeg"
                n.endsWith(".m4a") || n.endsWith(".mp4") -> "audio/mp4"
                n.endsWith(".flac") -> "audio/flac"
                n.endsWith(".ogg") -> "audio/ogg"
                n.endsWith(".opus") -> "audio/opus"
                n.endsWith(".wav") -> "audio/wav"
                n.endsWith(".aac") -> "audio/aac"
                else -> "application/octet-stream"
            }
        }

        private fun readHead(input: InputStream): String? {
            val buf = ByteArrayOutputStream()
            var matched = 0
            val end = intArrayOf('\r'.code, '\n'.code, '\r'.code, '\n'.code)
            while (true) {
                val b = input.read()
                if (b < 0) break
                buf.write(b)
                if (b == end[matched]) {
                    matched++
                    if (matched == 4) break
                } else {
                    matched = if (b == '\r'.code) 1 else 0
                }
                if (buf.size() > 65536) return null
            }
            if (buf.size() == 0) return null
            return String(buf.toByteArray(), Charsets.ISO_8859_1)
        }

        private fun parseQuery(q: String?): Map<String, String> {
            val m = HashMap<String, String>()
            if (q.isNullOrEmpty()) return m
            for (part in q.split("&")) {
                val e = part.indexOf('=')
                try {
                    if (e > 0) {
                        m[URLDecoder.decode(part.substring(0, e), "UTF-8")] =
                            URLDecoder.decode(part.substring(e + 1), "UTF-8")
                    } else {
                        m[URLDecoder.decode(part, "UTF-8")] = ""
                    }
                } catch (ignored: Exception) {
                }
            }
            return m
        }
    }
}
