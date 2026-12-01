import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.jogatina.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jogatina.app"
        minSdk = 26
        targetSdk = 36
        // No CI, o versionCode vem do número da execução do workflow (sempre crescente).
        versionCode = providers.gradleProperty("jogatinaVersionCode").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("jogatinaVersionName").orNull ?: "1.0"
    }

    // Chave de upload da Play Store: lida de variáveis de ambiente (secrets do GitHub Actions).
    val uploadKeystore = providers.environmentVariable("JOGATINA_KEYSTORE").orNull
    val uploadStorePassword = providers.environmentVariable("JOGATINA_KEYSTORE_PASSWORD").orNull
    val uploadKeyAlias = providers.environmentVariable("JOGATINA_KEY_ALIAS").orNull
    val uploadKeyPassword = providers.environmentVariable("JOGATINA_KEY_PASSWORD").orNull
    signingConfigs {
        if (uploadKeystore != null && uploadStorePassword != null && uploadKeyAlias != null && uploadKeyPassword != null) {
            create("upload") {
                storeFile = file(uploadKeystore)
                storePassword = uploadStorePassword
                keyAlias = uploadKeyAlias
                keyPassword = uploadKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Sem a chave de upload (build local), assina com a chave de debug para instalação manual.
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // Testes de tela usam a Activity de teste que só existe na variante debug.
            if (test.name.contains("Release")) test.filter.excludeTestsMatching("*ScreenshotTest")
            test.filter.isFailOnNoMatchingTests = false
            // Opcional: espelho do Maven para o Robolectric baixar o android-all (ex.: em CI com limite de taxa).
            providers.gradleProperty("robolectricRepoUrl").orNull?.let {
                test.systemProperty("robolectric.dependency.repo.url", it)
            }
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":domain"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
