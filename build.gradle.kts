plugins {
    alias(libs.plugins.androidKotlinMultiplatformLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}

System.getenv("GIT_TAG_NAME")?.also {
    version = it
}

allprojects {
    repositories {
        maven("https://devserver3.ustadmobile.com/maven2/")
        mavenCentral()
        google()
        gradlePluginPortal()
    }
}

subprojects {
    group = rootProject.group
    version = rootProject.version
}