package com.nanonaitor.arsenal.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Server to client: a charged Morning Star smash landed on a surface here. */
public final class MorningSmashMessage implements IMessage {
    private double x, y, z;
    private float radius;
    private byte face, quarters;

    public MorningSmashMessage() {}

    public MorningSmashMessage(Vec3d point, EnumFacing face, double radius, int quarters) {
        x = point.x; y = point.y; z = point.z;
        this.face = (byte) face.getIndex();
        this.radius = (float) radius;
        this.quarters = (byte) quarters;
    }

    @Override public void fromBytes(ByteBuf buffer) {
        x = buffer.readDouble(); y = buffer.readDouble(); z = buffer.readDouble();
        radius = buffer.readFloat();
        face = buffer.readByte();
        quarters = buffer.readByte();
    }

    @Override public void toBytes(ByteBuf buffer) {
        buffer.writeDouble(x); buffer.writeDouble(y); buffer.writeDouble(z);
        buffer.writeFloat(radius);
        buffer.writeByte(face);
        buffer.writeByte(quarters);
    }

    public static final class Handler implements IMessageHandler<MorningSmashMessage, IMessage> {
        @Override public IMessage onMessage(MorningSmashMessage m, MessageContext context) {
            Minecraft.getMinecraft().addScheduledTask(() -> com.nanonaitor.arsenal.client.MorningSmashFx.start(
                new Vec3d(m.x, m.y, m.z), EnumFacing.getFront(m.face), m.radius, m.quarters));
            return null;
        }
    }
}
