plugins {
    alias(libs.plugins.android.application) apply false
    // Only pins the Kotlin version; the Android plugin applies Kotlin itself.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
