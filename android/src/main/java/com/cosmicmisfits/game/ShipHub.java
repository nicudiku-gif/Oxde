package com.cosmicmisfits.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.BoundingBox;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute;
import net.mgsx.gltf.scene3d.lights.DirectionalLightEx;
import net.mgsx.gltf.scene3d.lights.PointLightEx;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneManager;

/** The safe flight deck: a cutaway ship interior with walkable rooms and working stations. */
final class ShipHub implements Disposable {
    /** Kit pieces are authored in metres; the astronaut is about 1.5 game units per metre. */
    private static final float K = 1.5f;

    enum Kind { MISSION, ARMORY, SYSTEMS, AIRLOCK }

    static final class Station {
        final Kind kind;
        final float x, z, radius, labelHeight;
        final String name;
        Station(Kind kind, String name, float x, float z, float radius, float labelHeight) {
            this.kind = kind;
            this.name = name;
            this.x = x;
            this.z = z;
            this.radius = radius;
            this.labelHeight = labelHeight;
        }
    }

    static final class Sign {
        final String text;
        final float x, y, z;
        Sign(String text, float x, float y, float z) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    final Station[] stations = {
            new Station(Kind.MISSION, "MISSION TERMINAL", 0, -9.4f, 3.4f, 3.6f),
            new Station(Kind.ARMORY, "ARMORY LOCKERS", -8.2f, 1.6f, 3.0f, 3.8f),
            new Station(Kind.SYSTEMS, "SHIP SYSTEMS", 8.6f, 1.6f, 3.0f, 3.8f),
            new Station(Kind.AIRLOCK, "AIRLOCK CONTROL", 0, 8.0f, 2.4f, 3.6f),
    };
    final Sign[] signs = {
            new Sign("BRIDGE", -7.6f, .1f, -6.2f),
            new Sign("ARMORY  ·  CREW", -6.6f, .1f, 6.8f),
            new Sign("ENGINEERING", 6.8f, .1f, 6.8f),
            new Sign("MISSION  >", 0, .1f, -1.6f),
            new Sign("DOCKING BAY", 0, .1f, 13.4f),
    };

    final SceneManager manager;
    final PerspectiveCamera camera = new PerspectiveCamera(42, 16, 9);
    private final Array<Rectangle> rooms = new Array<>();
    private final Rectangle passage = new Rectangle(-.75f, 7.5f, 1.5f, 5f);
    private final Rectangle dock = new Rectangle(-11f, 11.6f, 22f, 8.4f);
    private final Array<Vector3> blockers = new Array<>();
    private final Kit kit;
    private Node hatch;
    private final Quaternion hatchClosed = new Quaternion();
    private final Quaternion hatchRotation = new Quaternion();
    private Scene airlock, drone;
    private final Array<ModelInstance> blinkers = new Array<>();
    float hatchAngle;
    boolean airlockOpen;
    float x = 0, z = 1.5f, yaw = 180;
    private float time;
    private final Array<PointLightEx> lamps = new Array<>();
    private static final class StaticRenderable {
        final ModelInstance instance;
        final Vector3 center = new Vector3();
        final float radius;
        boolean submitted;
        StaticRenderable(ModelInstance instance) {
            this.instance = instance;
            BoundingBox bounds = new BoundingBox();
            instance.calculateBoundingBox(bounds, true);
            bounds.getCenter(center);
            Vector3 dimensions = bounds.getDimensions(new Vector3());
            radius = dimensions.len() * .5f + 2f;
        }
    }
    private final Array<StaticRenderable> staticRenderables = new Array<>();

    ShipHub(Kit kit) {
        this.kit = kit;
        manager = Kit.mobileSceneManager(48, 1, 2);
        camera.near = 1f;
        camera.far = 90f;
        manager.setCamera(camera);
        manager.setAmbientLight(.9f);
        manager.environment.set(new ColorAttribute(ColorAttribute.AmbientLight, .42f, .47f, .62f, 1));
        DirectionalLightEx key = new DirectionalLightEx();
        key.direction.set(-.5f, -1.4f, -.7f).nor();
        key.baseColor.set(.82f, .88f, 1f, 1);
        key.intensity = 1.7f;
        manager.environment.add(key);
        light(new Color(.2f, .8f, 1f, 1), 0, 3.2f, -9.4f, 22f);
        light(new Color(.6f, .35f, 1f, 1), 7.5f, 3.2f, 5f, 18f);

        rooms.add(new Rectangle(-11f, -14f, 22f, 9.6f));    // bridge
        rooms.add(new Rectangle(-2.4f, -5f, 4.8f, 13.4f));  // corridor
        rooms.add(new Rectangle(-11f, -.6f, 9.4f, 9f));     // armory
        rooms.add(new Rectangle(1.6f, -.6f, 9.4f, 9f));     // engineering

        dim();
        buildDeck();
        buildFittings();
        resetCamera();
    }

    private void light(Color color, float lx, float y, float lz, float intensity) {
        PointLightEx l = new PointLightEx();
        l.set(color, new Vector3(lx, y, lz), intensity, 14f);
        manager.environment.add(l);
        lamps.add(l);
    }

    private void add(ModelInstance instance) {
        staticRenderables.add(new StaticRenderable(instance));
    }

    /** Submit only ship geometry intersecting the current camera frustum. */
    private void updateVisibleRenderables() {
        com.badlogic.gdx.utils.Array<com.badlogic.gdx.graphics.g3d.RenderableProvider> providers = manager.getRenderableProviders();
        for (StaticRenderable entry : staticRenderables) {
            boolean visible = camera.frustum.sphereInFrustum(entry.center, entry.radius);
            if (visible && !entry.submitted) {
                providers.add(entry.instance);
                entry.submitted = true;
            } else if (!visible && entry.submitted) {
                providers.removeValue(entry.instance, true);
                entry.submitted = false;
            }
        }
    }

    /** The kit ships in bright white; dim it so the deck sits in the same night as the planet. */
    private void dim() {
        String[] names = {"viewport-window-large", "control-panel-wall", "wall-window", "wall-panel", "door-sliding", "pipe-wall",
                "airlock-door", "storage-lockers", "crew-bunk", "cargo-crate", "engine-core", "bridge-console-light",
                "captain-chair", "pilot-seat", "holo-star-map", "plant-pod", "escape-pod"};
        for (String name : names) {
            for (Material m : kit.asset("models/ship/spaceship-" + name + ".glb").scene.model.materials) {
                PBRColorAttribute base = m.get(PBRColorAttribute.class, PBRColorAttribute.BaseColorFactor);
                if (base != null) base.color.mul(.46f, .52f, .72f, 1);
                else m.set(PBRColorAttribute.createBaseColorFactor(new Color(.46f, .52f, .72f, 1)));
            }
        }
    }

    private Scene put(String name, float px, float pz, float yawDeg, float scale) {
        Scene s = Kit.place(kit.ship(name), px, 0, pz, yawDeg, scale, scale, scale);
        // Static ship fittings are submitted as renderables directly. Only the moving crew actor
        // is registered as a Scene, so SceneManager does not tick dozens of static glTF scenes.
        add(s.modelInstance);
        return s;
    }

    /** A wall module; height squashes camera-side and interior walls so the floor stays visible. */
    private Scene wall(String name, float px, float pz, float yawDeg, float height) {
        Scene s = Kit.place(kit.ship(name), px, 0, pz, yawDeg, K, K * height, K);
        manager.getRenderableProviders().add(s.modelInstance);
        return s;
    }

    private void fitting(String name, float px, float pz, float yawDeg, float radius) {
        put(name, px, pz, yawDeg, K);
        if (radius > 0) blockers.add(new Vector3(px, pz, radius));
    }

    private void buildDeck() {
        Texture plates = kit.texture(256, (px, py) -> {
            int tx = px % 128, ty = py % 128;
            float v = .74f + ((px * 31 + py * 17) % 13) * .004f;
            if (tx < 3 || ty < 3) v = .30f;
            else if (tx < 6 || ty < 6) v = .95f;
            float rx = Math.min(Math.abs(tx - 16), Math.abs(tx - 112)), ry = Math.min(Math.abs(ty - 16), Math.abs(ty - 112));
            if (rx * rx + ry * ry < 14) v = .42f;
            if ((px / 128 + py / 128) % 2 == 1 && ty > 40 && ty < 88 && tx > 30 && tx < 98 && ty % 12 < 4) v = .46f;
            return Color.rgba8888(v, v, v, 1);
        });
        Material bridge = Kit.surface(plates, new Color(.25f, .33f, .52f, 1), .35f, .55f);
        Material hall = Kit.surface(plates, new Color(.34f, .38f, .48f, 1), .4f, .5f);
        Material armory = Kit.surface(plates, new Color(.42f, .30f, .26f, 1), .35f, .6f);
        Material engine = Kit.surface(plates, new Color(.28f, .25f, .46f, 1), .35f, .55f);
        Material bay = Kit.surface(plates, new Color(.22f, .24f, .32f, 1), .5f, .5f);
        add(new ModelInstance(kit.floor(-11.6f, -14.8f, 11.6f, -4.4f, 4.5f, bridge)));
        add(new ModelInstance(kit.floor(-2.6f, -4.4f, 2.6f, 9f, 4.5f, hall)));
        add(new ModelInstance(kit.floor(-11.6f, -1.4f, -2.6f, 9f, 4.5f, armory)));
        add(new ModelInstance(kit.floor(2.6f, -1.4f, 11.6f, 9f, 4.5f, engine)));
        add(new ModelInstance(kit.floor(-1.2f, 9f, 1.2f, 11.4f, 2f, hall)));
        add(new ModelInstance(kit.floor(-12f, 11.4f, 12f, 21f, 4.5f, bay)));

        // Hull slab under the deck so the ship reads as a solid craft floating in space.
        Material hull = Kit.matte(new Color(.075f, .095f, .15f, 1));
        slab(hull, -12.4f, -15.6f, 12.4f, -4f);
        slab(hull, -12.4f, -4f, -2f, 9.8f);
        slab(hull, 2f, -4f, 12.4f, 9.8f);
        slab(hull, -2f, -4f, 2f, 11.4f);
        slab(hull, -12.8f, 10.9f, 12.8f, 21.6f);

        Model strip = kit.box(.14f, .03f, 1f, Kit.glowing(new Color(.1f, .65f, .9f, 1)));
        Model warm = kit.box(.14f, .03f, 1f, Kit.glowing(new Color(1f, .55f, .12f, 1)));
        for (float zz = -4f; zz <= 8f; zz += 1.6f) {
            add(Kit.instance(strip, -2.1f, .03f, zz, 1, 1));
            add(Kit.instance(strip, 2.1f, .03f, zz, 1, 1));
        }
        for (float zz = -3.6f; zz <= 6.8f; zz += 2.6f) add(Kit.instance(warm, 0, .03f, zz, 1, 1));
        for (float xx = -10f; xx <= 10f; xx += 2.5f) {
            ModelInstance i = new ModelInstance(warm);
            i.transform.setToTranslation(xx, .03f, 11.9f).rotate(Vector3.Y, 90);
            add(i);
        }
        // Nose and engine lights on the outside of the hull.
        Model engineGlow = kit.box(1.6f, .5f, .5f, Kit.glowing(new Color(.25f, .7f, 1f, 1)));
        for (float side : new float[]{-1, 1}) {
            add(Kit.instance(engineGlow, side * 10f, -.5f, 21.8f, 1, 1));
            add(Kit.instance(engineGlow, side * 6f, -.5f, 21.8f, 1, 1));
        }

        Model pool = kit.decal(new Color(.10f, .50f, .75f, .55f), true);
        add(Kit.instance(pool, 0, .06f, -9.4f, 4.2f, 4.2f));
        add(Kit.instance(pool, -8.2f, .06f, 1.6f, 2.6f, 2.6f));
        add(Kit.instance(pool, 8.6f, .06f, 1.6f, 2.6f, 2.6f));
    }

    private void slab(Material material, float x0, float z0, float x1, float z1) {
        Model m = kit.box(x1 - x0, 1.2f, z1 - z0, material);
        add(Kit.instance(m, (x0 + x1) / 2, -.62f, (z0 + z1) / 2, 1, 1));
    }

    private void buildFittings() {
        float cell = 3 * K;
        // Bridge: panoramic viewports across the bow.
        for (int i = -2; i <= 2; i++) wall("spaceship-viewport-window-large", i * cell, -14.9f, 0, 1f);
        for (float zz = -12.4f; zz < -5; zz += cell) {
            wall(zz < -9 ? "spaceship-control-panel-wall" : "spaceship-wall-window", -11.6f, zz, 90, .8f);
            wall(zz < -9 ? "spaceship-control-panel-wall" : "spaceship-wall-window", 11.6f, zz, -90, .8f);
        }
        for (float side : new float[]{-1, 1}) {
            wall("spaceship-wall-panel", side * 4.85f, -4.3f, 0, .34f);
            wall("spaceship-wall-panel", side * 9.35f, -4.3f, 0, .34f);
        }
        fitting("spaceship-holo-star-map", 0, -9.4f, 0, 1.45f);
        fitting("spaceship-bridge-console-light", 0, -13.2f, 0, 0);
        blockers.add(new Vector3(-1.1f, -13.2f, 1.2f));
        blockers.add(new Vector3(1.1f, -13.2f, 1.2f));
        fitting("spaceship-captain-chair", 0, -12f, 180, .85f);
        fitting("spaceship-bridge-console-light", -7f, -12.6f, 18, 2f);
        fitting("spaceship-bridge-console-light", 7f, -12.6f, -18, 2f);
        fitting("spaceship-pilot-seat", -6.6f, -10.8f, 198, .7f);
        fitting("spaceship-pilot-seat", 6.6f, -10.8f, 162, .7f);
        fitting("spaceship-plant-pod", -10.2f, -5.8f, 0, .75f);
        fitting("spaceship-plant-pod", 10.2f, -5.8f, 0, .75f);

        // Sliding doors framing the corridor at the bridge end.
        wall("spaceship-door-sliding", -4.6f, -1.6f, 0, .55f);
        wall("spaceship-door-sliding", 4.6f, -1.6f, 0, .55f);
        wall("spaceship-pipe-wall", -9.2f, -1.6f, 0, .55f);
        wall("spaceship-control-panel-wall", 9.2f, -1.6f, 0, .55f);

        // Armory and crew quarters.
        fitting("spaceship-storage-lockers", -9.4f, 0f, 0, 1.3f);
        fitting("spaceship-storage-lockers", -6.9f, 0f, 0, 1.3f);
        fitting("spaceship-crew-bunk", -9.4f, 6.6f, 90, 1.5f);
        fitting("spaceship-cargo-crate", -5f, 7.4f, 20, .85f);
        fitting("spaceship-cargo-crate", -3.7f, 7.7f, -15, .85f);
        for (float zz = 1f; zz < 8; zz += cell) wall("spaceship-wall-window", -11.6f, zz + 1.1f, 90, .45f);

        // Engineering.
        fitting("spaceship-engine-core", 8.2f, 6.2f, 0, 1.6f);
        fitting("spaceship-bridge-console-light", 8.6f, 0f, 0, 1.9f);
        drone = put("spaceship-maintenance-drone", 5.2f, 4f, -30, K);
        for (float zz = 1f; zz < 8; zz += cell) wall("spaceship-pipe-wall", 11.6f, zz + 1.1f, -90, .45f);

        // Low camera-side walls and the airlock.
        for (float side : new float[]{-1, 1}) {
            wall("spaceship-wall-panel", side * 4.45f, 9.2f, 0, .22f);
            wall("spaceship-wall-panel", side * 8.95f, 9.2f, 0, .22f);
        }
        airlock = wall("spaceship-airlock-door", 0, 9.2f, 0, .9f);
        hatch = find(airlock.modelInstance.nodes, "spaceship-airlock-door_hatch");
        if (hatch == null) throw new IllegalStateException("Ship airlock hatch node is missing.");
        hatchClosed.set(hatch.rotation);

        // Docking bay: the expedition shuttle and cargo.
        put("low-poly-spaceship", -5.4f, 16.4f, 25, .72f);
        blockers.add(new Vector3(-5.4f, 16.4f, 3.6f));
        fitting("spaceship-escape-pod", 7.6f, 14.2f, -40, 1.6f);
        fitting("spaceship-cargo-crate", 4.6f, 18f, 35, .85f);
        fitting("spaceship-cargo-crate", 5.9f, 17.4f, 0, .85f);
    }

    private static Node find(Iterable<Node> nodes, String id) {
        for (Node node : nodes) {
            if (id.equals(node.id)) return node;
            Node nested = find(node.getChildren(), id);
            if (nested != null) return nested;
        }
        return null;
    }

    boolean walkable(float px, float pz) {
        boolean inside = false;
        for (Rectangle r : rooms) if (r.contains(px, pz)) inside = true;
        if (airlockOpen && (passage.contains(px, pz) || dock.contains(px, pz))) inside = true;
        if (!inside) return false;
        for (Vector3 b : blockers) {
            float dx = px - b.x, dz = pz - b.y, r = b.z + .3f;
            if (dx * dx + dz * dz < r * r) return false;
        }
        return true;
    }

    /** Opening is instant for collision and animated visually. Refuses to shut anyone outside. */
    boolean toggleAirlock() {
        if (airlockOpen && z > 8.4f) return false;
        airlockOpen = !airlockOpen;
        return true;
    }

    Station nearest() {
        Station best = null;
        float bestD = Float.MAX_VALUE;
        for (Station s : stations) {
            float dx = x - s.x, dz = z - s.z, d = (float) Math.sqrt(dx * dx + dz * dz);
            if (d < s.radius && d < bestD) {
                bestD = d;
                best = s;
            }
        }
        return best;
    }

    void arrive() {
        x = 0;
        z = 1.5f;
        yaw = 180;
        airlockOpen = false;
        hatchAngle = 0;
        resetCamera();
    }

    void move(float dt, float mx, float mz) {
        float nx = x + mx * 6.5f * dt, nz = z + mz * 6.5f * dt;
        if (walkable(nx, z)) x = nx;
        if (walkable(x, nz)) z = nz;
        if (Math.abs(mx) + Math.abs(mz) > .12f) yaw = MathUtils.atan2(mx, mz) * MathUtils.radiansToDegrees;
    }

    private final Vector3 eye = new Vector3(), aim = new Vector3();

    private void cameraTarget() {
        float tx = MathUtils.clamp(x, -6f, 6f), tz = MathUtils.clamp(z, -8f, 15f);
        aim.set(tx, 0, tz - 3.2f);
        eye.set(tx, 21f, tz + 10.8f);
    }

    void resetCamera() {
        cameraTarget();
        camera.position.set(eye);
        camera.lookAt(aim);
        camera.update();
    }

    void update(float dt) {
        time += dt;
        cameraTarget();
        camera.position.lerp(eye, Math.min(1, dt * 6));
        camera.lookAt(camera.position.x, 0, camera.position.z - 14f);
        camera.up.set(Vector3.Y);
        camera.update();
        float target = airlockOpen ? 110 : 0;
        hatchAngle += MathUtils.clamp(target - hatchAngle, -dt * 160, dt * 160);
        hatchRotation.setFromAxis(Vector3.Y, -hatchAngle);
        hatch.rotation.set(hatchClosed).mul(hatchRotation);
        airlock.modelInstance.calculateTransforms();
        Kit.place(drone, 5.2f + MathUtils.sin(time * .5f) * 1.6f, 1.6f + MathUtils.sin(time * 2.2f) * .15f,
                4f + MathUtils.cos(time * .35f) * 1.4f, -30 + MathUtils.sin(time * .5f) * 40, K, K, K);
        lamps.get(1).intensity = 14f + MathUtils.sin(time * 4f) * 6f;
        lamps.get(0).intensity = 20f + MathUtils.sin(time * 1.7f) * 4f;
        updateVisibleRenderables();
    }

    void resize(int w, int h) {
        camera.viewportWidth = w;
        camera.viewportHeight = h;
        camera.update();
    }

    @Override
    public void dispose() {
        manager.dispose();
    }
}