package dev.ironvault.menu;

import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.crafting.PatternItem;
import dev.ironvault.setup.ModItems;
import dev.ironvault.setup.ModMenus;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import org.jspecify.annotations.Nullable;

/**
 * Pattern Encoding Terminal: a terminal with a ghost grid for writing patterns. The grid only records
 * which items (and, for processing, how many) a pattern uses; nothing is taken from the player.
 * <ul>
 *     <li>Crafting mode: a 3x3 grid; the result comes from the recipe.</li>
 *     <li>Processing mode: up to 9 inputs and 3 outputs with amounts, for a machine to process. With Faces on, clicking
 *     an input picks the face of the machine it goes into (an Advanced Pattern Provider follows it).</li>
 *     <li>Stonecutting mode: one input; clicking the result picks another of the stonecutter's results.</li>
 *     <li>Smithing mode: template, base and addition; the result comes from the recipe.</li>
 * </ul>
 * The check button writes the grid onto a Blank Pattern (or rewrites the pattern in the output slot).
 */
public class PatternTerminalMenu extends GridMenu {
    public static final int SECTION_H = 54;
    /** Positions within the section, relative to {@link TerminalLayout#sectionX()} and {@link TerminalLayout#sectionY()}. */
    public static final int MODE_X = 0;
    /** The grid starts right of the 2x2 mode buttons; the arrow and the result move over with it. */
    public static final int GRID_X = 28;
    public static final int ARROW_X = 85;
    public static final int OUT_X = 116;
    public static final int PATTERN_X = 144;
    public static final int BLANK_Y = 0;
    public static final int ENCODED_Y = 36;

    public static final int BUTTON_ENCODE = 0;
    public static final int BUTTON_CRAFTING = 1;
    public static final int BUTTON_PROCESSING = 2;
    public static final int BUTTON_CLEAR = 3;
    public static final int BUTTON_SUBSTITUTES = 4;
    public static final int BUTTON_STONECUTTING = 5;
    public static final int BUTTON_SMITHING = 6;
    public static final int BUTTON_FACES = 7;
    public static final int BUTTON_STONE_NEXT = 8;
    public static final int BUTTON_STONE_PREV = 9;
    /** Encode and upload on or off. */
    public static final int BUTTON_UPLOAD = 10;
    /** Processing mode: every amount in the grid times 2 or 3, or divided by 2 or 3. */
    public static final int BUTTON_TIMES_2 = 11;
    public static final int BUTTON_DIVIDE_2 = 12;
    public static final int BUTTON_TIMES_3 = 13;
    public static final int BUTTON_DIVIDE_3 = 14;

    public static final int INPUT_START = 0;
    public static final int OUTPUT_START = INPUT_START + PatternData.INPUTS;
    public static final int BLANK_SLOT = OUTPUT_START + PatternData.OUTPUTS;
    public static final int ENCODED_SLOT = BLANK_SLOT + 1;

    private final PatternEncoder encoder;

    public static PatternTerminalMenu client(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        boolean wireless = buf.readBoolean();
        TerminalKind tab = TerminalKind.readTab(buf);
        // A Wireless Pattern Encoding Terminal has the card slots; a Universal Terminal's Pattern tab only leaves room for them
        net.minecraft.world.Container upgrades = wireless && tab == null
                ? new net.minecraft.world.SimpleContainer(dev.ironvault.item.WirelessTerminalItem.SLOTS) : null;
        PatternTerminalMenu menu = new PatternTerminalMenu(id, inventory, null, new PatternEncoder(() -> { }), upgrades);
        menu.setUniversalTab(tab);
        menu.setWireless(wireless);
        return menu;
    }

    public PatternTerminalMenu(int id, Inventory inventory, @Nullable GridHost host, PatternEncoder encoder) {
        this(id, inventory, host, encoder, null);
    }

    /** With {@code upgrades}, the card slots of a Wireless Pattern Encoding Terminal. */
    public PatternTerminalMenu(int id, Inventory inventory, @Nullable GridHost host, PatternEncoder encoder,
                               net.minecraft.world.@Nullable Container upgrades) {
        super(ModMenus.PATTERN_TERMINAL.get(), id, inventory, host);
        this.encoder = encoder;
        for (int i = 0; i < PatternData.INPUTS; i++) addSlot(new GhostSlot(encoder.inputs, i, false));
        for (int i = 0; i < PatternData.OUTPUTS; i++) addSlot(new GhostSlot(encoder.outputs, i, true));
        addSlot(new PatternSlot(PatternEncoder.BLANK, BLANK_Y));
        addSlot(new PatternSlot(PatternEncoder.ENCODED, ENCODED_Y));
        addPlayerSlots();
        addUpgradeSlots(upgrades);
        // Keeps the client's mode in step with the server's
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return encoder.mode().ordinal() | (encoder.substitutes() ? 4 : 0) | (encoder.editingFaces() ? 8 : 0) | (encoder.upload() ? 16 : 0);
            }

            @Override
            public void set(int value) {
                encoder.setMode(PatternEncoder.Mode.values()[Math.min(value & 3, PatternEncoder.Mode.values().length - 1)]);
                encoder.setSubstitutes((value & 4) != 0);
                encoder.setEditingFaces((value & 8) != 0);
                encoder.setUpload((value & 16) != 0);
            }
        });
        // Each input's face (sent as 0 for any, 1 to 6 for the directions)
        for (int i = 0; i < PatternData.INPUTS; i++) {
            int input = i;
            addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return encoder.face(input) + 1;
                }

                @Override
                public void set(int value) {
                    encoder.setFace(input, value - 1);
                }
            });
        }
        // The stonecutter result picked, and how many there are
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                return Math.min(encoder.stoneChoice(), 0xFF) | Math.min(encoder.stoneOptions(), 0x7F) << 8;
            }

            @Override
            public void set(int value) {
                encoder.setStoneState(value & 0xFF, value >> 8 & 0x7F);
            }
        });
        applyLayout(defaultLayout());
        refresh();
    }

    public PatternEncoder encoder() {
        return encoder;
    }

    public boolean isProcessing() {
        return encoder.isProcessing();
    }

    public PatternEncoder.Mode mode() {
        return encoder.mode();
    }

    /** Whether clicking a processing input picks its face. */
    public boolean editingFaces() {
        return encoder.isProcessing() && encoder.editingFaces();
    }

    public boolean substitutes() {
        return encoder.substitutes();
    }

    @Override
    public int sectionHeight() {
        return SECTION_H;
    }

    @Override
    public void applyLayout(TerminalLayout layout) {
        super.applyLayout(layout);
        int sx = layout.sectionX();
        int sy = layout.sectionY();
        PatternEncoder.Mode mode = mode();
        for (int i = 0; i < PatternData.INPUTS; i++) {
            Slot s = slots.get(INPUT_START + i);
            // The stonecutter's one input sits in the middle; the smithing table's three run across the middle row
            int column = mode == PatternEncoder.Mode.STONECUTTING ? 1 : mode == PatternEncoder.Mode.SMITHING ? i : i % 3;
            int row = mode == PatternEncoder.Mode.STONECUTTING || mode == PatternEncoder.Mode.SMITHING ? 1 : i / 3;
            s.x = sx + GRID_X + column * 18;
            s.y = sy + row * 18;
        }
        // A crafting result sits in the middle row; processing outputs fill the column
        boolean proc = isProcessing();
        for (int i = 0; i < PatternData.OUTPUTS; i++) {
            Slot s = slots.get(OUTPUT_START + i);
            s.x = sx + OUT_X;
            s.y = sy + (proc ? i * 18 : 18);
        }
        slots.get(BLANK_SLOT).x = sx + PATTERN_X;
        slots.get(BLANK_SLOT).y = sy + BLANK_Y;
        slots.get(ENCODED_SLOT).x = sx + PATTERN_X;
        slots.get(ENCODED_SLOT).y = sy + ENCODED_Y;
    }

    /** Recomputes the crafting result on the server. */
    private void refresh() {
        if (playerInventory.player.level() instanceof ServerLevel level) encoder.refresh(level);
    }

    public static boolean isGhost(int slot) {
        return slot >= INPUT_START && slot < BLANK_SLOT;
    }

    /** Whether a ghost slot can be set by hand: the inputs the mode uses, outputs only in processing mode. */
    public boolean isEditableGhost(int slot) {
        return slot >= INPUT_START && slot < INPUT_START + mode().inputSlots() || slot >= OUTPUT_START && slot < BLANK_SLOT && isProcessing();
    }

    /** Whether a ghost input is in use in this mode (the stonecutter uses one, the smithing table three). */
    public boolean usesInput(int slot) {
        return slot >= INPUT_START && slot < INPUT_START + mode().inputSlots();
    }

    /**
     * What a ghost slot may hold given {@code stack}: amounts beyond 1 and fluids (marker stacks, see
     * {@link GhostFluid}) only in processing mode.
     */
    private static ItemStack ghostValue(ItemStack stack, boolean processing) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (dev.ironvault.crafting.GhostChemical.isChemical(stack)) {
            return processing ? dev.ironvault.crafting.GhostChemical.stack(dev.ironvault.crafting.GhostChemical.resource(stack),
                    dev.ironvault.crafting.GhostChemical.amount(stack)) : ItemStack.EMPTY;
        }
        if (GhostFluid.isFluid(stack)) {
            FluidStack fluid = GhostFluid.fluid(stack);
            return processing && !fluid.isEmpty() ? GhostFluid.stack(FluidResource.of(fluid), fluid.getAmount()) : ItemStack.EMPTY;
        }
        return stack.copyWithCount(Math.clamp(stack.getCount(), 1, processing ? PatternEncoder.MAX_AMOUNT : 1));
    }

    /** Sets a ghost slot (from a JEI drag or the scroll wheel). */
    public void setGhost(int slot, ItemStack stack) {
        if (!isEditableGhost(slot)) return;
        slots.get(slot).set(ghostValue(stack, isProcessing()));
        refresh();
    }

    /** Fills the whole grid from a JEI recipe. Fluids come as {@link GhostFluid} marker stacks. */
    public void setRecipe(boolean processingMode, List<ItemStack> inputs, List<ItemStack> outputs) {
        setRecipe(processingMode, inputs, outputs, List.of());
    }

    /**
     * As above; for a crafting recipe whose items make no recipe as given, tries the {@code alternatives} for each slot
     * (slots given the same item together, so two of a wrong item are swapped as a pair) until the grid makes something.
     */
    public void setRecipe(boolean processingMode, List<ItemStack> inputs, List<ItemStack> outputs, List<List<ItemStack>> alternatives) {
        setRecipe(processingMode ? PatternEncoder.Mode.PROCESSING : PatternEncoder.Mode.CRAFTING, inputs, outputs, alternatives);
    }

    /** As above, in any mode: a stonecutter recipe picks its result, a smithing recipe fills template, base and addition. */
    public void setRecipe(PatternEncoder.Mode mode, List<ItemStack> inputs, List<ItemStack> outputs, List<List<ItemStack>> alternatives) {
        boolean processingMode = mode == PatternEncoder.Mode.PROCESSING;
        encoder.setMode(mode);
        encoder.clear();
        if (mode == PatternEncoder.Mode.STONECUTTING || mode == PatternEncoder.Mode.SMITHING) {
            for (int i = 0; i < Math.min(inputs.size(), mode.inputSlots()); i++) encoder.inputs.setItem(i, ghostValue(inputs.get(i), false));
            if (mode == PatternEncoder.Mode.STONECUTTING && !outputs.isEmpty()) encoder.wantStoneResult(outputs.getFirst());
            refresh();
            broadcastChanges();
            return;
        }
        for (int i = 0; i < Math.min(inputs.size(), PatternData.INPUTS); i++) {
            encoder.inputs.setItem(i, ghostValue(inputs.get(i), processingMode));
        }
        if (processingMode) {
            for (int i = 0; i < Math.min(outputs.size(), PatternData.OUTPUTS); i++) {
                encoder.outputs.setItem(i, ghostValue(outputs.get(i), true));
            }
        }
        refresh();
        if (!processingMode && encoder.outputs.getItem(0).isEmpty()) fitAlternatives(alternatives);
        if (!processingMode && encoder.outputs.getItem(0).isEmpty()) fitFromHeld();
        broadcastChanges();
    }

    /**
     * Last resort for a grid that makes nothing: a viewer can only show an item without the data the recipe looks for (a
     * jetpack with no tier, when the recipe takes any tier-2 jetpack). Tries copies of that item the player carries or
     * the network stores, each stripped of the data the recipe doesn't need (a jetpack's charge), so the pattern records
     * the kind of item, not one particular copy.
     */
    private void fitFromHeld() {
        java.util.Set<net.minecraft.world.item.Item> tried = new java.util.HashSet<>();
        for (int i = 0; i < PatternData.INPUTS; i++) {
            ItemStack first = encoder.inputs.getItem(i).copy();
            if (first.isEmpty() || GhostFluid.isFluid(first) || !tried.add(first.getItem())) continue;
            List<Integer> group = new java.util.ArrayList<>();
            for (int j = 0; j < PatternData.INPUTS; j++) {
                if (ItemStack.isSameItemSameComponents(encoder.inputs.getItem(j), first)) group.add(j);
            }
            for (ItemStack copy : heldCopies(first)) {
                if (!setGroup(group, copy)) continue;
                // The data the recipe doesn't look at comes off again
                ItemStack lean = copy;
                for (var entry : copy.getComponentsPatch().entrySet()) {
                    if (entry.getValue().isEmpty()) continue;
                    ItemStack without = lean.copy();
                    without.remove(entry.getKey());
                    if (setGroup(group, without)) lean = without;
                }
                setGroup(group, lean);
                return;
            }
            setGroup(group, first);
        }
    }

    /** Puts {@code stack} in every slot of {@code group}; whether the grid then makes something. */
    private boolean setGroup(List<Integer> group, ItemStack stack) {
        for (int j : group) encoder.inputs.setItem(j, stack.copyWithCount(1));
        refresh();
        return !encoder.outputs.getItem(0).isEmpty();
    }

    /** Copies of an item with other data than {@code stack}: in the player's inventory, then in the network. */
    private List<ItemStack> heldCopies(ItemStack stack) {
        List<ItemStack> found = new java.util.ArrayList<>();
        var inventory = playerInventory;
        for (int i = 0; i < inventory.getContainerSize() && found.size() < 16; i++) {
            ItemStack s = inventory.getItem(i);
            if (s.is(stack.getItem()) && !ItemStack.isSameItemSameComponents(s, stack)) found.add(s.copyWithCount(1));
        }
        var network = network();
        if (network != null) {
            for (var res : network.snapshot().keySet()) {
                if (found.size() >= 32) break;
                if (res.getItem() == stack.getItem() && !ItemStack.isSameItemSameComponents(res.toStack(1), stack)) found.add(res.toStack(1));
            }
        }
        return found;
    }

    private void fitAlternatives(List<List<ItemStack>> alternatives) {
        java.util.Set<Integer> tried = new java.util.HashSet<>();
        for (int i = 0; i < Math.min(alternatives.size(), PatternData.INPUTS); i++) {
            if (alternatives.get(i).isEmpty() || !tried.add(i)) continue;
            ItemStack first = encoder.inputs.getItem(i).copy();
            // Every slot holding the same item, swapped together
            List<Integer> group = new java.util.ArrayList<>();
            for (int j = 0; j < PatternData.INPUTS; j++) {
                if (ItemStack.isSameItemSameComponents(encoder.inputs.getItem(j), first)) {
                    group.add(j);
                    tried.add(j);
                }
            }
            for (ItemStack alt : alternatives.get(i)) {
                if (alt.isEmpty() || ItemStack.isSameItemSameComponents(alt, first)) continue;
                for (int j : group) encoder.inputs.setItem(j, ghostValue(alt, false));
                refresh();
                if (!encoder.outputs.getItem(0).isEmpty()) return;
            }
            for (int j : group) encoder.inputs.setItem(j, first.copy());
            refresh();
        }
    }

    // ------------------------------------------------------------------ encode and upload

    public boolean upload() {
        return encoder.upload();
    }

    /** The places the pattern in the encoded slot could go, worked out on the server. */
    private List<dev.ironvault.crafting.PatternUpload.Target> uploadTargets(PatternData data) {
        return dev.ironvault.crafting.PatternUpload.targets(network(), data.processing(), encoder.machines());
    }

    /**
     * Uploads the pattern just encoded: into the first Autocrafter with room (crafting kinds), or the first provider beside
     * one of the recipe's machines (processing). A processing pattern with no such provider asks the player to pick one
     * of the providers with room; with no room anywhere the pattern stays in the encoded slot, and the player is told why.
     */
    private void uploadEncoded(ServerPlayer player) {
        ItemStack encoded = encoder.patterns.getItem(PatternEncoder.ENCODED);
        PatternData data = dev.ironvault.crafting.PatternItem.data(encoded);
        if (data == null) return;
        var targets = uploadTargets(data);
        var target = dev.ironvault.crafting.PatternUpload.auto(targets, data.processing());
        if (target != null) {
            moveEncodedTo(player, target);
        } else if (data.processing() && dev.ironvault.crafting.PatternUpload.anyRoom(targets)) {
            List<dev.ironvault.crafting.PatternUpload.View> views = new java.util.ArrayList<>();
            for (var t : targets) if (t.free() > 0 && views.size() < dev.ironvault.packet.UploadChoicesPayload.MAX) views.add(dev.ironvault.crafting.PatternUpload.View.of(t));
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new dev.ironvault.packet.UploadChoicesPayload(containerId, views));
        } else {
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(data.processing()
                    ? "message.ironvault.upload.no_provider" : "message.ironvault.upload.no_autocrafter").withStyle(net.minecraft.ChatFormatting.YELLOW));
        }
    }

    /** The player picked where the pattern in the encoded slot goes (see {@link dev.ironvault.packet.UploadPickPayload}). */
    public void uploadTo(ServerPlayer player, net.minecraft.core.BlockPos pos, int side) {
        PatternData data = dev.ironvault.crafting.PatternItem.data(encoder.patterns.getItem(PatternEncoder.ENCODED));
        if (data == null) return;
        var target = dev.ironvault.crafting.PatternUpload.find(uploadTargets(data), pos, side);
        if (target == null || target.free() <= 0) {
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.ironvault.upload.gone")
                    .withStyle(net.minecraft.ChatFormatting.YELLOW));
            return;
        }
        moveEncodedTo(player, target);
    }

    private void moveEncodedTo(ServerPlayer player, dev.ironvault.crafting.PatternUpload.Target target) {
        ItemStack encoded = encoder.patterns.getItem(PatternEncoder.ENCODED);
        if (encoded.isEmpty() || !dev.ironvault.crafting.PatternUpload.put(target, encoded)) return;
        encoder.patterns.setItem(PatternEncoder.ENCODED, ItemStack.EMPTY);
        encoder.patterns.setChanged();
        // (the slots sync on the next tick, as any change does)
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.ironvault.upload.done", target.name()));
    }

    // ------------------------------------------------------------------ the pattern tree

    /**
     * The pattern tree behind the grid's pattern (see {@link dev.ironvault.crafting.PatternTree}), with the player's
     * changes; with {@code encode}, and Blank Patterns enough (carried, in the terminal, or in storage), the patterns
     * are written and go into the player's inventory.
     */
    public dev.ironvault.packet.PatternTreePayload tree(ServerPlayer player, java.util.Map<net.neoforged.neoforge.transfer.item.ItemResource,
            dev.ironvault.crafting.PatternTree.Choice> choices, boolean encode) {
        ServerLevel level = player.level();
        encoder.refresh(level);
        PatternData root = encoder.pattern();
        if (root == null || root.output().isEmpty()) {
            return new dev.ironvault.packet.PatternTreePayload(containerId, List.of(), 0, 0, false, false);
        }
        var network = network();
        java.util.Set<net.neoforged.neoforge.transfer.resource.Resource> patterned = network == null ? java.util.Set.of() : network.patterns().keySet();
        java.util.function.ToLongFunction<net.neoforged.neoforge.transfer.item.ItemResource> stored = network == null ? r -> 0 : network::count;
        var result = dev.ironvault.crafting.PatternTree.build(root, level, patterned, stored, choices, encoder.substitutes());
        int needed = result.patterns().size();
        int have = blanks(player);
        boolean done = false;
        // With upload on: where each pattern would go (crafting kinds into Autocrafters, the tree's furnace patterns into
        // providers by a furnace), counting slots down as they fill; what has nowhere to go goes to the inventory
        boolean upload = encoder.upload();
        var crafters = upload ? dev.ironvault.crafting.PatternUpload.targets(network, false, java.util.Set.of()) : List.<dev.ironvault.crafting.PatternUpload.Target>of();
        var providers = upload ? dev.ironvault.crafting.PatternUpload.targets(network, true, dev.ironvault.crafting.PatternUpload.FURNACE)
                : List.<dev.ironvault.crafting.PatternUpload.Target>of();
        int[] room = upload ? uploadRoom(result.patterns(), crafters, providers) : new int[3];
        if (encode && needed > 0 && have >= needed) {
            takeBlanks(player, needed);
            int uploaded = 0;
            for (PatternData data : result.patterns()) {
                ItemStack pattern = new ItemStack(ModItems.ENCODED_PATTERN.get());
                pattern.set(dev.ironvault.setup.ModComponents.PATTERN.get(), data);
                if (upload && uploadOne(pattern, data.processing() ? providers : crafters, data.processing())) {
                    uploaded++;
                } else {
                    player.getInventory().placeItemBackInInventory(pattern);
                }
            }
            level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.0f);
            player.sendOverlayMessage(!upload ? net.minecraft.network.chat.Component.translatable("message.ironvault.tree.encoded", needed)
                    : uploaded == needed ? net.minecraft.network.chat.Component.translatable("message.ironvault.tree.uploaded", needed)
                    : net.minecraft.network.chat.Component.translatable("message.ironvault.tree.uploaded_some", needed, uploaded, needed - uploaded));
            done = true;
            have -= needed;
            if (upload) room = uploadRoom(List.of(), crafters, providers);
        }
        List<dev.ironvault.packet.PatternTreePayload.Row> rows = new java.util.ArrayList<>();
        for (var row : result.rows()) {
            PatternData p = row.pattern();
            int kind = p == null ? dev.ironvault.packet.PatternTreePayload.CRAFTING : p.processing() ? dev.ironvault.packet.PatternTreePayload.PROCESSING
                    : switch (p.kind()) {
                        case STONECUTTING -> dev.ironvault.packet.PatternTreePayload.STONECUTTING;
                        case SMITHING -> dev.ironvault.packet.PatternTreePayload.SMITHING;
                        default -> dev.ironvault.packet.PatternTreePayload.CRAFTING;
                    };
            List<ItemStack> inputs = new java.util.ArrayList<>();
            if (p != null) {
                for (var e : p.ingredients().entrySet()) {
                    if (inputs.size() < 9 && e.getKey() instanceof net.neoforged.neoforge.transfer.item.ItemResource item) {
                        inputs.add(item.toStack((int) Math.min(99, e.getValue())));
                    }
                }
            }
            rows.add(new dev.ironvault.packet.PatternTreePayload.Row(row.item().toStack(1), row.depth(), row.status().ordinal(), row.recipe(),
                    row.recipes(), kind, inputs, row.stored()));
        }
        return new dev.ironvault.packet.PatternTreePayload(containerId, rows, needed, have, result.truncated(), done, upload, room[0], room[1], room[2]);
    }

    /**
     * For the tree's patterns with upload on: how many would be uploaded, and how many crafting and processing patterns
     * would find no free slot (and go to the inventory instead). Doesn't change the targets.
     */
    private static int[] uploadRoom(List<PatternData> patterns, List<dev.ironvault.crafting.PatternUpload.Target> crafters,
                                    List<dev.ironvault.crafting.PatternUpload.Target> providers) {
        int craftingRoom = 0;
        int processingRoom = 0;
        for (var t : crafters) craftingRoom += Math.max(0, t.free());
        for (var t : providers) if (t.matches()) processingRoom += Math.max(0, t.free());
        int crafting = 0;
        int processing = 0;
        for (PatternData p : patterns) {
            if (p.processing()) processing++;
            else crafting++;
        }
        int craftingShort = Math.max(0, crafting - craftingRoom);
        int processingShort = Math.max(0, processing - processingRoom);
        return new int[] {crafting + processing - craftingShort - processingShort, craftingShort, processingShort};
    }

    /** Puts one of the tree's patterns into the first target with room (a provider by a furnace, for processing). */
    private static boolean uploadOne(ItemStack pattern, List<dev.ironvault.crafting.PatternUpload.Target> targets, boolean processing) {
        for (int i = 0; i < targets.size(); i++) {
            var t = targets.get(i);
            if (t.free() <= 0 || processing && !t.matches()) continue;
            if (!dev.ironvault.crafting.PatternUpload.put(t, pattern)) continue;
            targets.set(i, dev.ironvault.crafting.PatternUpload.free(t, t.free() - 1));
            return true;
        }
        return false;
    }

    /** Blank Patterns the player can use: in the terminal's blank slot, carried, and in storage. */
    private int blanks(ServerPlayer player) {
        long n = encoder.patterns.getItem(PatternEncoder.BLANK).getCount();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(ModItems.BLANK_PATTERN.get())) n += inventory.getItem(i).getCount();
        }
        var network = network();
        if (network != null) n += network.count(net.neoforged.neoforge.transfer.item.ItemResource.of(ModItems.BLANK_PATTERN.get()));
        return (int) Math.min(Integer.MAX_VALUE, n);
    }

    /** Uses up Blank Patterns: the terminal's first, then carried ones, then stored ones. */
    private void takeBlanks(ServerPlayer player, int count) {
        int left = count;
        ItemStack slot = encoder.patterns.getItem(PatternEncoder.BLANK);
        int fromSlot = Math.min(left, slot.getCount());
        if (fromSlot > 0) {
            slot.shrink(fromSlot);
            encoder.patterns.setChanged();
            left -= fromSlot;
        }
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
            ItemStack s = inventory.getItem(i);
            if (!s.is(ModItems.BLANK_PATTERN.get())) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        var network = network();
        if (left > 0 && network != null) network.extract(net.neoforged.neoforge.transfer.item.ItemResource.of(ModItems.BLANK_PATTERN.get()), left, false);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        switch (id) {
            case BUTTON_ENCODE -> {
                if (player.level() instanceof ServerLevel level && encoder.encode(level)) {
                    level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,
                            net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.2f);
                    if (encoder.upload() && player instanceof ServerPlayer serverPlayer) uploadEncoded(serverPlayer);
                }
            }
            case BUTTON_UPLOAD -> encoder.setUpload(!encoder.upload());
            case BUTTON_CRAFTING, BUTTON_PROCESSING, BUTTON_STONECUTTING, BUTTON_SMITHING -> {
                encoder.setMode(switch (id) {
                    case BUTTON_PROCESSING -> PatternEncoder.Mode.PROCESSING;
                    case BUTTON_STONECUTTING -> PatternEncoder.Mode.STONECUTTING;
                    case BUTTON_SMITHING -> PatternEncoder.Mode.SMITHING;
                    default -> PatternEncoder.Mode.CRAFTING;
                });
                refresh();
            }
            case BUTTON_FACES -> encoder.setEditingFaces(!encoder.editingFaces());
            case BUTTON_STONE_NEXT, BUTTON_STONE_PREV -> {
                encoder.cycleStone(id == BUTTON_STONE_PREV);
                refresh();
            }
            case BUTTON_CLEAR -> {
                encoder.clear();
                refresh();
            }
            case BUTTON_SUBSTITUTES -> encoder.setSubstitutes(!encoder.substitutes());
            case BUTTON_TIMES_2, BUTTON_DIVIDE_2, BUTTON_TIMES_3, BUTTON_DIVIDE_3 -> {
                int factor = id == BUTTON_TIMES_3 || id == BUTTON_DIVIDE_3 ? 3 : 2;
                if (!encoder.scale(factor, id == BUTTON_DIVIDE_2 || id == BUTTON_DIVIDE_3)) return false;
            }
            default -> {
                return super.clickMenuButton(player, id);
            }
        }
        return true;
    }

    /**
     * Ghost slots: left-click with an item sets the slot to it (the whole stack in processing mode),
     * right-click sets one or adds one, an empty hand clears (right-click takes one off in processing mode).
     * In processing mode, left-click with a bucket or tank sets its fluid instead (or adds to the same
     * fluid); right-click still sets the container item itself.
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (!isGhost(slotIndex)) {
            super.clicked(slotIndex, button, input, player);
            return;
        }
        // Stonecutting: clicking the result picks the next one (right-click the one before)
        if (slotIndex == OUTPUT_START && mode() == PatternEncoder.Mode.STONECUTTING && input == ContainerInput.PICKUP) {
            encoder.cycleStone(button == 1);
            refresh();
            return;
        }
        // Faces on: clicking an input picks the face it goes into (right-click the one before)
        if (editingFaces() && slotIndex < OUTPUT_START && input == ContainerInput.PICKUP) {
            encoder.cycleFace(slotIndex - INPUT_START, button == 1);
            return;
        }
        if (!isEditableGhost(slotIndex)) return;
        Slot slot = slots.get(slotIndex);
        ItemStack current = slot.getItem();
        ItemStack carried = getCarried();
        boolean proc = isProcessing();
        ItemStack next = current;
        if (input == ContainerInput.QUICK_MOVE || input == ContainerInput.THROW) {
            next = ItemStack.EMPTY;
        } else if (input == ContainerInput.PICKUP) {
            // Mekanism chemicals as fluids are: a held tank lists its chemical, a bucket (1,000 mB) a click
            var heldChemical = proc && button == 0 ? dev.ironvault.storage.Chemicals.contained(carried) : dev.ironvault.storage.ChemicalResource.EMPTY;
            var ghostChemical = dev.ironvault.crafting.GhostChemical.resource(current);
            int chemicalAmount = dev.ironvault.crafting.GhostChemical.amount(current);
            FluidStack held = proc && button == 0 && heldChemical.isEmpty() ? FluidUtil.getFirstStackContained(carried) : FluidStack.EMPTY;
            FluidStack ghost = GhostFluid.fluid(current);
            if (carried.isEmpty() && !ghostChemical.isEmpty()) {
                next = button == 1 && chemicalAmount > FluidType.BUCKET_VOLUME
                        ? dev.ironvault.crafting.GhostChemical.stack(ghostChemical, chemicalAmount - FluidType.BUCKET_VOLUME) : ItemStack.EMPTY;
            } else if (!heldChemical.isEmpty()) {
                next = dev.ironvault.crafting.GhostChemical.stack(heldChemical,
                        heldChemical.equals(ghostChemical) ? chemicalAmount + FluidType.BUCKET_VOLUME : FluidType.BUCKET_VOLUME);
            } else if (carried.isEmpty() && !ghost.isEmpty()) {
                // A bucket less, or clear
                next = button == 1 && ghost.getAmount() > FluidType.BUCKET_VOLUME
                        ? GhostFluid.stack(FluidResource.of(ghost), ghost.getAmount() - FluidType.BUCKET_VOLUME) : ItemStack.EMPTY;
            } else if (carried.isEmpty()) {
                next = button == 1 && proc && current.getCount() > 1 ? current.copyWithCount(current.getCount() - 1) : ItemStack.EMPTY;
            } else if (!held.isEmpty()) {
                int amount = FluidStack.isSameFluidSameComponents(held, ghost) ? ghost.getAmount() + held.getAmount() : held.getAmount();
                next = GhostFluid.stack(FluidResource.of(held), amount);
            } else if (button == 0) {
                next = carried.copyWithCount(proc ? carried.getCount() : 1);
            } else {
                next = proc && ItemStack.isSameItemSameComponents(current, carried)
                        ? current.copyWithCount(Math.min(PatternEncoder.MAX_AMOUNT, current.getCount() + 1))
                        : carried.copyWithCount(1);
            }
        } else {
            return;
        }
        slot.set(next);
        refresh();
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !isGhost(slot.index) && super.canDragTo(slot);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return !isGhost(target.index) && super.canTakeItemForPickAll(carried, target);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (isGhost(slotIndex)) return ItemStack.EMPTY;
        if (slotIndex == BLANK_SLOT || slotIndex == ENCODED_SLOT) {
            Slot slot = slots.get(slotIndex);
            moveItemStackTo(slot.getItem(), playerSlotStart(), playerSlotStart() + 36, true);
            slot.setChanged();
            return ItemStack.EMPTY;
        }
        // Blank Patterns from the inventory go into the blank slot rather than the network
        if (slotIndex >= playerSlotStart() && slotIndex < playerSlotStart() + 36
                && slots.get(slotIndex).getItem().is(ModItems.BLANK_PATTERN.get())) {
            Slot slot = slots.get(slotIndex);
            moveItemStackTo(slot.getItem(), BLANK_SLOT, BLANK_SLOT + 1, false);
            slot.setChanged();
            return ItemStack.EMPTY;
        }
        return super.quickMoveStack(player, slotIndex);
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // Without a host (should not happen) the patterns would vanish: give them back.
        if (host == null && player instanceof ServerPlayer) {
            for (ItemStack s : encoder.drops()) player.getInventory().placeItemBackInInventory(s);
            encoder.patterns.clearContent();
        }
    }

    /** A ghost slot: shows an item, never holds a real one. Outputs 2 and 3 only show in processing mode. */
    private class GhostSlot extends Slot {
        private final boolean output;

        GhostSlot(Container container, int index, boolean output) {
            super(container, index, 0, 0);
            this.output = output;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return PatternEncoder.MAX_AMOUNT;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return PatternEncoder.MAX_AMOUNT;
        }

        @Override
        public boolean isActive() {
            return output ? getContainerSlot() == 0 || isProcessing() : getContainerSlot() < mode().inputSlots();
        }

        @Override
        public boolean isFake() {
            return true;
        }
    }

    /** Blank Pattern in, encoded pattern out. Putting an encoded pattern in loads it into the grid. */
    private class PatternSlot extends Slot {
        PatternSlot(int index, int y) {
            super(encoder.patterns, index, 0, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return container.canPlaceItem(getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return getContainerSlot() == PatternEncoder.ENCODED ? 1 : 64;
        }

        @Override
        public void setByPlayer(ItemStack stack, ItemStack previous) {
            super.setByPlayer(stack, previous);
            PatternData data = PatternItem.data(stack);
            if (getContainerSlot() == PatternEncoder.ENCODED && data != null && !ItemStack.matches(stack, previous)) {
                encoder.load(data);
                refresh();
            }
        }
    }
}
