// Suki: a copy of the build of the AVIF reader of Akari, for the ad blocker.
// The ad blocker of the Suki for phones, built by cargo for each kind of processor with the linker of the Android NDK. The Android targets of Rust must be installed, which rustup does with rustup target add.
val adblockDir = rootProject.layout.projectDirectory.dir("app/adblock")
val adblockLibs = layout.buildDirectory.dir("adblock-libs")

// The oldest Android the app runs on, which picks the linker.
val adblockApi = extensions
    .getByType<VersionCatalogsExtension>()
    .named("libs")
    .findVersion("android-minSdk")
    .get()
    .requiredVersion

// Each kind of processor, with its name in Rust and the start of the name of its NDK linker.
val adblockTargets = mapOf(
    "arm64-v8a" to ("aarch64-linux-android" to "aarch64-linux-android"),
    "armeabi-v7a" to ("armv7-linux-androideabi" to "armv7a-linux-androideabi"),
    "x86_64" to ("x86_64-linux-android" to "x86_64-linux-android"),
    "x86" to ("i686-linux-android" to "i686-linux-android"),
)

// The NDK set for the computer, or else the newest one in the Android SDK.
fun findAdblockNdk(): File? {
    val named = listOf("ANDROID_NDK_HOME", "ANDROID_NDK_ROOT", "ANDROID_NDK_LATEST_HOME")
        .mapNotNull { System.getenv(it) }
        .map { File(it) }
        .firstOrNull { it.isDirectory }
    if (named != null) return named
    val local = rootProject
        .file("local.properties")
        .takeIf { it.isFile }
        ?.readLines()
        ?.firstOrNull { it.startsWith("sdk.dir=") }
        ?.substringAfter("=")
        ?.replace("\\:", ":")
        ?.replace("\\\\", "\\")
    val sdks = listOfNotNull(System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"), local)
    return sdks
        .asSequence()
        .mapNotNull { File(it, "ndk").listFiles()?.filter { dir -> dir.isDirectory } }
        .flatten()
        .maxByOrNull { it.name }
}

val buildAdblockAndroid = tasks.register("buildAdblockAndroid") {
    val ndk = findAdblockNdk()
    // The machines of GitHub must build it, so a release never ships without it. A computer without the NDK builds the app without it.
    val required = System.getenv("CI") == "true"
    val cargo = providers.gradleProperty("cargo").orNull ?: "cargo"
    val system = System.getProperty("os.name").lowercase()
    val host = when {
        "win" in system -> "windows-x86_64"
        "mac" in system -> "darwin-x86_64"
        else -> "linux-x86_64"
    }
    val script = if ("win" in system) ".cmd" else ""
    val api = adblockApi
    val source = adblockDir.asFile
    val targets = adblockTargets
    val out = adblockLibs
    inputs.dir(adblockDir.dir("src"))
    inputs.files(adblockDir.file("Cargo.toml"), adblockDir.file("Cargo.lock"))
    inputs.property("ndk", ndk?.path ?: "")
    outputs.dir(out)
    doLast {
        if (ndk == null) {
            if (required) {
                throw GradleException(
                    "No Android NDK was found, so the ad blocker cannot be built.",
                )
            }
            logger.warn("No Android NDK was found, so this build has no ad blocker.")
            return@doLast
        }
        val bin = ndk.resolve("toolchains/llvm/prebuilt/$host/bin")
        for ((abi, names) in targets) {
            val (rust, clang) = names
            val linker = bin.resolve("$clang$api-clang$script").path
            val key = rust.uppercase().replace('-', '_')
            val build = ProcessBuilder(cargo, "build", "--release", "--locked", "--target", rust)
                .directory(source)
                .redirectErrorStream(true)
            build.environment()["CARGO_TARGET_${key}_LINKER"] = linker
            build.environment()["CC_${rust.replace('-', '_')}"] = linker
            // Pages of 16 KB, which newer phones use and Google Play asks for.
            build.environment()["CARGO_TARGET_${key}_RUSTFLAGS"] = "-C link-arg=-Wl,-z,max-page-size=16384"
                        val running = build.start()
            val said = running.inputStream.bufferedReader().readText()
            if (running.waitFor() != 0) throw GradleException("The ad blocker did not build for $abi:\n$said")
            source
                .resolve("target/$rust/release/libsumizuri_adblock.so")
                .copyTo(out.get().asFile.resolve("$abi/libsumizuri_adblock.so"), overwrite = true)
        }
    }
}
