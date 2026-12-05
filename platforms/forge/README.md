# Forge 1.20.1 port

Use Java 21 for the root wrapper and set `FORGE_JAVA_HOME` to a Java 17
installation. Run these commands from the repository root.

```sh
./gradlew buildForge1201
./gradlew checkForge1201
./gradlew runForge1201Client
./gradlew runForge1201Server
```

The root tasks export inactive Stonecutter sources and invoke the Gradle 8.8
wrapper under `platforms/forge`. The build pins ForgeGradle 6.0.54, Forge
47.4.10, and official 1.20.1 mappings. Mandatory runtime mods are AE2 15.4.12
(Modrinth `QRpVsqDI`) and its GuideME 20.1.7 dependency (`UD2nQxJx`).
The packaged Lattice JAR includes MixinExtras 0.5.3.

## AE2 bytecode audit

- `CraftingCpuLogic.executeCrafting` calls
  `ICraftingProvider.pushPattern(IPatternDetails, KeyCounter[])` once at the
  dispatch site. Both expected-output and container-item counters are live
  there. The exact artifact lists them in slots 10 and 11, respectively.
- `CraftingCpuLogic.insert(AEKey, long, Actionable)` has one call each to
  `CraftingLink.insert` (returns `long`) and `ListCraftingInventory.insert`
  (returns `void`). The CPU debits the full clamped quantity in MODULATE mode,
  even if the requester rejects part of it. Keep that retired quantity
  separate from the amount accepted by the requester.
- `finishJob(boolean)` and the AE2 fields used by the CPU, job, task, service,
  menu, provider and assembler accessors exist in the release JAR with the
  field types expected by Lattice. The official-mapped Forge furnace also
  exposes the three expected integer fields. Runtime Mixin application and
  production remapping require target-side tests.

## Verification

The Forge JAR compiles and reobfuscates. The 24 unit tests and all six shared
crafting GameTests passed with the optional mods absent. The GameTest runtime
reported six applied AE2 hooks.

A dedicated server reached ready state with optional GTCEu 7.5.3 enabled.
Use `-PforgeGregTech` with the Forge wrapper to load the remapped fixture.
The adapter reads machine state, progress, waiting reason, and original recipe
identity. Recipe contents and matching remain disabled on Forge. Live machine
validation, interactive client checks, and snapshot performance measurements
remain open.
