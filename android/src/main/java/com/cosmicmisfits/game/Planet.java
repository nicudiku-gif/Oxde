package com.cosmicmisfits.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.RenderableProvider;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import java.util.Random;
import net.mgsx.gltf.scene3d.attributes.FogAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute;
import net.mgsx.gltf.scene3d.lights.DirectionalLightEx;
import net.mgsx.gltf.scene3d.lights.PointLightEx;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneAsset;
import net.mgsx.gltf.scene3d.scene.SceneManager;

/**
 * The mission world. Everything is stored in torus coordinates and drawn relative to the player,
 * who always sits at the render origin. The camera never moves, so crossing the seam cannot jump.
 */
final class Planet implements Disposable {
    static final int CHUNKS = 9;
    static final float CHUNK = Sim.SIZE / CHUNKS;
    static final Vector3 EYE = new Vector3(0, 19f, 12.5f);
    static final Vector3 LOOK = new Vector3(0, 0, -.8f);

    static final class Zone {
        final String name;
        final float x, z;
        final Color ground, dot;
        Zone(String name, float x, float z, Color ground, Color dot) {
            this.name = name;
            this.x = x;
            this.z = z;
            this.ground = ground;
            this.dot = dot;
        }
    }

    static final Zone[] ZONES = {
            new Zone("LANDING WASTES", 90, 90, new Color(.22f, .07f, .15f, 1), Ui.MUTED),
            new Zone("CRYSTAL FIELDS", 145, 70, new Color(.10f, .10f, .27f, 1), Ui.CYAN),
            new Zone("SPIRAL GROVE", 120, 150, new Color(.15f, .06f, .25f, 1), Ui.VIOLET),
            new Zone("ANCIENT OUTPOST", 40, 125, new Color(.20f, .11f, .15f, 1), Ui.AMBER),
            new Zone("EMBER RIFT", 35, 40, new Color(.27f, .05f, .09f, 1), Ui.RED),
            new Zone("BONE RIDGES", 100, 20, new Color(.17f, .09f, .17f, 1), Ui.TEXT),
    };

    static final class Prop {
        float x, z, radius;
        ModelInstance instance, shadow, light;
        float y, yaw, scale;
    }

    static final class Cluster {
        float x, z, scale, yaw;
        int color;
    }

    final SceneManager manager;
    final PerspectiveCamera camera;
    final Array<Prop> props = new Array<>();
    final Array<Cluster> clusters = new Array<>();
    final Array<Prop> landmarks = new Array<>();
    private final ModelInstance[] ground = new ModelInstance[CHUNKS * CHUNKS];
    private final Model[] groundModels = new Model[CHUNKS * CHUNKS];
    private final ModelInstance[] crystalInstances = new ModelInstance[3];
    private final Array<ModelInstance> instancePool = new Array<>();
    private final Model[] crystalModels = new Model[3];
    private final Model shadowModel, emberModel, cyanPool;
    private final PointLightEx[] lights = new PointLightEx[4];
    private final Kit kit;
    private int poolUsed;
    float viewRadius = 34;

    Planet(Kit kit, Array<Sim.Obstacle> obstacles, Array<Sim.Pickup> pickups, int quality) {
        this.kit = kit;
        manager = new SceneManager(48);
        camera = new PerspectiveCamera(40, 16, 9);
        camera.near = 1f;
        camera.far = 90f;
        camera.position.set(EYE);
        camera.lookAt(LOOK);
        camera.update();
        manager.setCamera(camera);
        manager.setAmbientLight(.12f);
        manager.environment.set(new ColorAttribute(ColorAttribute.AmbientLight, .10f, .025f, .13f, 1));
        DirectionalLightEx key = new DirectionalLightEx();
        key.direction.set(-.7f, -1.3f, -.55f).nor();
        key.baseColor.set(1f, .52f, .43f, 1);
        key.intensity = .72f;
        manager.environment.add(key);
        DirectionalLightEx rim = new DirectionalLightEx();
        rim.direction.set(.9f, -.5f, .6f).nor();
        rim.baseColor.set(.28f, .45f, 1f, 1);
        rim.intensity = .82f;
        manager.environment.add(rim);
        for (int i = 0; i < lights.length; i++) {
            lights[i] = new PointLightEx();
            lights[i].set(Color.BLACK, new Vector3(0, -50, 0), 0f, 12f);
            manager.environment.add(lights[i]);
        }
        manager.environment.set(new ColorAttribute(ColorAttribute.Fog, .085f, .035f, .13f, 1));
        manager.environment.set(FogAttribute.createFog(22f, 52f, 1.2f));

        shadowModel = kit.decal(new Color(0, 0, 0, .55f), false);
        emberModel = kit.decal(new Color(1f, .30f, .08f, .55f), true);
        cyanPool = kit.decal(new Color(.12f, .55f, .85f, .40f), true);
        Color[] crystalColors = {new Color(.25f, .85f, 1f, 1), new Color(.70f, .35f, 1f, 1), new Color(1f, .45f, .25f, 1)};
        for (int i = 0; i < 3; i++) {
            crystalModels[i] = kit.crystal(crystalColors[i]);
            crystalInstances[i] = new ModelInstance(crystalModels[i]);
        }
        buildGround();
        buildProps(obstacles);
        setQuality(quality);
        scatterPickups(pickups, quality);
    }

    // ---- periodic fields: every function here repeats exactly every Sim.SIZE units ----

    private static float hash(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535f;
    }

    static float noise(float x, float z, int cells) {
        float fx = Sim.wrap(x) / Sim.SIZE * cells, fz = Sim.wrap(z) / Sim.SIZE * cells;
        int ix = (int) fx, iz = (int) fz;
        float tx = fx - ix, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        int ax = ix % cells, bx = (ix + 1) % cells, az = iz % cells, bz = (iz + 1) % cells;
        return MathUtils.lerp(MathUtils.lerp(hash(ax, az), hash(bx, az), tx), MathUtils.lerp(hash(ax, bz), hash(bx, bz), tx), tz);
    }

    static int zoneAt(float x, float z) {
        float wx = x + (noise(x, z, 9) - .5f) * 30, wz = z + (noise(x + 47, z + 13, 9) - .5f) * 30;
        int best = 0;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < ZONES.length; i++) {
            float d = Sim.distance(wx, wz, ZONES[i].x, ZONES[i].z);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private static void groundColor(float x, float z, Color out) {
        float r = 0, g = 0, b = 0, total = 0;
        float wx = x + (noise(x, z, 9) - .5f) * 30, wz = z + (noise(x + 47, z + 13, 9) - .5f) * 30;
        for (Zone zone : ZONES) {
            float d = Sim.distance(wx, wz, zone.x, zone.z);
            float w = 1f / (float) Math.pow(d + 6, 6);
            r += zone.ground.r * w;
            g += zone.ground.g * w;
            b += zone.ground.b * w;
            total += w;
        }
        float shade = .26f + noise(x, z, 30) * .55f + (noise(x, z, 90) - .5f) * .45f + Math.max(0, noise(x + 11, z + 67, 18) - .62f) * 1.1f;
        out.set(r / total * shade, g / total * shade, b / total * shade, 1);
    }

    /** Seamless cracked-rock texture built from a wrapped Voronoi pattern. */
    private Texture rockTexture() {
        final int size = 512, sites = 9;
        final float cell = size / (float) sites;
        return kit.texture(size, (px, py) -> {
            float warpX = px + MathUtils.sin(py * MathUtils.PI2 * 3 / size) * 7;
            float warpY = py + MathUtils.sin(px * MathUtils.PI2 * 2 / size) * 7;
            int cx = MathUtils.floor(warpX / cell), cy = MathUtils.floor(warpY / cell);
            float first = 1e9f, second = 1e9f, id = 0;
            for (int j = -1; j <= 1; j++) {
                for (int i = -1; i <= 1; i++) {
                    int gx = cx + i, gy = cy + j;
                    int mx = ((gx % sites) + sites) % sites, my = ((gy % sites) + sites) % sites;
                    float sx = (gx + .15f + hash(mx, my) * .7f) * cell, sy = (gy + .15f + hash(my + 31, mx + 7) * .7f) * cell;
                    float d = Vector3.dst(warpX, warpY, 0, sx, sy, 0);
                    if (d < first) {
                        second = first;
                        first = d;
                        id = hash(mx + 101, my + 57);
                    } else if (d < second) second = d;
                }
            }
            float edge = MathUtils.clamp((second - first) / 4.5f, 0, 1);
            float patch = noise(px * Sim.SIZE / size, py * Sim.SIZE / size, 5);
            float grain = hash(px / 2, py / 2) * .16f + hash(px / 7, py / 7) * .10f + noise(px * Sim.SIZE / size, py * Sim.SIZE / size, 23) * .30f;
            edge = MathUtils.lerp(1, edge, MathUtils.clamp(patch * 2.2f - .5f, 0, 1));
            float v = MathUtils.clamp(.42f + edge * (.22f + id * .14f) + grain - first / cell * .10f, 0, 1);
            return Color.rgba8888(v, v, v, 1);
        });
    }

    private void buildGround() {
        Texture rock = rockTexture();
        Material material = Kit.surface(rock, new Color(1, 1, 1, 1), 0f, .95f);
        int cells = 10;
        float step = CHUNK / cells, tile = Sim.SIZE / 8f;
        Color color = new Color();
        for (int cz = 0; cz < CHUNKS; cz++) {
            for (int cx = 0; cx < CHUNKS; cx++) {
                ModelBuilder mb = new ModelBuilder();
                mb.begin();
                MeshPartBuilder part = mb.part("ground", GL20.GL_TRIANGLES,
                        Usage.Position | Usage.Normal | Usage.ColorUnpacked | Usage.TextureCoordinates, material);
                for (int z = 0; z <= cells; z++) {
                    for (int x = 0; x <= cells; x++) {
                        float wx = cx * CHUNK + x * step, wz = cz * CHUNK + z * step;
                        groundColor(wx, wz, color);
                        part.vertex(new MeshPartBuilder.VertexInfo()
                                .setPos(x * step - CHUNK / 2, 0, z * step - CHUNK / 2)
                                .setNor(0, 1, 0).setCol(color).setUV(wx / tile, wz / tile));
                    }
                }
                for (int z = 0; z < cells; z++) {
                    for (int x = 0; x < cells; x++) {
                        short a = (short) (z * (cells + 1) + x), b = (short) (a + 1), c = (short) (a + cells + 1), d = (short) (c + 1);
                        part.triangle(a, c, b);
                        part.triangle(b, c, d);
                    }
                }
                int i = cz * CHUNKS + cx;
                groundModels[i] = kit.own(mb.end());
                ground[i] = new ModelInstance(groundModels[i]);
            }
        }
    }

    private static final String ENV = "models/space/Environment/GLTF/";

    /** name, base scale, collision radius at that scale (0 = walk through), tint */
    private static final Object[][][] SETS = {
            // landing wastes
            {{"Rock_1", .7f, 1.0f}, {"Rock_2", .6f, .8f}, {"Grass_2", .8f, 0f}, {"Bush_3", .8f, 0f}, {"Rock_Large_1", .55f, 2.0f}},
            // crystal fields
            {{"Rock_4", .9f, .9f}, {"Rock_3", .8f, 1.2f}, {"Grass_1", .9f, 0f}, {"Tree_Light_2", .9f, .35f}, {"Rock_Large_3", .7f, 2.0f}},
            // spiral grove
            {{"Tree_Spiral_1", 1f, .45f}, {"Tree_Spiral_2", .85f, .45f}, {"Tree_Swirl_1", .8f, .45f}, {"Tree_Floating_1", 1f, .4f},
                    {"Plant_1", 1f, 0f}, {"Bush_1", .9f, 0f}, {"Tree_Spiral_3", .9f, .45f}},
            // ancient outpost
            {{"Rock_2", .7f, .9f}, {"MetalSupport", 1f, 0f}, {"Rock_1", .5f, .7f}, {"Grass_3", .6f, 0f}},
            // ember rift
            {{"Tree_Lava_1", 1.1f, .4f}, {"Tree_Lava_2", 1.1f, .4f}, {"Tree_Spikes_2", .8f, .7f}, {"Rock_3", .7f, 1.1f}, {"Rock_Large_2", .55f, 2.1f}},
            // bone ridges
            {{"Tree_Spikes_1", .8f, .9f}, {"Rock_Large_3", .65f, 1.8f}, {"Rock_4", 1.1f, 1.1f}, {"Grass_2", 1f, 0f}, {"Plant_3", .8f, 0f}},
    };

    private Prop prop(String path, float x, float z, float y, float yaw, float scale, float radius) {
        Prop p = new Prop();
        p.x = Sim.wrap(x);
        p.z = Sim.wrap(z);
        p.y = y;
        p.yaw = yaw;
        p.scale = scale;
        p.radius = radius;
        p.instance = kit.scene(path).modelInstance;
        float shadow = Math.max(.7f, radius * 1.5f);
        p.shadow = new ModelInstance(shadowModel);
        p.shadow.transform.setToScaling(shadow, 1, shadow);
        props.add(p);
        return p;
    }

    /** Darkens and warms the pack's bright default palette so it sits in the alien night. */
    private void tint(String path, Color color) {
        SceneAsset asset = kit.asset(path);
        for (Material m : asset.scene.model.materials) {
            PBRColorAttribute base = m.get(PBRColorAttribute.class, PBRColorAttribute.BaseColorFactor);
            if (base != null) base.color.mul(color);
            else m.set(PBRColorAttribute.createBaseColorFactor(color));
        }
    }

    private void buildProps(Array<Sim.Obstacle> obstacles) {
        Array<String> tinted = new Array<>();
        for (Object[][] set : SETS) {
            for (Object[] entry : set) {
                String name = (String) entry[0];
                if (tinted.contains(name, false)) continue;
                tinted.add(name);
                Color color = name.startsWith("Rock") ? new Color(.50f, .42f, .92f, 1)
                        : name.startsWith("Metal") ? new Color(.7f, .65f, .75f, 1) : new Color(.85f, .65f, .95f, 1);
                tint(ENV + name + ".gltf", color);
            }
        }
        Random rng = new Random(41);
        buildLandmarks(rng);
        // Jittered grid over the whole torus, so density is even across the seam.
        int grid = 30;
        float cell = Sim.SIZE / grid;
        for (int gz = 0; gz < grid; gz++) {
            for (int gx = 0; gx < grid; gx++) {
                float x = (gx + .15f + rng.nextFloat() * .7f) * cell, z = (gz + .15f + rng.nextFloat() * .7f) * cell;
                if (rng.nextFloat() > .86f || Sim.distance(x, z, Sim.START, Sim.START) < 9 || nearLandmark(x, z)) continue;
                int zone = zoneAt(x, z);
                Object[] entry = SETS[zone][rng.nextInt(SETS[zone].length)];
                float scale = (Float) entry[1] * (.8f + rng.nextFloat() * .45f);
                float radius = (Float) entry[2] * scale / (Float) entry[1];
                Prop p = prop(ENV + entry[0] + ".gltf", x, z, 0, rng.nextFloat() * 360, scale, radius);
                if (zone == 4 && rng.nextFloat() < .5f) {
                    p.light = new ModelInstance(emberModel);
                    p.light.transform.setToScaling(3.2f, 1, 3.2f);
                }
            }
        }
        for (int i = 0; i < 900; i++) {
            float x = rng.nextFloat() * Sim.SIZE, z = rng.nextFloat() * Sim.SIZE;
            Prop p = prop(ENV + (rng.nextBoolean() ? "Rock_1" : "Rock_2") + ".gltf", x, z, -.05f, rng.nextFloat() * 360, .1f + rng.nextFloat() * .14f, 0);
            p.shadow.transform.setToScaling(0, 0, 0);
        }
        for (Prop p : props) if (p.radius > 0) obstacles.add(new Sim.Obstacle(p.x, p.z, p.radius));
        // Crystal clusters: dense in the crystal fields, sparse elsewhere.
        for (int i = 0; i < 850; i++) {
            float x = rng.nextFloat() * Sim.SIZE, z = rng.nextFloat() * Sim.SIZE;
            int zone = zoneAt(x, z);
            if (zone != 1 && rng.nextFloat() > .45f) continue;
            if (Sim.distance(x, z, Sim.START, Sim.START) < 7 || nearLandmark(x, z)) continue;
            Cluster c = new Cluster();
            c.x = x;
            c.z = z;
            c.scale = .45f + rng.nextFloat() * (zone == 1 ? 1f : .5f);
            c.yaw = rng.nextFloat() * 360;
            c.color = zone == 4 ? 2 : zone == 2 ? 1 : rng.nextFloat() < .8f ? 0 : 1;
            clusters.add(c);
        }
    }

    private boolean nearLandmark(float x, float z) {
        for (Prop p : landmarks) if (Sim.distance(x, z, p.x, p.z) < p.radius + 3) return true;
        return false;
    }

    private void landmark(String name, float x, float z, float yaw, float scale, float radius) {
        Prop p = prop(ENV + name + ".gltf", x, z, 0, yaw, scale, radius);
        landmarks.add(p);
    }

    private void buildLandmarks(Random rng) {
        for (String name : new String[]{"GeodesicDome", "House_Single", "Building_L", "SolarPanel_Structure", "Base_Large"}) {
            tint(ENV + name + ".gltf", new Color(.72f, .62f, .70f, 1));
        }
        landmark("GeodesicDome", 40, 118, 0, 1.1f, 4.3f);
        landmark("Building_L", 28, 132, 35, 1f, 3.6f);
        landmark("House_Single", 52, 134, -30, 1f, 2.2f);
        landmark("SolarPanel_Structure", 50, 110, 20, 1f, 1.8f);
        landmark("Base_Large", 150, 160, 0, 1f, 4.2f);
        landmark("SolarPanel_Structure", 100, 30, -40, 1f, 1.8f);
        // The drop pod that brought the player down.
        Prop pod = new Prop();
        pod.x = Sim.START + 4.5f;
        pod.z = Sim.START - 3.5f;
        pod.yaw = -35;
        pod.scale = 1.5f;
        pod.radius = 1.6f;
        pod.instance = kit.ship("spaceship-escape-pod").modelInstance;
        pod.shadow = new ModelInstance(shadowModel);
        pod.shadow.transform.setToScaling(2.6f, 1, 2.6f);
        pod.light = new ModelInstance(cyanPool);
        pod.light.transform.setToScaling(5f, 1, 5f);
        props.add(pod);
        landmarks.add(pod);
    }

    private void scatterPickups(Array<Sim.Pickup> pickups, int quality) {
        Random rng = new Random(73);
        int count = quality == 0 ? 120 : quality == 1 ? 170 : 220;
        pickups.clear();
        while (pickups.size < count) {
            float x = rng.nextFloat() * Sim.SIZE, z = rng.nextFloat() * Sim.SIZE;
            boolean free = true;
            for (Prop p : props) if (p.radius > 0 && Sim.distance(x, z, p.x, p.z) < p.radius + 1.2f) free = false;
            if (free) pickups.add(new Sim.Pickup(x, z));
        }
    }

    void setQuality(int quality) {
        viewRadius = quality == 0 ? 27 : quality == 1 ? 31 : 36;
    }

    void resize(int w, int h) {
        camera.viewportWidth = w;
        camera.viewportHeight = h;
        camera.update();
    }

    /** Puts one of the four point lights at a player-relative position. */
    void light(int index, Color color, float rx, float y, float rz, float intensity, float range) {
        lights[index].set(color, new Vector3(rx, y, rz), intensity, range);
    }

    /** Fills the renderable list with what is near (px, pz); actors are appended by the caller. */
    Array<RenderableProvider> gather(float px, float pz, float time) {
        Array<RenderableProvider> out = manager.getRenderableProviders();
        out.clear();
        poolUsed = 0;
        for (int cz = 0; cz < CHUNKS; cz++) {
            for (int cx = 0; cx < CHUNKS; cx++) {
                float rx = Sim.delta(px, cx * CHUNK + CHUNK / 2), rz = Sim.delta(pz, cz * CHUNK + CHUNK / 2);
                if (Math.abs(rx) > viewRadius + CHUNK / 2 || rz > 16 + CHUNK / 2 || rz < -viewRadius - CHUNK / 2) continue;
                ground[cz * CHUNKS + cx].transform.setToTranslation(rx, 0, rz);
                out.add(ground[cz * CHUNKS + cx]);
            }
        }
        for (Prop p : props) {
            float rx = Sim.delta(px, p.x), rz = Sim.delta(pz, p.z);
            if (Math.abs(rx) > viewRadius || rz > 18 || rz < -viewRadius) continue;
            p.instance.transform.setToTranslation(rx, p.y, rz).rotate(Vector3.Y, p.yaw).scale(p.scale, p.scale, p.scale);
            out.add(p.instance);
            p.shadow.transform.setTranslation(rx, .03f, rz);
            out.add(p.shadow);
            if (p.light != null) {
                p.light.transform.setTranslation(rx, .05f, rz);
                out.add(p.light);
            }
        }
        for (Cluster c : clusters) {
            float rx = Sim.delta(px, c.x), rz = Sim.delta(pz, c.z);
            if (Math.abs(rx) > viewRadius || rz > 16 || rz < -viewRadius) continue;
            out.add(pooled(crystalModels[c.color], rx, 0, rz, c.yaw, c.scale));
        }
        return out;
    }

    ModelInstance pickupInstance(float rx, float rz, float time) {
        return pooled(crystalModels[0], rx, .35f + MathUtils.sin(time * 3 + rx) * .12f, rz, time * 60, .55f);
    }

    private final Array<Model> poolModels = new Array<>();

    private ModelInstance pooled(Model model, float x, float y, float z, float yaw, float scale) {
        if (poolUsed == instancePool.size) {
            instancePool.add(new ModelInstance(model));
            poolModels.add(model);
        } else if (poolModels.get(poolUsed) != model) {
            instancePool.set(poolUsed, new ModelInstance(model));
            poolModels.set(poolUsed, model);
        }
        ModelInstance i = instancePool.get(poolUsed++);
        i.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yaw).scale(scale, scale, scale);
        return i;
    }

    @Override
    public void dispose() {
        manager.dispose();
    }
}