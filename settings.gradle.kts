rootProject.name = "lib-kotlin-xapi"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        mavenLocal()
        maven("https://devserver3.ustadmobile.com/maven2/")
    }
}

include(":lib-xapi-core")
include(":lib-xapi-http-client")
include(":lib-xapi-repository")
include(":lib-xapi-ktor-server")
include(":lib-xapi-test")
include(":lib-xapi-roomdb")
include(":lib-dataloadstate")
include(":lib-dataloadstate-ktor-server")