# Test plugins

Small plugins to test changes on a real server. They aren't part of regular builds or releases.

```
./gradlew runServer-26.3 -PtestPlugin=MoveEventTest5072
```

This starts a server with PlotSquared, FAWE and the test plugin. The server is located in `build/test-server` and is reset on
every start, with a new plot world called `plotworld`. The commands to run and the expected results are listed in the `README.md`
of each test plugin.

## Running the server

The `runServer-<version>` tasks use the [run-paper](https://github.com/jpenilla/run-task) Gradle plugin, which downloads and starts
Paper. Run `./gradlew tasks --group "run paper"` to list the available versions.

- Type commands directly into the terminal the task runs in, without a leading slash. Use `stop` to stop the server.
- Join `localhost` to test something as a player. Run `op <name>` in the terminal first, if you need permissions.
- Without `-PtestPlugin`, the server starts with PlotSquared and FAWE only. It's located in `run-<version>` and isn't reset.

### Additional plugins

LuckPerms, Vault, EssentialsX and WorldEdit can be added with `-PextraPlugins`, with or without a test plugin:

```
./gradlew runServer-26.3 -PextraPlugins=luckperms,vault,essentialsx
```

`worldedit` replaces FAWE, to test changes with WorldEdit only. The versions are defined in the `build.gradle.kts` of the root
project and updated by Renovate.

## Overview

| Test plugin | What is tested |
|---|---|
| [CondenseTest5071](CondenseTest5071/README.md) | `/plot condense` only moves plots outside of the radius and keeps their content |
| [MoveEventTest5072](MoveEventTest5072/README.md) | `/plot condense` calls the plot move events and respects their result |
| [EntityMoveTest5073](EntityMoveTest5073/README.md) | Entities are kept when moving, swapping and copying plots with WorldEdit |
| [HomeTest4348](HomeTest4348/README.md) | Plot homes in the corner of a plot and the default home of owners |

## What to test

- Run the test plugin on the lowest and highest version in `supportedVersions` of the root `build.gradle.kts`.
- If the change moves, copies or clears blocks or entities, also run it with `-PextraPlugins=worldedit`, as FAWE and WorldEdit can
  behave differently.

## When to use a test plugin

Use a JUnit test if the code can be tested without a server, as those run on every build. Test plugins are for everything else,
for example:

- Changes to blocks, entities, chunks or worlds
- Events and API calls used by other plugins
- Anything that requires a player or console commands

## Adding a test plugin

1. Create `<Name>/<Name>.java` without a package. The class has to extend `JavaPlugin`. The name ends with the number of the pull
   request it was added for, such as `CondenseTest5071`. If there is no pull request yet, use the number of the issue or add it
   once the pull request is open.
2. Handle the `pstest` command in `onCommand`. The `plugin.yml` is shared by all test plugins and doesn't have to be changed.
   If possible, let the plugin check the outcome itself and log the result as described in [Running on GitHub](#running-on-github).
3. Add a `README.md` next to it, with what is tested, the commands to run and the expected results. Add it to the overview above as well.
4. Run `./gradlew :test-plugins:spotlessApply -PtestPlugin=<Name>` to add the license header.

### IntelliJ IDEA

All test plugins are part of the project in IntelliJ, so completion, imports and error highlighting work as usual:

1. Run `./gradlew :plotsquared-bukkit:shadowJar` once, as test plugins use the built PlotSquared jar. Run it again after API changes.
2. Reload the Gradle project. This is also required after adding a new test plugin.

`-PtestPlugin` is still required to run a test plugin on a server.

## Should it be committed?

- **Useful again later**, for example to test a feature that is likely to change again: Commit it with the pull request. It stays
  in the repository after merging.
- **Only useful for a single pull request**: Don't commit it. Add the source code, commands and expected results to the pull request
  description instead. Reviewers can copy it into a new folder to run it.

Pull requests compile all test plugins, but don't run them. Update them if an API change breaks one, or remove those that are no
longer useful. Run `./gradlew :test-plugins:build -PallTestPlugins` to check them locally.

## Running on GitHub

The `Run test plugins` workflow runs the test plugins on the lowest and highest supported version. Add the `run-test-plugins` label
to a pull request to test it, or start the workflow manually to test a branch. Remove the label and add it again to test new commits.

A test plugin can run there if `pstest plotworld` runs the whole test and logs `Result: <amount> checked, <amount> failed` at the end.
Add its name to the list in `.github/workflows/run-test-plugins.yml`. Tests that need a player can only be run by hand.
