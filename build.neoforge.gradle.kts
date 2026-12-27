import org.gradle.jvm.tasks.Jar

plugins {
    id("net.neoforged.moddev")
    id("java")
}

val modId = property("mod.id") as String
val modName = property("mod.name") as String
val modVersion = property("mod.version") as String
val modGroup = property("mod.group") as String
val modArchivesName = property("mod.archives_name") as String
val modLicense = property("mod.license") as String
val modDescription = property("mod.description") as String
val modAuthors = property("mod.authors") as String

val minecraftVersion = property("deps.minecraft") as String
val minecraftRange = property("deps.minecraft_range") as String
val neoforgeVersion = property("deps.neoforge") as String
val neoforgeRange = property("deps.neoforge_range") as String
val fcapVersion = property("deps.fcap") as String
val fcapRange = property("deps.fcap_range") as String
val javaVersion = (property("java.version") as String).toInt()

group = modGroup
version = "$modVersion+$minecraftVersion-neoforge"

base {
    archivesName.set(modArchivesName)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(javaVersion))
    }
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(javaVersion)
}

neoForge {
    version = neoforgeVersion

    runs {
        register("client") {
            client()
            gameDirectory.set(layout.projectDirectory.dir("run"))
        }
    }

    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }
}

repositories {
    maven("https://raw.githubusercontent.com/Fuzss/modresources/main/maven/") {
        content { includeGroup("fuzs.forgeconfigapiport") }
    }
}

dependencies {
    implementation("fuzs.forgeconfigapiport:forgeconfigapiport-neoforge:$fcapVersion")
    testRuntimeOnly("com.google.code.gson:gson:2.13.2")
    testRuntimeOnly("org.slf4j:slf4j-api:2.0.17")
    testImplementation("org.joml:joml:1.10.9")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    from(rootProject.file("LICENSE"))
    exclude("fabric.mod.json", "META-INF/mods.toml")

    val props = mapOf(
        "mod_id" to modId,
        "mod_name" to modName,
        "mod_version" to modVersion,
        "mod_description" to modDescription,
        "mod_license" to modLicense,
        "mod_authors" to modAuthors,
        "minecraft_range" to minecraftRange,
        "neoforge_range" to neoforgeRange,
        "fcap_range" to fcapRange,
        "java_version" to javaVersion.toString(),
        "mixin_refmap" to ""
    )

    inputs.properties(props)

    filesMatching(listOf("META-INF/neoforge.mods.toml", "modern_screenshot_gallery.mixins.json")) {
        expand(props)
    }
}

tasks.register<Copy>("buildAndCollect") {
    group = "build"
    description = "Builds the NeoForge jar and collects it into root build/libs."
    dependsOn(tasks.named("build"))
    from(tasks.named<Jar>("jar").flatMap { it.archiveFile })
    into(rootProject.layout.buildDirectory.dir("libs/$modVersion"))
}
