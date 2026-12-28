package dev.rlcraftceaddons.ceqol.client.tools;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fml.common.Loader;

/** Optional First Aid 1.6.x adapter. Read on activation only, never cache the player or capability data. */
final class VitalParts {
    enum Part { HEAD, BODY }
    private final Field capability, head, body, hp;
    private final Method maximum;

    private VitalParts() throws ReflectiveOperationException {
        String api="ichttt.mods.firstaid.api.";
        capability=Class.forName(api+"CapabilityExtendedHealthSystem").getField("INSTANCE");
        Class<?> model=Class.forName(api+"damagesystem.AbstractPlayerDamageModel");
        head=model.getField("HEAD");
        body=model.getField("BODY");
        Class<?> type=Class.forName(api+"damagesystem.AbstractDamageablePart");
        hp=type.getField("currentHealth");
        maximum=type.getMethod("getMaxHealth");
    }

    static Part check(EntityPlayer player,ToolSettings options) {
        if(!options.blockLowHealth || !Loader.isModLoaded("firstaid")) return null;
        try {
            VitalParts api=new VitalParts();
            Capability<?> cap=(Capability<?>)api.capability.get(null);
            Object model=cap==null?null:player.getCapability(cap,null);
            if(model==null) return null;
            if(api.low(api.head.get(model),options)) return Part.HEAD;
            if(api.low(api.body.get(model),options)) return Part.BODY;
        } catch(ReflectiveOperationException | RuntimeException | LinkageError incompatible) {
            org.apache.logging.log4j.LogManager.getLogger("CE QoL").debug("First Aid health unavailable",incompatible);
        }
        return null;
    }

    private boolean low(Object part,ToolSettings options) throws ReflectiveOperationException {
        return part!=null && critical(hp.getFloat(part),((Number)maximum.invoke(part)).intValue(),options);
    }

    static boolean critical(float hp,int max,ToolSettings options) {
        return max>0 && hp>=0 && CameraGuard.low(hp,max,options);
    }
}
