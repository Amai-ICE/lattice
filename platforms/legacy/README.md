# Legacy AE2 development probes

These builds exercise the shared return-accounting adapter on the two legacy
AE2 implementations. The probe mod ID is `ae2latticelegacyprobe`. The probe
artifacts stay outside release collection.

| Build | Toolchain | Dependencies |
|---|---|---|
| `forge` | Gradle 7.3.3, Java 17 Gradle JVM, Java 8 game toolchain | Forge 36.2.34, ForgeGradle 5.1.77, AE2 8.4.7, MixinExtras 0.5.3 |
| `cleanroom` | Gradle 9.8.1 and Java 25 | Cleanroom 0.7.14-alpha, CleanroomGradle 0.22.0, AE2UEL 0.56.5 development JAR |

From the repository root, run the Forge command with a Java 17 Gradle JVM and
the Cleanroom command with Java 25. Gradle locates the Java 8 toolchain from
the path supplied to the Forge build.

```sh
platforms/legacy/forge/gradlew -p platforms/legacy/forge \
  -Porg.gradle.java.installations.paths=/path/to/jdk8 build
platforms/legacy/cleanroom/gradlew -p platforms/legacy/cleanroom build
```

Each wrapper writes its reobfuscated probe JAR under its own `build/libs`.
The Forge file is named `lattice-probe-forge-1.16.5-<version>.jar` and the
Cleanroom file is named `lattice-probe-cleanroom-1.12.2-<version>.jar`.
Cleanroom also produces an MCP development JAR with the `-mcp` classifier.

Use `runServer` to verify the CPU, task progress, menu and dispatch Mixins and run the
accounting and snapshot scenarios. The
development server uses the build group's `run/server` directory for its
EULA and server properties.

The exact legacy CPU bytecode exposes separate events for retiring an expected
output and delivering it to its requester or internal inventory. The adapter
records a receipt per call, takes the offered count before AE2 can mutate the
stack, and subtracts the returned remainder from that count. The
`Actionable.SIMULATE` path leaves the ledger untouched. For partial
intermediate returns, the adapter observes the inventory operation directly
because AE2 can discard that operation's remainder. The two post-dispatch
additions to the waiting list record real expected output and container items.

Both loaders register a target-local snapshot channel and have a development
crafting-menu preview. Accepted legacy interface dispatches report detached destination coordinates.
Both builds read vanilla furnace progress in already loaded chunks. Cleanroom
also reads the loaded GTCEu 2.8.10-beta controller's operational state and progress
through its single existing part attachment. Run the packaged Cleanroom
fixture with GTCEu 2.8.10-beta and CodeChickenLib 3.2.3.358 using
`-Dae2lattice.testLegacyGregTech=true` on a disposable server world. The
Forge furnace fixture similarly uses `-Dae2lattice.testLegacyFurnace=true`.
Both production probes accept `-Dae2lattice.testLegacyDispatch=true` for a
real AE2 dispatch to a placed hopper. These tests place real tile entities
and seed fixture state. Real multiblock
formation, recipe compatibility, and inventory inspection remain open.
The crafting-menu preview uses the shared graph layout. Runtime and packaged
validation still need to cover live job delivery and machine detail. The probes exercise the real CPU insertion and requester paths with unplaced
CPUs. The detached snapshot also round-trips through each target's AE2 stack
codec.
End-to-end legacy crafting, UI, and GTCEu machine behavior remain open.
