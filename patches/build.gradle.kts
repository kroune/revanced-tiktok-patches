group = "app.revanced"

patches {
    about {
        name = "Kroune TikTok Patches"
        description = "TikTok 48.1.3 fixes and upstream ReVanced patches"
        source = "https://github.com/kroune/revanced-tiktok-patches"
        author = "kroune and ReVanced"
        contact = "https://github.com/kroune/revanced-tiktok-patches/issues"
        website = "https://github.com/kroune/revanced-tiktok-patches"
        license = "GNU General Public License v3.0"
    }
}

dependencies {
    // Required due to smali, or build fails. Can be removed once smali is bumped.
    implementation(libs.guava)

    implementation(libs.apksig)

    // Android API stubs defined here.
    compileOnly(project(":patches:stub"))
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-Xexplicit-backing-fields",
            "-Xcontext-parameters"
        )
    }
}

publishing {
    repositories {
        maven {
            name = "githubPackages"
            url = uri("https://maven.pkg.github.com/revanced/revanced-patches")
            credentials(PasswordCredentials::class)
        }
    }
}

apply(from = "strings-processing.gradle.kts")
