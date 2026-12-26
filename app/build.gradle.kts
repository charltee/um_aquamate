import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Keep the key in the ignored local.properties file or supply it through CI.
val mapsApiKey = providers.environmentVariable("MAPS_API_KEY")
    .orElse(providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
        .asText.map { contents ->
            Properties().apply { load(contents.reader()) }.getProperty("MAPS_API_KEY", "")
        })
    .getOrElse("")
    .trim()
val mapsApiKeyConfigured = mapsApiKey.isNotEmpty() && mapsApiKey != "YOUR_API_KEY"

android {
    buildFeatures {
        resValues = true
    }

    namespace = "com.example.um_aquamate"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.um_aquamate"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["MAPS_API_KEY"] =
            if (mapsApiKeyConfigured) mapsApiKey else "MAPS_API_KEY_NOT_CONFIGURED"
        resValue("bool", "maps_api_key_configured", mapsApiKeyConfigured.toString())
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.play.services.maps)
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
    implementation("androidx.navigation:navigation-fragment:2.7.7")
    implementation("androidx.navigation:navigation-ui:2.7.7")
}
