package com.nexor.npcstudio.network;

import com.nexor.npcstudio.NexorNpcStudio;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class NetworkHandler {
    private static final String VERSION = "5";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(NexorNpcStudio.MOD_ID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);
    private static boolean registered;

    private NetworkHandler() {}

    public static void register() {
        if (registered) return;
        CHANNEL.registerMessage(0, SaveNpcDataPacket.class,
                SaveNpcDataPacket::encode, SaveNpcDataPacket::decode, SaveNpcDataPacket::handle);
        CHANNEL.registerMessage(1, TradeNpcPacket.class,
                TradeNpcPacket::encode, TradeNpcPacket::decode, TradeNpcPacket::handle);
        CHANNEL.registerMessage(2, StageCuePacket.class,
                StageCuePacket::encode, StageCuePacket::decode, StageCuePacket::handle);
        CHANNEL.registerMessage(3, SceneTimelinePacket.class,
                SceneTimelinePacket::encode, SceneTimelinePacket::decode, SceneTimelinePacket::handle);
        CHANNEL.registerMessage(4, ConnectNpcModPacket.class,
                ConnectNpcModPacket::encode, ConnectNpcModPacket::decode, ConnectNpcModPacket::handle);
        CHANNEL.registerMessage(5, CameraBookmarkPacket.class,
                CameraBookmarkPacket::encode, CameraBookmarkPacket::decode, CameraBookmarkPacket::handle);
        registered = true;
    }
}
