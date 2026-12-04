// The PVC deployment's addresses: entered in the app and remembered, so one build works with
// any deployment.
package io.github.enclaveml.privatechat

import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

object PvcSettings {
    private class Field(val key: String, val label: String, val default: String)

    /** The defaults fit PVC on minikube, forwarded with adb reverse. */
    private val FIELDS = listOf(
        Field("identity_url", "Identity server", "http://127.0.0.1:8000"),
        Field("gateway_url", "Gateway", "http://127.0.0.1:8082"),
        Field("relay_url", "Relay", "http://127.0.0.1:8787"),
        Field("target", "Target (host:port)", "pvc-tee-server:9000"),
    )

    /** The saved value, or the default if none is saved or it is empty. */
    fun get(context: Context, key: String): String =
        prefs(context).getString(key, null)?.ifEmpty { null } ?: FIELDS.first { it.key == key }.default

    /** Shows the addresses for editing, and calls [onSaved] once they are saved. */
    fun edit(context: Context, onSaved: () -> Unit) {
        val inputs = FIELDS.map { field ->
            EditText(context).apply {
                setText(get(context, field.key))
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                isSingleLine = true
            }
        }
        val form = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 16, 48, 0)
            FIELDS.zip(inputs).forEach { (field, input) ->
                addView(TextView(context).apply { text = field.label })
                addView(input)
            }
        }
        AlertDialog.Builder(context)
            .setTitle("PVC server")
            .setView(form)
            .setPositiveButton("Save") { _, _ ->
                prefs(context).edit().apply {
                    FIELDS.zip(inputs).forEach { (field, input) -> putString(field.key, input.text.toString().trim()) }
                }.apply()
                onSaved()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("pvc_server", Context.MODE_PRIVATE)
}
