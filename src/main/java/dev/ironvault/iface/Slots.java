package dev.ironvault.iface;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * A row of slots that each hold one resource, in any amount, and take part in transactions: what a pipe puts in or
 * takes out is undone if its transaction is. Changes made outside a transaction (by the Interface itself, each tick)
 * go through {@link #set}.
 */
final class Slots<R extends Resource> {
    private record Saved<R>(int slot, R resource, int amount) {
    }

    private record Snapshot<R>(R resource, int amount) {
    }

    private final R empty;
    private final List<R> resources;
    private final int[] amounts;
    private final List<Journal> journals = new ArrayList<>();
    private final Runnable onChange;

    Slots(int size, R empty, Runnable onChange) {
        this.empty = empty;
        this.resources = new ArrayList<>(java.util.Collections.nCopies(size, empty));
        this.amounts = new int[size];
        this.onChange = onChange;
        for (int i = 0; i < size; i++) journals.add(new Journal(i));
    }

    int size() {
        return amounts.length;
    }

    R resource(int slot) {
        return resources.get(slot);
    }

    int amount(int slot) {
        return amounts[slot];
    }

    boolean isEmpty(int slot) {
        return amounts[slot] <= 0;
    }

    /** How much of a resource all the slots hold together. */
    long total(R resource) {
        long n = 0;
        for (int i = 0; i < amounts.length; i++) if (amounts[i] > 0 && resources.get(i).equals(resource)) n += amounts[i];
        return n;
    }

    /** Sets a slot outright. Only outside a transaction. */
    void set(int slot, R resource, int amount) {
        if (amount <= 0 || resource.isEmpty()) {
            resources.set(slot, empty);
            amounts[slot] = 0;
        } else {
            resources.set(slot, resource);
            amounts[slot] = amount;
        }
        onChange.run();
    }

    int insert(int slot, R resource, int amount, int capacity, TransactionContext transaction) {
        if (amount <= 0 || resource.isEmpty()) return 0;
        if (amounts[slot] > 0 && !resources.get(slot).equals(resource)) return 0;
        int added = Math.min(amount, capacity - amounts[slot]);
        if (added <= 0) return 0;
        journals.get(slot).updateSnapshots(transaction);
        resources.set(slot, resource);
        amounts[slot] += added;
        return added;
    }

    int extract(int slot, R resource, int amount, TransactionContext transaction) {
        if (amount <= 0 || amounts[slot] <= 0 || !resources.get(slot).equals(resource)) return 0;
        int taken = Math.min(amount, amounts[slot]);
        journals.get(slot).updateSnapshots(transaction);
        amounts[slot] -= taken;
        if (amounts[slot] == 0) resources.set(slot, empty);
        return taken;
    }

    void save(ValueOutput output, String key, Codec<R> codec) {
        List<Saved<R>> list = new ArrayList<>();
        for (int i = 0; i < amounts.length; i++) {
            if (amounts[i] > 0) list.add(new Saved<>(i, resources.get(i), amounts[i]));
        }
        output.store(key, savedCodec(codec), list);
    }

    void load(ValueInput input, String key, Codec<R> codec) {
        for (int i = 0; i < amounts.length; i++) {
            resources.set(i, empty);
            amounts[i] = 0;
        }
        for (Saved<R> s : input.read(key, savedCodec(codec)).orElse(List.of())) {
            if (s.slot() >= 0 && s.slot() < amounts.length && s.amount() > 0 && !s.resource().isEmpty()) {
                resources.set(s.slot(), s.resource());
                amounts[s.slot()] = s.amount();
            }
        }
    }

    private static <R> Codec<List<Saved<R>>> savedCodec(Codec<R> codec) {
        return RecordCodecBuilder.<Saved<R>>create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(Saved::slot),
                codec.fieldOf("resource").forGetter(Saved::resource),
                Codec.INT.fieldOf("amount").forGetter(Saved::amount)).apply(i, Saved::new)).listOf();
    }

    private final class Journal extends SnapshotJournal<Snapshot<R>> {
        private final int slot;

        Journal(int slot) {
            this.slot = slot;
        }

        @Override
        protected Snapshot<R> createSnapshot() {
            return new Snapshot<>(resources.get(slot), amounts[slot]);
        }

        @Override
        protected void revertToSnapshot(Snapshot<R> snapshot) {
            resources.set(slot, snapshot.resource());
            amounts[slot] = snapshot.amount();
        }

        @Override
        protected void onRootCommit(Snapshot<R> originalState) {
            onChange.run();
        }
    }
}
