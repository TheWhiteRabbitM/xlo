plugins {
    id("polkadotapp.android.library")
    id("polkadotapp.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.paritytech.polkadotapp.feature_posts_impl"
}

dependencies {
    implementation(project(":common"))
    implementation(project(":feature:posts:api"))
    implementation(project(":feature:statement-store:api"))
    implementation(project(":feature:account:api"))

    testImplementation(project(":test-shared"))
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
}
