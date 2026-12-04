# private-llm-android

An Android chat app, **Private chat**, that runs the model either on the
device, in a protected VM
([attested-model-delivery](https://github.com/enclave-ml/attested-model-delivery)),
or on a PVC server ([pvc-android](https://github.com/enclave-ml/pvc-android)).
It holds only UI code; the libraries are submodules.

## Get started

**[Startup guide](docs/startup-guide.md)**: build the app and chat on the device or with PVC.

<img src="docs/images/app-welcome.png" width="260" alt="The app before loading the model, explaining that it runs on the phone"> <img src="docs/images/app-device.png" width="260" alt="A chat answered on the phone, in the protected VM"> <img src="docs/images/app-remote.png" width="260" alt="A chat answered on the PVC server after attesting it">

## Docs

- [Build options and updates](docs/setup.md), [how it works](docs/architecture.md)

Apache-2.0
