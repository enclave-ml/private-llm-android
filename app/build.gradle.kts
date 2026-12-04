// Private chat: one app that runs the model in a protected VM when the phone can, or uses PVC.
plugins {
    id("com.android.application")
}

fun setting(name: String, default: String = "") = (findProperty(name) as String?) ?: default

// Copies the keys from ca/generate.sh into the APK's assets: the owner's public key, which the
// pVM payload reads, and the CA that signs the delivery server's TLS certificate.
abstract class CopyKeys : DefaultTask() {
    @get:InputFiles abstract val ownerKey: ConfigurableFileCollection
    @get:InputFiles abstract val serverCa: ConfigurableFileCollection
    @get:OutputDirectory abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        mapOf("owner.pub" to ownerKey.singleFile, "server_ca.crt" to serverCa.singleFile).forEach { (name, file) ->
            check(file.isFile) { "$file is missing: run ca/generate.sh, or set -PownerKeyFile and -PserverCaFile" }
            file.copyTo(output.file(name).get().asFile, overwrite = true)
        }
    }
}

val keys = "../libs/attested-model-delivery/ca/out"
val copyKeys = tasks.register<CopyKeys>("copyKeys") {
    ownerKey.from(setting("ownerKeyFile", "$keys/model_signing.pub"))
    serverCa.from(setting("serverCaFile", "$keys/ca.crt"))
}

androidComponents {
    onVariants { variant -> variant.sources.assets?.addGeneratedSourceDirectory(copyKeys, CopyKeys::output) }
}

android {
    namespace = "io.github.enclaveml.privatechat"
    compileSdk = 35
    // This module compiles no native code, but packaging strips debug symbols from the
    // libraries' .so files with this NDK. Without it, Gradle looks for another NDK version,
    // cannot strip them, and the APK is several times larger.
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "io.github.enclaveml.privatechat"
        minSdk = 35
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
        ndk { abiFilters += "arm64-v8a" }

        // On device: the model delivery server. The default works over USB, with adb reverse.
        buildConfigField("String", "SERVER_URL", "\"${setting("serverUrl", "https://127.0.0.1:8443")}\"")
        buildConfigField("boolean", "VM_DEBUG", "${setting("vmDebug") == "true"}")
    }
    buildFeatures { buildConfig = true }
    packaging {
        // Microdroid loads libpayload.so from the APK, so native libraries stay uncompressed.
        jniLibs { useLegacyPackaging = true }
    }
    signingConfigs {
        getByName("debug") {
            // AVF reads the v3 signature to start the VM ("Failed to create idsig" without it).
            enableV3Signing = true
            // The v4 signature carries the code hash the delivery server approves.
            enableV4Signing = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":pvm"))
    implementation(project(":pvc"))
}
