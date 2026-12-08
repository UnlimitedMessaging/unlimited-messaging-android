// AGP 8.x bundles an R8 that cannot read the metadata of Kotlin 2.4 and later
// (https://developer.android.com/build/kotlin-support), which the app and
// kotlinx-serialization are compiled with. A newer R8 on the build classpath
// replaces it. Drop this block once AGP is 9.1 or later.
buildscript {
    repositories {
        google()
    }
    dependencies {
        classpath(libs.android.r8)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
