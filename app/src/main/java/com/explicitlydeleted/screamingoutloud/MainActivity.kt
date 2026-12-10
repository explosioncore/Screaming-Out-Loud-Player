package com.explicitlydeleted.screamingoutloud

import android.app.Activity
import android.content.ComponentName
import android.content.res.ColorStateList
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.Typeface
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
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
    private var equalizer: Equalizer? = null
    private lateinit var status: TextView
    private lateinit var streamUrl: EditText
    private lateinit var equalizerPanel: LinearLayout
    private val folderRequest = 4102
    private val babyBlue = Color.rgb(183, 228, 247)
    private val deepNavy = Color.rgb(6, 19, 34)
    private val lightText = Color.rgb(232, 248, 255)
    private val inputHint = Color.rgb(35, 61, 78)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 10, 20)
        window.navigationBarColor = Color.rgb(5, 10, 20)
        buildInterface()
        val token = SessionToken(this, ComponentName(this, PlayerService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                controller = future.get()
                controller?.addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        attachEqualizer(audioSessionId)
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        status.text = mediaItem?.mediaMetadata?.title?.toString() ?: "Ready to play"
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (isPlaying) status.text = "Playing • ${controller?.currentMediaItem?.mediaMetadata?.title ?: "Audio"}"
                    }
                })
                val activeSession = controller?.audioSessionId ?: 0
                if (activeSession > 0) attachEqualizer(activeSession)
            } catch (_: Exception) {
                status.text = "Player could not start. Please reopen the app."
            }
        }, Executor { it.run() })
    }

    private fun buildInterface() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(22, 24, 22, 24)
            setBackgroundColor(Color.rgb(7, 11, 19))
        }
        page.addView(text("SCREAMING OUT LOUD", 25f, babyBlue, true))
        page.addView(text("PLAYER  •  ELECTRIC-BLUE EDITION", 12f, Color.LTGRAY))
        page.addView(text("LOCAL MUSIC  +  INTERNET RADIO", 14f, lightText, true))

        page.addView(playerButton("SELECT MUSIC FOLDER") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), folderRequest)
        }, matchWidth())

        streamUrl = EditText(this).apply {
            hint = "Paste a Shoutcast / Icecast stream URL"
            setHintTextColor(inputHint)
            setTextColor(deepNavy)
            setSingleLine(true)
            background = GradientDrawable().apply {
                setColor(babyBlue)
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), deepNavy)
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        page.addView(streamUrl, matchWidth())
        page.addView(playerButton("PLAY STREAM URL") {
            val raw = streamUrl.text.toString().trim()
            if (raw.startsWith("https://") || raw.startsWith("http://")) {
                playItems(listOf(MediaItem.Builder().setUri(Uri.parse(raw)).build()), "Internet radio stream")
            } else Toast.makeText(this, "Enter a valid http or https stream URL", Toast.LENGTH_LONG).show()
        }, matchWidth())

        page.addView(text("NOW PLAYING", 12f, babyBlue, true))
        status = text("Connecting to player…", 16f, lightText)
        page.addView(status, matchWidth())

        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        controls.addView(playerButton("PREVIOUS") { controller?.seekToPreviousMediaItem() })
        controls.addView(playerButton("PLAY / PAUSE") {
            controller?.let { if (it.isPlaying) it.pause() else it.play() }
        })
        controls.addView(playerButton("NEXT") { controller?.seekToNextMediaItem() })
        page.addView(controls, matchWidth())

        page.addView(text("5-BAND EQUALIZER", 14f, babyBlue, true))
        equalizerPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        equalizerPanel.addView(text("Equalizer becomes available when playback starts.", 12f, Color.LTGRAY))
        page.addView(equalizerPanel, matchWidth())
        page.addView(text("Playback continues in the background. Use your device’s lock-screen media controls.", 11f, Color.LTGRAY))

        val scroll = android.widget.ScrollView(this).apply {
            setBackgroundColor(Color.rgb(7, 11, 19))
            isFillViewport = true
            addView(page)
        }
        setContentView(scroll)
    }

    private fun attachEqualizer(audioSessionId: Int) {
        equalizer?.release()
        equalizer = null
        if (audioSessionId <= 0) return
        try {
            val effect = Equalizer(0, audioSessionId).apply { enabled = true }
            equalizer = effect
            equalizerPanel.removeAllViews()
            val range = effect.bandLevelRange
            val minLevel = range[0].toInt()
            val maxLevel = range[1].toInt()
            for (band in 0 until effect.numberOfBands.toInt()) {
                val centerHz = effect.getCenterFreq(band.toShort()).toInt() / 1000
                val label = if (centerHz >= 1000) "${centerHz / 1000.0} kHz" else "$centerHz Hz"
                val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                row.addView(text(label, 12f, lightText), LinearLayout.LayoutParams(80, ViewGroup.LayoutParams.WRAP_CONTENT))
                val slider = SeekBar(this).apply {
                    max = maxLevel - minLevel
                    progress = effect.getBandLevel(band.toShort()).toInt() - minLevel
                    contentDescription = "Equalizer $label"
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                            if (fromUser) try { effect.setBandLevel(band.toShort(), (progress + minLevel).toShort()) } catch (_: Exception) { }
                        }
                        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
                    })
                }
                row.addView(slider, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                equalizerPanel.addView(row, matchWidth())
            }
        } catch (_: Exception) {
            equalizerPanel.removeAllViews()
            equalizerPanel.addView(text("The device does not provide an audio equalizer.", 12f, Color.LTGRAY))
        }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
        gravity = Gravity.CENTER
        setPadding(4, 8, 4, 8)
    }

    private fun playerButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setTextColor(deepNavy)
        backgroundTintList = ColorStateList.valueOf(babyBlue)
        setOnClickListener { onClick() }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun matchWidth() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = 8 }

    @Deprecated("Deprecated Android folder-picker callback retained for broad compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != folderRequest || resultCode != RESULT_OK) return
        val tree = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) { }
        val docId = DocumentsContract.getTreeDocumentId(tree)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val audioItems = mutableListOf<MediaItem>()
        contentResolver.query(childrenUri, null, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                if (mime?.startsWith("audio/") == true && idCol >= 0) {
                    val childId = cursor.getString(idCol)
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(tree, childId)
                    val title = if (nameCol >= 0) cursor.getString(nameCol) else null
                    val metadata = androidx.media3.common.MediaMetadata.Builder().setTitle(title).build()
                    audioItems.add(MediaItem.Builder().setUri(childUri).setMediaMetadata(metadata).build())
                }
            }
        }
        if (audioItems.isNotEmpty()) playItems(audioItems, "${audioItems.size} audio file(s) loaded")
        else Toast.makeText(this, "No audio files found directly in that folder. Choose a folder containing audio files.", Toast.LENGTH_LONG).show()
    }

    private fun playItems(items: List<MediaItem>, label: String) {
        val player = controller
        if (player == null) {
            Toast.makeText(this, "Player is still starting. Try again in a moment.", Toast.LENGTH_SHORT).show()
            return
        }
        player.setMediaItems(items)
        player.prepare()
        player.play()
        status.text = label
    }

    override fun onDestroy() {
        equalizer?.release()
        equalizer = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
        super.onDestroy()
    }
}
