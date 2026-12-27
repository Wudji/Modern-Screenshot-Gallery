import org.gradle.jvm.tasks.Jar

plugins {
    id("net.fabricmc.fabric-loom-remap")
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
val fabricLoaderVersion = property("deps.fabric_loader") as String
val fabricApiVersion = property("deps.fabric_api") as String
val fcapVersion = property("deps.fcap") as String
val fcapRange = property("deps.fcap_range") as String
val modmenuVersion = property("deps.modmenu") as String
val javaVersion = (property("java.version") as String).toInt()

group = modGroup
version = "$modVersion+$minecraftVersion-fabric"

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

repositories {
    maven("https://raw.githubusercontent.com/Fuzss/modresources/main/maven/") {
        content { includeGroup("fuzs.forgeconfigapiport") }
    }
    maven("https://maven.terraformersmc.com/releases/") {
        content { includeGroup("com.terraformersmc") }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
    modImplementation("fuzs.forgeconfigapiport:forgeconfigapiport-fabric:$fcapVersion")
    modCompileOnly("com.terraformersmc:modmenu:$modmenuVersion") { isTransitive = false }

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

loom {
    runConfigs.named("client") {
        ideConfigGenerated(true)
        runDir("run")
    }
}

tasks.processResources {
    from(rootProject.file("LICENSE"))
    exclude("META-INF/neoforge.mods.toml", "META-INF/mods.toml")

    val props = mapOf(
        "mod_id" to modId,
        "mod_name" to modName,
        "mod_version" to modVersion,
        "mod_description" to modDescription,
        "mod_license" to modLicense,
        "mod_authors" to modAuthors,
        "minecraft_range" to minecraftRange,
        "fabric_loader" to fabricLoaderVersion,
        "fcap_range" to fcapRange,
        "java_version" to javaVersion.toString(),
        "mixin_refmap" to ""
    )

    inputs.properties(props)

    filesMatching(listOf("fabric.mod.json", "modern_screenshot_gallery.mixins.json")) {
        expand(props)
    }
}

tasks.register<Copy>("buildAndCollect") {
    group = "build"
    description = "Builds the remapped Fabric jar and collects it into root build/libs."
    dependsOn(tasks.named("build"))
    from(tasks.named<Jar>("remapJar").flatMap { it.archiveFile })
    into(rootProject.layout.buildDirectory.dir("libs/$modVersion"))
}
