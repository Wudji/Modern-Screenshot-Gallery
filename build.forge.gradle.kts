import org.gradle.jvm.tasks.Jar

plugins {
    id("net.neoforged.moddev.legacyforge")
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
val forgeVersion = property("deps.forge") as String
val forgeRange = property("deps.forge_range") as String
val javaVersion = (property("java.version") as String).toInt()

group = modGroup
version = "$modVersion+$minecraftVersion-forge"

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

mixin {
    add(sourceSets.main.get(), "modern_screenshot_gallery.refmap.json")
    config("modern_screenshot_gallery.mixins.json")
}

legacyForge {
    version = forgeVersion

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

dependencies {
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")

    testRuntimeOnly("com.google.code.gson:gson:2.10.1")
    testRuntimeOnly("org.slf4j:slf4j-api:2.0.7")
    testImplementation("org.joml:joml:1.10.5")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    manifest {
        attributes(mapOf("MixinConfigs" to "modern_screenshot_gallery.mixins.json"))
    }
}

tasks.processResources {
    from(rootProject.file("LICENSE"))
    from(rootProject.file("src/forge/resources"))
    exclude("fabric.mod.json", "META-INF/neoforge.mods.toml")

    val props = mapOf(
        "mod_id" to modId,
        "mod_name" to modName,
        "mod_version" to modVersion,
        "mod_description" to modDescription,
        "mod_license" to modLicense,
        "mod_authors" to modAuthors,
        "minecraft_range" to minecraftRange,
        "forge_range" to forgeRange,
        "java_version" to javaVersion.toString(),
        "mixin_refmap" to "  \"refmap\": \"modern_screenshot_gallery.refmap.json\",\n"
    )

    inputs.properties(props)

    filesMatching(listOf("META-INF/mods.toml", "modern_screenshot_gallery.mixins.json")) {
        expand(props)
    }
}

tasks.register<Copy>("buildAndCollect") {
    group = "build"
    description = "Builds the reobfuscated Forge jar and collects it into root build/libs."
    dependsOn(tasks.named("build"))
    from(tasks.named<Jar>("reobfJar").flatMap { it.archiveFile })
    into(rootProject.layout.buildDirectory.dir("libs/$modVersion"))
}
