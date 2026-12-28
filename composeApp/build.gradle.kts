import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.sqldelight)
}

kotlin {
    // Compile with a JDK 17 toolchain (auto-provisioned by Gradle if none is installed),
    // so builds don't depend on the ambient JDK — a JRE-only PATH would otherwise fail
    // Android's compileDebugJavaWithJavac.
    jvmToolchain(17)

    @Suppress("DEPRECATION")
    androidTarget {
        compilations.all {
            kotlinOptions { jvmTarget = "17" }
        }
    }

    @Suppress("DEPRECATION")
    jvm("desktop") {
        compilations.all {
            kotlinOptions { jvmTarget = "17" }
        }
    }

    sourceSets {
        val desktopMain by getting

        // Shared JVM code between Android and desktop (jsoup is JVM-only).
        val jvmShared by creating {
            dependsOn(commonMain.get())
            dependencies {
                implementation(libs.jsoup)
                // OkHttp network engine for Coil; auto-registered on both JVM targets.
                implementation(libs.coil.network.okhttp)
                // OkHttp directly, for the GitHub sync backend (same code on Android + desktop).
                implementation(libs.okhttp)
            }
        }
        androidMain.get().dependsOn(jvmShared)
        desktopMain.dependsOn(jvmShared)

        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.sqldelight.coroutines)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.rssparser)
            implementation(libs.coil.compose)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.splashscreen)
            implementation(libs.sqldelight.android.driver)
            implementation(libs.koin.android)
            implementation(libs.androidx.lifecycle.process)
            implementation(libs.androidx.work.runtime)
        }
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.sqldelight.sqlite.driver)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.core)
        }

        val desktopTest by getting
        desktopTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.sqldelight.sqlite.driver)
            implementation(libs.kotlinx.coroutines.core)
        }

        // Android unit tests run on the local JVM (testDebugUnitTest) and reuse commonTest,
        // so the shared data/RSS/extractor coverage matches the Linux desktop run.
        val androidUnitTest by getting
        androidUnitTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.sqldelight.sqlite.driver)
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}

// Single source of truth for the app version. In CI it's derived from the git tag
// (-PappVersion=X.Y.Z from a v* tag); defaults to 1.0.0 for local/main builds.
val appVersion = (findProperty("appVersion") as String?)?.takeIf { it.isNotBlank() } ?: "1.0.0"
val appVersionCode = (findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

android {
    namespace = "org.dev.minoreader"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "org.dev.minoreader"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = appVersionCode
        versionName = appVersion
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }

    // Name the packaged APK like the jpackage .deb (minoreader_<version>.apk) instead of the
    // default composeApp-<buildType>.apk, so release assets are named consistently.
    applicationVariants.all {
        val versionName = versionName
        outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
                "minoreader_$versionName.apk"
        }
    }
}

sqldelight {
    databases {
        create("MinoDb") {
            packageName.set("org.dev.minoreader.db")
        }
    }
}

// AWT derives the visible window's WM_CLASS from this class name (dots become dashes:
// "org-dev-minoreader-MainKt"), not from the packageName/launcher binary name — verified
// with `xprop`/`xwininfo` against the window's actual WM_CLASS, as opposed to the several
// same-titled internal AWT helper windows a jpackage build also creates, which carry
// WM_CLASS "minoreader"/"Minoreader" and easily get mismeasured for the real one instead.
val desktopMainClass = "org.dev.minoreader.MainKt"

compose.desktop {
    application {
        mainClass = desktopMainClass
        nativeDistributions {
            // Pick formats by host OS: the Compose plugin fails configuration on a macOS
            // host when a Linux-only format such as AppImage is listed ("Unexpected target
            // format for MacOS: AppImage"), and jpackage can't cross-build anyway.
            val isMacHost = System.getProperty("os.name").startsWith("Mac", ignoreCase = true)
            if (isMacHost) {
                targetFormats(TargetFormat.Dmg)
            } else {
                targetFormats(TargetFormat.Deb, TargetFormat.AppImage)
            }
            packageName = "minoreader"
            packageVersion = appVersion
            // JDK modules the minimized (jlink) runtime must include.
            // java.sql: SQLite (JDBC) driver; the rest come from suggestRuntimeModules.
            modules("java.instrument", "java.net.http", "java.sql", "jdk.unsupported")

            linux {
                // Without this, jpackage falls back to its own default icon (the Kotlin
                // logo), so the app shows up in search/dock with the wrong icon.
                iconFile.set(rootProject.file("packaging/linux/minoreader.png"))
            }

            macOS {
                bundleID = "org.dev.minoreader"
                iconFile.set(rootProject.file("packaging/macos/minoreader.icns"))
            }
        }
    }
}

// jpackage's Linux packaging is missing a few things the Compose Gradle plugin doesn't
// expose a DSL for yet (it has no --resource-dir hook in this plugin version), so patch
// the built .deb afterward — see fix-deb-desktop.sh for what and why.
//
// afterEvaluate: the Compose Gradle plugin registers packageDeb lazily during project
// evaluation, after this script block runs, so tasks.named("packageDeb") can't see it yet.
afterEvaluate {
    // matching{} (not named()) so configuration never fails if the task is absent (e.g. macOS).
    tasks.matching { it.name == "packageDeb" }.configureEach {
        doLast {
            val debDir = layout.buildDirectory.dir("compose/binaries/main/deb").get().asFile
            val deb = debDir.listFiles { f -> f.extension == "deb" }?.singleOrNull()
                ?: error("expected exactly one .deb in $debDir, found: ${debDir.listFiles()?.map { it.name }}")
            exec {
                commandLine(
                    "fakeroot", rootProject.file("packaging/linux/fix-deb-desktop.sh").absolutePath,
                    deb.absolutePath,
                    "minoreader",
                    desktopMainClass.replace(".", "-"),
                )
            }
        }
    }
}
