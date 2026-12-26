pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
        maven("https://maven.minecraftforge.net/") { name = "MinecraftForge" }
        maven("https://maven.kikugie.dev/releases") { name = "Stonecutter Releases" }
        maven("https://maven.kikugie.dev/snapshots") { name = "Stonecutter Snapshots" }
    }
    plugins {
        id("net.fabricmc.fabric-loom") version "1.20.2"
        id("net.fabricmc.fabric-loom-remap") version "1.20.2"
        id("net.neoforged.moddev") version "2.0.151"
        id("net.neoforged.moddev.legacyforge") version "2.0.151"
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10.1"
}

stonecutter {
    create(rootProject) {
        fun isUnobfuscated(mcVersion: String): Boolean =
            mcVersion.substringBefore('.').toIntOrNull()?.let { it >= 26 } == true

        fun match(mcVersion: String, vararg loaders: String) {
            for (loader in loaders) {
                val script = when {
                    loader == "fabric" && !isUnobfuscated(mcVersion) -> "build.fabric-remap.gradle.kts"
                    else -> "build.$loader.gradle.kts"
                }
                version("$mcVersion-$loader", mcVersion).buildscript(script)
            }
        }

        match("26.4.1", "fabric", "neoforge")
        match("26.1.2", "fabric", "neoforge")
        match("1.21.11", "fabric", "neoforge")
        match("1.21.1", "fabric", "neoforge")
        match("1.20.1", "fabric", "forge")
        vcsVersion = "26.4.1-fabric"
    }
}

rootProject.name = "modern-screenshot-gallery"
