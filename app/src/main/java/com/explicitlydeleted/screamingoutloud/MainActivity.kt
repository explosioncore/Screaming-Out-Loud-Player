package com.explicitlydeleted.screamingoutloud

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import java.util.concurrent.Executor

@OptIn(UnstableApi::class)
class MainActivity : Activity() {
    private var controller: MediaController? = null
    private var controllerFuture: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
    private var equalizer: android.media.audiofx.Equalizer? = null
    private lateinit var status: TextView
    private lateinit var streamUrl: EditText
    private lateinit var trackList: TextView
    private lateinit var equalizerPanel: LinearLayout
    private lateinit var position: SeekBar
    private lateinit var timeLabel: TextView
    private var draggingPosition = false
    private val uiHandler = Handler(Looper.getMainLooper())
    private val progressTick = object : Runnable {
        override fun run() {
            val player = controller
            if (::position.isInitialized && player != null && !draggingPosition) {
                val duration = player.duration
                if (duration > 0 && duration != androidx.media3.common.C.TIME_UNSET) {
                    position.progress = ((player.currentPosition.coerceAtLeast(0) * position.max) / duration).toInt().coerceIn(0, position.max)
                    timeLabel.text = "${formatTime(player.currentPosition)} / ${formatTime(duration)}"
                }
            }
            uiHandler.postDelayed(this, 500)
        }
    }
    private var shuffle = false
    private var repeat = false
    private val folderRequest = 4102
    private val bg = Color.rgb(10, 15, 9)
    private val panel = Color.rgb(24, 35, 21)
    private val panelStroke = Color.rgb(66, 88, 53)
    private val lime = Color.rgb(183, 247, 38)
    private val cream = Color.rgb(240, 246, 218)
    private val muted = Color.rgb(178, 190, 161)
    private val purple = Color.rgb(86, 34, 124)
    private val purpleLight = Color.rgb(190, 134, 255)
    private val navy = Color.rgb(25, 13, 43)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        buildInterface()
        val token = SessionToken(this, ComponentName(this, PlayerService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                controller = future.get()
                controller?.addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) = attachEqualizer(audioSessionId)
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        status.text = mediaItem?.mediaMetadata?.title?.toString() ?: "Nothing playing yet"
                    }
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (isPlaying) status.text = controller?.currentMediaItem?.mediaMetadata?.title?.toString() ?: "Playing"
                        updatePosition()
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) = updatePosition()
                })
                status.text = "Nothing playing yet"
                updatePosition()
            } catch (_: Exception) { status.text = "Player unavailable — close and reopen the app" }
        }, Executor { it.run() })
    }

    private fun buildInterface() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(26), dp(22), dp(24))
            setBackgroundColor(bg)
        }
        page.addView(text("SCREAMING OUT LOUD", 28f, lime, true), full())
        page.addView(text("PLAYER  •  ELECTRIC LIME EDITION", 16f, lime, true), full())
        page.addView(waveform(), LinearLayout.LayoutParams(dp(300), dp(70)).apply { topMargin = dp(18); bottomMargin = dp(6) })

        val art = ImageView(this).apply {
            setImageResource(R.drawable.track_art)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(panel, dp(24), panelStroke, dp(2))
            clipToOutline = true
            contentDescription = "Screaming Out Loud band artwork"
        }
        val artFrame = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(22), dp(12), dp(22))
            background = rounded(panel, dp(34), panelStroke, dp(2))
            addView(art, LinearLayout.LayoutParams(dp(270), dp(270)))
        }
        page.addView(artFrame, full().apply { bottomMargin = dp(22) })

        status = text("Nothing playing yet", 28f, cream, true)
        page.addView(status, full())
        page.addView(text("Choose a folder or add a stream", 18f, muted), full())
        page.addView(text("READY", 16f, lime, true).apply { setPadding(0, dp(12), 0, dp(8)) }, full())
        position = SeekBar(this).apply {
            max = 1000
            progress = 0
            progressTintList = ColorStateList.valueOf(panelStroke)
            thumbTintList = ColorStateList.valueOf(lime)
            contentDescription = "Playback position"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) { if (fromUser) draggingPosition = true }
                override fun onStartTrackingTouch(bar: SeekBar?) { draggingPosition = true }
                override fun onStopTrackingTouch(bar: SeekBar?) {
                    controller?.let { player ->
                        val duration = player.duration
                        if (duration > 0 && duration != androidx.media3.common.C.TIME_UNSET) player.seekTo(duration * position.progress / position.max)
                    }
                    draggingPosition = false
                }
            })
        }
        page.addView(position, full())
        timeLabel = text("0:00 / 0:00", 15f, muted).apply { setPadding(0, dp(2), 0, dp(12)) }
        page.addView(timeLabel, full())

        val primary = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        primary.addView(glossButton("PREV") { controller?.seekToPreviousMediaItem() }, weight(1f, 0, dp(8)))
        primary.addView(glossButton("PLAY", featured = true) { controller?.let { if (it.isPlaying) it.pause() else it.play() } }, weight(1.2f, 0, dp(8)))
        primary.addView(glossButton("NEXT") { controller?.seekToNextMediaItem() }, weight(1f, 0))
        page.addView(primary, full().apply { topMargin = dp(14) })
        val secondary = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val shuffleButton = glossButton("SHUFFLE") { shuffle = !shuffle; controller?.shuffleModeEnabled = shuffle; it.text = "SHUFFLE" + if (shuffle) "  ✓" else "" }
        val repeatButton = glossButton("REPEAT") { repeat = !repeat; controller?.repeatMode = if (repeat) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF; it.text = "REPEAT" + if (repeat) "  ✓" else "" }
        secondary.addView(shuffleButton, weight(1f, 0, dp(8))); secondary.addView(repeatButton, weight(1f, 0))
        page.addView(secondary, full().apply { topMargin = dp(8); bottomMargin = dp(30) })

        page.addView(section("YOUR MUSIC"), full())
        page.addView(glossButton("CHOOSE MUSIC FOLDER") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), folderRequest) }, full().apply { topMargin = dp(8) })
        page.addView(text("Select a folder. MP3 files in its subfolders are included.", 14f, muted).apply { gravity = Gravity.START }, full())
        trackList = text("No tracks loaded yet.", 15f, muted).apply {
            gravity = Gravity.START
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(panel, dp(28), panelStroke, dp(1))
        }
        page.addView(trackList, full().apply { topMargin = dp(8); bottomMargin = dp(24) })
        page.addView(section("INTERNET RADIO / PODCAST"), full())
        streamUrl = EditText(this).apply {
            hint = "Direct Shoutcast / Icecast / audio URL"
            setHintTextColor(muted)
            setTextColor(cream)
            textSize = 16f
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            background = rounded(panel, dp(26), panelStroke, dp(1))
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        page.addView(streamUrl, full().apply { topMargin = dp(8) })
        page.addView(glossButton("ADD STREAM") {
            val raw = streamUrl.text.toString().trim()
            if (raw.startsWith("https://") || raw.startsWith("http://")) playItems(listOf(MediaItem.Builder().setUri(Uri.parse(raw)).build()), "Internet stream")
            else Toast.makeText(this, "Enter a valid http or https stream URL", Toast.LENGTH_LONG).show()
        }, full())
        page.addView(section("5-BAND EQUALIZER"), full().apply { topMargin = dp(26) })
        equalizerPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(text("Equalizer becomes available when playback starts.", 14f, muted)) }
        page.addView(equalizerPanel, full())
        page.addView(text("MP3 LIBRARY  •  DIRECT STREAM URLS", 14f, muted).apply { setPadding(0, dp(20), 0, dp(6)) }, full())
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(page) }
        setContentView(scroll)
    }

    private fun waveform(): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val heights = intArrayOf(60,68,48,34,18,28,48,66,70,50,26,38,62,70,68,50,30,20,42,66,70,68,50,30,18,26,44,64,68,48)
        heights.forEach { h -> addView(View(this@MainActivity).apply { background = rounded(lime, dp(8)) }, LinearLayout.LayoutParams(dp(8), dp(h)).apply { marginEnd = dp(4) }) }
    }

    private fun section(label: String) = TextView(this).apply { text = label; textSize = 20f; setTextColor(lime); setTypeface(null, Typeface.BOLD); gravity = Gravity.START; setPadding(0, dp(6), 0, dp(8)) }
    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply { text = value; textSize = size; setTextColor(color); if (bold) setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER; setPadding(dp(3), dp(5), dp(3), dp(5)) }

    private fun glossButton(label: String, featured: Boolean = false, action: (Button) -> Unit): Button = Button(this).apply {
        text = label; textSize = 15f; isAllCaps = false; setTypeface(null, Typeface.BOLD)
        setTextColor(if (featured) navy else cream)
        background = glossy(featured)
        stateListAnimator = null
        minHeight = dp(60)
        setPadding(dp(10), dp(10), dp(10), dp(10))
        contentDescription = label
        setOnClickListener { action(this) }
    }

    private fun glossy(featured: Boolean): StateListDrawable {
        fun layered(colors: IntArray, border: Int): LayerDrawable {
            val base = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors)
                .apply { cornerRadius = dp(28).toFloat(); setStroke(dp(2), border) }
            val shine = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.argb(82, 255, 255, 255), Color.argb(38, 255, 255, 255), Color.TRANSPARENT, Color.TRANSPARENT))
                .apply { cornerRadius = dp(26).toFloat() }
            return LayerDrawable(arrayOf(base, shine)).apply {
                setLayerInset(1, dp(3), dp(3), dp(3), dp(3))
            }
        }
        val normalColors = if (featured) intArrayOf(Color.rgb(224, 193, 255), purpleLight, Color.rgb(143, 80, 213))
            else intArrayOf(Color.rgb(134, 70, 179), purple, Color.rgb(55, 22, 86))
        val normal = layered(normalColors, if (featured) Color.rgb(223, 196, 255) else Color.rgb(161, 98, 207))
        val pressed = layered(intArrayOf(purpleLight, purple, Color.rgb(45, 18, 67)), lime)
        return StateListDrawable().apply { addState(intArrayOf(android.R.attr.state_pressed), pressed); addState(intArrayOf(), normal) }
    }

    private fun formatTime(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
    }

    private fun updatePosition() {
        uiHandler.removeCallbacks(progressTick)
        uiHandler.post(progressTick)
    }

    private fun rounded(color: Int, radius: Int, stroke: Int? = null, strokeWidth: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius.toFloat(); if (stroke != null) setStroke(strokeWidth, stroke)
    }
    private fun full() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun weight(w: Float, marginStart: Int = 0, marginEnd: Int = 0) = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w).apply { this.marginStart = marginStart; this.marginEnd = marginEnd }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun attachEqualizer(audioSessionId: Int) {
        equalizer?.release(); equalizer = null
        if (audioSessionId <= 0) return
        try {
            val effect = android.media.audiofx.Equalizer(0, audioSessionId).apply { enabled = true }
            equalizer = effect; equalizerPanel.removeAllViews()
            val range = effect.bandLevelRange; val minLevel = range[0].toInt(); val maxLevel = range[1].toInt()
            for (band in 0 until effect.numberOfBands.toInt()) {
                val hz = effect.getCenterFreq(band.toShort()).toInt() / 1000
                val label = if (hz >= 1000) "${hz / 1000.0} kHz" else "$hz Hz"
                val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                row.addView(text(label, 13f, cream), LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT))
                row.addView(SeekBar(this).apply {
                    max = maxLevel - minLevel; progress = effect.getBandLevel(band.toShort()).toInt() - minLevel
                    progressTintList = ColorStateList.valueOf(lime); thumbTintList = ColorStateList.valueOf(lime)
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) { if (fromUser) try { effect.setBandLevel(band.toShort(), (value + minLevel).toShort()) } catch (_: Exception) { } }
                        override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                        override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                    })
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                equalizerPanel.addView(row, full())
            }
        } catch (_: Exception) { equalizerPanel.addView(text("Equalizer unavailable on this device.", 14f, muted)) }
    }

    @Deprecated("Folder picker callback retained for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != folderRequest || resultCode != RESULT_OK) return
        val tree = data?.data ?: return
        try { contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: SecurityException) { }
        val items = mutableListOf<MediaItem>()
        fun scan(parentId: String) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
            contentResolver.query(children, null, null, null, null)?.use { c ->
                val idCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val mimeCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val nameCol = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (c.moveToNext()) {
                    val id = if (idCol >= 0) c.getString(idCol) else continue
                    val mime = if (mimeCol >= 0) c.getString(mimeCol) else ""
                    val name = if (nameCol >= 0) c.getString(nameCol) else "Audio"
                    if (mime.startsWith("audio/") || name.endsWith(".mp3", true)) {
                        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                        items.add(MediaItem.Builder().setUri(uri).setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle(name).build()).build())
                    } else if (mime == DocumentsContract.Document.MIME_TYPE_DIR) scan(id)
                }
            }
        }
        try {
            scan(DocumentsContract.getTreeDocumentId(tree))
            if (items.isNotEmpty()) {
                trackList.text = items.joinToString("\n") { it.mediaMetadata.title?.toString() ?: "Audio track" }
                playItems(items, "${items.size} track(s) ready")
            } else Toast.makeText(this, "No audio files found in the selected folder.", Toast.LENGTH_LONG).show()
        } catch (_: Exception) { Toast.makeText(this, "Could not read this folder. Please try another music folder.", Toast.LENGTH_LONG).show() }
    }

    private fun playItems(items: List<MediaItem>, label: String) {
        val player = controller
        if (player == null) { Toast.makeText(this, "Player is still starting. Try again shortly.", Toast.LENGTH_SHORT).show(); return }
        player.setMediaItems(items); player.prepare(); player.play(); status.text = label
    }

    override fun onDestroy() {
        uiHandler.removeCallbacks(progressTick)
        equalizer?.release(); equalizer = null
        controllerFuture?.let { MediaController.releaseFuture(it) }; controllerFuture = null; controller = null
        super.onDestroy()
    }
}

