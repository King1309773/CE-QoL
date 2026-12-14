package net.minecraft.client.entity;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.ITextComponent;
public class EntityPlayerSP extends EntityPlayer {
    public EntityPlayerSP(UUID id){super(id);}
    public int notices;
    public final List<ITextComponent> chat = new ArrayList<>();
    public void func_146105_b(ITextComponent text,boolean actionBar){
        if (actionBar) notices++;
        else chat.add(text);
    }
}
