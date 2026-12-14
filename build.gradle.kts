plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinSerialization) apply false
}

// Convenience: `./gradlew runIos` (or `./gradlew runIos -Pdevice="iPhone 17"`)
// builds the Xcode host app and launches it on the iOS Simulator. macOS only.
tasks.register<Exec>("runIos") {
    group = "run"
    description = "Build and launch the iOS app on the iOS Simulator (macOS only)."
    workingDir = rootDir
    commandLine(
        listOf("./run-ios.sh") + listOfNotNull(providers.gradleProperty("device").orNull),
    )
}
