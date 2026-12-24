package com.cosmicmisfits.game;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

public class SimCombatTest {
    private Sim sim;
    private Sim.Mob target;

    @Before
    public void setUp() {
        sim = new Sim(new EventsStub(), 11);
        sim.reset(0);
        target = sim.addMob(0, 102, 90, 10000, 0, false, 1);
    }

    @Test
    public void everyWeaponMagazineIsPositiveAndAtMostThirtyRounds() {
        for (int capacity : Sim.MAGAZINE_SIZES) {
            assertTrue(capacity > 0);
            assertTrue(capacity <= 30);
        }
    }

    @Test
    public void deadTargetCannotBeFiredAt() {
        target.hp = 0;
        assertFalse(sim.tryFire(target, 0, 1, 0));
        assertTrue(sim.shots.isEmpty());
    }

    @Test
    public void combatDoesNotFireWithoutAnExplicitTrigger() {
        sim.update(.5f, 0, 0);
        assertTrue(sim.shots.isEmpty());
        assertEquals(Sim.MAGAZINE_SIZES[0], sim.ammo[0]);
    }

    @Test
    public void shotStartsAtTheProvidedMuzzlePosition() {
        assertTrue(sim.tryFire(target, .4f, 1.3f, -.8f));
        assertFalse(sim.shots.isEmpty());
        assertEquals(Sim.wrap(sim.x + .4f), sim.shots.first().x, .0001f);
        assertEquals(Sim.wrap(sim.z - .8f), sim.shots.first().z, .0001f);
        assertEquals(Sim.MAGAZINE_SIZES[0] - 1, sim.ammo[0]);
    }

    @Test
    public void magazinesReloadFullyAfterExactlyOneSecond() {
        sim.ammo[0] = 1;
        assertTrue(sim.tryFire(target, 0, 1, 0));
        assertTrue(sim.reloading(0));
        assertEquals(0, sim.ammo[0]);
        sim.update(.99f, 0, 0);
        assertTrue(sim.reloading(0));
        assertEquals(0, sim.ammo[0]);
        sim.update(.01f, 0, 0);
        assertFalse(sim.reloading(0));
        assertEquals(Sim.MAGAZINE_SIZES[0], sim.ammo[0]);
    }

    @Test
    public void reloadTimerContinuesAcrossWeaponSwitchAndResetClearsIt() {
        sim.ammo[0] = 1;
        assertTrue(sim.tryFire(target, 0, 1, 0));
        sim.weapon = 1;
        sim.update(.4f, 0, 0);
        sim.weapon = 0;
        assertEquals(.6f, sim.reloadRemaining[0], .001f);
        sim.reset(0);
        assertFalse(sim.reloading(0));
        assertEquals(Sim.MAGAZINE_SIZES[0], sim.ammo[0]);
    }

    @Test
    public void solidObstacleBlocksLineOfSightAcrossTheWorldSeam() {
        sim.obstacles.add(new Sim.Obstacle(1, 90, 1));
        assertTrue(sim.lineBlocked(178, 90, 4, 90));
        assertFalse(sim.lineBlocked(178, 90, 4, 95));
    }

    @Test
    public void aimingTurnsTheBodyTowardTheTargetWithoutSnapping() {
        sim.faceYaw = 0;
        sim.aimToward(target, .05f);
        assertTrue(sim.faceYaw > 0);
        assertTrue(sim.faceYaw < 90);
    }

    private static final class EventsStub implements Sim.Events {
        @Override public void spawned(Sim.Mob mob) {}
        @Override public void removed(Sim.Mob mob) {}
        @Override public void fired(int weapon) {}
        @Override public void struck(Sim.Mob mob, float damage, int weapon) {}
        @Override public void exploded(float x, float z, float radius) {}
        @Override public void killed(Sim.Mob mob) {}
        @Override public void playerHurt() {}
        @Override public void bossEnraged(Sim.Mob mob) {}
        @Override public void collected(Sim.Pickup pickup) {}
        @Override public void message(String text) {}
    }
}