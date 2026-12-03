package com.beatnova.player

import android.Manifest
import android.content.ComponentName
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.Cursor
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor

data class Song(val id: Long, val title: String, val artist: String, val uri: String)

class MainActivity : AppCompatActivity() {
    private lateinit var root: LinearLayout
    private lateinit var songsContainer: LinearLayout
    private lateinit var titleNow: TextView
    private lateinit var artistNow: TextView
    private lateinit var playButton: Button
    private lateinit var controllerFuture: ListenableFuture<MediaController>
    private var controller: MediaController? = null
    private var songs: List<Song> = emptyList()
    private var favorites = mutableSetOf<Long>()
    private var currentSongs: List<Song> = emptyList()
    private var shuffle = false
    private var repeat = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) loadSongs() else showPermissionMessage()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 6, 17)
        window.navigationBarColor = android.graphics.Color.rgb(8, 6, 17)
        buildInterface()
        connectPlayback()
        requestAudioPermissionIfNeeded()
    }

    private fun buildInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 12)
            setBackgroundColor(0xFF080611.toInt())
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)

        content.addView(TextView(this).apply {
            text = "♫  BEATNOVA"
            textSize = 30f
            setTextColor(0xFFB86CFF.toInt())
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.create("sans-serif-black", 1)
            setPadding(0, 12, 0, 2)
        })
        content.addView(TextView(this).apply {
            text = "A New World of Music"
            textSize = 13f
            setTextColor(0xFF00D9FF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 20)
        })

        val search = EditText(this).apply {
            hint = "Search your music..."
            setHintTextColor(0xFF9B91AA.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
            singleLine = true
            setPadding(16, 10, 16, 10)
            setBackgroundColor(0xFF1A1427.toInt())
        }
        content.addView(search)
        search.addTextChangedListener(SimpleTextWatcher { query ->
            showSongs(songs.filter { it.title.contains(query, true) || it.artist.contains(query, true) })
        })

        val section = TextView(this).apply {
            text = "YOUR LIBRARY"
            textSize = 12f
            letterSpacing = 0.15f
            setTextColor(0xFF00D9FF.toInt())
            setPadding(2, 22, 0, 10)
        }
        content.addView(section)

        val filters = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        filters.addView(actionButton("ALL SONGS") { showSongs(songs) })
        filters.addView(actionButton("FAVOURITES") { showSongs(songs.filter { favorites.contains(it.id) }) })
        filters.addView(actionButton("RESCAN") { loadSongs() })
        content.addView(filters)

        songsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(songsContainer)

        val player = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 14)
            setBackgroundColor(0xFF1B1230.toInt())
        }
        player.addView(TextView(this).apply {
            text = "NOW PLAYING"
            textSize = 11f
            setTextColor(0xFF00D9FF.toInt())
        })
        titleNow = TextView(this).apply {
            text = "Choose a song"
            textSize = 18f
            setTextColor(-1)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 8, 0, 2)
        }
        artistNow = TextView(this).apply {
            text = "Your offline music is ready"
            textSize = 13f
            setTextColor(0xFFB8AEC7.toInt())
        }
        player.addView(titleNow)
        player.addView(artistNow)

        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 0)
        }
        controls.addView(actionButton("⏮") { controller?.seekToPreviousMediaItem() })
        playButton = actionButton("▶") {
            controller?.let { if (it.isPlaying) it.pause() else it.play() }
            updatePlayButton()
        }
        controls.addView(playButton)
        controls.addView(actionButton("⏭") { controller?.seekToNextMediaItem() })
        controls.addView(actionButton("SHUFFLE") {
            shuffle = !shuffle
            controller?.shuffleModeEnabled = shuffle
            toast(if (shuffle) "Shuffle on" else "Shuffle off")
        })
        controls.addView(actionButton("REPEAT") {
            repeat = !repeat
            controller?.repeatMode = if (repeat) androidx.media3.common.Player.REPEAT_MODE_ALL else androidx.media3.common.Player.REPEAT_MODE_OFF
            toast(if (repeat) "Repeat all on" else "Repeat off")
        })
        player.addView(controls)
        content.addView(player)

        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(TextView(this).apply {
            text = "© Keneth Ndyomugabe   •   +256 785882537"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(0xFF8F829F.toInt())
            setPadding(4, 12, 4, 5)
        })
        setContentView(root)
    }

    private fun actionButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 10f
            isAllCaps = false
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF6424B8.toInt()))
            setPadding(8, 2, 8, 2)
            setOnClickListener { action() }
        }

    private fun connectPlayback() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture.addListener({
            try {
                controller = controllerFuture.get()
                updatePlayButton()
            } catch (_: Exception) { toast("Music engine could not start") }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun requestAudioPermissionIfNeeded() {
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
                         else Manifest.permission.READ_EXTERNAL_STORAGE
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            loadSongs()
        } else {
            permissionLauncher.launch(permission)
        }
    }

    private fun loadSongs() {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val found = mutableListOf<Song>()
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(collection, projection, selection, null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")
            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                while (it.moveToNext()) {
                    val id = it.getLong(idCol)
                    val uri = ContentUris.withAppendedId(collection, id).toString()
                    found.add(Song(id, it.getString(titleCol) ?: "Unknown title",
                        it.getString(artistCol) ?: "Unknown artist", uri))
                }
            }
        } catch (_: Exception) { toast("Could not scan audio files") }
        songs = found
        showSongs(songs)
        if (songs.isEmpty()) toast("No music found. Add audio files to your phone and tap RESCAN.")
    }

    private fun showSongs(list: List<Song>) {
        if (!::songsContainer.isInitialized) return
        songsContainer.removeAllViews()
        if (list.isEmpty()) {
            songsContainer.addView(TextView(this).apply {
                text = "No songs to show."
                setTextColor(0xFFB8AEC7.toInt())
                setPadding(4, 18, 4, 18)
            })
            return
        }
        list.forEach { song ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 9, 8, 9)
                setBackgroundColor(0xFF151020.toInt())
            }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            info.addView(TextView(this).apply {
                text = song.title
                textSize = 15f
                setTextColor(-1)
                maxLines = 1
            })
            info.addView(TextView(this).apply {
                text = song.artist
                textSize = 12f
                setTextColor(0xFFAA9EBB.toInt())
                maxLines = 1
            })
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(actionButton(if (favorites.contains(song.id)) "♥" else "♡") {
                if (!favorites.add(song.id)) favorites.remove(song.id)
                showSongs(list)
            })
            row.setOnClickListener { playSong(song) }
            val params = LinearLayout.LayoutParams(-1, -2)
            params.bottomMargin = 5
            songsContainer.addView(row, params)
        }
    }

    private fun playSong(song: Song) {
        val c = controller
        if (c == null) { toast("Starting music player… try again in a moment"); return }
        currentSongs = songs
        val items = currentSongs.map {
            MediaItem.Builder().setUri(it.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).setArtist(it.artist).build())
                .build()
        }
        val index = currentSongs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        c.setMediaItems(items, index, 0)
        c.prepare()
        c.play()
        titleNow.text = song.title
        artistNow.text = song.artist
        updatePlayButton()
    }

    private fun updatePlayButton() {
        if (::playButton.isInitialized) playButton.text = if (controller?.isPlaying == true) "⏸" else "▶"
    }

    private fun showPermissionMessage() {
        songsContainer.addView(TextView(this).apply {
            text = "Allow audio access to show music stored on this phone."
            setTextColor(-1)
        })
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onStart() {
        super.onStart()
        if (::controllerFuture.isInitialized) {
            controllerFuture.addListener({
                try { controller = controllerFuture.get(); updatePlayButton() } catch (_: Exception) {}
            }, ContextCompat.getMainExecutor(this))
        }
    }

    override fun onStop() {
        super.onStop()
    }

    override fun onDestroy() {
        if (::controllerFuture.isInitialized) MediaController.releaseFuture(controllerFuture)
        controller = null
        super.onDestroy()
    }
}

private class SimpleTextWatcher(val changed: (String) -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed(s?.toString() ?: "") }
    override fun afterTextChanged(s: android.text.Editable?) {}
}
