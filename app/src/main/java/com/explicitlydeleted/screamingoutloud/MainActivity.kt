package com.explicitlydeleted.screamingoutloud

import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.documentfile.provider.DocumentFile
import kotlin.math.abs
import kotlin.math.sin

private const val BLUE = 0xFF20A7FF.toInt()
private const val PALE = 0xFFB8E4FF.toInt()
private const val DARK = 0xFF070B13.toInt()
private const val PANEL = 0xFF111C2B.toInt()
private const val MUTED = 0xFF8EA9C1.toInt()
private const val PICK_FOLDER = 410

private data class Track(val name: String, val artist: String, val uri: Uri, val stream: Boolean = false)

class MainActivity : Activity() {
    private val tracks = mutableListOf<Track>()
    private var current = -1
    private var player: MediaPlayer? = null
    private var shuffle = false
    private var repeat = false
    private var scrubbing = false
    private lateinit var songTitle: TextView
    private lateinit var artist: TextView
    private lateinit var state: TextView
    private lateinit var artwork: ImageView
    private lateinit var seek: SeekBar
    private lateinit var timeLabel: TextView
    private lateinit var playlist: LinearLayout
    private lateinit var streamInput: EditText
    private lateinit var playButton: Button
    private val handler = Handler(Looper.getMainLooper())

    private val clock = object : Runnable {
        override fun run() {
            val p = player
            if (p != null) try {
                if (p.isPlaying) {
                    if (!scrubbing) { seek.max = p.duration.coerceAtLeast(1); seek.progress = p.currentPosition }
                    timeLabel.text = formatTime(p.currentPosition) + " / " + formatTime(p.duration)
                }
            } catch (_: Exception) {}
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = DARK
        window.navigationBarColor = DARK
        buildScreen()
        handler.post(clock)
    }

    private fun buildScreen() {
        val scroll = ScrollView(this).apply { setBackgroundColor(DARK); isFillViewport = true }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(28))
        }
        scroll.addView(page)
        setContentView(scroll)

        page.addView(label("SCREAMING OUT LOUD", 23f, PALE, true).apply {
            gravity = Gravity.CENTER; letterSpacing = .07f
        }, full())
        page.addView(label("PLAYER  •  ELECTRIC BLUE EDITION", 10f, BLUE, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(6), 0, dp(16))
        }, full())
        page.addView(BlueEqualizer(this), LinearLayout.LayoutParams(-1, dp(54)))

        val artPanel = LinearLayout(this).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), dp(12), dp(12), dp(12))
            background = panel(18)
        }
        artwork = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_media_play)
            setColorFilter(BLUE)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            contentDescription = "Album artwork"
        }
        artPanel.addView(artwork, LinearLayout.LayoutParams(dp(170), dp(170)))
        page.addView(artPanel, LinearLayout.LayoutParams(-1, dp(194)).apply { bottomMargin = dp(14) })

        songTitle = label("Nothing playing yet", 19f, PALE, true).apply { gravity = Gravity.CENTER }
        artist = label("Choose a folder or add a stream", 12f, MUTED).apply { gravity = Gravity.CENTER }
        state = label("READY", 10f, BLUE, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8)) }
        page.addView(songTitle, full()); page.addView(artist, full()); page.addView(state, full())

        seek = SeekBar(this).apply {
            progressTintList = android.content.res.ColorStateList.valueOf(BLUE)
            thumbTintList = android.content.res.ColorStateList.valueOf(PALE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {}
                override fun onStartTrackingTouch(bar: SeekBar?) { scrubbing = true }
                override fun onStopTrackingTouch(bar: SeekBar?) {
                    scrubbing = false
                    try { player?.seekTo(bar?.progress ?: 0) } catch (_: Exception) {}
                }
            })
        }
        page.addView(seek, full())
        timeLabel = label("0:00 / 0:00", 10f, MUTED).apply { gravity = Gravity.CENTER }
        page.addView(timeLabel, full())

        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(12)) }
        controls.addView(button("PREV") { previous() }, weighted())
        playButton = button("PLAY") { togglePlayback() }.apply {
            setTextColor(DARK); background = rounded(BLUE, 40)
        }
        controls.addView(playButton, weighted(1.2f))
        controls.addView(button("NEXT") { next() }, weighted())
        page.addView(controls, full())

        val modes = LinearLayout(this).apply { gravity = Gravity.CENTER }
        modes.addView(button("SHUFFLE") {
            shuffle = !shuffle; state.text = if (shuffle) "SHUFFLE ON" else "SHUFFLE OFF"
        }, weighted())
        modes.addView(button("REPEAT") {
            repeat = !repeat; state.text = if (repeat) "REPEAT ON" else "REPEAT OFF"
        }, weighted())
        page.addView(modes, full())

        heading(page, "YOUR MUSIC")
        page.addView(button("CHOOSE MUSIC FOLDER") { pickFolder() }, full())
        page.addView(label("Select a folder. MP3 files in its subfolders are included.", 11f, MUTED), full())
        playlist = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = panel(14)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        page.addView(playlist, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        drawPlaylist()

        heading(page, "INTERNET RADIO / PODCAST")
        streamInput = EditText(this).apply {
            hint = "Direct Shoutcast / Icecast / audio URL"
            setHintTextColor(MUTED); setTextColor(PALE); textSize = 12f; isSingleLine = true
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setPadding(dp(12), dp(10), dp(12), dp(10)); background = panel(12)
        }
        page.addView(streamInput, full())
        page.addView(button("ADD STREAM") { addStream() }, full())
        page.addView(label("MP3 LIBRARY  •  DIRECT STREAM URLS", 9f, MUTED).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(22), 0, 0)
        }, full())
    }

    private fun pickFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, PICK_FOLDER)
    }

    @Deprecated("Uses Android's system folder picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK_FOLDER || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        val folder = DocumentFile.fromTreeUri(this, uri) ?: run { state.text = "FOLDER ERROR"; return }
        val found = mutableListOf<Track>()
        scanFolder(folder, found)
        tracks.removeAll { !it.stream }
        tracks.addAll(found)
        current = tracks.indexOfFirst { it.stream }
        drawPlaylist()
        state.text = if (found.isEmpty()) "NO MP3 FILES FOUND" else "${found.size} MP3 FILE(S) ADDED"
        if (found.isNotEmpty()) playTrack(tracks.indexOf(found.first()))
    }

    private fun scanFolder(folder: DocumentFile, output: MutableList<Track>) {
        folder.listFiles().forEach { file ->
            if (file.isDirectory) scanFolder(file, output)
            else if (file.isFile && file.name?.endsWith(".mp3", true) == true) {
                var name = file.name?.substringBeforeLast(".") ?: "Unknown track"
                var by = "Unknown artist"
                val meta = MediaMetadataRetriever()
                try {
                    meta.setDataSource(this, file.uri)
                    meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.let { name = it }
                    meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let { by = it }
                } catch (_: Exception) {
                } finally { try { meta.release() } catch (_: Exception) {} }
                output.add(Track(name, by, file.uri))
            }
        }
    }

    private fun addStream() {
        val url = streamInput.text.toString().trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            state.text = "ENTER A VALID HTTP OR HTTPS URL"; return
        }
        tracks.add(Track("Internet stream", url, Uri.parse(url), true))
        drawPlaylist()
        playTrack(tracks.lastIndex)
        streamInput.setText("")
    }

    private fun playTrack(which: Int) {
        if (which !in tracks.indices) return
        current = which
        val track = tracks[current]
        releasePlayer()
        songTitle.text = track.name
        artist.text = track.artist
        state.text = if (track.stream) "CONNECTING TO STREAM" else "LOADING MP3"
        artwork.setImageResource(android.R.drawable.ic_media_play)
        artwork.setColorFilter(BLUE)
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            if (track.stream) mp.setDataSource(track.uri.toString()) else mp.setDataSource(this, track.uri)
            mp.setOnPreparedListener {
                it.start()
                playButton.text = "PAUSE"
                state.text = if (track.stream) "LIVE STREAM PLAYING" else "NOW PLAYING"
                drawPlaylist()
            }
            mp.setOnCompletionListener { if (repeat) playTrack(current) else next() }
            mp.setOnErrorListener { _, _, _ ->
                state.text = "PLAYBACK ERROR — CHECK FILE OR STREAM URL"
                playButton.text = "PLAY"
                true
            }
            player = mp
            mp.prepareAsync()
        } catch (_: Exception) { state.text = "UNABLE TO OPEN AUDIO SOURCE" }
        drawPlaylist()
    }

    private fun togglePlayback() {
        val p = player
        if (p == null) {
            if (tracks.isNotEmpty()) playTrack(if (current < 0) 0 else current)
            else state.text = "CHOOSE A FOLDER OR ADD A STREAM"
            return
        }
        try {
            if (p.isPlaying) { p.pause(); playButton.text = "PLAY"; state.text = "PAUSED" }
            else { p.start(); playButton.text = "PAUSE"; state.text = "NOW PLAYING" }
        } catch (_: Exception) { state.text = "PLAYER IS NOT READY" }
    }

    private fun previous() {
        if (tracks.isNotEmpty()) playTrack(if (current <= 0) tracks.lastIndex else current - 1)
    }

    private fun next() {
        if (tracks.isEmpty()) return
        val target = when {
            shuffle && tracks.size > 1 -> tracks.indices.filter { it != current }.random()
            current < tracks.lastIndex -> current + 1
            repeat -> 0
            else -> -1
        }
        if (target >= 0) playTrack(target) else {
            try { player?.pause() } catch (_: Exception) {}
            playButton.text = "PLAY"; state.text = "PLAYLIST FINISHED"
        }
    }

    private fun drawPlaylist() {
        if (!::playlist.isInitialized) return
        playlist.removeAllViews()
        if (tracks.isEmpty()) {
            playlist.addView(label("No tracks loaded yet.", 12f, MUTED), full())
            return
        }
        tracks.forEachIndexed { i, track ->
            val row = label((if (i == current) "▶  " else "") + track.name + if (track.stream) "  • LIVE" else "",
                12f, if (i == current) BLUE else PALE)
            row.setPadding(dp(8), dp(12), dp(8), dp(12))
            row.setOnClickListener { playTrack(i) }
            playlist.addView(row, full())
        }
    }

    private fun releasePlayer() {
        try { player?.stop() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        player = null
        if (::seek.isInitialized) seek.progress = 0
        if (::timeLabel.isInitialized) timeLabel.text = "0:00 / 0:00"
        if (::playButton.isInitialized) playButton.text = "PLAY"
    }

    private fun heading(parent: LinearLayout, value: String) {
        parent.addView(label(value, 12f, BLUE, true).apply { setPadding(0, dp(22), 0, dp(10)) }, full())
    }
    private fun button(value: String, action: () -> Unit) = Button(this).apply {
        text = value; textSize = 10f; isAllCaps = false; setTextColor(PALE)
        background = rounded(0xFF17283A.toInt(), 12); setOnClickListener { action() }
    }
    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private fun rounded(color: Int, radius: Int) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), 0xFF25435E.toInt())
    }
    private fun panel(radius: Int) = rounded(PANEL, radius)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun full() = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun weighted(weight: Float = 1f) = LinearLayout.LayoutParams(0, dp(48), weight).apply {
        marginStart = dp(4); marginEnd = dp(4)
    }
    private fun formatTime(ms: Int): String {
        val seconds = (ms / 1000).coerceAtLeast(0)
        return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
    }

    override fun onDestroy() {
        handler.removeCallbacks(clock)
        releasePlayer()
        super.onDestroy()
    }
}

private class BlueEqualizer(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BLUE }
    private var phase = 0f
    private val animator = android.animation.ValueAnimator.ofFloat(0f, 6.28f).apply {
        duration = 1200
        repeatCount = android.animation.ValueAnimator.INFINITE
        addUpdateListener { phase = it.animatedValue as Float; invalidate() }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); animator.start() }
    override fun onDetachedFromWindow() { animator.cancel(); super.onDetachedFromWindow() }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val count = 30
        val step = width.toFloat() / (count * 1.8f)
        for (i in 0 until count) {
            val h = (0.18f + abs(sin(phase + i * .47f)).toFloat() * .72f) * height
            val left = i * step + step * .25f
            canvas.drawRoundRect(RectF(left, (height - h) / 2, left + step * .8f, (height + h) / 2),
                step * .4f, step * .4f, paint)
        }
    }
}
