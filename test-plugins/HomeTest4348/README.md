# HomeTest4348

Tests that a plot home on the north-west corner block is used, and that owners without a home are sent to `home.default` instead of
`home.nonmembers`.
Added for [#4348](https://github.com/IntellectualSites/PlotSquared/pull/4348).

```
./gradlew runServer-26.3 -PtestPlugin=HomeTest4348
```

Run the command from the console:

```
pstest plotworld
```

Expected result: `Result: 22 checked, 0 failed`.

To test the commands, join the server and stand on the north-west corner block of your plot, which has the lowest x and z:

| Command | Expected result |
|---|---|
| `/plot sethome`, walk away, `/plot home` | Teleported to the corner |
| `/plot sethome none`, `/plot home` | Teleported to the default home |
