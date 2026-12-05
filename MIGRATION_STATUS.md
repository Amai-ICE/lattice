# Lattice multi-version migration

| Minecraft | Pinned platform | State |
|---|---|---|
| 1.21.1 | NeoForge 21.1.248, AE2 19.2.20, Java 21, Gradle 9.2.1, ModDevGradle 2.0.143 | Canonical Stonecutter 0.7.11 target |
| 1.20.1 | Forge 47.4.10, AE2 15.4.12, Java 17, Gradle 8.8, ForgeGradle 6.0.54 | Builds and passes shared crafting regression tests |
| 1.19.2 | Forge 43.5.0, AE2 12.9.12, Java 17, Gradle 8.8, ForgeGradle 6.0.54 | Builds and passes shared crafting regression tests |
| 1.18.2 | Forge 40.3.9, AE2 11.7.6, Java 17, Gradle 8.8, ForgeGradle 6.0.54 | Builds and passes shared crafting regression tests |
| 1.16.5 | Forge 36.2.34, AE2 8.4.7, Java 8, Gradle 7.3.3, ForgeGradle 5.1.77 | Planned |
| 1.12.2 | Cleanroom 0.7.14-alpha, AE2UEL 0.56.5, Java 25, Gradle 9.8.1, CleanroomGradle 0.22.0 | Planned |

- `ebf154b` migrated 1.21.1 to Stonecutter. The baseline build passed 24 JUnit tests and six GameTests. The migrated JAR entries matched the original. The client initialized with EMI and the existing GT fixture. A dedicated server with GT reached ready state.
- `9c36d5e` added the Forge wrapper and opt-in Stonecutter export. The exact Forge and remapped AE2 dependencies resolved. Bytecode evidence for AE2 hooks is in [Forge port notes](platforms/forge/README.md). The 1.21.1 regression suite passed again.
- Interactive client behavior, live GT behavior, and performance parity remain open. GT Modern 7.5.3 on 1.20.1 and GTCEu 2.8.10-beta on 1.12.2 are optional candidates. The legacy GT part exposes a single controller association.
- `79a322e` adds the 1.20.1 AE2 port with Forge registration, snapshot codecs, capabilities, rendering and resources. The reobfuscated JAR includes MixinExtras 0.5.3. AE2 requires GuideME 20.1.7. Forge passed 24 unit tests and six crafting GameTests with six AE2 hooks applied. The aggregate build, checks and artifact collection passed for 1.21.1 and 1.20.1. A separate Forge dedicated server reached ready state. The Forge client run was blocked at GLFW initialization on the virtual display.
- `10e2f66` adds Forge GTCEu 7.5.3 reads for formed state, status, progress, waiting reason and the original recipe ID. It uses the stored associations already checked by the resolver. GTCEu 7.5.3 started on a Forge development server with `-PforgeGregTech`, after ForgeGradle remapped the dependency. Both target regression suites passed. Live GT machine behavior and runtime cost remain open. Recipe matching and recipe content display stay disabled on Forge pending ingredient and live-machine validation.
- `f38161c` adds 1.19.2 with a PoseStack drawing adapter and uses the older AE2 provider and key rendering types. Its bytecode has one live expected-output counter at dispatch. The reobfuscated artifact, all 24 unit tests, and all six crafting GameTests passed. The aggregate suite passed for all three targets. A separate 1.19.2 client and normal dedicated-server startup remain open.
- 1.18.2 adapts older Forge events, capabilities and network registration, Minecraft text construction and AE2's amount format. Forge 40.3.9 with AE2 11.7.6 built a reobfuscated JAR, passed 24 unit tests and six GameTests, and reported six applied AE2 hooks. EMI is excluded on this target. The aggregate run passed for all four implemented targets and collected their JARs.
- Legacy preparation verified Java 8 from Azul and built the Cleanroom template on Java 25 with the exact AE2UEL 0.56.5 development artifact. The legacy AE2 source audits confirm that both branches debit the CPU waiting list separately from the remainder returned by their consuming call.
- Resume with the Java 8 ledger and Forge 1.16.5. Use the isolated wrapper and adapt `CraftingCPUCluster.injectItems` at the actual link and intermediate inventory calls, including the branch that ignores the intermediate insertion remainder. Then integrate the tracker, machine resolution, packets and client UI before registering the target.
