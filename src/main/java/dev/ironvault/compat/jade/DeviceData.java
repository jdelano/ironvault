package dev.ironvault.compat.jade;

import dev.ironvault.Ironvault;
import dev.ironvault.bus.CableBusBlock;
import dev.ironvault.bus.CableBusBlockEntity;
import dev.ironvault.bus.LevelEmitterPart;
import dev.ironvault.bus.Part;
import dev.ironvault.bus.TransferPart;
import dev.ironvault.bus.WorldPart;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.Resources;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.security.NetworkAccess;
import dev.ironvault.security.TrustData;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

/** What only the server knows about a network device: power, locks, the Autocrafter's job, a part's status. */
enum DeviceData implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    /** Shared with {@link DeviceTooltip}, so one Jade setting turns both off. */
    static final Identifier UID = Ironvault.id("device");

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlock() instanceof NetworkBlock) || !(accessor.getLevel() instanceof ServerLevel level)) return;
        StorageNetwork network = NetworkManager.get(level, accessor.getPosition());
        if (network != null) {
            if (!network.isPowered()) data.putBoolean("unpowered", true);
            if (NetworkAccess.enabled()) {
                Set<UUID> owners = NetworkAccess.lockOwners(network);
                if (!owners.isEmpty()) {
                    ListTag names = new ListTag();
                    for (String name : TrustData.get(level.getServer()).names(level.getServer(), new ArrayList<>(owners))) names.add(StringTag.valueOf(name));
                    data.put("locked", names);
                }
            }
        }
        BlockEntity be = accessor.getBlockEntity();
        if (be instanceof AutocrafterBlockEntity crafter) {
            CraftingJob job = crafter.jobs().stream().findFirst().orElse(null);
            if (job == null) {
                if (crafter.isHelping()) {
                    data.putBoolean("helping", true);
                    if (crafter.helpStep() != null) data.put("helpStep", accessor.encodeAsNbt(Resources.STREAM_CODEC, crafter.helpStep()));
                }
            } else {
                data.put("job", accessor.encodeAsNbt(Resources.STREAM_CODEC, job.target));
                data.putInt("amount", job.amount);
                data.putInt("jobStatus", job.displayStatus());
                data.putInt("step", job.stepIndex());
                data.putInt("steps", job.stepCount());
                data.putInt("queue", crafter.queueSize());
            }
        }
        if (be instanceof CableBusBlockEntity bus) {
            CableBusBlock.Component piece = CableBusBlock.pick(bus, accessor.getBlockState(), accessor.getHitResult().getLocation());
            Part part = piece != null && piece.kind() == CableBusBlock.Component.Kind.PART && piece.side() != null ? bus.getPart(piece.side()) : null;
            String key = null;
            boolean alert = false;
            if (part instanceof WorldPart world) {
                key = world.statusKey();
                alert = WorldPart.isAlert(world.status());
            } else if (part instanceof TransferPart transfer) {
                int status = transfer.status();
                key = switch (status) {
                    case TransferPart.STATUS_NO_INVENTORY -> "gui.ironvault.status.no_inventory";
                    case TransferPart.STATUS_NO_NETWORK -> "gui.ironvault.status.no_network";
                    case TransferPart.STATUS_REDSTONE -> "gui.ironvault.status.redstone";
                    case TransferPart.STATUS_CRAFTING -> "gui.ironvault.exporter.crafting";
                    default -> null; // no power is said once for the whole device
                };
                alert = status == TransferPart.STATUS_NO_INVENTORY || status == TransferPart.STATUS_NO_NETWORK;
            } else if (part instanceof LevelEmitterPart emitter) {
                key = emitter.lit() ? "gui.ironvault.level_emitter.on" : "gui.ironvault.level_emitter.off";
            }
            if (key != null) {
                data.putString("part", key);
                if (alert) data.putBoolean("partAlert", true);
            }
        }
    }
}
