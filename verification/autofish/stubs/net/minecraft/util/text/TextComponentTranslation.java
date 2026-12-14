package net.minecraft.util.text;
public class TextComponentTranslation implements ITextComponent {
    public final String key;
    public final Object[] arguments;
    public TextComponentTranslation(String key,Object... arguments){
        this.key = key;
        this.arguments = arguments;
    }
}
