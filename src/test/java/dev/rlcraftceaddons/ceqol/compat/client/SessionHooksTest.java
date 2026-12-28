package dev.rlcraftceaddons.ceqol.compat.client;

import dev.rlcraftceaddons.ceqol.compat.client.bootstrap.SessionTransformer;
import java.io.InputStream;
import java.util.*;
import net.minecraft.enchantment.EnchantmentData;
import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.junit.Assert.*;

public class SessionHooksTest {
    @Test public void rejectMissingOrReplacedConnectionOrWorld() {
        Object net=new Object(),world=new Object();
        assertTrue(SessionPackets.valid(net,net,world,world));
        assertFalse(SessionPackets.valid(net,null,world,world));
        assertFalse(SessionPackets.valid(null,null,world,world));
        assertFalse(SessionPackets.valid(net,net,null,null));
        assertFalse(SessionPackets.valid(net,new Object(),world,world));
        assertFalse(SessionPackets.valid(net,net,world,new Object()));
    }

    @Test public void verifyAllLevelsAndEntries() {
        net.minecraft.init.Bootstrap.register();
        EnchantmentData first=new EnchantmentData(net.minecraft.init.Enchantments.SHARPNESS,1);
        EnchantmentData second=new EnchantmentData(net.minecraft.init.Enchantments.SHARPNESS,2);
        assertTrue(OfferLedger.same(Arrays.asList(first,second),Arrays.asList(first,second)));
        assertFalse(OfferLedger.same(Arrays.asList(first,second),Arrays.asList(first,first)));
        assertFalse(OfferLedger.same(Arrays.asList(first,second),Collections.singletonList(first)));
    }

    @Test public void onlyIntendedMethodsAreChangedOnce() throws Exception {
        check("net.minecraft.client.network.NetHandlerPlayClient","block","block");
        check("net.minecraft.inventory.ContainerEnchantment","record");
    }

    private static void check(String cls,String... names) throws Exception {
        SessionTransformer asm=new SessionTransformer();
        byte[] original;
        try(InputStream in=SessionHooksTest.class.getResourceAsStream("/"+cls.replace('.','/')+".class")) {
            original=new ClassReader(in).b;
        }
        byte[] result=asm.transform(cls,cls,original);
        assertSame(result,asm.transform(cls,cls,result));
        ClassNode node=new ClassNode();
        new ClassReader(result).accept(node,0);
        List<String> calls=new ArrayList<>();
        for(MethodNode m:node.methods) for(AbstractInsnNode x:m.instructions.toArray()) if(x instanceof MethodInsnNode) {
            MethodInsnNode call=(MethodInsnNode)x;
            if(call.owner.startsWith("dev/rlcraftceaddons")) calls.add(call.name);
        }
        Collections.sort(calls);
        assertEquals(Arrays.asList(names),calls);
    }
}
