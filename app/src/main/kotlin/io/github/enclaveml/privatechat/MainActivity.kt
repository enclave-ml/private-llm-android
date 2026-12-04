// The app's only screen: choose where the model runs, prepare it, then chat.
package io.github.enclaveml.privatechat

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import io.github.enclaveml.privatechat.Backend.Kind
import io.github.enclaveml.privatechat.Backend.Phase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : Activity() {
    private val scope = MainScope()
    private lateinit var colors: Palette
    private var backend: Backend? = null
    private var backendState: Job? = null
    private var kind = Kind.DEVICE
    private var state = Backend.State("", Phase.IDLE)
    private val log = StringBuilder()

    private lateinit var chat: ChatView
    private lateinit var segments: Map<Kind, TextView>
    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var actionButton: TextView
    private lateinit var menuButton: TextView
    private lateinit var promptField: EditText
    private lateinit var sendButton: TextView

    /** An operation is running; actions stay disabled until it ends. */
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        colors = Palette(this)
        setContentView(layout())
        Kind.entries.forEach { kind ->
            Backend.unavailableReason(this, kind)?.let { appendLog("${kind.label} is unavailable: $it") }
        }
        // On the phone when it can, as prompts then never leave it; otherwise the PVC server.
        select(Kind.entries.firstOrNull { Backend.unavailableReason(this, it) == null } ?: Kind.REMOTE)
    }

    override fun onDestroy() {
        scope.cancel()
        backend?.close()
        super.onDestroy()
    }

    /** Switches to [kind], closing the current backend. */
    private fun select(kind: Kind) {
        this.kind = kind
        backendState?.cancel()
        backend?.close()
        backend = null
        chat.showWelcome(kind.welcomeTitle, kind.welcomeBody)

        val reason = Backend.unavailableReason(this, kind)
        if (reason != null) {
            state = Backend.State("Unavailable: $reason", Phase.FAILED)
            render()
            return
        }
        val created = Backend.create(this, kind) { line -> runOnUiThread { appendLog(line) } }
        backend = created
        backendState = scope.launch {
            created.state.collect {
                state = it
                render()
            }
        }
        appendLog("Using ${kind.label}")
    }

    private fun layout(): View {
        chat = ChatView(this, colors)

        val title = label("Private chat", 26f, colors.text, bold = true)
        menuButton = label("⋮", 26f, colors.text).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(4), 0)
            setOnClickListener { showMenu() }
        }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(title, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(menuButton)
        }

        segments = Kind.entries.associateWith { kind ->
            label(kind.label, 15f, colors.text).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener { onSegment(kind) }
            }
        }
        val switcher = LinearLayout(this).apply {
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = rounded(colors.track, 24)
            segments.values.forEach { addView(it, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) }
        }.margins(top = 16)

        statusDot = View(this)
        statusText = label("", 14f, colors.text).apply { maxLines = 2 }
        actionButton = pillButton("", colors.accent, colors.onAccent) {
            launchOperation("Prepare") { backend?.prepare() }
        }
        val statusCard = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(12), dp(12))
            background = rounded(colors.surface, 18, colors.border)
            addView(statusDot, LinearLayout.LayoutParams(dp(10), dp(10)).apply { marginEnd = dp(12) })
            addView(statusText, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(actionButton, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(8) })
        }.margins(top = 12)

        val conversation = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(chat.container)
        }

        promptField = EditText(this).apply {
            hint = "Message"
            textSize = 16f
            setTextColor(colors.text)
            setHintTextColor(colors.muted)
            background = null
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            maxLines = 5
            setPadding(dp(18), dp(12), dp(8), dp(12))
        }
        sendButton = label("↑", 22f, colors.onAccent, bold = true).apply {
            gravity = Gravity.CENTER
            background = circle(colors.accent)
            setOnClickListener { send() }
        }
        val inputBar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), dp(6), dp(4))
            background = rounded(colors.surface, 26, colors.border)
            addView(promptField, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(sendButton, LinearLayout.LayoutParams(dp(42), dp(42)))
        }.margins(top = 8)

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colors.background)
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                view.setPadding(dp(20), dp(16) + bars.top, dp(20), dp(12) + bars.bottom)
                insets
            }
            addView(header)
            addView(switcher)
            addView(statusCard)
            addView(conversation, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(inputBar)
        }
    }

    private fun render() {
        segments.forEach { (k, view) ->
            val selected = k == kind
            view.background = if (selected) rounded(colors.surface, 20) else null
            view.elevation = if (selected) dp(1).toFloat() else 0f
            view.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            view.setTextColor(if (selected) colors.text else colors.muted)
            view.alpha = if (Backend.unavailableReason(this, k) == null) 1f else 0.45f
        }

        statusText.text = state.text
        statusDot.background = circle(
            when (state.phase) {
                Phase.IDLE -> colors.muted
                Phase.WORKING -> colors.amber
                Phase.READY -> colors.green
                Phase.FAILED -> colors.red
            },
        )
        actionButton.text = if (state.phase == Phase.FAILED) "Try again" else kind.prepareLabel
        actionButton.visibility = if (backend == null || state.ready) View.GONE else View.VISIBLE
        actionButton.isEnabled = !busy
        actionButton.alpha = if (busy) 0.5f else 1f

        val canSend = !busy && state.ready
        sendButton.isEnabled = canSend
        sendButton.alpha = if (canSend) 1f else 0.35f
        promptField.hint = if (state.ready) "Message" else "${kind.prepareLabel} to start"
    }

    private fun onSegment(kind: Kind) {
        if (kind == this.kind || busy) return
        val reason = Backend.unavailableReason(this, kind)
        if (reason != null) {
            Toast.makeText(this, "${kind.label} is unavailable: $reason", Toast.LENGTH_LONG).show()
            return
        }
        select(kind)
    }

    /** The less common actions, for the backend in use. */
    private fun showMenu() {
        PopupMenu(this, menuButton).apply {
            menu.add("Attestation").setOnMenuItemClickListener { showAttestation(); true }
            when (val current = backend) {
                is DeviceBackend -> {
                    menu.add("Update model").setOnMenuItemClickListener {
                        launchOperation("Update") { current.update() }
                        true
                    }
                    menu.add("Reset model").setOnMenuItemClickListener { confirmReset(current); true }
                }
                is RemoteBackend -> {
                    menu.add("Disconnect").setOnMenuItemClickListener {
                        launchOperation("Disconnect") { current.disconnect() }
                        true
                    }
                }
            }
            menu.add("PVC server…").setOnMenuItemClickListener {
                // Saving new addresses restarts the remote backend, if it is the one in use.
                PvcSettings.edit(this@MainActivity) { if (kind == Kind.REMOTE) select(Kind.REMOTE) }
                true
            }
            menu.add("Activity log").setOnMenuItemClickListener { showText("Activity log", log); true }
            menu.forEach { it.isEnabled = !busy || it.title == "Activity log" }
            show()
        }
    }

    private fun android.view.Menu.forEach(block: (android.view.MenuItem) -> Unit) {
        for (i in 0 until size()) block(getItem(i))
    }

    private fun showAttestation() {
        val current = backend ?: return
        if (!state.ready) {
            showText("Attestation", "${kind.prepareLabel} first.")
            return
        }
        launchOperation("Attestation") { showText("Attestation", current.attestation()) }
    }

    private fun confirmReset(device: DeviceBackend) {
        AlertDialog.Builder(this)
            .setTitle("Reset the model?")
            .setMessage("Deletes the protected VM, the model stored in it and the downloaded encrypted model.")
            .setPositiveButton("Reset") { _, _ -> launchOperation("Reset") { device.reset() } }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showText(title: String, text: CharSequence) {
        val body = label(text.ifEmpty { "Nothing yet." }.toString(), 12f, colors.text).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(ScrollView(this).apply { addView(body) })
            .setPositiveButton("Close", null)
            .show()
    }

    /** Runs one backend operation, keeping the actions disabled until it ends. */
    private fun launchOperation(name: String, block: suspend () -> Unit) {
        busy = true
        render()
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                appendLog("$name failed: ${e.message}")
                Toast.makeText(this@MainActivity, "$name failed: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                busy = false
                render()
            }
        }
    }

    private fun send() {
        val current = backend ?: return
        val prompt = promptField.text.toString().trim()
        if (prompt.isEmpty() || !state.ready || busy) return
        promptField.text.clear()
        chat.addPrompt(prompt)
        val answer = chat.addAnswer()
        val started = System.currentTimeMillis()
        val text = StringBuilder()
        val where = kind.where
        launchOperation("Generate") {
            try {
                current.generate(prompt).collect { piece ->
                    text.append(piece)
                    answer.show(text)
                }
            } finally {
                val seconds = (System.currentTimeMillis() - started) / 1000.0
                answer.finish(text.ifEmpty { "(no answer)" }, "%.1f s · %s".format(Locale.US, seconds, where))
            }
        }
    }

    private fun appendLog(line: String) {
        log.append(SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())).append("  ").append(line).append('\n')
    }
}
