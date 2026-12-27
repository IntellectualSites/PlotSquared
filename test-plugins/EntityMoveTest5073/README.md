# EntityMoveTest5073

Tests that entities are kept at the right place when moving, swapping and copying plots with WorldEdit.
Added for [#5073](https://github.com/IntellectualSites/PlotSquared/pull/5073).

```
./gradlew runServer-26.3 -PtestPlugin=EntityMoveTest5073 -PextraPlugins=worldedit
```

Run the commands from the console and wait for the messages in between:

```
pstest build plotworld
(wait for "Build done")
pstest run plotworld
(wait for "Move done", "Swap done" and a few more seconds)
pstest check plotworld
```

Expected result: all 6 lines of `check` say `correct`.
