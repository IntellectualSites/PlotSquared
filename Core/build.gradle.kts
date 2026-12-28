import groovy.json.JsonSlurper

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
    }

    register("syncTranslations") {
        group = "translations"
        description = "Updates the keys in all translations to match messages_en.json."
        val root = rootDir
        doLast {
            val englishPath = "Core/src/main/resources/lang/messages_en.json"

            fun git(vararg args: String): String? {
                val process = ProcessBuilder("git", *args).directory(root)
                        .redirectError(ProcessBuilder.Redirect.DISCARD).start()
                val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                return output.takeIf { process.waitFor() == 0 }
            }

            fun parse(json: String) = (JsonSlurper().parseText(json) as Map<*, *>)
                    .entries.associate { it.key as String to it.value as String }

            fun quote(text: String) = text.map {
                when {
                    it == '"' || it == '\\' -> "\\$it"
                    it == '\n' -> "\\n"
                    it < ' ' -> "\\u%04x".format(it.code)
                    else -> it.toString()
                }
            }.joinToString("", "\"", "\"")

            // The state before the current changes, used to find English messages that were changed
            val base = git("merge-base", "HEAD", "origin/main")?.trim() ?: "HEAD"
            fun before(revision: String, path: String) = git("show", "$revision:$path")?.let(::parse).orEmpty()

            val english = parse(root.resolve(englishPath).readText())
            val englishBefore = listOf(base, "HEAD").map { it to before(it, englishPath) }

            root.resolve("translations").listFiles { file -> file.extension == "json" }!!.sorted().forEach { file ->
                val old = parse(file.readText())
                val oldBefore = englishBefore.associate { (revision, _) ->
                    revision to before(revision, "translations/${file.name}")
                }
                val reset = english.keys.filter { key ->
                    key in old && old[key] != english[key] && englishBefore.any { (revision, messages) ->
                        // Keep translations that were updated together with the English message
                        key in messages && messages[key] != english[key] && oldBefore.getValue(revision)[key] == old[key]
                    }
                }
                val new = english.mapValues { (key, message) -> if (key in reset) message else old[key] ?: message }
                file.writeText(new.entries.joinToString(",\n", "{\n", "\n}\n") { "  ${quote(it.key)}: ${quote(it.value)}" })

                val untranslated = english.keys.filter { new[it] == english[it] }
                logger.lifecycle("${file.name}: ${(english.keys - old.keys).size} added, ${(old.keys - english.keys).size} removed, " +
                        "${reset.size} reset, ${untranslated.size} same as English")
                reset.forEach { logger.lifecycle("  reset, the English message changed: $it") }
                untranslated.forEach { logger.info("  same as English: $it") }
            }
        }
    }

    javadoc {
        val opt = options as StandardJavadocDocletOptions
        opt.links("https://docs.enginehub.org/javadoc/com.sk89q.worldedit/worldedit-core/" + libs.worldeditCore.get().versionConstraint.toString())
        opt.links("https://jd.advntr.dev/text-minimessage/" + libs.adventureApi.get().versionConstraint.toString())
    }
}
