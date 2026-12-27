# MoveEventTest5072

Tests that `/plot condense` calls `PlotMoveEvent` and `PostPlotMoveEvent`, and respects changes made by other plugins.
Added for [#5072](https://github.com/IntellectualSites/PlotSquared/pull/5072).

```
./gradlew runServer-26.3 -PtestPlugin=MoveEventTest5072
```

Run the commands from the console:

```
pstest plotworld
plot condense plotworld start 4
```

| Plot | What the plugin does | Expected result |
|---|---|---|
| `10;0`, `10;10` (merged) | Nothing | Moved |
| `12;0`, `13;10` (merged) | Cancels the move | Skipped |
| `14;0`, `16;10` (merged) | Changes the destination to a free plot | Moved to `3;3` and `-3;-3` |
| `16;0` | Changes the destination to a plot outside the radius | Skipped |
| `18;0` | Claims the destination | Skipped |
| `20;0` | Throws an exception | Moved, exception is logged |
