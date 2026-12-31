package dev.ironvault.packet;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModPayloads {
    private ModPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        // Raised whenever a payload's format changes, so a client and server on different versions are told so instead of misreading each other
        PayloadRegistrar registrar = event.registrar("7");
        registrar.playToClient(GridContentsPayload.TYPE, GridContentsPayload.STREAM_CODEC, GridContentsPayload::handle);
        registrar.playToServer(GridActionPayload.TYPE, GridActionPayload.STREAM_CODEC, GridActionPayload::handle);
        registrar.playToServer(FluidActionPayload.TYPE, FluidActionPayload.STREAM_CODEC, FluidActionPayload::handle);
        registrar.playToServer(ChemicalActionPayload.TYPE, ChemicalActionPayload.STREAM_CODEC, ChemicalActionPayload::handle);
        registrar.playToServer(UploadPickPayload.TYPE, UploadPickPayload.STREAM_CODEC, UploadPickPayload::handle);
        registrar.playToClient(UploadChoicesPayload.TYPE, UploadChoicesPayload.STREAM_CODEC, UploadChoicesPayload::handle);
        registrar.playToClient(NetworkViewPayload.TYPE, NetworkViewPayload.STREAM_CODEC, NetworkViewPayload::handle);
        registrar.playToServer(CraftingTransferPayload.TYPE, CraftingTransferPayload.STREAM_CODEC, CraftingTransferPayload::handle);
        registrar.playToServer(SetFilterPayload.TYPE, SetFilterPayload.STREAM_CODEC, SetFilterPayload::handle);
        registrar.playToClient(MenuMessagePayload.TYPE, MenuMessagePayload.STREAM_CODEC, MenuMessagePayload::handle);
        registrar.playToServer(SetPatternSlotPayload.TYPE, SetPatternSlotPayload.STREAM_CODEC, SetPatternSlotPayload::handle);
        registrar.playToServer(PatternTransferPayload.TYPE, PatternTransferPayload.STREAM_CODEC, PatternTransferPayload::handle);
        registrar.playToServer(CraftRequestPayload.TYPE, CraftRequestPayload.STREAM_CODEC, CraftRequestPayload::handle);
        registrar.playToClient(CraftPlanPayload.TYPE, CraftPlanPayload.STREAM_CODEC, CraftPlanPayload::handle);
        registrar.playToClient(JobListPayload.TYPE, JobListPayload.STREAM_CODEC, JobListPayload::handle);
        registrar.playToServer(SwitchTabPayload.TYPE, SwitchTabPayload.STREAM_CODEC, SwitchTabPayload::handle);
        registrar.playToClient(AutocrafterMemoryPayload.TYPE, AutocrafterMemoryPayload.STREAM_CODEC, AutocrafterMemoryPayload::handle);
        registrar.playToClient(JobRequesterStatePayload.TYPE, JobRequesterStatePayload.STREAM_CODEC, JobRequesterStatePayload::handle);
        registrar.playToServer(JobRequesterEditPayload.TYPE, JobRequesterEditPayload.STREAM_CODEC, JobRequesterEditPayload::handle);
        registrar.playToServer(MenuTextPayload.TYPE, MenuTextPayload.STREAM_CODEC, MenuTextPayload::handle);
        registrar.playToClient(InterfaceStatePayload.TYPE, InterfaceStatePayload.STREAM_CODEC, InterfaceStatePayload::handle);
        registrar.playToServer(InterfaceEditPayload.TYPE, InterfaceEditPayload.STREAM_CODEC, InterfaceEditPayload::handle);
        registrar.playToServer(OpenTerminalPayload.TYPE, OpenTerminalPayload.STREAM_CODEC, OpenTerminalPayload::handle);
        registrar.playToClient(LockStatePayload.TYPE, LockStatePayload.STREAM_CODEC, LockStatePayload::handle);
        registrar.playToServer(PickFromNetworkPayload.TYPE, PickFromNetworkPayload.STREAM_CODEC, PickFromNetworkPayload::handle);
        registrar.playToServer(PatternTreeRequestPayload.TYPE, PatternTreeRequestPayload.STREAM_CODEC, PatternTreeRequestPayload::handle);
        registrar.playToClient(PatternTreePayload.TYPE, PatternTreePayload.STREAM_CODEC, PatternTreePayload::handle);
    }
}
