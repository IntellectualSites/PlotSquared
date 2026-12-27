// Not set in IntelliJ, where all test plugins are compiled together
val testPlugin = providers.gradleProperty("testPlugin").orNull

require(testPlugin == null || file("$testPlugin/$testPlugin.java").isFile) {
    "test-plugins/$testPlugin/$testPlugin.java does not exist"
}

val sourceDirectories = if (testPlugin != null) {
    listOf(file(testPlugin))
} else {
    projectDir.listFiles().orEmpty().filter { it.resolve("${it.name}.java").isFile }.sorted()
}

// Required with configuration on demand, as the shadowJar task is used below
evaluationDependsOn(":plotsquared-bukkit")

repositories {
    maven {
        name = "PaperMC"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
}

dependencies {
    compileOnly(libs.paper)
    // The shaded jar, as some libraries are relocated at runtime
    compileOnly(files(rootProject.project(":plotsquared-bukkit").tasks.named<Jar>("shadowJar").map { it.archiveFile }))
}

sourceSets.main {
    java.setSrcDirs(sourceDirectories)
    java.include("**/*.java")
}

tasks {
    compileJava {
        options.release.set(21)
        // Writes to the same file as the shadowJar task
        mustRunAfter(":plotsquared-bukkit:jar")
    }

    processResources {
        val properties = mapOf("name" to (testPlugin ?: project.name))
        inputs.properties(properties)
        from("plugin.yml") {
            expand(properties)
        }
    }

    jar {
        archiveFileName.set("${testPlugin ?: project.name}.jar")
    }
}
