# Images for the CurseForge page

The description (`curseforge.md`) names its images by file name, as they are in `docs/images`. Those names only work on
GitHub. On CurseForge, each one has to be replaced by the address of the copy uploaded there (see "How the two connect"
at the end).

Status: **ready** (in `docs/images`, taken in 0.9.0 unless it says otherwise) or **to take**.

## In the description, top to bottom

| # | Section | File | Status | What it shows |
|---|---------|------|--------|---------------|
| 1 | Top (hero) | `overview.png` | ready | A base from the corner: three tiers of Disk Drives with solar panels on top, Autocrafters and a lit furnace row with Pattern Providers, a desk of terminals, the Wireless Antenna and Hub. Wide (2:1). |
| 2 | Terminals | `terminal_craftable.png` | ready | The Terminal 12 columns wide: items, lava and water, and "Craft" entries with the green corner. |
| 3 | Autocrafting, Patterns | `pattern_terminal.png` | ready | The Pattern Encoding Terminal in Processing mode: 8 concrete powder and 1 B of water make 8 concrete, face letters on the inputs, the ×2 / ÷2 buttons. |
| 4 | Autocrafting, Patterns | `pattern_tree.png` | ready | The pattern tree list for a Crafter: parts to encode ticked, raw materials and parts with patterns left out, a choice of recipe. |
| 5 | Autocrafting, Jobs | `craft_preview.png` | ready | The itemized preview of 16 Sticky Pistons: from storage, crafted, totals, "Ready to start". |
| 6 | Autocrafting, Jobs | `crafting_status_terminal.png` | ready (0.5) | Jobs waiting on furnaces, with time and fuel left. |
| 7 | Automation | `network_visualizer.png` | ready | The same base as the hero, with the Network Visualizer's overlay: storage blue, crafting orange, terminals white, power yellow, wireless green. |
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
| `fluid_request.png` | ready | Request fluids | 10 B of lava requested from a terminal, made from cobblestone. |
| `level_emitter.png` | ready | Level Emitter | "On to craft it": a job that needs cobblestone turns the generator on. |
| `pattern_editor.png` | ready | Pattern Editor | Up to 27 patterns at once: multiply, divide, or replace an ingredient; the ones left unchanged are marked. |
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
