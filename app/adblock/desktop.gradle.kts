// Suki: a copy of the build of the AVIF reader of Akari, for the ad blocker.
// The ad blocker of the Suki, built by cargo for the computer the app is built on, and put with the other files of the app.
val adblockDir = rootProject.layout.projectDirectory.dir("app/adblock")
val adblockLibrary = System.mapLibraryName("sumizuri_adblock")
val adblockSystem = System.getProperty("os.name").lowercase().let {
    when {
        "win" in it -> "windows"
        "mac" in it -> "macos"
        else -> "linux"
    }
}
val adblockFolder = layout.buildDirectory.dir("app-resources/$adblockSystem")

val buildAdblock = tasks.register<Exec>("buildAdblock") {
    inputs.dir(adblockDir.dir("src"))
    inputs.files(adblockDir.file("Cargo.toml"), adblockDir.file("Cargo.lock"), adblockDir.file(".cargo/config.toml"))
    outputs.file(adblockDir.file("target/release/$adblockLibrary"))
    workingDir(adblockDir)
    executable(providers.gradleProperty("cargo").orNull ?: "cargo")
    args("build", "--release", "--locked")
}

val copyAdblock = tasks.register<Copy>("copyAdblock") {
    dependsOn(buildAdblock)
    from(adblockDir.file("target/release/$adblockLibrary"))
    into(adblockFolder)
}

tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(copyAdblock) }

// A run is not an installed app, so it finds the ad blocker in the folder the build puts it in.
tasks.withType<JavaExec>().configureEach {
    dependsOn(copyAdblock)
    systemProperty("sumizuri.adblock.dir", adblockFolder.get().asFile.absolutePath)
}
