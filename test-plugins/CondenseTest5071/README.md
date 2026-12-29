# CondenseTest5071

Tests that `/plot condense` only moves plots outside of the radius, and that their content, entities and merges are kept.
Added for [#5071](https://github.com/IntellectualSites/PlotSquared/pull/5071).

```
./gradlew runServer-26.3 -PtestPlugin=CondenseTest5071
```

Run the command from the console:

```
pstest plotworld
```

It claims plots at random locations, builds on them, runs `/plot condense` with a radius of 4 and checks the plots afterwards. Add a
number to the command to use other locations, for example `pstest plotworld 2`. Restart the server before running it again.

Expected result: `Result: 12 checked, 0 failed`.
