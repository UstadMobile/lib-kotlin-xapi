plugins {
    alias(libs.plugins.kotlinMultiplatform)
    kotlin("plugin.serialization") version libs.versions.kotlin.get()
    id("maven-publish")
}

kotlin {
    compilerOptions {
        jvmToolchain(libs.versions.jvm.toolchain.get().toInt())
        optIn.add("kotlin.time.ExperimentalTime")
        optIn.add("kotlin.uuid.ExperimentalUuidApi")
    }

    jvm()

    sourceSets {
        commonMain.dependencies {
            api(projects.libXapiCore)
            api(projects.libDataloadstateKtorServer)
            api(libs.ktor.server.core)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}