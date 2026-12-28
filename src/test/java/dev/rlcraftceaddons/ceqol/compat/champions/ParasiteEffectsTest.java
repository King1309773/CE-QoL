package dev.rlcraftceaddons.ceqol.compat.champions;

import net.minecraft.entity.ai.attributes.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ParasiteEffectsTest {
    private final IAttributeInstance attack = new AttributeMap()
            .registerAttribute(new RangedAttribute(null, "test", 10, 0, 10000));
    private final AttributeModifier template = new AttributeModifier("rage", .1, 2);
    private static final String RAGE = "mob_effect.srparasites:rage ";

    private AttributeModifier add(String name, double amount, int op) {
        AttributeModifier modifier = new AttributeModifier(name, amount, op);
        attack.applyModifier(modifier);
        return modifier;
    }

    @Test public void restoresOneCurrentModifierAndPreservesUnrelatedDamage() {
        add(RAGE + 2, .3, 2);
        add(RAGE + 2, .3, 2);
        add(RAGE + 0, .1, 2);
        AttributeModifier other = add("another_mod", 2, 0);
        ParasiteEffects.RAGE.reconcile(attack, template, 2, .3);
        AttributeModifier first = attack.getModifier(template.getID());
        for (int i=0; i<10; i++) ParasiteEffects.RAGE.reconcile(attack, template, 2, .3);
        assertSame(first, attack.getModifier(template.getID()));
        assertSame(other, attack.getModifier(other.getID()));
        assertEquals(2, attack.getModifiers().size());
        assertEquals(15.6, attack.getAttributeValue(), .00001);
        ParasiteEffects.RAGE.reconcile(attack, template, 0, .1);
        assertEquals(13.2, attack.getAttributeValue(), .00001);
        ParasiteEffects.RAGE.reconcile(attack, template, -1, 0);
        assertEquals(12, attack.getAttributeValue(), 0);
    }

    @Test public void removesOrphansOnlyForTheExactEffectNameAndOperation() {
        add(RAGE + 4, .5, 2);
        add(RAGE + "2 bonus", .5, 2);
        add(RAGE + 1, 1, 0);
        add("mob_effect.other:rage 1", .1, 2);
        add(RAGE, .2, 2);
        ParasiteEffects.RAGE.reconcile(attack, template, -1, 0);
        assertEquals(4, attack.getModifiers().size());
    }

    @Test public void oldZeroSpeedAndCurrentBonusDoNotAccumulate() {
        ParasiteEffects.RAGE.reconcile(attack, template, 2, 0);
        add(RAGE + 2, 0, 2);
        ParasiteEffects.RAGE.reconcile(attack, template, 2, 0);
        assertEquals(1, attack.getModifiers().size());
    }

    @Test public void sensesIgnoresRageAndRemovesOldFollowBonusesEvenAfterExpiry() {
        AttributeModifier foreign = add(RAGE + 2, .3, 2);
        add("mob_effect.srparasites:senses 1", .2, 2);
        add("mob_effect.srparasites:senses 3", .4, 2);
        for (int i=0; i<10; i++) ParasiteEffects.SENSES.reconcile(attack, template, 2, .3);
        assertEquals(2, attack.getModifiers().size());
        assertEquals("mob_effect.srparasites:senses 2", attack.getModifier(template.getID()).getName());
        ParasiteEffects.SENSES.reconcile(attack, template, -1, 0);
        assertEquals(1, attack.getModifiers().size());
        assertTrue(attack.hasModifier(foreign));
    }

    @Test public void neverOverwritesForeignUuid() {
        AttributeModifier foreign = new AttributeModifier(template.getID(), "custom", .4, 2);
        attack.applyModifier(foreign);
        ParasiteEffects.RAGE.reconcile(attack, template, 2, .3);
        assertSame(foreign, attack.getModifier(template.getID()));
    }
}
