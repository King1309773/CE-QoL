package smoke;

import dev.rlcraftceaddons.visualcontrols.binding.BindingEditor;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfile;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = "ceqolkeyoracle", name = "CE QoL Key Profile Oracle", version = "test",
        clientSideOnly = true, dependencies = "required-after:ceqol")
public final class KeyProfileOracle {
    private static final String EDITOR = BindingEditor.class.getName();
    private static final String PLAN = BindingProfilePlan.class.getName();
    private static final MethodType PREVIEW = MethodType.methodType(Object.class, BindingProfile.class);
    private static final int WARMUP = 300, SAMPLES = 600;
    private static volatile Object lastPlan;
    private long menuSince;
    private boolean finished;

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen screen = mc.currentScreen;
        if (!(screen instanceof GuiMainMenu) && (screen == null
                || !"lumien.custommainmenu.gui.GuiCustom".equals(screen.getClass().getName()))) return;
        long now = System.nanoTime();
        if (menuSince == 0) menuSince = now;
        if (now - menuSince < 2_000_000_000L) return;
        finished = true;
        try {
            verify(mc);
            System.out.println("KEY_PROFILE_ORACLE_COMPLETE");
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.out.println("KEY_PROFILE_ORACLE_FAILED");
        } finally {
            mc.shutdown();
        }
    }

    private static void verify(Minecraft mc) throws Throwable {
        require(mc.gameSettings.getSoundLevel(SoundCategory.MASTER) == 0F, "Fixture must be muted");
        KeyBinding[] live = mc.gameSettings.keyBindings;
        KeyBinding[] original = live.clone();
        require(original.length >= 200, "Expected the live v4 binding registry");
        Map<KeyBinding, KeyState> saved = new IdentityHashMap<>();
        for (KeyBinding binding : live) {
            if (binding != null) saved.put(binding, new KeyState(binding));
        }
        Path options = mc.gameDir.toPath().resolve("options.txt");
        byte[] optionsBefore = Files.readAllBytes(options);
        Runnable rejectSave = () -> { throw new AssertionError("Preview attempted to write settings"); };
        BindingEditor editor = new BindingEditor(live, rejectSave);
        BindingProfile captured = editor.captureProfile("Live v4");
        BindingProfile.Value jump = value(captured, "key.jump");

        BindingProfile one = new BindingProfile("One change", Collections.singletonMap("key.forward", jump));
        Map<String, BindingProfile.Value> multiple = new LinkedHashMap<>();
        multiple.put("key.forward", jump);
        multiple.put("key.use", new BindingProfile.Value(Keyboard.KEY_K, KeyModifier.CONTROL));
        multiple.put("key.sprint", new BindingProfile.Value(Keyboard.KEY_K, KeyModifier.CONTROL));
        multiple.put("key.sneak", new BindingProfile.Value(Keyboard.KEY_LCONTROL, KeyModifier.NONE));
        multiple.put("key.pickItem", new BindingProfile.Value(Keyboard.KEY_K, KeyModifier.SHIFT));
        multiple.put("key.back", new BindingProfile.Value(Keyboard.KEY_K, KeyModifier.NONE));
        multiple.put("key.left", new BindingProfile.Value(Keyboard.KEY_K, KeyModifier.ALT));
        multiple.put("key.right", new BindingProfile.Value(Keyboard.KEY_NONE, KeyModifier.NONE));
        multiple.put("key.ceqolkeyoracle.missing", jump);
        for (String name : multiple.keySet()) {
            if (!name.equals("key.ceqolkeyoracle.missing")) value(captured, name);
        }
        BindingProfile many = new BindingProfile("Modifiers and unbind", multiple);

        Path baseline = mc.gameDir.toPath().resolve("../legacy-ceqol.jar").normalize();
        try (BaselineLoader loader = new BaselineLoader(baseline.toUri().toURL())) {
            Class<?> oldEditor = loader.loadClass(EDITOR);
            Class<?> oldPlan = loader.loadClass(PLAN);
            require(oldEditor != BindingEditor.class && oldPlan != BindingProfilePlan.class, "Baseline shadowed by candidate");
            Object legacy = oldEditor.getConstructor(KeyBinding[].class, Runnable.class).newInstance(live, rejectSave);
            MethodHandle before = previewHandle(oldEditor, oldPlan, legacy);
            MethodHandle after = previewHandle(BindingEditor.class, BindingProfilePlan.class, editor);
            System.out.printf(Locale.ROOT, "KEY_PROFILE_ORACLE_REGISTRY loaded=%d unique=%d exported=%d warmup=%d samples=%d%n",
                    original.length, saved.size(), captured.bindings().size(), WARMUP, SAMPLES);

            BindingProfilePlan unchanged = compare("unchanged", captured, before, after);
            require(unchanged.changes.isEmpty() && unchanged.conflicts.isEmpty(), "Captured table was not an unchanged profile");
            BindingProfilePlan single = compare("single", one, before, after);
            require(single.changes.size() == 1 && hasPair(single, "key.forward", "key.jump"),
                    "Single-key draft omitted the intended new conflict");
            BindingProfilePlan mixed = compare("mixed", many, before, after);
            require(mixed.changes.size() >= 7 && mixed.missing.equals(Collections.singletonList("key.ceqolkeyoracle.missing"))
                    && hasPair(mixed, "key.sprint", "key.use") && hasPair(mixed, "key.sprint", "key.sneak"),
                    "Mixed draft omitted same-combo or modifier-as-key coverage");
        }
        require(Arrays.equals(original, mc.gameSettings.keyBindings), "Preview changed the key registry");
        for (Map.Entry<KeyBinding, KeyState> entry : saved.entrySet()) entry.getValue().verify(entry.getKey());
        require(Arrays.equals(optionsBefore, Files.readAllBytes(options)), "Preview changed options.txt");
        System.out.println("KEY_PROFILE_ORACLE_STATE_PASS optionsUnchanged=true liveUnchanged=true");
    }

    private static BindingProfile.Value value(BindingProfile profile, String name) {
        BindingProfile.Value result = profile.bindings().get(name);
        require(result != null, "Missing real v4 binding: " + name);
        return result;
    }

    private static MethodHandle previewHandle(Class<?> editor, Class<?> plan, Object receiver) throws Exception {
        return MethodHandles.publicLookup().findVirtual(editor, "previewProfile",
                MethodType.methodType(plan, BindingProfile.class)).bindTo(receiver).asType(PREVIEW);
    }

    private static BindingProfilePlan compare(String name, BindingProfile profile, MethodHandle before, MethodHandle after)
            throws Throwable {
        Object legacy = before.invokeExact(profile);
        BindingProfilePlan current = (BindingProfilePlan) (Object) after.invokeExact(profile);
        require(current.missing.equals(field(legacy, "missing")) && current.ambiguous.equals(field(legacy, "ambiguous")),
                name + " changed missing or ambiguous bindings");
        compareRows(name, current.changes, legacy, "changes", "binding", "id", "previousCode", "nextCode",
                "previousModifier", "nextModifier");
        compareRows(name, current.conflicts, legacy, "conflicts", "first", "second");
        for (int i = 0; i < WARMUP; i++) {
            lastPlan = (Object) before.invokeExact(profile);
            lastPlan = (Object) after.invokeExact(profile);
        }
        long[] oldTimes = new long[SAMPLES];
        long[] newTimes = new long[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            if ((i & 1) == 0) {
                oldTimes[i] = time(before, profile);
                newTimes[i] = time(after, profile);
            } else {
                newTimes[i] = time(after, profile);
                oldTimes[i] = time(before, profile);
            }
        }
        long[] deltas = new long[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) deltas[i] = newTimes[i] - oldTimes[i];
        System.out.printf(Locale.ROOT, "KEY_PROFILE_ORACLE_CASE %s changes=%d conflicts=%d missing=%d "
                        + "oldP50us=%.3f oldP95us=%.3f newP50us=%.3f newP95us=%.3f pairedMedianDeltaUs=%+.3f%n",
                name, current.changes.size(), current.conflicts.size(), current.missing.size(),
                percentile(oldTimes, 50), percentile(oldTimes, 95), percentile(newTimes, 50), percentile(newTimes, 95),
                percentile(deltas, 50));
        return current;
    }

    private static long time(MethodHandle method, BindingProfile profile) throws Throwable {
        long started = System.nanoTime();
        lastPlan = (Object) method.invokeExact(profile);
        return System.nanoTime() - started;
    }

    private static double percentile(long[] values, int percentile) {
        Arrays.sort(values);
        int rank = (values.length * percentile + 99) / 100;
        return values[rank - 1] / 1_000.0;
    }

    private static void compareRows(String name, List<?> current, Object legacy, String kind, String... columns) throws Exception {
        List<?> expected = (List<?>) field(legacy, kind);
        require(expected.size() == current.size(), name + " count mismatch for " + kind);
        for (int row = 0; row < expected.size(); row++) {
            for (String column : columns) {
                Object oldValue = field(expected.get(row), column);
                Object newValue = field(current.get(row), column);
                boolean equal = oldValue instanceof KeyBinding ? oldValue == newValue : oldValue.equals(newValue);
                require(equal, name + " changed ordering or content of " + kind + " at row " + row + ", field " + column);
            }
        }
    }

    private static Object field(Object instance, String name) throws Exception {
        return instance.getClass().getField(name).get(instance);
    }

    private static boolean hasPair(BindingProfilePlan plan, String first, String second) {
        for (BindingProfilePlan.Conflict conflict : plan.conflicts) {
            String a = conflict.first.getKeyDescription(), b = conflict.second.getKeyDescription();
            if (a.equals(first) && b.equals(second) || a.equals(second) && b.equals(first)) return true;
        }
        return false;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class KeyState {
        final int code;
        final KeyModifier modifier;
        final IKeyConflictContext context;

        KeyState(KeyBinding binding) {
            code = binding.getKeyCode();
            modifier = binding.getKeyModifier();
            context = binding.getKeyConflictContext();
        }

        void verify(KeyBinding binding) {
            require(code == binding.getKeyCode() && modifier == binding.getKeyModifier()
                    && context == binding.getKeyConflictContext(), "Preview modified " + binding.getKeyDescription());
        }
    }

    /** Run only the original editor and its plan classes from the archived release. */
    private static final class BaselineLoader extends URLClassLoader {
        BaselineLoader(URL baseline) { super(new URL[] {baseline}, KeyProfileOracle.class.getClassLoader()); }

        @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!name.equals(EDITOR) && !name.equals(PLAN) && !name.startsWith(PLAN + "$")) {
                return super.loadClass(name, resolve);
            }
            synchronized (getClassLoadingLock(name)) {
                Class<?> result = findLoadedClass(name);
                if (result == null) result = findClass(name);
                if (resolve) resolveClass(result);
                return result;
            }
        }
    }
}
