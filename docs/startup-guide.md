# Startup guide

Build the app and run it with either backend: on the device, with the delivery
server on your computer, or remote, with PVC on minikube. Run the commands from
the repository root.

## What you need

- Docker, Python 3.10 or later, `adb`, and a phone with USB debugging.
- On device: a phone with protected VMs, a Qwen3 GGUF model (for example
  `Qwen3-0.6B-Q8_0.gguf`), and Google's AVF root certificate saved as
  `google_root_ca.pem`.
- Remote: minikube and `kubectl`.

## Set up once

Get the code:

```bash
git clone --recurse-submodules https://github.com/enclave-ml/private-llm-android
cd private-llm-android
```

Build the image that builds the Android apps. This takes a while:

```bash
docker build --platform linux/amd64 -t android-builder libs/attested-model-delivery/builder
```

Install what the attestation tool needs:

```bash
pip install -r libs/attested-model-delivery/server/avf-attestation/requirements.txt
```

## Build and install

1. Create the test keys and add the AVF root. The app and the delivery server
   both use the copies in `libs/attested-model-delivery/ca/out`:

   ```bash
   libs/attested-model-delivery/ca/generate.sh
   cp /path/to/google_root_ca.pem libs/attested-model-delivery/ca/out/
   ```

2. Build the app:

   ```bash
   ./builder/build.sh ./gradlew :app:assembleDebug
   ```

3. Install it and allow it to create VMs:

   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   adb shell pm grant io.github.enclaveml.privatechat android.permission.MANAGE_VIRTUAL_MACHINE
   ```

## On device

Put the model in `libs/attested-model-delivery/models/`. From the library
folder, approve this build and start the delivery server:

```bash
cd libs/attested-model-delivery
PYTHONPATH=server/avf-attestation python3 -m avf_attestation add-build server/config/policy.json ../../app/build/outputs/apk/debug/app-debug.apk --replace
MODEL_FILE=models/Qwen3-0.6B-Q8_0.gguf MODEL_ID=qwen3-0.6b docker compose -f server/compose.yaml up --build -d
adb reverse tcp:8443 tcp:8443
```

Approve every new build of the app the same way before loading the model.

## Remote

Run PVC as in step 1 of pvc-android's
[startup guide](https://github.com/enclave-ml/pvc-android/blob/main/docs/startup-guide.md).
For minikube, keep `libs/pvc-android/tools/minikube-forward.sh` running; the
app's PVC settings start with minikube's addresses and target. For Google Cloud,
enter the target and addresses as in step 3 of that guide, under ⋮ →
**PVC server…**.

## Use it

Open the app, pick **On this phone** or **PVC server**, tap **Load the model**
or **Connect**, and chat. The ⋮ menu shows what the attestation verified
(**Attestation**) and the **Activity log**.

<img src="images/app-attestation-device.png" width="300" alt="Attestation on the phone: what the model owner's server checked"> <img src="images/app-attestation-remote.png" width="300" alt="Attestation on the PVC server: the claims PVC verified">
