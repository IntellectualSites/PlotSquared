# EntityMoveTest5073

Tests that entities are kept at the right place when moving, swapping and copying plots with WorldEdit.
Added for [#5073](https://github.com/IntellectualSites/PlotSquared/pull/5073).

```
./gradlew runServer-26.3 -PtestPlugin=EntityMoveTest5073 -PextraPlugins=worldedit
```

Run the command from the console:

```
pstest plotworld
```

Restart the server before running it again.

Expected result: `Result: 6 checked, 0 failed`.

It currently has no result with FAWE, which throws an exception when copying the entities.
