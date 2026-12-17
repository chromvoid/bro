plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.compiler)
}

dependencyLocking { lockFile.set(file("gradle-ios.lockfile")) }
// Include only the generated palette from the Android resource generator.
val sharedPalette by tasks.registering(Sync::class) {
    from("src/main/kotlin/assistant/mobile/design/GeneratedPalette.kt")
    into(layout.buildDirectory.dir("generated/palette"))
}
kotlin {
    iosArm64()
    iosSimulatorArm64()
    sourceSets {
        commonMain { kotlin.srcDir(sharedPalette) }
        commonMain.dependencies {
            api(libs.multiplatform.material3)
            api(libs.multiplatform.foundation)
        }
    }
}
