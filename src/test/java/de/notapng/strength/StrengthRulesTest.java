package de.notapng.strength;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrengthRulesTest {

    private final StrengthRules rules = new StrengthRules(0, 0, 5);

    @Test
    void killMovesOnePointFromVictimToKiller() {
        assertEquals(new StrengthRules.KillResult(1, 3, false), rules.onKill(2, 2));
    }

    @Test
    void victimWithoutStrengthGivesNothing() {
        assertEquals(new StrengthRules.KillResult(0, 2, false), rules.onKill(0, 2));
        assertEquals(new StrengthRules.KillResult(0, 5, false), rules.onKill(0, 5));
    }

    @Test
    void killerAtMaximumMakesTheItemDrop() {
        assertEquals(new StrengthRules.KillResult(2, 5, true), rules.onKill(3, 5));
    }

    @Test
    void naturalDeathStopsAtMinimum() {
        assertEquals(0, rules.onNaturalDeath(0));
        assertEquals(2, rules.onNaturalDeath(3));
    }

    @Test
    void consumingStopsAtMaximum() {
        assertTrue(rules.canConsume(4));
        assertFalse(rules.canConsume(5));
    }

    @Test
    void withdrawRespectsTheFloor() {
        StrengthRules negative = new StrengthRules(1, -3, 3);
        assertTrue(negative.canWithdraw(3, 2, true));
        assertFalse(negative.canWithdraw(3, 3, true));
        assertTrue(negative.canWithdraw(3, 6, false));
        assertFalse(negative.canWithdraw(3, 0, false));
        assertFalse(negative.canWithdraw(3, Integer.MAX_VALUE, false));
    }
}
