// The two ways the app runs the model, behind one interface: on the device in a protected VM
// (pvm library), or on a PVC server (pvc library).
package io.github.enclaveml.privatechat

import android.content.Context
import io.github.enclaveml.pvc.PvcClient
import io.github.enclaveml.pvc.PvcConfig
import io.github.enclaveml.pvm.PrivateModel
import io.github.enclaveml.pvm.PrivateModelConfig
import io.github.enclaveml.pvm.Sampling
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface Backend : AutoCloseable {
    enum class Phase { IDLE, WORKING, READY, FAILED }

    /** What the status line shows, and whether prompts can be sent. */
    data class State(val text: String, val phase: Phase) {
        val ready get() = phase == Phase.READY
    }

    val state: Flow<State>

    /** Loads the model or connects, so that [generate] works. */
    suspend fun prepare()

    fun generate(prompt: String): Flow<String>

    /** What the attestation showed, for the Attestation dialog. */
    suspend fun attestation(): String

    enum class Kind(
        val label: String,
        val prepareLabel: String,
        /** Shown under each answer. */
        val where: String,
        val welcomeTitle: String,
        val welcomeBody: String,
    ) {
        DEVICE(
            "On this phone", "Load the model", "on this phone",
            "Runs on this phone",
            "The model runs in a protected VM that Android itself cannot read. " +
                "Your prompts and the answers never leave the phone.",
        ),
        REMOTE(
            "PVC server", "Connect", "on the PVC server",
            "Runs on a verified server",
            "Prompts are encrypted to a server in a confidential VM, once its attestation is " +
                "verified. A relay hides your address from it.",
        ),
    }

    companion object {
        /** Why [kind] cannot run here, or null if it can. */
        fun unavailableReason(context: Context, kind: Kind): String? = when (kind) {
            Kind.DEVICE -> PrivateModel.unavailableReason(context)
            Kind.REMOTE -> runCatching { pvcConfig(context) {} }.exceptionOrNull()?.message
        }

        fun create(context: Context, kind: Kind, log: (String) -> Unit): Backend = when (kind) {
            Kind.DEVICE -> DeviceBackend(context, log)
            Kind.REMOTE -> RemoteBackend(pvcConfig(context, log))
        }

        /** The PVC deployment from the app's settings. */
        private fun pvcConfig(context: Context, log: (String) -> Unit) = PvcConfig(
            identityServerUrl = PvcSettings.get(context, "identity_url"),
            ohttpGatewayUrl = PvcSettings.get(context, "gateway_url"),
            relayUrl = PvcSettings.get(context, "relay_url"),
            target = PvcSettings.get(context, "target"),
            log = log,
        )
    }
}

class DeviceBackend(context: Context, log: (String) -> Unit) : Backend {
    private val model = PrivateModel(
        context,
        PrivateModelConfig(
            serverUrl = BuildConfig.SERVER_URL,
            serverCaAsset = "server_ca.crt",
            debug = BuildConfig.VM_DEBUG,
            log = log,
        ),
    )
    private var loaded: PrivateModel.Status.Ready? = null

    override val state = model.status.map { status ->
        when (status) {
            PrivateModel.Status.Stopped -> Backend.State("Model not loaded", Backend.Phase.IDLE)
            PrivateModel.Status.Starting -> Backend.State("Starting the protected VM…", Backend.Phase.WORKING)
            is PrivateModel.Status.Downloading -> Backend.State(
                "Downloading the encrypted model: ${status.bytes / MIB} of ${status.total / MIB} MiB",
                Backend.Phase.WORKING,
            )
            PrivateModel.Status.Attesting -> Backend.State("Proving the VM to the model owner…", Backend.Phase.WORKING)
            is PrivateModel.Status.Delivering -> Backend.State(
                "Decrypting inside the VM: ${100 * status.segment / maxOf(status.total, 1)}%",
                Backend.Phase.WORKING,
            )
            is PrivateModel.Status.Ready -> {
                loaded = status
                Backend.State("${status.modelId} v${status.version} · protected VM", Backend.Phase.READY)
            }
            is PrivateModel.Status.Failed -> Backend.State(status.message, Backend.Phase.FAILED)
        }
    }

    override suspend fun prepare() = model.ensureLoaded()

    suspend fun update() = model.update()

    suspend fun reset() = model.reset()

    override fun generate(prompt: String) = model.generate(chatMl(prompt), maxTokens = 256, sampling = SAMPLING)

    override suspend fun attestation(): String = loaded?.let {
        "The model owner's server checked this phone's protected VM against its policy, " +
            "approved builds of this app only, before releasing the model's key.\n\n" +
            "Model: ${it.modelId}, version ${it.version}\n" +
            "The decrypted model exists only inside the VM."
    } ?: "Load the model first."

    override fun close() = model.close()

    private companion object {
        const val MIB = 1024 * 1024

        const val SYSTEM_PROMPT =
            "You are a helpful assistant running privately on the user's Android phone, inside a " +
                "protected virtual machine (pVM) isolated by pKVM, Android's protected hypervisor. " +
                "Android and the apps cannot read your memory, and the user's messages never leave " +
                "the phone. Your model was delivered encrypted and released only after this VM's " +
                "attestation was verified. Answer clearly and concisely. If you are not sure, say so."

        /**
         * Qwen3's chat template (ChatML). The empty thinking block makes it answer directly.
         * Change it to match your model.
         */
        fun chatMl(prompt: String) =
            "<|im_start|>system\n$SYSTEM_PROMPT<|im_end|>\n" +
                "<|im_start|>user\n$prompt<|im_end|>\n" +
                "<|im_start|>assistant\n<think>\n\n</think>\n\n"

        /** Qwen3's recommended sampling without thinking. Change it to match your model. */
        val SAMPLING = Sampling(temperature = 0.7f, topK = 20, topP = 0.8f)
    }
}

class RemoteBackend(private val config: PvcConfig) : Backend {
    private val client = PvcClient(config)

    override val state = client.status.map { status ->
        when (status) {
            PvcClient.Status.Disconnected -> Backend.State("Not connected", Backend.Phase.IDLE)
            PvcClient.Status.Connecting -> Backend.State("Verifying the server's attestation…", Backend.Phase.WORKING)
            PvcClient.Status.Connected -> Backend.State("Connected to ${config.target} · attested", Backend.Phase.READY)
            is PvcClient.Status.Failed -> Backend.State(status.message, Backend.Phase.FAILED)
        }
    }

    override suspend fun prepare() = client.connect()

    // The server applies the model's chat template.
    override fun generate(prompt: String) = client.generate(prompt, maxTokens = 256)

    override suspend fun attestation(): String {
        val evidence = client.attest()
        return buildString {
            append("Fresh evidence from ${config.target}, verified by PVC. It shows the server's ")
            append("measurements; it does not compare them with a known build.\n")
            evidence.forEach { append("\n${it.source}\n${it.claims.toString(2)}\n") }
        }
    }

    suspend fun disconnect() = client.disconnect()

    override fun close() = client.close()
}
