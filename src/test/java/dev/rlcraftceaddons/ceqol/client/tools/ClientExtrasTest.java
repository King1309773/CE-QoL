package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.compat.client.bootstrap.ClientExtrasTransformer;
import java.io.InputStream;
import java.util.*;
import net.minecraft.enchantment.Enchantment;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import static org.junit.Assert.*;

public class ClientExtrasTest {
    @Test public void experienceThresholdsUseWholeLevels() {
        long sum=0;
        for (int n=0;sum<=Integer.MAX_VALUE;n++) {
            assertEquals(n,ExtraTooltips.level((int)sum));
            if (n>0) assertEquals(n-1,ExtraTooltips.level((int)sum-1));
            sum+=n<15?7+2*n:n<30?37+5*(n-15):112+9*(n-30);
        }
        assertEquals(30,ExtraTooltips.level(1395));
        assertEquals(500,ExtraTooltips.level(1045971));
    }

    @Test public void enchantedBookWeightsMatchAnvilPlan() {
        assertEquals(1,ExtraTooltips.bookPrice(Enchantment.Rarity.COMMON));
        assertEquals(1,ExtraTooltips.bookPrice(Enchantment.Rarity.UNCOMMON));
        assertEquals(2,ExtraTooltips.bookPrice(Enchantment.Rarity.RARE));
        assertEquals(4,ExtraTooltips.bookPrice(Enchantment.Rarity.VERY_RARE));
    }

    @Test public void biomeFallbackIsScopedToLocalNames() {
        assertEquals("平原",VisualOptions.fallback("minecraft:plains","Plains"));
        assertEquals("红沙漠",VisualOptions.fallback("traverse:red_desert","Red Desert"));
        assertEquals("Custom",VisualOptions.fallback("unknown:plains","Custom"));
    }

    @Test public void optionalModsNotNeededWhenOff() {
        List<String> names=Arrays.asList("钻石","钢");
        assertSame(names,SearchSupport.names(names,(char)0));
        assertSame(names,SearchSupport.comments(names,new Object()));
        assertEquals(-1,SearchSupport.matchIndex("钻石","zuanshi",-1));
        assertTrue(VisualOptions.blindness(true));
        assertTrue(VisualOptions.nausea(true));
        assertEquals("Plains",VisualOptions.worldName(null,"Plains"));
    }

    @Test public void scrollUsesOnlyTheItemTooltipOverload() throws Exception {
        assertEquals(Collections.singletonList("place"),hooks("net.minecraftforge.fml.client.config.GuiUtils"));
    }
    @Test public void onlyRefillTagChecksChange() {
        String type="net.blay09.mods.craftingtweaks.client.ClientProvider";
        String desc="(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)Z";
        org.objectweb.asm.ClassWriter out=new org.objectweb.asm.ClassWriter(0);
        out.visit(52,1,type.replace('.','/'),null,"java/lang/Object",null);
        for(String name:Arrays.asList("refillLastCrafted","other")) {
            org.objectweb.asm.MethodVisitor m=out.visitMethod(9,name,desc,null,null);
            m.visitCode();
            m.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD,0);
            m.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD,1);
            m.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESTATIC,"net/minecraft/item/ItemStack",
                    "func_77970_a",desc,false);
            m.visitInsn(org.objectweb.asm.Opcodes.IRETURN);
            m.visitMaxs(2,2);
            m.visitEnd();
        }
        out.visitEnd();
        ClientExtrasTransformer transform=new ClientExtrasTransformer();
        byte[] bytes=transform.transform(type,type,out.toByteArray());
        assertSame(bytes,transform.transform(type,type,bytes));
        ClassNode node=new ClassNode();
        new ClassReader(bytes).accept(node,0);
        for(MethodNode m:node.methods) {
            int calls=0;
            for(AbstractInsnNode op:m.instructions.toArray()) {
                if(op instanceof MethodInsnNode && ((MethodInsnNode)op).name.equals("refill")) calls++;
            }
            assertEquals(m.name.equals("refillLastCrafted")?1:0,calls);
        }
    }
    @Test public void onlyRenderQueriesArePatched() throws Exception {
        assertEquals(Arrays.asList("blindness","blindness","nausea"),hooks("net.minecraft.client.renderer.EntityRenderer"));
        assertEquals(Collections.singletonList("nausea"),hooks("net.minecraft.client.entity.EntityPlayerSP"));
        assertEquals(Collections.singletonList("invisible"),hooks("net.minecraft.client.renderer.entity.RenderLivingBase"));
        assertTrue(hooks("net.minecraft.entity.EntityLivingBase").isEmpty());
        assertTrue(hooks("net.minecraft.world.biome.Biome").isEmpty());
    }

    @Test public void heiSearchHooksAreNarrow() throws Exception {
        assertEquals(Arrays.asList("mode","names","names"),hooks("mezz.jei.search.PrefixInfo"));
    }

    @Test public void bothXaeroMapsArePatched() throws Exception {
        assertEquals(Collections.singletonList("miniName"),hooks("xaero.hud.minimap.info.BuiltInInfoDisplays$16"));
        assertEquals(Collections.singletonList("worldName"),hooks("xaero.map.gui.GuiMap"));
    }

    private static List<String> hooks(String type) throws Exception {
        ClientExtrasTransformer transformer=new ClientExtrasTransformer();
        try (InputStream stream=ClientExtrasTest.class.getClassLoader().getResourceAsStream(type.replace('.','/')+".class")) {
            assertNotNull(type,stream);
            byte[] before=com.google.common.io.ByteStreams.toByteArray(stream);
            byte[] after=transformer.transform(type,type,before);
            assertSame(after,transformer.transform(type,type,after));
            ClassNode node=new ClassNode();
            new ClassReader(after).accept(node,0);
            List<String> names=new ArrayList<>();
            for (MethodNode method:node.methods) for(AbstractInsnNode op:method.instructions.toArray())
                if(op instanceof MethodInsnNode && ((MethodInsnNode)op).owner.startsWith("dev/rlcraftceaddons/"))
                    names.add(((MethodInsnNode)op).name);
            Collections.sort(names);
            return names;
        }
    }
}
