package com.explicitlydeleted.screamingoutloud

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.EditText
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.Player

class MainActivity : Activity() {
    private var player: ExoPlayer? = null
    private lateinit var status: TextView
    private lateinit var streamUrl: EditText
    private val folderRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 10, 20)
        window.navigationBarColor = Color.rgb(5, 10, 20)
        player = ExoPlayer.Builder(this).build()
        buildInterface()
    }

    private fun buildInterface() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 34, 28, 24)
            setBackgroundColor(Color.rgb(7, 11, 19))
        }
        fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
            TextView(this).apply {
                this.text = value
                textSize = size
                setTextColor(color)
                if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(4, 10, 4, 10)
            }
        val blue = Color.rgb(55, 160, 255)
        page.addView(text("SCREAMING OUT LOUD", 25f, blue, true))
        page.addView(text("PLAYER  •  EARLY TEST BUILD", 11f, Color.LTGRAY))
        page.addView(text("LOCAL MUSIC + INTERNET RADIO", 14f, Color.WHITE, true))

        val folder = Button(this).apply {
            this.text = "SELECT MUSIC FOLDER"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                startActivityForResult(intent, folderRequest)
            }
        }
        page.addView(folder, matchWidth())

        streamUrl = EditText(this).apply {
            hint = "Paste a Shoutcast / Icecast stream URL"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
        }
        page.addView(streamUrl, matchWidth())

        val addStream = Button(this).apply {
            text = "PLAY STREAM URL"
            setOnClickListener {
                val raw = streamUrl.text.toString().trim()
                if (raw.startsWith("https://") || raw.startsWith("http://")) {
                    playUri(Uri.parse(raw), "Internet radio stream")
                } else {
                    Toast.makeText(this@MainActivity, "Enter a valid http or https stream URL", Toast.LENGTH_LONG).show()
                }
            }
        }
        page.addView(addStream, matchWidth())

        page.addView(text("NOW PLAYING", 12f, blue, true))
        status = text("Nothing playing yet", 16f, Color.WHITE)
        page.addView(status, matchWidth())

        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        controls.addView(Button(this).apply {
            text = "PREVIOUS"
            setOnClickListener { player?.seekToPreviousMediaItem() }
        })
        controls.addView(Button(this).apply {
            text = "PLAY / PAUSE"
            setOnClickListener {
                player?.let { if (it.isPlaying) it.pause() else it.play() }
            }
        })
        controls.addView(Button(this).apply {
            text = "NEXT"
            setOnClickListener { player?.seekToNextMediaItem() }
        })
        page.addView(controls, matchWidth())
        page.addView(text("Electric-blue gothic edition • More features are being built", 11f, Color.LTGRAY))
        setContentView(page)
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = 10 }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == folderRequest && resultCode == RESULT_OK) {
            val tree = data?.data ?: return
            contentResolver.takePersistableUriPermission(
                tree, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val children = contentResolver.query(
                tree, arrayOf(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null
            )
            val docId = android.provider.DocumentsContract.getTreeDocumentId(tree)
            val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            val cursor = contentResolver.query(childrenUri, null, null, null, null)
            val audioItems = mutableListOf<MediaItem>()
            cursor?.use {
                val idCol = it.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val mimeCol = it.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (it.moveToNext()) {
                    val mime = if (mimeCol >= 0) it.getString(mimeCol) else null
                    if (mime?.startsWith("audio/") == true && idCol >= 0) {
                        val childId = it.getString(idCol)
                        val childUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, childId)
                        audioItems.add(MediaItem.fromUri(childUri))
                    }
                }
            }
            children?.close()
            if (audioItems.isNotEmpty()) {
                player?.setMediaItems(audioItems)
                player?.prepare()
                player?.play()
                status.text = "${audioItems.size} audio file(s) loaded"
            } else {
                Toast.makeText(this, "No audio files found directly in that folder. Try selecting a folder containing audio files.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun playUri(uri: Uri, label: String) {
        player?.setMediaItem(MediaItem.fromUri(uri))
        player?.prepare()
        player?.play()
        status.text = label
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}
