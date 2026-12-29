import com.diffplug.gradle.spotless.SpotlessPlugin
import com.github.jengelman.gradle.plugins.shadow.ShadowPlugin
import groovy.json.JsonSlurper
import xyz.jpenilla.runpaper.task.RunServer
import xyz.jpenilla.runtask.pluginsapi.DownloadPluginsSpec

plugins {
    java
    `java-library`
    signing

    alias(libs.plugins.shadow)
    alias(libs.plugins.spotless)
    alias(libs.plugins.publish)

    eclipse
    idea

    alias(libs.plugins.runPaper)
}

group = "com.intellectualsites.plotsquared"
version = "7.7.1-SNAPSHOT"

if (!File("$rootDir/.git").exists()) {
    logger.lifecycle("""
    **************************************************************************************
    You need to fork and clone this repository! Don't download a .zip file.
    If you need assistance, consult the GitHub docs: https://docs.github.com/get-started/quickstart/fork-a-repo
    **************************************************************************************
    """.trimIndent()
    ).also { kotlin.system.exitProcess(1) }
}

subprojects {
    group = rootProject.group
    version = rootProject.version

    repositories {
        mavenCentral()

        maven {
            name = "Jitpack"
            url = uri("https://jitpack.io")
            content {
                includeModule("com.github.MilkBowl", "VaultAPI")
            }
        }

        maven {
            name = "EngineHub"
            url = uri("https://maven.enginehub.org/repo/")
        }
    }

    apply {
        plugin<JavaPlugin>()
        plugin<JavaLibraryPlugin>()
        plugin<ShadowPlugin>()
        plugin<SpotlessPlugin>()

        plugin<EclipsePlugin>()
        plugin<IdeaPlugin>()
    }

    dependencies {
        // Tests
        testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
        testRuntimeOnly("org.junit.platform:junit-platform-launcher:6.1.3")
    }

    plugins.withId("java") {
        the<JavaPluginExtension>().toolchain {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
    }

    tasks.compileJava.configure {
        options.release.set(17)
    }

    configurations.matching { it.name != "signatures" }.configureEach {
        attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 21)
    }

    spotless {
        java {
            licenseHeaderFile(rootProject.file("HEADER.txt"))
            target("**/*.java")
            endWithNewline()
            trimTrailingWhitespace()
            removeUnusedImports()
        }
    }

    afterEvaluate {
        val javaComponent = components["java"] as AdhocComponentWithVariants
        configurations.findByName("shadowRuntimeElements")?.let { shadowRuntimeElements ->
            javaComponent.withVariantsFromConfiguration(shadowRuntimeElements) {
                skip()
            }
        } ?: run {
            logger.warn("Configuration 'shadowRuntimeElements' does not exist.")
        }
    }
}

configure(subprojects.filter { it.name != "test-plugins" }) {
    apply {
        plugin<com.vanniktech.maven.publish.MavenPublishPlugin>()
        plugin<SigningPlugin>()
    }

    signing {
        if (!project.hasProperty("skip.signing") && !version.toString().endsWith("-SNAPSHOT")) {
            useInMemoryPgpKeys(
                    project.findProperty("signingKey") as? String,
                    project.findProperty("signingPassword") as? String
            )
            signing.isRequired
            sign(publishing.publications)
        }
    }

    mavenPublishing {
        coordinates(
            groupId = "$group",
            artifactId = project.name,
            version = "${project.version}",
        )

        pom {
            name.set(project.name)
            description.set("PlotSquared, a land and world management plugin for Minecraft.")
            url.set("https://github.com/IntellectualSites/PlotSquared")

            licenses {
                license {
                    name.set("GNU General Public License, Version 3.0")
                    url.set("https://www.gnu.org/licenses/gpl-3.0.html")
                    distribution.set("repo")
                }
            }

            developers {
                developer {
                    id.set("Sauilitired")
                    name.set("Alexander Söderberg")
                    organization.set("IntellectualSites")
                    organizationUrl.set("https://github.com/IntellectualSites")
                }
                developer {
                    id.set("NotMyFault")
                    name.set("Alexander Brandes")
                    organization.set("IntellectualSites")
                    organizationUrl.set("https://github.com/IntellectualSites")
                    email.set("contact(at)notmyfault.dev")
                }
                developer {
                    id.set("SirYwell")
                    name.set("Hannes Greule")
                    organization.set("IntellectualSites")
                    organizationUrl.set("https://github.com/IntellectualSites")
                }
                developer {
                    id.set("dordsor21")
                    name.set("dordsor21")
                    organization.set("IntellectualSites")
                    organizationUrl.set("https://github.com/IntellectualSites")
                }
            }

            scm {
                url.set("https://github.com/IntellectualSites/PlotSquared")
                connection.set("scm:git:https://github.com/IntellectualSites/PlotSquared.git")
                developerConnection.set("scm:git:git@github.com:IntellectualSites/PlotSquared.git")
                tag.set("${project.version}")
            }

            issueManagement {
                system.set("GitHub")
                url.set("https://github.com/IntellectualSites/PlotSquared/issues")
            }

            publishToMavenCentral()
        }
    }
}

subprojects {
    tasks {

        compileJava {
            options.compilerArgs.add("-parameters")
            options.encoding = "UTF-8"
        }

        shadowJar {
            this.archiveClassifier.set(null as String?)
            this.archiveFileName.set("${project.name}-${project.version}.${this.archiveExtension.getOrElse("jar")}")
        }

        named("build") {
            dependsOn(named("shadowJar"))
        }
        test {
            useJUnitPlatform()
        }

        // Links specific to a module are added in its own build script
        javadoc {
            val opt = options as StandardJavadocDocletOptions
            opt.links("https://jd.advntr.dev/api/" + libs.adventureApi.get().versionConstraint.toString())
            opt.links("https://google.github.io/guice/api-docs/" + libs.guice.get().versionConstraint.toString() + "/javadoc/")
            opt.links("https://guava.dev/releases/" + libs.guava.get().versionConstraint.toString() + "/api/docs/")
            opt.links("https://checkerframework.org/api/")
            opt.isLinkSource = true
            opt.bottom(rootProject.file("javadocfooter.html").readText())
            opt.isUse = true
            opt.encoding("UTF-8")
            opt.keyWords()
            // The order defines where the tags are shown, keep the API notes above the parameters
            opt.tags("apiNote:a:API Note:", "param", "return", "throws", "since", "see")
            opt.addStringOption("-since", if (version.toString().endsWith("-SNAPSHOT")) "TODO" else version.toString())
            opt.noTimestamp()
        }

        withType<AbstractArchiveTask>().configureEach {
            isPreserveFileTimestamps = false
            isReproducibleFileOrder = true
        }
    }
}

tasks.getByName<Jar>("jar") {
    enabled = false
}

val testPlugin = providers.gradleProperty("testPlugin").orNull

// Additional plugins to download onto the server, for example -PextraPlugins=luckperms,vault
val availablePlugins = mapOf<String, DownloadPluginsSpec.() -> Unit>(
        "luckperms" to { modrinth("luckperms", "v5.5.95-bukkit") },
        "vault" to { github("MilkBowl", "Vault", "1.7.3", "Vault.jar") },
        "essentialsx" to { github("EssentialsX", "Essentials", "2.22.1", "EssentialsX-2.22.1.jar") },
        // Replaces FAWE. Not from Modrinth, as the Fabric version has the same version number there
        "worldedit" to { hangar("WorldEdit", "7.4.6") }
)
val extraPluginNames = providers.gradleProperty("extraPlugins").orNull.orEmpty()
        .split(",")
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .distinct()
val extraPlugins = extraPluginNames
        .map { requireNotNull(availablePlugins[it]) { "Unknown plugin '$it', available: ${availablePlugins.keys.joinToString()}" } }

// Update the versions in .github/workflows/run-test-plugins.yml as well, if the lowest or highest one changes
val supportedVersions = listOf("1.21.11", "26.1.2", "26.2", "26.3")
tasks {
    val latestFaweArtifact by lazy {
        val lastSuccessfulBuildUrl = uri("https://ci.athion.net/job/FastAsyncWorldEdit/lastSuccessfulBuild/api/json").toURL()
        ((JsonSlurper().parse(lastSuccessfulBuildUrl) as Map<*, *>)["artifacts"] as List<*>)
                .map { it as Map<*, *> }
                .map { it["fileName"] as String }
                .first { it.contains("Paper") }
    }

    supportedVersions.forEach { version ->
        register<RunServer>("runServer-$version") {
            description = "Run a Paper server version $version."
            minecraftVersion(version)
            pluginJars(project.files(
                project(":plotsquared-bukkit").tasks.named<Jar>("shadowJar")
                .map { it.archiveFile }
            ))
            jvmArgs("-DPaper.IgnoreJavaVersion=true", "-Dcom.mojang.eula.agree=true")
            downloadPlugins {
                if ("worldedit" !in extraPluginNames) {
                    url("https://ci.athion.net/job/FastAsyncWorldEdit/lastSuccessfulBuild/artifact/artifacts/$latestFaweArtifact")
                }
                extraPlugins.forEach { it() }
            }
            group = "run paper"
            javaLauncher.set(project.javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(25))
            })
            if (testPlugin == null) {
                runDirectory.set(file("run-$version"))
            } else {
                val testDirectory = layout.buildDirectory.dir("test-server/$version").get().asFile
                runDirectory.set(testDirectory)
                pluginJars(project.files(project(":test-plugins").tasks.named<Jar>("jar").map { it.archiveFile }))
                doFirst {
                    testDirectory.listFiles()
                            ?.filter { it.name !in setOf("cache", "libraries", "versions") }
                            ?.forEach { it.deleteRecursively() }
                    testDirectory.mkdirs()
                    testDirectory.resolve("server.properties").writeText("level-name=plotworld\n")
                    testDirectory.resolve("bukkit.yml").writeText("worlds:\n  plotworld:\n    generator: PlotSquared\n")
                }
            }
        }
    }
}
