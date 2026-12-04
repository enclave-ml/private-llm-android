// The conversation: a welcome card, the user's prompts, and the model's answers as they stream in.
package io.github.enclaveml.privatechat

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class ChatView(private val context: Context, private val colors: Palette) {
    val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, context.dp(8), 0, context.dp(16))
    }
    private var welcome: View? = null

    /** An answer bubble: shows a typing indicator until the first text arrives. */
    inner class Answer(private val bubble: TextView, private val meta: TextView) {
        private val handler = Handler(Looper.getMainLooper())
        private var dots = 0
        private val typing = object : Runnable {
            override fun run() {
                dots = dots % 3 + 1
                bubble.text = "●".repeat(dots).padEnd(3, '○')
                handler.postDelayed(this, 350)
            }
        }

        init {
            typing.run()
        }

        fun show(text: CharSequence) {
            handler.removeCallbacks(typing)
            bubble.text = text
            scrollToEnd()
        }

        /** Ends the answer, with a line such as "2.1 s · on this phone" under it. */
        fun finish(text: CharSequence, note: String) {
            show(text)
            meta.text = note
            meta.visibility = View.VISIBLE
            scrollToEnd()
        }
    }

    /** Starts a new conversation, with a card that explains where prompts go. */
    fun showWelcome(title: String, body: String) {
        container.removeAllViews()
        welcome = context.column(
            context.label("🔒", 28f, colors.text).apply { gravity = Gravity.CENTER },
            context.label(title, 18f, colors.text, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(0, context.dp(8), 0, context.dp(6))
            },
            context.label(body, 14f, colors.muted).apply {
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.2f)
            },
        ).apply {
            setPadding(context.dp(24), context.dp(28), context.dp(24), context.dp(28))
            background = context.rounded(colors.surface, 20, colors.border)
            margins(left = 8, top = 24, right = 8)
        }
        container.addView(welcome)
    }

    fun addPrompt(text: String) {
        removeWelcome()
        val bubble = bubble(text, colors.accent, colors.onAccent, null)
        container.addView(row(Gravity.END, bubble))
        scrollToEnd()
    }

    fun addAnswer(): Answer {
        removeWelcome()
        val bubble = bubble("", colors.assistant, colors.text, colors.border)
        val meta = context.label("", 12f, colors.muted).apply {
            visibility = View.GONE
            setPadding(context.dp(6), context.dp(4), 0, 0)
        }
        container.addView(row(Gravity.START, context.column(bubble, meta)))
        return Answer(bubble, meta)
    }

    private fun removeWelcome() {
        welcome?.let { container.removeView(it) }
        welcome = null
    }

    private fun bubble(text: String, color: Int, textColor: Int, border: Int?) = TextView(context).apply {
        this.text = text
        textSize = 16f
        setTextColor(textColor)
        setLineSpacing(0f, 1.15f)
        maxWidth = (context.resources.displayMetrics.widthPixels * 0.78f).toInt()
        setPadding(context.dp(16), context.dp(11), context.dp(16), context.dp(11))
        setTextIsSelectable(true)
        background = context.rounded(color, 20, border)
    }

    private fun row(gravity: Int, child: View) = LinearLayout(context).apply {
        this.gravity = gravity
        setPadding(0, context.dp(5), 0, context.dp(5))
        addView(child)
    }

    // Not fullScroll: it also moves focus to the last bubble, away from the message field.
    fun scrollToEnd() {
        (container.parent as? ScrollView)?.let { scroll -> scroll.post { scroll.smoothScrollTo(0, container.height) } }
    }
}
