plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.4.1-fabric" /* [SC] DO NOT EDIT */

stonecutter parameters {
    val loader = node.metadata.project.substringAfterLast('-')
    constants.match(loader, "fabric", "neoforge", "forge")
    constants["unobfuscated"] = eval(current.version, ">=26.1")
}

tasks.register("buildAll") {
    group = "build"
    description = "Builds and collects jars for all configured versions and loaders."
    dependsOn(subprojects.map { ":${it.name}:buildAndCollect" })
}
