import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.roborazzi)
}

val sharedDir = rootProject.projectDir.resolve("../shared")

// shared/db/001_*.sql 是初始 schema，之後的 NNN_*.sql 是 migration；轉成 SQLDelight 要的檔名（照 Cacao）
val syncSharedSchema by tasks.registering(Sync::class) {
    from(sharedDir.resolve("db")) {
        include("*.sql")
        rename { name ->
            val number = name.substringBefore("_").toInt()
            if (number == 1) "Schema.sq" else "${number - 1}.sqm"
        }
    }
    into(layout.buildDirectory.dir("generated/sharedSchema/com/ruru/dandori/db"))
}

android {
    namespace = "com.ruru.dandori"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ruru.dandori"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    // 上傳金鑰放 repo 外，路徑與密碼寫在本機 keystore.properties（不進 git）
    val keystoreFile = rootProject.file("keystore.properties")
    signingConfigs {
        if (keystoreFile.exists()) {
            val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
            create("upload") {
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // 還沒有上傳金鑰時用 debug 金鑰簽，只供本機測 R8 版本，不能上架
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

    packaging {
        resources {
            excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("dandori.sharedDir", sharedDir.absolutePath)
            it.maxHeapSize = "1g"
            it.maxParallelForks = 1
        }
    }
}

kotlin {
    jvmToolchain(17)
}

sqldelight {
    databases {
        create("DandoriDatabase") {
            packageName.set("com.ruru.dandori.db")
            srcDirs.setFrom(
                "src/main/sqldelight",
                layout.buildDirectory.dir("generated/sharedSchema"),
            )
        }
    }
}

tasks.matching { it.name.startsWith("generate") && it.name.contains("DandoriDatabase") }.configureEach {
    dependsOn(syncSharedSchema)
}
tasks.matching { it.name.startsWith("verify") && it.name.contains("DandoriDatabase") }.configureEach {
    dependsOn(syncSharedSchema)
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.appcompat)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.sqldelight.android)
    implementation(libs.bouncycastle)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.sqldelight.jvm)
    testImplementation(libs.serialization.json)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.rule)
    debugImplementation(libs.compose.ui.test.manifest)
}
