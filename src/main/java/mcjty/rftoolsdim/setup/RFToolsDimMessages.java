package mcjty.rftoolsdim.setup;

import mcjty.lib.network.Networking;

import mcjty.rftoolsdim.dimension.network.PackagePropageDataToClients;
import mcjty.rftoolsdim.dimension.tools.PacketSyncDimensionListChanges;
import mcjty.rftoolsdim.modules.dimlets.network.PacketSendDimletPackages;
import mcjty.rftoolsdim.modules.workbench.network.PacketPatternToClient;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

public class RFToolsDimMessages {

    public static void registerMessages() {
        PayloadTypeRegistry.clientboundPlay().register(PacketSendDimletPackages.TYPE, PacketSendDimletPackages.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PacketPatternToClient.TYPE, PacketPatternToClient.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PackagePropageDataToClients.TYPE, PackagePropageDataToClients.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PacketSyncDimensionListChanges.TYPE, PacketSyncDimensionListChanges.CODEC);
    }

    public static <T extends CustomPacketPayload> void sendToPlayer(T packet, Player player) {
        Networking.sendToPlayer(packet, player);
    }

    public static <T extends CustomPacketPayload> void sendToAll(MinecraftServer server, T packet) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendToPlayer(packet, player);
        }
    }

    public static <T extends CustomPacketPayload> void sendToServer(T packet) {
        Networking.sendToServer(packet);
    }
}
