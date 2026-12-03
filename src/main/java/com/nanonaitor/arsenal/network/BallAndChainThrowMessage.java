package com.nanonaitor.arsenal.network;

import com.nanonaitor.arsenal.combat.BallAndChainCombat;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Attack with a Ball and Chain. */
public final class BallAndChainThrowMessage implements IMessage {
    public BallAndChainThrowMessage() {}

    @Override
    public void fromBytes(ByteBuf buffer) {}

    @Override
    public void toBytes(ByteBuf buffer) {}

    public static final class Handler
        implements IMessageHandler<BallAndChainThrowMessage, IMessage> {
        @Override
        public IMessage onMessage(BallAndChainThrowMessage message,
                                  MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() ->
                BallAndChainCombat.requestThrow(player));
            return null;
        }
    }
}
