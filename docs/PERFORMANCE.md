# Performance: the biggest base

How much an Iron Vault base costs the server, measured on the biggest one we could build, and what was done in 0.8.0
to keep that cost low.

## The base

One network at the size cap (8,192 blocks), built by the `bench_max_network` game test:

- **Storage:** 504 Advanced Disk Drives full of Cosmic disks (10,080 disks, 200 of them FE disks), 48 Vault Chests and
  8 more drives across Wireless Clients. 10,000 kinds of items are stored, plus 50 million each of the raw materials.
- **Crafting:** 400 Autocrafters (half Advanced, with Speed and Stack Upgrades), each with three patterns. 200 Pattern
  Providers smelt in furnaces, and 20 Job Requesters each keep 8 items in stock up to 100 million, so jobs never stop.
- **Interfaces:** 100 Advanced Interfaces with 45 entries each. Fifteen keep a stack ready, fifteen push into a chest,
  and fifteen keep something the network has none of. A fifth of them have an Autocrafting Card. There are also 52
  Interfaces.
- **Cable parts (720 in all):** 202 Importers and 176 Exporters moving cobblestone round a loop of chests and hoppers,
  92 Storage Buses on full chests, 92 Chest Links, 88 Level Emitters, slim Interfaces and Pattern Providers, terminal
  parts, and Block Breakers and Placers.
- **Everything else:** 100 Power Cells, 30 generators, 17 terminals, 2 Disk Workbenches in IO Port mode, a Wireless
  Hub, antennas, a Network Lock, a Ferrite Bead to a second network, and 6,375 plain cables.
- **Players:** six of them each have a different terminal open; one also holds a linked wireless terminal with Magnet
  and Restock Cards, and the Network Visualizer.

It runs in two states. **Busy:** every job crafting and smelting, every part moving items. **Idle:** no jobs, while the
parts and terminals keep running.

## Results

Whole server ticks, in milliseconds (a tick has 50 ms before the server falls behind). The game test server with
nothing built takes about 0.7 ms.

| | Before | After (range of four runs) |
| --- | --- | --- |
| Busy: average | 379 | 5.6 to 7.6 |
| Busy: 95th percentile | 2,467 | 7.5 to 10.7 |
| Busy: worst | 2,969 | 10.6 to 19.0 |
| Idle: average | 444 | 3.3 to 4.3 |
| Iron Vault's own share, busy | 415 | about 5.3 |
| Iron Vault's own share, idle | 391 | about 2.5 |

"Before" is 0.8.0 with the storage lists already kept between operations, but without the work below. Numbers vary
from run to run on the 4-core machine they were measured on; the block tables below are from the last run. The share is
measured with a timer around each block's tick, so it includes the timer's own cost.

The worst ticks left are real work arriving at once, not repeated waste:

- a busy Autocrafter doing its spare helpers' crafts in its own tick;
- a crafting plan for a long chain;
- now and then a Java garbage collection, about 10 ms every ten seconds or so, which any server has.

## Every block

From one representative run. "Each" is one block's average cost per tick; most blocks work only every few ticks, so a
single working tick costs several times this. A cable's figure includes the parts on it, which are also listed alone.

### Busy

| Block or part | How many | All of them (µs a tick) | Each (µs a tick) |
| --- | ---: | ---: | ---: |
| Autocrafter | 200 | 1,073.2 | 5.366 |
| Cable (with its parts) | 6730 | 875.8 | 0.130 |
| Advanced Interface | 100 | 867.6 | 8.676 |
| Job Requester | 20 | 609.2 | 30.461 |
| Advanced Autocrafter | 200 | 503.3 | 2.517 |
| Interface | 52 | 235.9 | 4.536 |
| &nbsp;&nbsp;part: Exporter | 176 | 232.5 | 1.321 |
| &nbsp;&nbsp;part: Importer | 202 | 195.4 | 0.968 |
| a player with a Crafting Terminal open (2 players) |  | 134.1 |  |
| Pattern Provider | 150 | 101.4 | 0.676 |
| &nbsp;&nbsp;part: Slim Advanced Interface | 10 | 98.8 | 9.876 |
| &nbsp;&nbsp;part: Block Breaker | 10 | 93.7 | 9.365 |
| &nbsp;&nbsp;part: Block Placer | 10 | 86.5 | 8.650 |
| a player with a Terminal open |  | 73.1 |  |
| a player with a Crafting Status Terminal open |  | 71.7 |  |
| a player with a Pattern Encoding Terminal open |  | 70.8 |  |
| Advanced Pattern Provider | 50 | 64.4 | 1.288 |
| Advanced Disk Drive | 512 | 51.6 | 0.101 |
| Potato Battery | 10 | 43.5 |  |
| Coal Generator | 10 | 36.0 |  |
| Power Cell | 100 | 22.9 | 0.229 |
| Disk Workbench (IO Port) | 2 | 20.2 | 10.076 |
| &nbsp;&nbsp;part: Level Emitter | 88 | 15.4 | 0.175 |
| &nbsp;&nbsp;part: Slim Advanced Pattern Provider | 10 | 12.4 | 1.241 |
| &nbsp;&nbsp;part: Slim Interface | 10 | 12.1 | 1.209 |
| Solar Panel | 10 | 10.9 |  |
| Wireless Client | 8 | 7.3 | 0.912 |
| &nbsp;&nbsp;part: Slim Pattern Provider | 10 | 5.3 | 0.531 |
| &nbsp;&nbsp;part: Chest Link | 92 | 4.9 | 0.054 |
| &nbsp;&nbsp;part: Storage Bus | 92 | 4.6 | 0.050 |
| Wireless Hub | 1 | 3.6 | 3.632 |
| Vault Chest | 48 | 2.3 | 0.047 |
| &nbsp;&nbsp;part: Terminal | 2 | 1.6 | 0.790 |
| &nbsp;&nbsp;part: Universal Terminal | 2 | 0.9 | 0.431 |
| &nbsp;&nbsp;part: Pattern Encoding Terminal | 2 | 0.7 | 0.339 |
| &nbsp;&nbsp;part: Ferrite Bead | 1 | 0.4 | 0.401 |
| &nbsp;&nbsp;part: Crafting Status Terminal | 2 | 0.4 | 0.197 |
| &nbsp;&nbsp;part: Crafting Terminal | 2 | 0.4 | 0.182 |
| **All of Iron Vault** | | **4,880** | |

### Idle

| Block or part | How many | All of them (µs a tick) | Each (µs a tick) |
| --- | ---: | ---: | ---: |
| Advanced Interface | 100 | 781.6 | 7.816 |
| Cable (with its parts) | 6730 | 753.9 | 0.112 |
| Interface | 52 | 227.1 | 4.367 |
| &nbsp;&nbsp;part: Exporter | 176 | 198.1 | 1.126 |
| &nbsp;&nbsp;part: Importer | 202 | 172.8 | 0.856 |
| Pattern Provider | 150 | 106.5 | 0.710 |
| a player with a Crafting Terminal open (2 players) |  | 98.3 |  |
| &nbsp;&nbsp;part: Slim Advanced Interface | 10 | 84.5 | 8.447 |
| &nbsp;&nbsp;part: Block Breaker | 10 | 81.1 | 8.109 |
| &nbsp;&nbsp;part: Block Placer | 10 | 67.9 | 6.788 |
| Autocrafter | 200 | 52.9 | 0.264 |
| a player with a Terminal open |  | 52.6 |  |
| a player with a Pattern Encoding Terminal open |  | 50.6 |  |
| Advanced Disk Drive | 512 | 50.3 | 0.098 |
| Advanced Pattern Provider | 50 | 47.2 | 0.945 |
| Potato Battery | 10 | 43.3 |  |
| a player with a Crafting Status Terminal open |  | 39.1 |  |
| Coal Generator | 10 | 32.0 |  |
| Advanced Autocrafter | 200 | 26.8 | 0.134 |
| Job Requester | 20 | 21.3 | 1.067 |
| Power Cell | 100 | 20.0 | 0.200 |
| Disk Workbench (IO Port) | 2 | 12.8 | 6.413 |
| &nbsp;&nbsp;part: Slim Interface | 10 | 12.6 | 1.258 |
| Solar Panel | 10 | 9.2 |  |
| &nbsp;&nbsp;part: Level Emitter | 88 | 8.8 | 0.100 |
| &nbsp;&nbsp;part: Slim Advanced Pattern Provider | 10 | 6.3 | 0.625 |
| &nbsp;&nbsp;part: Slim Pattern Provider | 10 | 6.1 | 0.608 |
| &nbsp;&nbsp;part: Chest Link | 92 | 4.8 | 0.052 |
| &nbsp;&nbsp;part: Storage Bus | 92 | 4.3 | 0.046 |
| Wireless Client | 8 | 4.1 | 0.509 |
| Vault Chest | 48 | 3.1 | 0.064 |
| Wireless Hub | 1 | 2.2 | 2.190 |
| &nbsp;&nbsp;part: Ferrite Bead | 1 | 0.7 | 0.654 |
| &nbsp;&nbsp;part: Terminal | 2 | 0.6 | 0.286 |
| &nbsp;&nbsp;part: Crafting Terminal | 2 | 0.5 | 0.236 |
| &nbsp;&nbsp;part: Crafting Status Terminal | 2 | 0.3 | 0.165 |
| &nbsp;&nbsp;part: Pattern Encoding Terminal | 2 | 0.3 | 0.158 |
| &nbsp;&nbsp;part: Universal Terminal | 2 | 0.3 | 0.156 |
| **All of Iron Vault** | | **2,430** | |

## What made the difference

- **The network indexes what its storage holds.** Before, counting an item, putting something away, or listing
  everything went through every storage, 10,272 of them here. The network now keeps running totals, and notes which
  storages hold each kind. Disks report every change as it happens. Other storages are looked at again every 5
  ticks, such as a chest behind a Storage Bus, another mod's cell, or an Autocrafter's own storage. A count is one
  lookup, and an extraction visits only the storages that hold the item.
- **Lists are kept until they change:** the storages, the patterns, the network's block entities, each drive's upkeep,
  and each Autocrafter's memory.
- **Terminals sync only what changed.** The index keeps a short log of which kinds changed, so a terminal compares
  those, not all 10,000. Terminals also spread their syncs over the interval.
- **Exporters and Disk Workbenches look up their listed items directly.** Planning reads the network's stock through a
  live view instead of a copy.
- **Plain cables aren't ticked at all.** A cable is ticked only while it has parts.
- **Work is spread over ticks.** Devices on a countdown (parts, Interfaces, Autocrafters) start it at an offset from
  their position, so a whole base doesn't act on the same tick, as it did after every world load.

## Things that behave a little differently

- What another block does to a chest behind a Storage Bus shows in counts and terminals within 5 ticks, not at once.
  What the network itself puts in or takes out shows at once, as before.
- After a world loads, each part, Interface and Autocrafter waits up to one of its own intervals before acting, so they
  don't all act together.

## Running it

```
./gradlew runGameTestServer -PtestOnly=bench_max
```

The report goes to `run/bench-report.txt`. Flight recordings of the two profiled windows go to `run/bench-busy.jfr` and
`run/bench-idle.jfr`, and can be opened with JDK Mission Control or `jfr print`. It takes about a minute. It is left out
of the normal game test run.
