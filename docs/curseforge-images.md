# Images for the CurseForge page

The description (`curseforge.md`) names its images by file name, as they are in `docs/images`. Those names only work on
GitHub. On CurseForge, each one has to be replaced by the address of the copy uploaded there (see "How the two connect"
at the end).

The page describes 0.8.0, the version on CurseForge, and every image here shows 0.8.0. Status: **ready** (in
`docs/images`) or **to take**. Images and text that only fit 0.9.0 are kept at the end, for when it's released.

## In the description, top to bottom

| # | Section | File | Status | What it shows |
|---|---------|------|--------|---------------|
| 1 | Top (hero) | `overview.png` | ready | A simple setup on flat grass, in a row joined by cables: a Vault Chest, a Power Cell with a Solar Panel, two Disk Drives, a Terminal, a Crafting Terminal, a Pattern Encoding Terminal and an Autocrafter, a Pattern Provider under a lit furnace, a Wireless Antenna. Wide (2:1). |
| 2 | Terminals | `terminal_craftable.png` | ready (taken with 0.8.0) | The Terminal 12 columns wide: items, lava and water, and "Craft" entries with the green corner. |
| 3 | Autocrafting, Patterns | `pattern_terminal.png` | ready (taken with 0.8.0) | The Pattern Encoding Terminal in Processing mode: 8 concrete powder and 1 B of water make 8 concrete, with face letters on the inputs. |
| 4 | Autocrafting, Patterns | `pattern_tree.png` | ready | The pattern tree list for a Crafter: parts to encode ticked, raw materials and parts with patterns left out, a choice of recipe. |
| 5 | Autocrafting, Jobs | `craft_preview.png` | ready | The itemized preview of 16 Sticky Pistons: from storage, crafted, totals, "Ready to start". |
| 6 | Autocrafting, Jobs | `crafting_status_terminal.png` | ready (0.5) | Jobs waiting on furnaces, with time and fuel left. |
| 7 | Automation | `network_visualizer.png` | ready | The same setup as the hero, with the Network Visualizer's overlay: storage blue, crafting orange, terminals white, power yellow, wireless green. |
| 8 | Automation | `cable_bus.png` | ready (0.5) | Cable parts and facades. |
| 9 | Wireless | `wireless_hub.png` | ready (0.5) | A Wireless Hub with three clients. |
| 10 | A 90s desktop look | `theme_comparison.png` | ready | The Crafting Terminal with a Glass Pane recipe, in the classic look and in the vanilla theme side by side. |

## Gallery only

Everything above goes in the gallery too, plus these. Give each a title and a one-line description; the gallery shows
both.

| File | Status | Title | Description |
|------|--------|-------|-------------|
| `disk_drives.png` | ready | Disk Drives | A wall of Disk Drives and Advanced Disk Drives, each disk on the front. |
| `craft_tree.png` | ready | Crafting preview as a tree | What each crafted part is made from, and where it comes from. |
| `advanced_pattern_provider.png` | ready | Advanced Pattern Provider | 45 pattern slots with four Stack Upgrades; patterns shown as what they make. |
| `jade.png` | ready | Jade | A Disk Drive's disks and how full it is, at a glance. |
| `vault_chest.png` | ready (0.5) | Vault Chest | Searchable storage on day one: no power, no cables. |
| `job_requester.png` | ready (0.5) | Job Requester | Keeps items in stock, and says what a job is short of. |
| `pattern_access_terminal.png` | ready (0.5) | Pattern Access Terminal | Every pattern on the network in one window. |
| `advanced_autocrafter.png` | ready (0.5) | Advanced Autocrafter | Running a job, with its memory and upgrade cards. |
| `standalone_autocrafter.png` | to take | Autocrafter on its own | Fed by pipes, Keep slots holding infusion crystals. |
| `universal_terminal.png` | to take | Universal Terminal | Every terminal as a tab, wireless. |
| `disk_workbench.png` | to take | Disk Workbench | A disk's own filter, and moving contents between disks. |
| `chemicals.png` | to take | Mekanism chemicals | Chemicals in a terminal and on Chemical Disks. |

## Held for 0.9.0

When 0.9.0 is released, swap in the 0.9.0 versions of two images and add three lines to `curseforge.md`.

- Replace `pattern_terminal.png` and `terminal_craftable.png` with the copies in `docs/images/0.9.0` (the encoder's
  ×2 / ÷2 buttons; lava marked as craftable).
- Gallery: `docs/images/0.9.0/fluid_request.png` ("Request fluids": 10 B of lava requested from a terminal, made from
  cobblestone), `level_emitter.png` ("Level Emitter": "On to craft it", a job that needs cobblestone turns the generator
  on) and `pattern_editor.png` ("Pattern Editor": up to 27 patterns at once; multiply, divide, or replace an ingredient).
- Under Autocrafting, Patterns, after Substitutes:
  `- **Pattern tools:** double or halve a processing pattern's amounts as you encode it, and use the **Pattern Editor** to multiply, divide or replace an ingredient in up to 27 patterns at once.`
- Under Autocrafting, Jobs, replace the first bullet with:
  `- **Request anything a pattern makes** from any terminal: items, and fluids or chemicals in millibuckets. The preview itemizes what the job uses, crafts and is missing, or shows it as a tree.`
- Under Storage, after the Fluid Disks bullet:
  `- **Infinite Disks:** an Infinite Cobblestone or Water Disk in a Disk Drive never runs out, and takes in what's put away of it, so cobblestone never clutters your other disks.`
- Under Storage, add to the Storage Buses sentence: `, and a limit of each item they keep in what they face`.
- Under Terminals (or Storage), add:
  `- **Portable Vault:** a Vault Chest to carry. Use it to open a terminal over the disk inside, anywhere, with no network.`
- Under Storage, the first bullet: `in ten tiers, from Copper (1,024 items) to Singularity (over 268 million)`.
- Under Storage, after the Disk Drive sentence: `A broken drive keeps its disks inside, like a shulker box.`
- Under Autocrafting, Machines, add:
  `- **Accelerator Cards** in a Pattern Provider or Interface make the machines it's attached to run 2, 4 or 8 times as fast, paid for in FE.`
- Under Automation, add:
  `- **Storage Monitors** show how much of an item the network holds, on a screen on a cable; **Conversion Monitors** also put that item in and take it out.`
- Under Automation, add:
  `- **Vacuums** pull dropped items around them into the network: a mob farm's drops go straight into storage.`
- Under Wireless, add:
  `- The **Auto-stock Card** keeps set amounts of your everyday items in your inventory, and can send junk you pick up straight into storage.`
- Under Automation, replace the Level Emitters bullet with:
  `- **Level Emitters** give a redstone signal by how much of something the network holds, latched from low to full for farms, while a job crafts it, or **to craft it**: a job that needs what your farm makes turns the farm on until enough has come in.`

## The project logo

Separate from both: a square image (the Vault Chest or a Disk Drive front on a plain background, large and simple,
since it is shown small in search results and the app).

## How the two connect

- **The gallery** (the project's Images tab) holds pictures for the Gallery page of your project, each with a title and
  description. Uploading one there does not put it in the description. CurseForge asks for at least one in-game image in
  the gallery.
- **The description** shows an image only where it names that image's web address. To use a gallery image there, open
  it on your project's public Gallery page, copy the image's address (right-click, Copy image address: a
  `media.forgecdn.net` link) and put it in the description: in the Markdown editor as `![Caption](address)`, in the
  visual editor with its insert-image button.
- **Or upload in the description editor itself**, where its image button offers one. Those pictures are kept for the
  description only and don't appear in the gallery.
