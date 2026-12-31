# Images for the CurseForge page

The description (`curseforge.md`) names its images by file name, as they are in `docs/images`. Those names only work on
GitHub. On CurseForge, each one has to be replaced by the address of the copy uploaded there (see "How the two connect"
at the end).

Status: **keep** (the screenshot in `docs/images` is still right), **retake** (the window or block has changed since it
was taken, in 0.5), **new** (nothing yet).

## In the description, top to bottom

| # | Section | File | Status | What it shows |
|---|---------|------|--------|---------------|
| 1 | Top (hero) | `overview.png` | retake | A tidy base at dusk: Disk Drives with lit fronts, Autocrafters, an Advanced Pattern Provider on a furnace row, cables with facades, with the Network Visualizer's overlay drawn over it. Wide (2:1), so it reads as a banner. |
| 2 | Terminals | `terminal_craftable.png` | retake | A full Terminal, 12 or so columns wide: items, a fluid and a chemical, a few "Craft" entries with the green corner, and a search such as `#c:ingots` in the box. |
| 3 | Autocrafting, Patterns | `pattern_terminal.png` | retake | The Pattern Encoding Terminal in Processing mode: an ore-processing recipe with a fluid input, face letters on the inputs, and the ×2 / ÷2 buttons. |
| 4 | Autocrafting, Patterns | `pattern_tree.png` | new | The pattern tree review list for something deep (a Piston or a Diamond Pickaxe from logs and ore): ticked rows, raw materials left out, a recipe choice arrow. |
| 5 | Autocrafting, Jobs | `craft_preview.png` | new (replaces `craft_request.png`) | The itemized Crafting Preview of a sizeable job, or its Tree view. It says more than the small Request Crafting window. |
| 6 | Autocrafting, Jobs | `crafting_status_terminal.png` | keep | Jobs waiting on furnaces, with time and fuel left. |
| 7 | Automation | `network_visualizer.png` | new | In the world: cyan cable lines and coloured device boxes through a wall or floor. |
| 8 | Automation | `cable_bus.png` | keep | Cable parts and facades. |
| 9 | Wireless | `wireless_hub.png` | keep | A Wireless Hub with three clients. |
| 10 | A 90s desktop look | `theme_comparison.png` | new (replaces `crafting_terminal.png`) | The same Crafting Terminal side by side in the classic look and in the vanilla theme. |

Ten images is about right for a page this long: one per section, never two in a row except where they compare.

## Gallery only

Everything above goes in the gallery too, plus these. Give each a title and a one-line description; the gallery shows
both.

| File | Status | Title | Description |
|------|--------|-------|-------------|
| `vault_chest.png` | keep | Vault Chest | Searchable storage on day one: no power, no cables. |
| `disk_drives.png` | new | Disk Drives | A wall of Disk Drives and Advanced Disk Drives, each disk's fill on the front. |
| `advanced_pattern_provider.png` | new | Advanced Pattern Provider | 45 patterns, each input into the face you pick. |
| `advanced_autocrafter.png` | retake | Advanced Autocrafter | Running a job, with its memory and upgrade cards. |
| `standalone_autocrafter.png` | new | Autocrafter on its own | Fed by pipes, Keep slots holding infusion crystals. |
| `pattern_editor.png` | new | Pattern Editor | Up to 27 patterns changed at once: multiply, divide or replace an ingredient. |
| `pattern_access_terminal.png` | retake | Pattern Access Terminal | Search by what a pattern makes; click to outline the machine. |
| `job_requester.png` | keep | Job Requester | Keeps items in stock, and says what a job is short of. |
| `level_emitter.png` | new | Level Emitter | "On to craft it": a job that needs cobblestone turns the generator on. |
| `fluid_request.png` | new | Request fluids | Request Crafting for 10 B of a fluid, in millibuckets. |
| `universal_terminal.png` | new | Universal Terminal | Every terminal as a tab, wireless. |
| `disk_workbench.png` | new | Disk Workbench | A disk's own filter, and moving contents between disks. |
| `chemicals.png` | new | Mekanism chemicals | Chemicals in a terminal and on Chemical Disks. |
| `jade.png` | new | Jade | A device's status at a glance. |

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
