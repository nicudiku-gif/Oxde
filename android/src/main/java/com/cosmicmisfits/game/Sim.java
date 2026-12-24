package com.cosmicmisfits.game;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import java.util.Random;

/**
 * Mission rules with no rendering. The planet is a torus: positions live in [0, SIZE) on both
 * axes and every distance or direction goes through {@link #delta}, so there is no edge.
 */
final class Sim {
    static final float SIZE = 180f;
    static final float START = 90f;
    static final float SPAWN_DISTANCE = 17f;
    static final int MOB_CAP = 28;
    static final float EXTRACTION_TIME = 180f;
    static final String[] WEAPON_NAMES = {"ASSAULT RIFLE", "SHOTGUN", "FLAMETHROWER", "LASER", "ROCKET LAUNCHER", "PLASMA CANNON"};
    static final float[] WEAPON_INTERVALS = {.23f, .55f, .12f, .62f, 1.05f, .42f};

    static final class Mob {
        int type;
        float x, z, hp, maxHp, speed, scale, yaw, flash;
        boolean boss, phaseTwo, extraction;
        Object view;
    }

    static final class Shot {
        float x, z, vx, vz, life, damage, splash;
        int type;
    }

    static final class Obstacle {
        final float x, z, radius;
        Obstacle(float x, float z, float radius) { this.x = x; this.z = z; this.radius = radius; }
    }

    static final class Pickup {
        final float x, z;
        boolean taken;
        Pickup(float x, float z) { this.x = x; this.z = z; }
    }

    interface Events {
        void spawned(Mob mob);
        void removed(Mob mob);
        void fired(int weapon);
        void struck(Mob mob, float damage, int weapon);
        void exploded(float x, float z, float radius);
        void killed(Mob mob);
        void playerHurt();
        void bossEnraged(Mob mob);
        void collected(Pickup pickup);
        void message(String text);
    }

    final Array<Mob> mobs = new Array<>();
    final Array<Shot> shots = new Array<>();
    final Array<Obstacle> obstacles = new Array<>();
    final Array<Pickup> pickups = new Array<>();
    private final Array<Mob> freeMobs = new Array<>();
    private final Array<Shot> freeShots = new Array<>();
    private final Random rng;
    private final Events events;

    float x = START, z = START, faceYaw = 180f;
    float hp = 100, xp, elapsed, spawn, fire, damageMultiplier = 1f, fireInterval = .23f;
    int level = 1, kills, resources, wave = 1, weapon;
    boolean bossSpawnedThisWave, extractionSpawned, extractionDefeated, levelUpPending, moving;

    Sim(Events events, long seed) {
        this.events = events;
        this.rng = new Random(seed);
    }

    static float wrap(float v) {
        float r = v % SIZE;
        if (r < 0) r += SIZE;
        return r >= SIZE ? 0 : r;
    }

    /** Shortest signed distance from {@code from} to {@code to} around the planet. */
    static float delta(float from, float to) {
        float d = (to - from) % SIZE;
        if (d > SIZE / 2) d -= SIZE;
        if (d < -SIZE / 2) d += SIZE;
        return d;
    }

    static float distance(float ax, float az, float bx, float bz) {
        float dx = delta(ax, bx), dz = delta(az, bz);
        return (float) Math.sqrt(dx * dx + dz * dz);
    }

    void reset(int weaponType) {
        for (Mob mob : mobs) {
            events.removed(mob);
            mob.view = null;
            freeMobs.add(mob);
        }
        mobs.clear();
        freeShots.addAll(shots);
        shots.clear();
        for (Pickup pickup : pickups) pickup.taken = false;
        x = z = START;
        faceYaw = 180f;
        hp = 100; xp = 0; elapsed = 0; spawn = 0; fire = 0; level = 1; kills = 0; resources = 0; wave = 1;
        damageMultiplier = 1f; fireInterval = .23f; weapon = weaponType;
        bossSpawnedThisWave = extractionSpawned = extractionDefeated = levelUpPending = moving = false;
    }

    boolean defeated() { return hp <= 0; }

    int reward() { return resources + kills / 3; }

    int xpNeeded() { return level * 7; }

    Mob activeBoss() {
        Mob found = null;
        for (Mob mob : mobs) {
            if (mob.extraction) return mob;
            if (mob.boss && found == null) found = mob;
        }
        return found;
    }

    private boolean blocked(float px, float pz, float radius) {
        for (Obstacle o : obstacles) {
            float dx = delta(o.x, px), dz = delta(o.z, pz), r = o.radius + radius;
            if (dx * dx + dz * dz < r * r) return true;
        }
        return false;
    }

    /** Moves with sliding along obstacles. moveX/moveZ are in units per second. */
    private void movePlayer(float moveX, float moveZ, float dt) {
        float nx = wrap(x + moveX * dt), nz = wrap(z + moveZ * dt);
        if (!blocked(nx, z, .55f)) x = nx;
        if (!blocked(x, nz, .55f)) z = nz;
    }

    Mob addMob(int type, float px, float pz, float health, float speed, boolean boss, float scale) {
        Mob mob = freeMobs.size > 0 ? freeMobs.pop() : new Mob();
        mob.type = type;
        mob.x = wrap(px);
        mob.z = wrap(pz);
        mob.hp = mob.maxHp = health;
        mob.speed = speed;
        mob.scale = scale;
        mob.yaw = 0;
        mob.flash = 0;
        mob.boss = boss;
        mob.phaseTwo = false;
        mob.extraction = false;
        mob.view = null;
        mobs.add(mob);
        events.spawned(mob);
        return mob;
    }

    private void spawnWaves(float dt) {
        int currentWave = (int) (elapsed / 25) + 1;
        if (currentWave != wave) {
            wave = currentWave;
            bossSpawnedThisWave = false;
        }
        spawn += dt;
        if (elapsed >= EXTRACTION_TIME && !extractionSpawned) {
            Mob guardian = addMob(2, x + 10, z + 1, 140f, .9f, true, 2.3f);
            guardian.extraction = true;
            extractionSpawned = true;
            events.message("EXTRACTION GUARDIAN DEPLOYED");
        }
        if (spawn <= Math.max(.48f, 1.65f - wave * .045f)) return;
        spawn = 0;
        int count = 1 + Math.min(1, wave / 5);
        for (int i = 0; i < count && mobs.size < MOB_CAP; i++) {
            float angle = rng.nextFloat() * MathUtils.PI2;
            int type = wave > 3 && rng.nextFloat() < .22f ? 2 : rng.nextInt(2);
            addMob(type, x + MathUtils.cos(angle) * SPAWN_DISTANCE, z + MathUtils.sin(angle) * SPAWN_DISTANCE,
                    type == 2 ? 8 : 3, type == 1 ? 1.6f : 2.0f, false, type == 2 ? 1.15f : 1f);
        }
        if (elapsed > 75 && wave >= 5 && wave % 5 == 0 && !bossSpawnedThisWave && !extractionSpawned && mobs.size < 18) {
            addMob(2, x + 10, z + 1, 65, .8f, true, 2.05f);
            bossSpawnedThisWave = true;
            events.message("ELITE BOSS INCOMING");
        }
    }

    /** @param moveX,moveZ stick direction already scaled by sensitivity */
    void update(float dt, float moveX, float moveZ) {
        elapsed += dt;
        fire -= dt;
        moving = Math.abs(moveX) + Math.abs(moveZ) > .12f;
        movePlayer(moveX * 7f, moveZ * 7f, dt);
        if (moving) faceYaw = MathUtils.atan2(moveX, moveZ) * MathUtils.radiansToDegrees;
        spawnWaves(dt);

        Mob target = null;
        float best = Float.MAX_VALUE;
        for (Mob m : mobs) {
            m.flash = Math.max(0, m.flash - dt);
            if (m.boss && !m.phaseTwo && m.hp < (m.scale > 2f ? 70f : 32.5f)) {
                m.phaseTwo = true;
                m.speed *= 1.65f;
                m.scale *= 1.12f;
                events.bossEnraged(m);
                events.message("BOSS PHASE II — ENRAGED");
            }
            float dx = delta(m.x, x), dz = delta(m.z, z), len = (float) Math.sqrt(dx * dx + dz * dz);
            if (len < best) {
                best = len;
                target = m;
            }
            float safe = Math.max(1f, len);
            m.x = wrap(m.x + dx / safe * m.speed * dt);
            m.z = wrap(m.z + dz / safe * m.speed * dt);
            m.yaw = MathUtils.atan2(dx, dz) * MathUtils.radiansToDegrees;
            if (len < (m.boss ? 2.1f : 1.5f)) {
                hp -= dt * (m.boss ? 18 : 8);
                events.playerHurt();
            }
        }
        if (fire <= 0 && target != null) fireWeapon(target);
        updateShots(dt);
        collect();

        if (xp >= xpNeeded() && !extractionDefeated && hp > 0) {
            xp = 0;
            level++;
            levelUpPending = true;
        }
        if (hp < 0) hp = 0;
    }

    private void fireWeapon(Mob target) {
        events.fired(weapon);
        fire = Math.max(.07f, WEAPON_INTERVALS[weapon] * (fireInterval / .23f));
        faceYaw = MathUtils.atan2(delta(x, target.x), delta(z, target.z)) * MathUtils.radiansToDegrees;
        if (weapon == 1) for (int i = -2; i <= 2; i++) addShot(target, i * 9f, 13f, .58f, 1.15f);
        else if (weapon == 2) for (int i = -1; i <= 1; i++) addShot(target, i * 13f, 8f, .72f, .62f);
        else if (weapon == 3) addShot(target, 0, 38f, 3.2f, 1.1f);
        else if (weapon == 4) addShot(target, 0, 8.5f, 6.5f, 2.2f);
        else if (weapon == 5) addShot(target, 0, 12.5f, 4.2f, 1.5f);
        else addShot(target, 0, 17f, 1.25f, 2f);
    }

    private void addShot(Mob target, float spread, float speed, float damage, float life) {
        Shot shot = freeShots.size > 0 ? freeShots.pop() : new Shot();
        shot.x = x;
        shot.z = z;
        float angle = MathUtils.atan2(delta(z, target.z), delta(x, target.x)) + spread * MathUtils.degreesToRadians;
        shot.vx = MathUtils.cos(angle) * speed;
        shot.vz = MathUtils.sin(angle) * speed;
        shot.damage = damage * damageMultiplier;
        shot.life = life;
        shot.type = weapon;
        shot.splash = weapon == 4 ? 2.8f : 0f;
        shots.add(shot);
    }

    private void updateShots(float dt) {
        for (int i = shots.size - 1; i >= 0; i--) {
            Shot s = shots.get(i);
            s.life -= dt;
            boolean hit = false;
            // Sub-steps keep fast rounds (laser) from skipping past a target between frames.
            int steps = 1 + (int) ((Math.abs(s.vx) + Math.abs(s.vz)) * dt / .6f);
            for (int step = 0; step < steps && !hit; step++) {
                s.x = wrap(s.x + s.vx * dt / steps);
                s.z = wrap(s.z + s.vz * dt / steps);
                for (int j = mobs.size - 1; j >= 0; j--) {
                    Mob m = mobs.get(j);
                    if (distance(s.x, s.z, m.x, m.z) >= (m.boss ? 1.8f : .85f)) continue;
                    hit = true;
                    damage(m, s.damage, s.type);
                    if (s.splash > 0) {
                        events.exploded(s.x, s.z, s.splash);
                        for (int k = mobs.size - 1; k >= 0; k--) {
                            Mob other = mobs.get(k);
                            if (other != m && distance(s.x, s.z, other.x, other.z) < s.splash) damage(other, s.damage * .6f, s.type);
                        }
                    }
                    break;
                }
            }
            if (hit || s.life <= 0) {
                shots.removeIndex(i);
                freeShots.add(s);
            }
        }
    }

    private void damage(Mob mob, float amount, int weaponType) {
        mob.hp -= amount;
        mob.flash = .12f;
        events.struck(mob, amount, weaponType);
        if (mob.hp > 0 || !mobs.removeValue(mob, true)) return;
        if (mob.extraction) extractionDefeated = true;
        kills++;
        xp += 1;
        resources += mob.boss ? 20 : 1;
        events.killed(mob);
        events.removed(mob);
        mob.view = null;
        freeMobs.add(mob);
    }

    private void collect() {
        for (Pickup p : pickups) {
            if (p.taken || Math.abs(delta(x, p.x)) > 1.3f || Math.abs(delta(z, p.z)) > 1.3f) continue;
            p.taken = true;
            resources++;
            events.collected(p);
        }
    }

    void upgrade(int choice) {
        if (choice == 0) damageMultiplier *= 1.35f;
        else if (choice == 1) fireInterval = Math.max(.07f, fireInterval * .75f);
        else if (choice == 2) weapon = (weapon + 1) % 6;
        else if (choice == 3) hp = Math.min(100, hp + 30);
        levelUpPending = false;
    }
}