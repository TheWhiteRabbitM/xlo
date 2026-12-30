plugins {
    id("polkadotapp.android.library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.paritytech.polkadotapp.feature_posts_api"
}

dependencies {
    api(project(":common"))
    api(project(":feature:statement-store:api"))
    api(project(":feature:account:api"))
}
