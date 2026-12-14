package net.minecraftforge.event.entity.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;

public class PlayerInteractEvent {
    private final EntityPlayer player;
    private final EnumHand hand;

    protected PlayerInteractEvent(EntityPlayer player,EnumHand hand){
        this.player=player;
        this.hand=hand;
    }

    public EntityPlayer getEntityPlayer(){return player;}
    public EnumHand getHand(){return hand;}

    public static class RightClickItem extends PlayerInteractEvent {
        public RightClickItem(EntityPlayer player,EnumHand hand){super(player,hand);}
    }
}
