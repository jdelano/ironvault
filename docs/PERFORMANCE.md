# Performance: the biggest base

How much an Iron Vault base costs the server, measured on the biggest one we could build, and what was done in 0.8.0
and 0.9.0 to keep that cost low.

## The base

One network at the size cap (8,192 blocks), built by the `bench_max_network` game test:

- **Storage:** 504 Advanced Disk Drives (10,080 disks: Cosmic, a tenth Quantum and a tenth Singularity, and 200 FE
  disks), an Infinite Cobblestone Disk and an Infinite Water Disk in each of two drives, 48 Vault Chests and 8 more
  drives across Wireless Clients. 10,000 kinds of items are stored, plus 50 million each of the raw materials.
- **Crafting:** 400 Autocrafters (half Advanced, with Speed and Stack Upgrades), each with three patterns. 200 Pattern
  Providers smelt in furnaces: a quarter of the furnaces run at 8x (three Accelerator Cards) and a quarter at 2x (one).
  20 Job Requesters each keep 8 items in stock up to 100 million, so jobs never stop.
- **Interfaces:** 100 Advanced Interfaces with 45 entries each. Fifteen keep a stack ready, fifteen push into a chest,
  and fifteen keep something the network has none of. A fifth of them have an Autocrafting Card. There are also 52
  Interfaces.
- **Cable parts (784 in all):** 202 Importers and 176 Exporters moving cobblestone round a loop of chests and hoppers,
  92 Storage Buses on full chests (half with a Limit), 92 Chest Links, 88 Level Emitters (a quarter each latched, on
  while crafting, and offering an item to craft), 48 Storage Monitors and 16 Conversion Monitors showing items that jobs
  use and make, slim Interfaces and Pattern Providers (the slim providers with an Accelerator Card), terminal parts, and
  Block Breakers and Placers.
- **Everything else:** 100 Power Cells, 30 generators, 17 terminals, 2 Disk Workbenches in IO Port mode, a Wireless
  Hub, antennas, a Network Lock, a Ferrite Bead to a second network, and 6,365 plain cables.
- **Players:** six of them each have a different terminal open; one also holds a linked wireless terminal with Magnet
  and Restock Cards, and the Network Visualizer. A seventh has a Portable Vault open, its Singularity disk holding 2,000
  kinds of items.

It runs in two states. **Busy:** every job crafting and smelting, every part moving items. **Idle:** the Job
Requesters stopped and their jobs cancelled, while the parts and terminals keep running (and the Interfaces with an
Autocrafting Card still start jobs of their own).

After the busy measurement the benchmark checks the 0.9.0 blocks in the running base: every Accelerator Card speeds up
its furnace and nothing else, every monitor shows what the network holds, cobblestone and water read as endless, the
Level Emitters switch, and the Portable Vault player sees all 2,000 kinds.

## Results

Whole server ticks, in milliseconds (a tick has 50 ms before the server falls behind). The game test server with
nothing built takes about 0.7 to 1.2 ms.

| | 0.8.0 (four runs) | 0.9.0 (seven runs) |
| --- | --- | --- |
| Busy: average | 5.6 to 7.6 | 5.1 to 5.3 |
| Busy: 95th percentile | 7.5 to 10.7 | 6.4 to 7.2 |
| Busy: 99th percentile | | 6.8 to 9.5 |
| Busy: worst | 10.6 to 19.0 | 8.0 to 27.4 |
| Idle: average | 3.3 to 4.3 | 3.1 to 3.6 |
| Idle: 99th percentile | | 4.3 to 6.6 |
| Iron Vault's own share, busy | about 5.3 | 4.4 to 4.7 |
| Iron Vault's own share, idle | about 2.5 | 2.6 to 3.1 |
| Crafted into storage, busy | | 907 to 909 items a tick |

The 0.9.0 base has everything the 0.8.0 one had, plus the new blocks above, and is still faster: the fixes below more
than paid for them, and its crafting is 40% faster (the 0.8.0 way of sharing jobs made 645 to 689 items a tick in the
same base).

Numbers vary from run to run on the 4-core machine they were measured on, and the worst ticks most of all: in the same
runs the server with nothing built had worst ticks of 3 to 32 ms. The worst ticks left in the base are:

- a Java garbage collection, which pauses the whole server for 4 to 22 ms about once every ten seconds here (any
  server has them). It shows up as the time of whatever block was running, so the benchmark now lists it in each of
  the slowest ticks: every slow tick with one block over 7 ms had a collection in it;
- the machine itself, as with the empty server;
- real work arriving at once: the most was a Job Requester planning a big job, up to about 7 ms.

The share is measured with a timer around each block's tick, so it includes the timer's own cost.

## Every block

From one representative 0.9.0 run. "Each" is one block's average cost per tick; most blocks work only every few ticks,
so a single working tick costs several times this. A cable's figure includes the parts on it, which are also listed
alone. The Job Requesters cost more than in 0.8.0 because crafting is faster: they plan more jobs a second. The
furnaces' extra ticks from Accelerator Cards (about 30 µs a tick for 120 furnaces) are in the Pattern Providers'
figures.

### Busy

| Block or part | How many | All of them (µs a tick) | Each (µs a tick) |
| --- | ---: | ---: | ---: |
| Cable (with its parts) | 6730 | 1,042.3 | 0.155 |
| Job Requester | 20 | 1,017.0 | 50.850 |
| Advanced Interface | 100 | 923.4 | 9.234 |
| Interface | 52 | 377.2 | 7.255 |
| &nbsp;&nbsp;part: Exporter | 176 | 265.6 | 1.509 |
| Advanced Autocrafter | 200 | 263.3 | 1.316 |
| &nbsp;&nbsp;part: Importer | 202 | 220.2 | 1.090 |
| Pattern Provider | 150 | 197.5 | 1.317 |
| Autocrafter | 200 | 193.6 | 0.968 |
| a player with a Crafting Terminal open (2 players) |  | 138.2 |  |
| &nbsp;&nbsp;part: Slim Advanced Interface | 10 | 93.1 | 9.306 |
| &nbsp;&nbsp;part: Level Emitter | 88 | 89.1 | 1.013 |
| &nbsp;&nbsp;part: Block Breaker | 10 | 85.6 | 8.563 |
| &nbsp;&nbsp;part: Block Placer | 10 | 78.1 | 7.810 |
| a player with a Crafting Status Terminal open |  | 70.3 |  |
| a player with a Terminal open |  | 69.8 |  |
| a player with a Pattern Encoding Terminal open |  | 67.4 |  |
| Advanced Disk Drive | 512 | 60.3 | 0.118 |
| Potato Battery |  | 43.5 |  |
| Coal Generator |  | 40.8 |  |
| Advanced Pattern Provider | 50 | 32.1 | 0.643 |
| &nbsp;&nbsp;part: Slim Advanced Pattern Provider | 10 | 19.5 | 1.951 |
| Power Cell | 100 | 19.0 | 0.190 |
| Disk Workbench (IO Port) | 2 | 16.7 | 8.326 |
| &nbsp;&nbsp;part: Slim Pattern Provider | 10 | 15.7 | 1.572 |
| &nbsp;&nbsp;part: Slim Interface | 10 | 15.4 | 1.544 |
| &nbsp;&nbsp;part: Storage Monitor (new) | 48 | 8.9 | 0.185 |
| Wireless Client | 8 | 8.4 | 1.055 |
| a player with a Portable Vault open (new) |  | 7.4 |  |
| &nbsp;&nbsp;part: Chest Link | 92 | 6.5 | 0.070 |
| &nbsp;&nbsp;part: Storage Bus | 92 | 5.3 | 0.057 |
| &nbsp;&nbsp;part: Conversion Monitor (new) | 16 | 3.0 | 0.188 |
| Vault Chest | 48 | 2.7 | 0.057 |
| Solar Panel |  | 2.6 |  |
| Wireless Hub | 1 | 1.5 | 1.479 |
| &nbsp;&nbsp;part: Terminal | 2 | 0.6 | 0.318 |
| &nbsp;&nbsp;part: Crafting Status Terminal | 2 | 0.6 | 0.282 |
| &nbsp;&nbsp;part: Universal Terminal | 2 | 0.4 | 0.210 |
| &nbsp;&nbsp;part: Pattern Encoding Terminal | 2 | 0.4 | 0.181 |
| &nbsp;&nbsp;part: Ferrite Bead | 1 | 0.3 | 0.345 |
| &nbsp;&nbsp;part: Crafting Terminal | 2 | 0.3 | 0.157 |
| **All of Iron Vault's blocks** | | **4,242** | |

### Idle

| Block or part | How many | All of them (µs a tick) | Each (µs a tick) |
| --- | ---: | ---: | ---: |
| Cable (with its parts) | 6730 | 827.3 | 0.123 |
| Advanced Interface | 100 | 802.8 | 8.028 |
| Interface | 52 | 229.3 | 4.410 |
| &nbsp;&nbsp;part: Exporter | 176 | 225.8 | 1.283 |
| &nbsp;&nbsp;part: Importer | 202 | 180.1 | 0.892 |
| Pattern Provider | 150 | 168.5 | 1.123 |
| a player with a Crafting Terminal open (2 players) |  | 100.5 |  |
| &nbsp;&nbsp;part: Slim Advanced Interface | 10 | 76.9 | 7.687 |
| &nbsp;&nbsp;part: Block Breaker | 10 | 69.2 | 6.918 |
| &nbsp;&nbsp;part: Block Placer | 10 | 58.7 | 5.869 |
| a player with a Terminal open |  | 55.1 |  |
| a player with a Pattern Encoding Terminal open |  | 51.7 |  |
| Advanced Disk Drive | 512 | 50.7 | 0.099 |
| Advanced Autocrafter | 200 | 47.8 | 0.239 |
| a player with a Crafting Status Terminal open |  | 47.8 |  |
| Potato Battery |  | 43.8 |  |
| &nbsp;&nbsp;part: Level Emitter | 88 | 35.8 | 0.407 |
| Coal Generator |  | 34.6 |  |
| Autocrafter | 200 | 34.5 | 0.172 |
| Advanced Pattern Provider | 50 | 22.8 | 0.456 |
| &nbsp;&nbsp;part: Slim Advanced Pattern Provider | 10 | 18.3 | 1.830 |
| Power Cell | 100 | 17.8 | 0.178 |
| Job Requester | 20 | 16.3 | 0.816 |
| Disk Workbench (IO Port) | 2 | 12.6 | 6.321 |
| &nbsp;&nbsp;part: Slim Pattern Provider | 10 | 11.4 | 1.144 |
| &nbsp;&nbsp;part: Slim Interface | 10 | 10.4 | 1.039 |
| &nbsp;&nbsp;part: Storage Monitor (new) | 48 | 6.1 | 0.127 |
| &nbsp;&nbsp;part: Chest Link | 92 | 6.0 | 0.065 |
| a player with a Portable Vault open (new) |  | 5.6 |  |
| &nbsp;&nbsp;part: Storage Bus | 92 | 4.9 | 0.053 |
| Vault Chest | 48 | 2.4 | 0.051 |
| Wireless Client | 8 | 2.3 | 0.290 |
| Solar Panel |  | 2.1 |  |
| &nbsp;&nbsp;part: Conversion Monitor (new) | 16 | 2.0 | 0.123 |
| Wireless Hub | 1 | 1.2 | 1.187 |
| &nbsp;&nbsp;part: Universal Terminal | 2 | 0.8 | 0.414 |
| &nbsp;&nbsp;part: Ferrite Bead | 1 | 0.5 | 0.496 |
| &nbsp;&nbsp;part: Terminal | 2 | 0.5 | 0.243 |
| &nbsp;&nbsp;part: Crafting Terminal | 2 | 0.4 | 0.199 |
| &nbsp;&nbsp;part: Pattern Encoding Terminal | 2 | 0.3 | 0.161 |
| &nbsp;&nbsp;part: Crafting Status Terminal | 2 | 0.3 | 0.148 |
| **All of Iron Vault's blocks** | | **2,317** | |

## What changed in 0.9.0

The new blocks, measured in this base, and what the benchmark found:

- **Accelerator Cards sped up Iron Vault's own generators.** A Coal Generator, Solar Panel or Potato Battery beside a
  Pattern Provider or Interface with cards was sped up too, though the card is meant to skip Iron Vault's blocks. At
  default settings that only lost FE, but with a pack's Solar Panel output raised above 32 FE a tick it would have made
  power from nothing. Fixed: no Iron Vault block is sped up.
- **Accelerator Cards look for machines once a second,** instead of looking at all six sides every tick. Pattern
  Providers with cards went from about 350 µs a tick to under 200 µs.
- **Autocrafters remember the recipe** they last found for each result. Finding a crafting recipe from scratch checks
  the grid against every crafting recipe in the game, and it happened for every helper every operation. Autocrafters'
  work fell from about 1,350 µs a tick to about 300 µs. The memory is cleared when recipes are reloaded.
- **Spare Autocrafters help on their own ticks.** Before, the first busy Autocrafter to work in a 4-tick window took
  every spare one on the network and did all their crafts in its own tick: up to 10 ms at once with hundreds of spares,
  and one job got all the help while others waited. Now each spare picks a running job (spares spread over all of them)
  and works on it in its own operation. That removed the biggest spikes and made crafting 40% faster.
- **Jobs ask fewer Pattern Providers for a machine.** Each batch for a machine went through every provider on the
  network from the first, asking again ones whose machines were already full: a helper sending fifty batches could take
  20 ms. Now the network keeps the providers that hold each pattern for the tick, and a provider with no room isn't
  asked again until the next tick.
- **Level Emitters set to "while crafting" or "to craft"** look up running jobs through the network, once per item per
  tick, instead of each going through every job.
- **Monitors** cost about 0.2 µs each a tick; a Portable Vault open with 2,000 kinds about 7 µs.

## What made the difference in 0.8.0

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
- A machine placed beside a Pattern Provider or Interface with Accelerator Cards is sped up within a second.
- A Pattern Provider whose machines were full is asked again on the next tick, not later in the same tick.
- The Crafting Status Terminal counts a job's helpers as the spare Autocrafters that worked on it since its own
  Autocrafter's last operation.

## Running it

```
./gradlew runGameTestServer -PtestOnly=bench_max
```

The report goes to `run/bench-report.txt`: the tick times, the slowest ticks with the garbage collection around them,
how much was crafted, the checks, and every block's cost. Flight recordings of the two profiled windows go to
`run/bench-busy.jfr` and `run/bench-idle.jfr`, and can be opened with JDK Mission Control or `jfr print`. The tick
times come from windows without the profiler or the flight recorder running, which add stalls of their own. It takes
about half a minute. It is left out of the normal game test run.
