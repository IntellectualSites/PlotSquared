apply(from = rootProject.file("gradle/translations.gradle.kts"))

dependencies {
    // Expected everywhere.
    compileOnlyApi(libs.checkerqual)
    compileOnlyApi(libs.jetbrainsAnnotations)

    // Minecraft expectations
    compileOnlyApi(libs.gson)
    compileOnly(libs.guava)

    // Platform expectations
    compileOnlyApi(libs.snakeyaml)

    // Adventure
    api(libs.adventureApi)
    api(libs.adventureMiniMessage)

    // Guice
    api(libs.guice) {
        exclude(group = "com.google.guava")
    }
    api(libs.guiceassistedinject) {
        exclude("com.google.inject", "guice")
    }
    api(libs.spotbugs)

    // Plugins
    compileOnly(libs.worldeditCore) {
        exclude(group = "bukkit-classloader-check")
        exclude(group = "mockito-core")
        exclude(group = "dummypermscompat")
    }
    testImplementation(libs.worldeditCore)
    compileOnly(libs.faweBukkit) { isTransitive = false }
    testImplementation(libs.faweCore) { isTransitive = false }

    // Logging
    compileOnlyApi(libs.log4j)

    // Other libraries
    api(libs.prtree)
    api(libs.aopalliance)
    api(libs.cloudServices)
    api(libs.arkitektonika)
    api(libs.paster)
}

fun gitOutput(vararg args: String): String =
    providers.exec {
        commandLine("git", *args)
        workingDir = rootDir
    }.standardOutput.asText.get().trim()

tasks.processResources {
    val properties = mapOf(
            "version" to project.version.toString(),
            "commit" to gitOutput("rev-parse", "--short=7", "HEAD")
    )
    inputs.properties(properties)
    filesMatching("plugin.properties") {
        expand(properties)
    }

    from(rootProject.file("LICENSE"))
}

tasks {
    test {
        inputs.dir(rootProject.file("translations")) // checked by TranslationsTest
        inputs.dir(rootProject.file("Bukkit/src/main/java")) // checked by CaptionKeysTest
    }

    javadoc {
        val opt = options as StandardJavadocDocletOptions
        opt.links("https://docs.enginehub.org/javadoc/com.sk89q.worldedit/worldedit-core/" + libs.worldeditCore.get().versionConstraint.toString())
        opt.links("https://jd.advntr.dev/text-minimessage/" + libs.adventureApi.get().versionConstraint.toString())
    }
}
