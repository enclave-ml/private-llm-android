# Build options and updates

To build and run the app, follow the [startup guide](startup-guide.md).

## Build options

Pass them to Gradle as `-Pname=value`.

| Option | Default | For |
| --- | --- | --- |
| `serverUrl` | `https://127.0.0.1:8443` | Delivery server; the default works over USB |
| `vmDebug` | `false` | Debuggable VM; the server rejects it by default |
| `ownerKeyFile`, `serverCaFile` | `libs/attested-model-delivery/ca/out/…` | Keys copied into the app |

The PVC addresses and target are entered in the app, under **PVC server**.

## Updating the libraries

The libraries are submodules in `libs/`. To move one to a newer commit:

```bash
git -C libs/pvc-android pull origin main && git add libs/pvc-android
git submodule update --init --recursive
```
