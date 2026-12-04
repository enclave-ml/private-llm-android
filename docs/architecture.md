# How it works

The app builds both libraries from source. `libs/` pins each as a git
submodule, so a commit of this repository always builds the same code.

![How the app chooses a backend and which library each uses](images/backends.svg)

| Path | What |
| --- | --- |
| `app/…/Backend.kt` | The `Backend` interface, with one class per library, and the choice of backend |
| `app/…/MainActivity.kt` | The screen: backend switch, status, chat, input and the ⋮ menu |
| `app/…/ChatView.kt` | The conversation: welcome card, message bubbles, streamed answers |
| `app/…/Ui.kt` | Colors for light and dark mode, and small view helpers |
| `app/…/PvcSettings.kt` | The PVC addresses and target, minikube's by default, editable in the app |
| `libs/attested-model-delivery` | The pVM library (`:pvm`), its payload and its tools |
| `libs/pvc-android` | The PVC library (`:pvc`) and its Rust bridge |

## Choosing the backend

At start, the app asks each library whether it can run:

- **On this phone** needs `PrivateModel.unavailableReason(context)` to be
  null: protected VM support, the VM permission, and the owner key in the
  assets.
- **PVC server** needs valid PVC settings.

It selects on-device if possible, since the prompt then never leaves the
phone. Switching closes the other backend and starts a new conversation; for
on-device, that stops the VM, which keeps its model for next time.

## Differences between the backends

| | On this phone | PVC server |
| --- | --- | --- |
| Prepare | Starts the VM; first time, downloads, attests and delivers the model | Attests the server and opens a session |
| Attestation dialog | What the model owner's server checked | The claims PVC verified in the server's evidence |
| Who is attested | The phone's VM, to the model owner's server | The server, to the app |
| Chat template and sampling | The app sets them (Qwen3's, in `Backend.kt`) | The server sets them |
| Needs | A phone with protected VMs, the VM permission | Network access to the deployment |

## One APK, both libraries

The APK contains both libraries' native code. The VM attests the whole APK,
so every build needs approving on the delivery server, as for the pVM demo.
