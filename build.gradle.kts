plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

group = "com.rdxlabs.stonks"
version = providers.gradleProperty("stonksCoreVersion").get()

tasks.register("verifyCoreVersion") {
    group = "verification"
    description = "Checks that the shared library and published artifact versions match."

    doLast {
        val expected = providers.gradleProperty("stonksCoreVersion").get()
        val sharedLibrary = file("shared/src/commonMain/kotlin/com/rdxlabs/stonks/core/version/SharedLibrary.kt")
            .readText()
        val declared = sharedLibrary
            .lineSequence()
            .firstOrNull { it.trimStart().startsWith("public const val VERSION: String =") }
            ?.substringAfter('"')
            ?.substringBefore('"')
            ?: error("SharedLibrary.VERSION was not found")
        check(declared == expected) {
            "SharedLibrary.VERSION $declared does not match stonksCoreVersion $expected"
        }
    }
}
