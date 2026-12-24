package com.cosmicmisfits.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/** Pooled particles, rings and floating numbers, stored in torus coordinates. */
final class Fx {
    static final int LIMIT = 180;

    static final class Particle {
        float x, y, z, vx, vy, vz, size, life, max;
        boolean ring;
        final Color color = new Color();
    }

    static final class Number {
        float x, y, z, life;
        String text;
        final Color color = new Color();
    }

    final Array<Particle> particles = new Array<>();
    final Array<Number> numbers = new Array<>();
    private final Array<Particle> free = new Array<>();
    private final Array<Number> freeNumbers = new Array<>();
    float density = 1f;

    private Particle obtain() {
        if (particles.size >= LIMIT) return null;
        Particle p = free.size > 0 ? free.pop() : new Particle();
        p.ring = false;
        particles.add(p);
        return p;
    }

    void burst(float x, float y, float z, Color color, int count, float speed, float size, float life) {
        for (int i = 0, n = Math.max(1, (int) (count * density)); i < n; i++) {
            Particle p = obtain();
            if (p == null) return;
            float a = MathUtils.random(MathUtils.PI2), s = speed * MathUtils.random(.3f, 1f);
            p.x = x;
            p.y = y;
            p.z = z;
            p.vx = MathUtils.cos(a) * s;
            p.vz = MathUtils.sin(a) * s;
            p.vy = MathUtils.random(.5f, speed * .8f);
            p.size = size * MathUtils.random(.6f, 1.3f);
            p.life = p.max = life * MathUtils.random(.6f, 1.2f);
            p.color.set(color);
        }
    }

    void trail(float x, float y, float z, Color color, float size, float life) {
        Particle p = obtain();
        if (p == null) return;
        p.x = x;
        p.y = y;
        p.z = z;
        p.vx = p.vy = p.vz = 0;
        p.size = size;
        p.life = p.max = life;
        p.color.set(color);
    }

    /** Expanding shock ring; size is the final world radius. */
    void ring(float x, float z, Color color, float radius, float life) {
        Particle p = obtain();
        if (p == null) return;
        p.ring = true;
        p.x = x;
        p.y = .2f;
        p.z = z;
        p.vx = p.vy = p.vz = 0;
        p.size = radius;
        p.life = p.max = life;
        p.color.set(color);
    }

    void number(float x, float z, String text, Color color) {
        Number n = numbers.size >= 40 ? numbers.removeIndex(0)
                : freeNumbers.size > 0 ? freeNumbers.pop() : new Number();
        n.x = x;
        n.y = 2.2f;
        n.z = z;
        n.life = .8f;
        n.text = text;
        n.color.set(color);
        numbers.add(n);
    }

    void update(float dt) {
        for (int i = particles.size - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.life -= dt;
            if (p.life <= 0) {
                particles.removeIndex(i);
                free.add(p);
                continue;
            }
            p.x = Sim.wrap(p.x + p.vx * dt);
            p.z = Sim.wrap(p.z + p.vz * dt);
            p.y = Math.max(.1f, p.y + p.vy * dt);
            if (!p.ring) p.vy -= 6f * dt;
        }
        for (int i = numbers.size - 1; i >= 0; i--) {
            Number n = numbers.get(i);
            n.life -= dt;
            n.y += dt * 1.6f;
            if (n.life <= 0) {
                numbers.removeIndex(i);
                freeNumbers.add(n);
            }
        }
    }

    void clear() {
        free.addAll(particles);
        particles.clear();
        freeNumbers.addAll(numbers);
        numbers.clear();
    }
}