package com.nanonaitor.arsenal.network;

import com.nanonaitor.arsenal.combat.CombatEvents;
import net.minecraft.resources.Identifier;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public final class ModNetwork {
   public static final byte FLAIL = 1;
   public static final byte BALL_CHAIN = 2;
   public static final byte RAM = 3;
   public static final byte BULWARK_BASH = 4;
   public static final byte CLAW = 5;
   public static final byte BLADE_STAFF_REFLECT = 6;
   public static final byte SCIMITAR_BASH = 7;
   public static final byte TARTSY_BASH = 8;
   public static final byte CLAW_MAIN = 9;
   public static final byte MORNING_STAR = 10;
   public static final byte SCIMITAR_ATTACK = 11;
   public static final byte BULWARK_MENU_GUARD = 12;
   public static final byte BALL_WIND_BOOST = 13;
   private static SimpleChannel channel;

   public static void init() {
      channel = ChannelBuilder.named(Identifier.fromNamespaceAndPath("nanonaitors_arsenal", "controls")).networkProtocolVersion(4).simpleChannel();
      channel.messageBuilder(ModNetwork.ControlPacket.class, 0, NetworkDirection.PLAY_TO_SERVER).encoder((message, buffer) -> {
         buffer.writeByte(message.action);
         buffer.writeBoolean(message.active);
      }).decoder(buffer -> new ModNetwork.ControlPacket(buffer.readByte(), buffer.readBoolean())).consumerMainThread((message, context) -> {
         if (context.getSender() != null) {
            CombatEvents.handleControl(context.getSender(), message.action, message.active);
         }
      }).add();
      channel.build();
   }

   public static void send(byte action, boolean active) {
      channel.send(new ModNetwork.ControlPacket(action, active), PacketDistributor.SERVER.noArg());
   }

   private ModNetwork() {
   }

   private record ControlPacket(byte action, boolean active) {
   }
}
