# CondenseTest5071

Tests that `/plot condense` only moves plots outside of the radius, and that their content, entities and merges are kept.
Added for [#5071](https://github.com/IntellectualSites/PlotSquared/pull/5071).

```
./gradlew runServer-26.3 -PtestPlugin=CondenseTest5071
```

Run the commands from the console and wait for the message in between:

```
pstest claim plotworld 12 12 1
(wait for "Claimed 27 plots")
pstest build plotworld
(wait for "Build done")
plot condense plotworld start 4
(wait for "Task complete" and a few more seconds)
pstest check plotworld 4
```

The arguments of `claim` are the amount of bases, the range and the seed. The argument of `check` is the radius used for condense.

Expected result: `check` reports `0 failed`.

With `-PextraPlugins=worldedit`, moved plots are currently reported with a `wrong amount of entities`, as entities are lost when
moving plots without FAWE.
