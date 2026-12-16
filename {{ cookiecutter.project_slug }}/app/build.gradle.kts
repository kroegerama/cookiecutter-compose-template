import com.android.build.api.variant.ResValue
import java.io.ByteArrayOutputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.dagger.hilt.android)
}

android {
    namespace = "{{ cookiecutter.namespace }}"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "{{ cookiecutter.application_id }}"
        minSdk {
            version = release(libs.versions.android.minSdk.get().toInt())
        }
        targetSdk {
            version = release(libs.versions.android.targetSdk.get().toInt())
        }
        versionCode = 1
        versionName = "0.9.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    androidResources {
        generateLocaleConfig = true
    }

    buildTypes {
        debug {
            isDefault = true
            versionNameSuffix = "-dbg"
            applicationIdSuffix = ".dbg"
        }
        release {
            versionNameSuffix = "-rls"

            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
    buildFeatures {
        buildConfig = true
        resValues = true
        compose = true
    }
    bundle {
        language {
            enableSplit = false
        }
    }
    testOptions {
        unitTests.all {
            // Needed by Robolectric
            it.jvmArgs("--add-opens=java.base/jdk.internal.access=ALL-UNNAMED")
        }
    }
}

val gitCommit = providers.of(GitCommitValueSource::class) {
    parameters.workingDir = layout.projectDirectory
}

androidComponents {
    onVariants { variant ->
        val output = variant.outputs.single()
        val resValueComment = "Value from variant: ${variant.name}"

        val versionStringKey = variant.makeResValueKey("string", "app_version")
        val versionStringProvider = output.versionName.zip(output.versionCode) { versionName, versionCode ->
            ResValue("$versionName ($versionCode)", resValueComment)
        }

        val gitCommitKey = variant.makeResValueKey("string", "git_commit")
        val gitCommitProvider = gitCommit.map { commit ->
            ResValue(commit, resValueComment)
        }

        variant.resValues.put(versionStringKey, versionStringProvider)
        variant.resValues.put(gitCommitKey, gitCommitProvider)
    }
}

base {
    archivesName = android.defaultConfig.run {
        "$applicationId-$versionName-b$versionCode"
    }
}

tasks.named { it == "packageReleaseBundle" }.configureEach {
    dependsOn("test")
}

dependencies {
    // dependency bundles
    implementation(libs.bundles.arrow)
    implementation(libs.bundles.kaiteki)
    implementation(libs.bundles.androidx.lifecycle)
    implementation(libs.bundles.androidx.navigation3)
    implementation(libs.bundles.compose.material3.adaptive)
    implementation(libs.bundles.coil)

    // androidx/kotlinx
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.concurrent.futures)
    implementation(libs.androidx.core)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.androidx.window)
    implementation(libs.androidx.window.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.preferences)

    // dagger/hilt
    implementation(libs.dagger.hilt.android)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    ksp(libs.dagger.hilt.compiler)
    ksp(libs.androidx.hilt.compiler)
    ksp(libs.kotlin.metadata)

    // utilities
    implementation(libs.logcat)

    // compose
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material3.adaptive.navigation.suite)

    // test
    testImplementation(libs.junit)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.compose.ui.test.junit4)

    // tooling
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    // other dependencies
    coreLibraryDesugaring(libs.desugar)

    implementation(projects.network)
}

kotlin {
    jvmToolchain(libs.versions.jvm.toolchain.get().toInt())
    compilerOptions {
        optIn.addAll(
            "kotlinx.coroutines.ExperimentalCoroutinesApi",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi"
        )
    }
}

composeCompiler {
    reportsDestination = layout.buildDirectory.dir("compose_compiler")
    metricsDestination = layout.buildDirectory.dir("compose_compiler")
    stabilityConfigurationFiles.addAll(
        layout.projectDirectory.file("compose_stability.conf")
    )
}

abstract class GitCommitValueSource @Inject constructor(
    private val execOperations: ExecOperations
) : ValueSource<String, GitCommitValueSource.Parameters> {

    interface Parameters : ValueSourceParameters {
        val workingDir: DirectoryProperty
    }

    override fun obtain(): String {
        val output = ByteArrayOutputStream()
        val hash = runCatching {
            execOperations.exec {
                workingDir(parameters.workingDir)
                commandLine("git", "rev-parse", "--short", "HEAD")
                standardOutput = output
                errorOutput = ByteArrayOutputStream()
            }
            output.toString().trim()
        }.getOrNull()
        return hash?.takeIf { it.isNotEmpty() } ?: "no-git"
    }
}
