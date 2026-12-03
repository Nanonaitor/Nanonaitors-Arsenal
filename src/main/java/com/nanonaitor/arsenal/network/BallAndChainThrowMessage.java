package com.nanonaitor.arsenal.network;

import com.nanonaitor.arsenal.combat.BallAndChainCombat;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Attack with a Ball and Chain; timed = clicked just as the ball came back. */
public final class BallAndChainThrowMessage implements IMessage {
    private boolean timed;

    public BallAndChainThrowMessage() {}

    public BallAndChainThrowMessage(boolean timed) {
        this.timed = timed;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        timed = buffer.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeBoolean(timed);
    }

    public static final class Handler
        implements IMessageHandler<BallAndChainThrowMessage, IMessage> {
        @Override
        public IMessage onMessage(BallAndChainThrowMessage message,
                                  MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() ->
                BallAndChainCombat.requestThrow(player, message.timed));
            return null;
        }
    }
}
