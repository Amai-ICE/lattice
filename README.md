<p align="center"><img src="docs/icon.png" width="96"></p>
<h1 align="center">Lattice for AE2</h1>

![Lattice crafting tree](docs/tree.png)

A live, animated **crafting tree** for Applied Energistics 2 crafting CPUs.

AE2's crafting status is a flat grid of numbers. Lattice shows the same job as a tree: every step, how it
connects, which machine is working on it, and what that machine is actually doing right now.

## Features

- **Tree view** on AE2's Crafting Status screen - toggle with the **Tree** button, back with **Grid** (or `G`).
  Remembers which view you used last (configurable).
- **Every step as a card**: what's ready, in machine, queued and still to do - straight from AE2's own numbers.
- **Machine chips**: the real machine for each step (with its icon and anvil name), and its real status:
  - GregTech CEu machines and multiblocks: recipe progress, idle / switched off, and GregTech's own waiting reason
  - Furnaces, blast furnaces, smokers: cooking progress, no fuel, output full
  - AE2 Molecular Assemblers: crafting progress, no power
  - Subnet setups (pattern provider → ME interface → storage bus → machine) are followed to the real machine
- **Hover a machine** to see its slots and tanks, and the recipe it's running (drawn by EMI if installed).
- **Click a machine** to highlight it in the world (through walls).
- **Problems in red** only when a machine itself reports one - nothing is estimated.
- **Shared machines and CPUs handled correctly**: only the step/CPU actually being served shows as working.
- **Item animations** along the lines when AE2 sends ingredients to a machine.
- **Job finished**: a short celebration and a summary (time, steps, machines used).
- AE2-style CPU list with the same tooltips.

![Machine panel](docs/machine-panel.png)

## Read-only

Lattice never changes anything: no items are created, moved or removed, and no machine is touched. It only
observes what AE2 is doing and reads machine state. The only action button is **Cancel**, which is AE2's own cancel.

## Requirements

- Minecraft **1.21.1**, NeoForge **21.1.248+**, Java **21**
- Applied Energistics 2 **19.2.20+** (19.2.x)
- Optional: EMI (recipe box in the machine panel, hides its panel while the tree is open), GregTech CEu Modern

## Install

For the tree view, put the same Lattice jar in the `mods` folder of **the server and each client using it**.
In singleplayer, just install it on the client.

## Config

- `config/ae2lattice-client.toml`: default view, animations, celebration (+ sound), highlight duration
- `config/ae2lattice-server.toml`: how often open tree views are updated

## Building

Use Java 21 for the root wrapper. Install Java 17 for the Minecraft 1.20.1, 1.19.2, and 1.18.2
Forge builds and set `FORGE_JAVA_HOME` to its installation path. Stonecutter
uses 1.21.1 as the source-control version. The Forge tasks export the inactive
target sources and invoke the separate Gradle 8.8 wrapper.

```sh
./gradlew :1.21.1:build
./gradlew buildForge1201
./gradlew buildForge1192
./gradlew buildForge1182
./gradlew buildAll
./gradlew checkAll
./gradlew collectReleaseArtifacts
./gradlew :1.21.1:runClient
./gradlew :1.21.1:runServer
./gradlew runForge1201Client
./gradlew runForge1201Server
./gradlew "Reset active project"
```

`checkAll` runs JUnit and the dedicated-server crafting GameTests. Start the
client and server separately when using the shared local `run/` directory.
JARs include the release, Minecraft version, and loader in their filenames. Artifact collection writes to
`build/release-artifacts/`. Run Stonecutter switching and reset commands in
their own Gradle invocation before building or committing.

The in-progress Forge 1.16.5 and Cleanroom 1.12.2 checks are documented in
[Legacy AE2 development probes](platforms/legacy/README.md).

## License

MIT - see [LICENSE](LICENSE).
