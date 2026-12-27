rootProject.name = "PlotSquared"

include("Core", "Bukkit")

project(":Core").name = "plotsquared-core"
project(":Bukkit").name = "plotsquared-bukkit"

if (providers.gradleProperty("testPlugin").isPresent
        || providers.gradleProperty("allTestPlugins").isPresent
        || providers.systemProperty("idea.active").orNull.toBoolean()) {
    include("test-plugins")
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
