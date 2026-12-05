# Forge 1.20.1 port

This build isolates the development classpath for the in-progress Forge port.
Run it with JDK 17 from the repository root.

```sh
bash platforms/forge/gradlew -p platforms/forge verifyPortClasspath
```

The pins are Gradle 8.8, ForgeGradle 6.0.54, Forge 47.4.10 with official 1.20.1
mappings, and AE2 15.4.12 Forge. The AE2 artifact is Modrinth version
`QRpVsqDI`, whose SHA-512 is
`16c00668c82fc77d166f2917e38e940ef85bb80b05307c0da5d8ecd9f1de9dfb01c7d8fab32da84df1707c4eb3b5993634e794143243694ab66ae59289530457`.

Generate the inactive sources with the root wrapper on Java 21.

```sh
./gradlew -PprepareForge1201 :1.20.1:exportSources
```

The export is under `versions/1.20.1/build/forge-sources/`. The property adds an
export-only Stonecutter node for port development. Keep the active project at
1.21.1.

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

## Remaining port work

An isolated compile of the current sources resolved both the Forge and AE2
dependencies before reaching Java/API errors. Implement the Forge packet
channel and 1.20.1 snapshot codecs, event and config registration, capabilities
and adjacent machine lookup, and rendering changes. Compile and run mandatory
AE2 first, then qualify EMI and GregTech independently. The Forge build currently
provides dependency validation. The supported artifact and aggregate tasks
still target Minecraft 1.21.1.

Record runtime Mixin application, concurrent output accounting, client and
server startup, interactive client behavior, live GregTech behavior and snapshot
performance separately when bringing up the port.
