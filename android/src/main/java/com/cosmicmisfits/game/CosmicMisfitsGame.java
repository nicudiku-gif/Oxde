package com.cosmicmisfits.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g3d.RenderableProvider;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import net.mgsx.gltf.scene3d.lights.DirectionalLightEx;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneAsset;
import net.mgsx.gltf.scene3d.scene.SceneManager;

/**
 * Screen flow and glue: ship hub -> mission terminal -> deploy -> planet -> result -> ship.
 * Combat rules live in {@link Sim}, the worlds in {@link ShipHub} and {@link Planet}.
 */
public class CosmicMisfitsGame extends ApplicationAdapter implements Sim.Events {
    enum State { MENU, HUB, MISSION, LOADOUT, DEPLOY, PLAY, PAUSE, SETTINGS, LEVELUP, GAMEOVER, VICTORY, RETURN }

    public interface InitializationListener {
        void onReady();
        void onFailure(Throwable error);
    }

    static final float DEPLOY_TIME = 2.6f, RETURN_TIME = 1.6f;
    private static final float JOY_RADIUS = 80f;
    private static final float[] NO_MOVEMENT = {0f, 0f};
    private static final Color WARM = new Color(1f, .68f, .42f, 1);
    private static final Color[] WEAPON_COLORS = {
            new Color(.35f, .95f, 1f, 1), new Color(1f, .82f, .35f, 1), new Color(1f, .42f, .08f, 1),
            new Color(.45f, .75f, 1f, 1), new Color(1f, .55f, .18f, 1), new Color(.75f, .35f, 1f, 1)};

    private final InitializationListener initializationListener;
    private boolean initialized, failed, readySent;

    Ui ui;
    Kit kit;
    ShipHub hub;
    Planet planet;
    Sim sim;
    final Fx fx = new Fx();
    private final RuntimeProfiler runtimeProfiler = new RuntimeProfiler();
    private Screens screens;
    private Preferences prefs;

    State state = State.MENU, settingsReturn = State.MENU;
    float stateTime, time, transition;
    String confirmTitle;
    Runnable confirmAction;
    String notice = "";
    float noticeTime, levelFlash, hurtFlash;

    float musicVol = .7f, sfxVol = .8f, sensitivity = 1f;
    boolean vibration = true;
    int quality = 2, weapon, lifetimeMinerals;

    private Music music;
    private final Sound[] weaponSounds = new Sound[6];
    private Sound hitSfx, deathSfx, clickSfx, confirmSfx, levelUpSfx, victorySfx;

    private SceneManager menuScene;
    private PerspectiveCamera menuCamera;
    private Scene menuShip, menuPlanet, hubPlanet, hubHero, hero;
    private String heroAnimation = "", hubAnimation = "";
    private SceneAsset[] enemyAssets;
    private float heroYaw = 180, hubYaw = 180;
    private float hitSoundCooldown, hurtCooldown, deathSoundCooldown, trailTimer, muzzle;
    private Node muzzleNode;
    private final Vector3 muzzleLocal = new Vector3();
    private float muzzleLightX, muzzleLightY, muzzleLightZ;
    private Sim.Mob fireTarget;
    private boolean fireHeld, fireTapPending, fireActive, fireHoldTriggered;
    private float fireHoldTime;
    private static final float FIRE_HOLD_THRESHOLD = .16f;

    int joyPointer = -1;
    int firePointer = -1;
    float joyStartX, joyStartY, joyX, joyY;
    private final Vector3 projected = new Vector3();
    private long profileActorUpdateNs, profileManagerUpdateNs, profileManagerRenderNs;
    private int profileRenderables, profileAnimated, profileShadowDecals, profileLights;

    public CosmicMisfitsGame() { this(null); }

    public CosmicMisfitsGame(InitializationListener listener) { initializationListener = listener; }

    @Override
    public void create() {
        try {
            ui = new Ui();
            kit = new Kit();
            prefs = Gdx.app.getPreferences("cosmic-misfits-save");
            lifetimeMinerals = prefs.getInteger("totalResources", 0);
            quality = MathUtils.clamp(prefs.getInteger("graphics", 2), 0, 2);
            weapon = MathUtils.clamp(prefs.getInteger("weapon", 0), 0, 5);
            vibration = prefs.getBoolean("vibration", true);
            musicVol = prefs.getFloat("music", .7f);
            sfxVol = prefs.getFloat("sfx", .8f);
            sensitivity = prefs.getFloat("sensitivity", 1f);

            sim = new Sim(this, 7);
            hub = new ShipHub(kit);
            buildActors();
            buildMenuScene();
            loadAudio();
            screens = new Screens(this);
            fx.density = densityFor(quality);
            Gdx.input.setCatchKey(Input.Keys.BACK, true);
            Gdx.input.setInputProcessor(input);
            resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
            runtimeProfiler.start();
            initialized = true;
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            Gdx.app.error("CosmicMisfits", "Initialization failed", error);
            if (initializationListener != null) Gdx.app.postRunnable(() -> initializationListener.onFailure(error));
        }
    }

    private static float densityFor(int quality) {
        return quality == 0 ? .4f : quality == 1 ? .7f : 1f;
    }

    private static final String ASTRONAUT_MODEL = "models/space/Characters/GLTF/Astronaut_BarbaraTheBee.gltf";

    /** Ship-only actor setup. Mission assets are loaded when deployment starts. */
    private void buildActors() {
        hubHero = kit.scene(ASTRONAUT_MODEL);
        hub.manager.addScene(hubHero);
        hub.manager.getRenderableProviders().add(Kit.instance(kit.decal(new Color(0, 0, 0, .5f), false), 0, .05f, 0, 1.1f, 1.1f));
        hubShadow = (com.badlogic.gdx.graphics.g3d.ModelInstance) hub.manager.getRenderableProviders().peek();
        heroShadow = new com.badlogic.gdx.graphics.g3d.ModelInstance(kit.decal(new Color(0, 0, 0, .55f), false));
        mobShadowModel = kit.decal(new Color(0, 0, 0, .5f), false);
        heroRing = new com.badlogic.gdx.graphics.g3d.ModelInstance(kit.decal(new Color(.12f, .65f, .9f, .6f), true));
        setHubAnimation("Idle");
    }

    private void ensureMissionWorld() {
        if (planet == null) planet = new Planet(kit, sim.obstacles, sim.pickups, quality);
        if (hero == null) {
            hero = kit.scene(ASTRONAUT_MODEL);
            muzzleNode = hero.modelInstance.getNode("Pistol", true);
            if (muzzleNode == null) throw new IllegalStateException("Astronaut pistol node is missing.");
            enemyAssets = new SceneAsset[]{
                    kit.asset("models/essentials/Enemy_QuadShell.gltf"),
                    kit.asset("models/essentials/Enemy_EyeDrone.gltf"),
                    kit.asset("models/essentials/Enemy_Trilobite.gltf")};
            setHeroAnimation("Idle_Gun");
        }
    }

    private com.badlogic.gdx.graphics.g3d.ModelInstance hubShadow, heroShadow, heroRing;
    private com.badlogic.gdx.graphics.g3d.Model mobShadowModel;

    private void buildMenuScene() {
        menuScene = Kit.mobileSceneManager(24, 1, 0);
        menuCamera = new PerspectiveCamera(40, 16, 9);
        menuCamera.near = 1;
        menuCamera.far = 200;
        menuCamera.position.set(0, 3, 24);
        menuCamera.lookAt(0, 0, 0);
        menuCamera.update();
        menuScene.setCamera(menuCamera);
        menuScene.setAmbientLight(.55f);
        menuScene.environment.set(new ColorAttribute(ColorAttribute.AmbientLight, .28f, .26f, .46f, 1));
        DirectionalLightEx sun = new DirectionalLightEx();
        sun.direction.set(-.8f, -.5f, -.45f).nor();
        sun.baseColor.set(1f, .82f, .70f, 1);
        sun.intensity = 3f;
        menuScene.environment.add(sun);
        menuShip = kit.ship("low-poly-spaceship");
        menuScene.addScene(menuShip);
        menuPlanet = kit.scene("models/space/Environment/GLTF/Planet_6.gltf");
        menuScene.addScene(menuPlanet);
        hubPlanet = kit.scene("models/space/Environment/GLTF/Planet_6.gltf");
        Kit.place(hubPlanet, 9f, -13f, -33f, 0, 6f, 6f, 6f);
        // The distant backdrop planet is static geometry, not an animated scene. Submit its model directly
        // so SceneManager only updates the astronaut skeleton each frame.
        hub.manager.getRenderableProviders().add(hubPlanet.modelInstance);
    }

    private void loadAudio() {
        music = Gdx.audio.newMusic(Gdx.files.internal("audio/music.ogg"));
        music.setLooping(true);
        music.setVolume(musicVol);
        if (musicVol > 0) music.play();
        String[] weapons = {"laserSmall_000", "laserRetro_000", "thrusterFire_000", "laserLarge_000", "explosionCrunch_000", "forceField_000"};
        for (int i = 0; i < 6; i++) weaponSounds[i] = sound("audio/kenney/" + weapons[i] + ".ogg");
        hitSfx = sound("audio/kenney/impactMetal_000.ogg");
        deathSfx = sound("audio/o-moba/death.ogg");
        clickSfx = sound("audio/o-moba/ui_click.ogg");
        confirmSfx = sound("audio/o-moba/ui_confirm.ogg");
        levelUpSfx = sound("audio/o-moba/level_up.ogg");
        victorySfx = sound("audio/o-moba/victory.ogg");
    }

    private static Sound sound(String path) {
        return Gdx.audio.newSound(Gdx.files.internal(path));
    }

    private void play(Sound s, float volume) {
        if (s != null && sfxVol > .01f) s.play(sfxVol * volume);
    }

    void click() { play(clickSfx, 1); }

    // ---- flow ----

    void go(State next) {
        state = next;
        stateTime = 0;
        confirmAction = null;
        releaseStick();
        releaseFire();
        ui.releaseAll();
    }

    float fireButtonX() { return ui.right() - 92f; }
    float fireButtonY() { return ui.bottom() + 142f; }
    boolean firePressed() { return fireHeld || Gdx.input.isKeyPressed(Input.Keys.SPACE); }

    private boolean fireButtonContains(int sx, int sy) {
        float x = sx / ui.scale, y = Ui.HEIGHT - sy / ui.scale;
        float dx = x - fireButtonX(), dy = y - fireButtonY();
        return dx * dx + dy * dy <= 66f * 66f;
    }

    private void releaseFire() {
        firePointer = -1;
        fireHeld = false;
        fireTapPending = false;
        fireHoldTriggered = false;
        fireHoldTime = 0;
        fireTarget = null;
        fireActive = false;
    }

    void toast(String text) {
        notice = text;
        noticeTime = 2.6f;
    }

    void confirm(String title, Runnable action) {
        confirmTitle = title;
        confirmAction = action;
    }

    void enterShip() {
        click();
        hub.arrive();
        hubYaw = 180;
        sim.reset(weapon);
        fx.clear();
        go(State.HUB);
        toast("FLIGHT DECK SECURE · WALK TO THE MISSION TERMINAL");
    }

    void interact() {
        if (state != State.HUB) return;
        ShipHub.Station station = hub.nearest();
        if (station == null) return;
        play(confirmSfx, 1);
        switch (station.kind) {
            case MISSION: go(State.MISSION); break;
            case ARMORY: go(State.LOADOUT); break;
            case SYSTEMS: openSettings(State.HUB); break;
            default:
                if (hub.toggleAirlock()) toast(hub.airlockOpen ? "AIRLOCK OPEN · DOCKING BAY ACCESS" : "AIRLOCK SEALED");
                else toast("STEP BACK INSIDE BEFORE SEALING THE AIRLOCK");
        }
    }

    void deploy() {
        play(confirmSfx, 1);
        go(State.DEPLOY);
    }

    void startRun() {
        ensureMissionWorld();
        sim.reset(weapon);
        fx.clear();
        heroYaw = 180;
        levelFlash = hurtFlash = 0;
        go(State.PLAY);
        toast("SURVIVE. MINE. EXTRACT.");
    }

    void returnToShip() {
        saveProgress();
        go(State.RETURN);
    }

    void toMenu() {
        saveProgress();
        sim.reset(weapon);
        fx.clear();
        go(State.MENU);
    }

    void openSettings(State from) {
        settingsReturn = from;
        go(State.SETTINGS);
    }

    void closeSettings() {
        savePreferences();
        go(settingsReturn);
    }

    void selectWeapon(int selected) {
        weapon = (selected + 6) % 6;
        prefs.putInteger("weapon", weapon);
        prefs.flush();
        play(confirmSfx, 1);
    }

    void chooseUpgrade(int choice) {
        sim.upgrade(choice);
        if (choice == 2) {
            weapon = sim.weapon;
            prefs.putInteger("weapon", weapon);
            prefs.flush();
            toast("WEAPON EQUIPPED: " + Sim.WEAPON_NAMES[weapon]);
        }
        play(confirmSfx, 1);
        go(State.PLAY);
    }

    void setMusic(float v) {
        musicVol = MathUtils.clamp(Math.round(v * 10) / 10f, 0, 1);
        music.setVolume(musicVol);
        if (musicVol > 0 && !music.isPlaying()) music.play();
        if (musicVol <= 0) music.pause();
        savePreferences();
    }

    void setSfx(float v) {
        sfxVol = MathUtils.clamp(Math.round(v * 10) / 10f, 0, 1);
        savePreferences();
        click();
    }

    void setQuality(int q) {
        quality = q;
        if (planet != null) planet.setQuality(q);
        fx.density = densityFor(q);
        savePreferences();
        click();
    }

    void savePreferences() {
        prefs.putFloat("music", musicVol);
        prefs.putFloat("sfx", sfxVol);
        prefs.putInteger("graphics", quality);
        prefs.putBoolean("vibration", vibration);
        prefs.putFloat("sensitivity", sensitivity);
        prefs.flush();
    }

    private void saveProgress() {
        prefs.putInteger("totalResources", lifetimeMinerals);
        prefs.flush();
    }

    private void back() {
        if (confirmAction != null) {
            confirmAction = null;
            return;
        }
        switch (state) {
            case MENU: Gdx.app.exit(); break;
            case HUB: toMenu(); break;
            case MISSION:
            case LOADOUT: go(State.HUB); break;
            case PLAY: go(State.PAUSE); break;
            case PAUSE: go(State.PLAY); break;
            case SETTINGS: closeSettings(); break;
            case GAMEOVER:
            case VICTORY: returnToShip(); break;
            default: break;
        }
    }

    // ---- input: one stick pointer plus any number of button taps ----

    private void releaseStick() {
        joyPointer = -1;
        joyX = joyY = 0;
    }

    private final InputAdapter input = new InputAdapter() {
        @Override
        public boolean touchDown(int x, int y, int pointer, int button) {
            if (ui.touchDown(x, y, pointer)) return true;
            if (state == State.PLAY && firePointer < 0 && fireButtonContains(x, y)) {
                firePointer = pointer;
                fireHeld = true;
                fireTapPending = true;
                fireHoldTime = 0;
                fireHoldTriggered = false;
                return true;
            }
            if ((state == State.PLAY || state == State.HUB) && confirmAction == null && joyPointer < 0
                    && x < Gdx.graphics.getWidth() * .5f) {
                joyPointer = pointer;
                joyStartX = x / ui.scale;
                joyStartY = Ui.HEIGHT - y / ui.scale;
                joyX = joyY = 0;
            }
            return true;
        }

        @Override
        public boolean touchDragged(int x, int y, int pointer) {
            if (pointer == firePointer) {
                boolean inside = fireButtonContains(x, y);
                if (!inside) {
                    fireHeld = false;
                    fireTapPending = false;
                    fireHoldTime = 0;
                    fireHoldTriggered = false;
                } else if (!fireHeld) {
                    fireHeld = true;
                    fireTapPending = true;
                    fireHoldTime = 0;
                    fireHoldTriggered = false;
                }
                return true;
            }
            if (pointer != joyPointer) return true;
            float dx = (x / ui.scale - joyStartX) / JOY_RADIUS, dy = (Ui.HEIGHT - y / ui.scale - joyStartY) / JOY_RADIUS;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len > 1) {
                dx /= len;
                dy /= len;
            }
            joyX = dx;
            joyY = dy;
            return true;
        }

        @Override
        public boolean touchUp(int x, int y, int pointer, int button) {
            if (pointer == firePointer) {
                firePointer = -1;
                fireHeld = false;
                fireHoldTime = 0;
                fireHoldTriggered = false;
            } else if (pointer == joyPointer) releaseStick();
            else if (ui.touchUp(x, y, pointer)) click();
            return true;
        }

        @Override
        public boolean touchCancelled(int x, int y, int pointer, int button) {
            if (pointer == firePointer) releaseFire();
            if (pointer == joyPointer) releaseStick();
            ui.releaseAll();
            return true;
        }

        @Override
        public boolean keyDown(int key) {
            if (key == Input.Keys.BACK || key == Input.Keys.ESCAPE) back();
            else if (key == Input.Keys.E || key == Input.Keys.ENTER) interact();
            return true;
        }
    };

    private final float[] move = new float[2];

    /** Stick plus WASD/arrows, length-limited, then scaled by the sensitivity setting. */
    private float[] movement() {
        float x = joyX, y = joyY;
        if (Gdx.input.isKeyPressed(Input.Keys.A) || Gdx.input.isKeyPressed(Input.Keys.LEFT)) x -= 1;
        if (Gdx.input.isKeyPressed(Input.Keys.D) || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) x += 1;
        if (Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP)) y += 1;
        if (Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN)) y -= 1;
        float len = (float) Math.sqrt(x * x + y * y);
        if (len > 1) {
            x /= len;
            y /= len;
        }
        move[0] = x * sensitivity;
        move[1] = -y * sensitivity;
        return move;
    }

    // ---- simulation events ----

    @Override
    public void spawned(Sim.Mob mob) {
        Scene scene = new Scene(enemyAssets[mob.boss ? 0 : mob.type].scene);
        scene.animationController.setAnimation(mob.boss ? "Run" : mob.type == 1 ? "Idle" : "Walk", -1);
        // Self-light so hostile silhouettes stay readable against the dark ground.
        Color heat = mob.boss ? new Color(.85f, .15f, .025f, 1) : mob.type == 2 ? new Color(.52f, .12f, .02f, 1) : new Color(.32f, .015f, .09f, 1);
        for (com.badlogic.gdx.graphics.g3d.Material material : scene.modelInstance.materials) {
            material.remove(net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute.EmissiveTexture);
            Color baseTint = mob.boss ? new Color(.52f, .16f, .11f, 1)
                    : mob.type == 2 ? new Color(.42f, .10f, .05f, 1) : new Color(.27f, .10f, .22f, 1);
            material.set(net.mgsx.gltf.scene3d.attributes.PBRColorAttribute.createBaseColorFactor(baseTint));
            material.set(ColorAttribute.createEmissive(mob.boss ? new Color(.12f, .018f, .012f, 1) : new Color(.08f, .015f, .06f, 1)));
        }
        mob.view = scene;
        fx.ring(mob.x, mob.z, mob.boss ? Ui.RED : Ui.VIOLET, mob.boss ? 5f : 1.6f, .5f);
    }

    @Override
    public void removed(Sim.Mob mob) {
        mob.view = null;
    }

    @Override
    public void fired(int type) {
        play(weaponSounds[type], type == 2 ? .35f : .55f);
        muzzle = .08f;
    }

    @Override
    public void muzzle(int type, float x, float y, float z) {
        muzzleLightX = Sim.delta(sim.x, x);
        muzzleLightY = y;
        muzzleLightZ = Sim.delta(sim.z, z);
        fx.burst(x, y, z, WEAPON_COLORS[type], 7, 1.6f, .14f, .1f);
    }

    @Override
    public void struck(Sim.Mob mob, float damage, int type) {
        fx.burst(mob.x, 1.1f * mob.scale, mob.z, WEAPON_COLORS[type], 6, 5f, .22f, .3f);
        fx.number(mob.x, mob.z, String.valueOf(Math.max(1, Math.round(damage * 10))), mob.boss ? Ui.AMBER : Ui.TEXT);
    }

    @Override
    public void exploded(float x, float z, float radius) {
        fx.ring(x, z, Ui.AMBER, radius, .35f);
        fx.burst(x, 1f, z, WEAPON_COLORS[4], 24, 8f, .45f, .5f);
    }

    @Override
    public void killed(Sim.Mob mob) {
        if (deathSoundCooldown <= 0) {
            play(deathSfx, .8f);
            deathSoundCooldown = .12f;
        }
        lifetimeMinerals += mob.boss ? 20 : 1;
        fx.burst(mob.x, 1f, mob.z, mob.boss ? Ui.AMBER : Ui.CYAN, mob.boss ? 90 : 24, mob.boss ? 11f : 6f, mob.boss ? .6f : .35f, .7f);
        if (!mob.boss) fx.burst(mob.x, .8f, mob.z, Ui.VIOLET, 10, 4f, .25f, .38f);
        fx.ring(mob.x, mob.z, mob.boss ? Ui.AMBER : Ui.VIOLET, mob.boss ? 7f : 1.8f, .45f);
        saveProgress();
    }

    @Override
    public void playerHurt() {
        hurtFlash = .25f;
        if (hurtCooldown > 0) return;
        hurtCooldown = .35f;
        if (vibration) Gdx.input.vibrate(35);
        play(hitSfx, .8f);
    }

    @Override
    public void bossEnraged(Sim.Mob mob) {
        ((Scene) mob.view).animationController.setAnimation("Run", -1);
        fx.ring(mob.x, mob.z, Ui.RED, 8f, .7f);
    }

    @Override
    public void collected(Sim.Pickup pickup) {
        lifetimeMinerals++;
        fx.burst(pickup.x, .8f, pickup.z, Ui.CYAN, 10, 4f, .22f, .45f);
        fx.number(pickup.x, pickup.z, "+1", Ui.CYAN);
        play(confirmSfx, .35f);
    }

    @Override
    public void message(String text) {
        toast(text);
    }

    // ---- frame ----

    private void setHeroAnimation(String name) {
        if (name.equals(heroAnimation)) return;
        heroAnimation = name;
        hero.animationController.animate(name, -1, null, .12f);
    }

    private void setHubAnimation(String name) {
        if (name.equals(hubAnimation)) return;
        hubAnimation = name;
        hubHero.animationController.animate(name, -1, null, .15f);
    }

    private static float turn(float from, float to, float dt) {
        float d = ((to - from) % 360 + 540) % 360 - 180;
        return from + d * Math.min(1, dt * 14);
    }

    private void update(float dt) {
        time += dt;
        stateTime += dt;
        noticeTime -= dt;
        levelFlash -= dt;
        hurtFlash -= dt;
        hitSoundCooldown -= dt;
        hurtCooldown -= dt;
        deathSoundCooldown -= dt;
        muzzle -= dt;

        if (state == State.HUB) {
            float[] m = confirmAction == null ? movement() : NO_MOVEMENT;
            hub.move(dt, m[0], m[1]);
            setHubAnimation(Math.abs(m[0]) + Math.abs(m[1]) > .12f ? "Run" : "Idle");
        } else if (state == State.PLAY) {
            float[] m = movement();
            sim.update(dt, m[0], m[1]);
            if (fireHeld) {
                fireHoldTime += dt;
                if (fireHoldTime >= FIRE_HOLD_THRESHOLD) fireHoldTriggered = true;
            }
            boolean tapRequested = fireTapPending;
            boolean continuous = fireHoldTriggered || Gdx.input.isKeyPressed(Input.Keys.SPACE);
            fireActive = false;
            if (sim.hp > 0 && (tapRequested || continuous)) {
                if (tapRequested) fireTarget = null;
                fireTarget = findFireTarget();
                if (fireTarget != null) {
                    sim.aimToward(fireTarget, dt);
                    boolean shot = tapRequested
                            ? sim.tryFire(fireTarget, muzzleLocal.x, muzzleLocal.y, muzzleLocal.z)
                            : continuous && sim.tryFire(fireTarget, muzzleLocal.x, muzzleLocal.y, muzzleLocal.z);
                    fireActive = shot || continuous && sim.ammo[sim.weapon] > 0 && !sim.reloading(sim.weapon);
                } else {
                    fireTarget = null;
                }
            } else {
                fireTarget = null;
            }
            fireTapPending = false;
            setHeroAnimation(fireActive ? "Run_Gun_Shoot" : sim.moving ? "Run_Gun" : "Idle_Gun");
            emitTrails(dt);
            fx.update(dt);
            if (sim.defeated()) {
                saveProgress();
                go(State.GAMEOVER);
            } else if (sim.extractionDefeated) {
                saveProgress();
                play(victorySfx, 1);
                go(State.VICTORY);
            } else if (sim.levelUpPending) {
                play(levelUpSfx, 1);
                levelFlash = 1.2f;
                fx.ring(sim.x, sim.z, Ui.CYAN, 9f, .8f);
        fx.burst(sim.x, 1f, sim.z, Ui.CYAN, 110, 10f, .4f, .9f);
                go(State.LEVELUP);
            }
        } else if (state == State.DEPLOY && stateTime >= DEPLOY_TIME) {
            startRun();
        } else if (state == State.RETURN && stateTime >= RETURN_TIME) {
            enterShip();
        }
    }

    private Sim.Mob findFireTarget() {
        if (fireTargetVisible(fireTarget)) return fireTarget;
        fireTarget = null;
        Sim.Mob nearest = null;
        float best = Float.MAX_VALUE;
        for (Sim.Mob mob : sim.mobs) {
            if (!fireTargetVisible(mob)) continue;
            float distance = Sim.distance(sim.x, sim.z, mob.x, mob.z);
            if (distance < best) {
                best = distance;
                nearest = mob;
            }
        }
        return nearest;
    }

    private boolean fireTargetVisible(Sim.Mob mob) {
        if (mob == null || mob.hp <= 0 || !sim.mobs.contains(mob, true)) return false;
        float rx = Sim.delta(sim.x, mob.x), rz = Sim.delta(sim.z, mob.z);
        float aimY = Math.max(.55f, mob.scale * .75f);
        projected.set(rx, aimY, rz);
        if (!planet.camera.frustum.pointInFrustum(projected)) return false;
        if (!project(planet.camera, rx, aimY, rz, projected)
                || projected.x < 0 || projected.x > ui.width || projected.y < 0 || projected.y > Ui.HEIGHT) return false;
        float muzzleX = Sim.wrap(sim.x + muzzleLocal.x), muzzleZ = Sim.wrap(sim.z + muzzleLocal.z);
        return !sim.lineBlocked(muzzleX, muzzleZ, mob.x, mob.z);
    }

    private void emitTrails(float dt) {
        trailTimer -= dt;
        if (trailTimer > 0) return;
        trailTimer = .025f;
        for (Sim.Shot s : sim.shots) {
            float size = s.type == 4 ? .55f : s.type == 2 ? .7f : s.type == 5 ? .6f : .32f;
            fx.trail(s.x, 1.1f, s.z, WEAPON_COLORS[s.type], size, s.type == 3 ? .1f : .14f);
        }
    }

    private boolean showsPlanet() {
        switch (state) {
            case PLAY:
            case PAUSE:
            case LEVELUP:
            case GAMEOVER:
            case VICTORY: return true;
            case SETTINGS: return settingsReturn == State.PAUSE;
            case DEPLOY: return planet != null && stateTime > DEPLOY_TIME * .55f;
            case RETURN: return stateTime < RETURN_TIME * .5f;
            default: return false;
        }
    }

    private boolean showsMenu() {
        return state == State.MENU || state == State.SETTINGS && settingsReturn == State.MENU;
    }

    private void renderPlanet(float dt) {
        profileActorUpdateNs = profileManagerUpdateNs = profileManagerRenderNs = 0;
        float px = sim.x, pz = sim.z, step = state == State.PLAY ? dt : 0;
        Array<RenderableProvider> list = planet.gather(px, pz, time);
        for (Sim.Pickup p : sim.pickups) {
            float rx = Sim.delta(px, p.x), rz = Sim.delta(pz, p.z);
            if (!p.taken && Math.abs(rx) < planet.viewRadius && Math.abs(rz) < planet.viewRadius) list.add(planet.pickupInstance(rx, rz, time));
        }

        heroShadow.transform.setToTranslation(0, .06f, 0).scale(1.2f, 1, 1.2f);
        heroRing.transform.setToTranslation(0, .07f, 0).scale(1.7f, 1, 1.7f);
        list.add(heroShadow);
        list.add(heroRing);
        long actorStart = System.nanoTime();
        heroYaw = turn(heroYaw, sim.faceYaw, dt);
        Kit.place(hero, 0, .05f, 0, heroYaw, 1, 1, 1);
        hero.update(planet.camera, state == State.GAMEOVER ? 0 : state == State.VICTORY || state == State.RETURN ? dt : step);
        list.add(hero.modelInstance);

        int used = 0;
        for (Sim.Mob m : sim.mobs) {
            float rx = Sim.delta(px, m.x), rz = Sim.delta(pz, m.z);
            if (Math.abs(rx) > planet.viewRadius || rz > 20 || rz < -planet.viewRadius) continue;
            Scene scene = (Scene) m.view;
            float grow = m.scale * (m.type == 1 ? 1.5f : 1.15f);
            float lift = m.type == 1 ? 1.2f + MathUtils.sin(time * 4 + m.speed * 7) * .15f : 0;
            Kit.place(scene, rx, lift, rz, m.yaw, grow, grow, grow);
            scene.update(planet.camera, step);
            list.add(scene.modelInstance);
            if (used == mobShadows.size) mobShadows.add(new com.badlogic.gdx.graphics.g3d.ModelInstance(mobShadowModel));
            com.badlogic.gdx.graphics.g3d.ModelInstance shadow = mobShadows.get(used++);
            shadow.transform.setToTranslation(rx, .05f, rz).scale(grow * 1.1f, 1, grow * 1.1f);
            list.add(shadow);
        }
        muzzleLocal.set(0, 0, .34f).mul(muzzleNode.globalTransform).mul(hero.modelInstance.transform);
        profileActorUpdateNs = System.nanoTime() - actorStart;
        profileAnimated = used + 1;
        profileRenderables = list.size;
        profileShadowDecals = planet.visibleShadowDecals + used + 1;
        profileLights = 4;

        Sim.Mob boss = sim.activeBoss();
        planet.light(0, WARM, 0, 5f, 0, 30f, 12f);
        if (muzzle > 0) planet.light(1, WEAPON_COLORS[sim.weapon], muzzleLightX, muzzleLightY, muzzleLightZ, 30f, 10f);
        else planet.light(1, Color.BLACK, 0, -40, 0, 0, 1);
        if (boss != null) planet.light(2, Ui.RED, Sim.delta(px, boss.x), 4f, Sim.delta(pz, boss.z), 18f, 14f);
        else planet.light(2, Color.BLACK, 0, -40, 0, 0, 1);
        planet.light(3, Ui.CYAN, -9f, 4f, -9f, quality == 0 ? 0 : 22f, 18f);

        Gdx.gl.glClearColor(.085f, .035f, .13f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        long managerStart = System.nanoTime();
        planet.manager.update(0);
        profileManagerUpdateNs = System.nanoTime() - managerStart;
        managerStart = System.nanoTime();
        planet.manager.render();
        profileManagerRenderNs = System.nanoTime() - managerStart;
    }

    private final Array<com.badlogic.gdx.graphics.g3d.ModelInstance> mobShadows = new Array<>();

    private void renderHub(float dt) {
        profileActorUpdateNs = profileManagerUpdateNs = profileManagerRenderNs = 0;
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
        long actorStart = System.nanoTime();
        hub.update(dt);
        hubYaw = turn(hubYaw, hub.yaw, dt);
        Kit.place(hubHero, hub.x, .02f, hub.z, hubYaw, .95f, .95f, .95f);
        hubShadow.transform.setToTranslation(hub.x, .08f, hub.z).scale(1.1f, 1, 1.1f);
        hubPlanet.modelInstance.transform.setToTranslation(9f, -13f, -33f).rotate(Vector3.Y, time * 1.5f).scale(6, 6, 6);
        profileActorUpdateNs = System.nanoTime() - actorStart;
        profileAnimated = 2;
        profileRenderables = hub.manager.getRenderableProviders().size;
        profileShadowDecals = 1;
        profileLights = 3;
        long managerStart = System.nanoTime();
        hub.manager.update(dt);
        profileManagerUpdateNs = System.nanoTime() - managerStart;
        managerStart = System.nanoTime();
        hub.manager.render();
        profileManagerRenderNs = System.nanoTime() - managerStart;
    }

    private void renderMenu(float dt) {
        profileActorUpdateNs = profileManagerUpdateNs = profileManagerRenderNs = 0;
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
        float halfWidth = menuCamera.viewportWidth / menuCamera.viewportHeight * 8.7f;
        Kit.place(menuShip, halfWidth * .42f, .4f + MathUtils.sin(time * .7f) * .35f, 2f, 205 + MathUtils.sin(time * .25f) * 10, .72f, .72f, .72f);
        menuShip.modelInstance.transform.rotate(Vector3.X, 9).rotate(Vector3.Z, MathUtils.sin(time * .5f) * 4);
        menuPlanet.modelInstance.transform.setToTranslation(halfWidth * 1.05f, -8f, -22f).rotate(Vector3.Y, time * 2).scale(5.4f, 5.4f, 5.4f);
        long managerStart = System.nanoTime();
        menuScene.update(dt);
        profileManagerUpdateNs = System.nanoTime() - managerStart;
        managerStart = System.nanoTime();
        menuScene.render();
        profileManagerRenderNs = System.nanoTime() - managerStart;
        profileRenderables = menuScene.getRenderableProviders().size;
        profileAnimated = 2;
        profileLights = 1;
    }

    /** Projects a render-space point to UI units; returns false when behind the camera. */
    boolean project(PerspectiveCamera camera, float x, float y, float z, Vector3 out) {
        out.set(x, y, z);
        if (camera.direction.dot(x - camera.position.x, y - camera.position.y, z - camera.position.z) <= 0) return false;
        camera.project(out, 0, 0, ui.width, Ui.HEIGHT);
        return true;
    }

    @Override
    public void render() {
        if (failed) return;
        long frameStart = System.nanoTime();
        float dt = Math.min(Gdx.graphics.getDeltaTime(), .04f);
        long updateStart = System.nanoTime();
        update(dt);
        long updateTime = System.nanoTime() - updateStart;

        Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        Gdx.gl.glClearColor(.016f, .020f, .050f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        if (showsPlanet()) {
            renderPlanet(dt);
        } else {
            ui.begin(0);
            screens.space();
            ui.end();
            Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
            if (showsMenu()) renderMenu(dt);
            else renderHub(dt);
        }

        ui.begin(dt);
        if (showsPlanet()) screens.combatEffects(projected);
        screens.draw(dt, projected);
        ui.end();

        if (initialized && !readySent) {
            readySent = true;
            if (initializationListener != null) Gdx.app.postRunnable(initializationListener::onReady);
        }
        runtimeProfiler.frame(state, System.nanoTime() - frameStart, updateTime,
                profileActorUpdateNs, profileManagerUpdateNs, profileManagerRenderNs,
                profileRenderables, profileAnimated, profileShadowDecals, profileLights);
    }

    static Color weaponColor(int type) { return WEAPON_COLORS[type]; }

    @Override
    public void resize(int width, int height) {
        if (failed || ui == null || width <= 0 || height <= 0) return;
        ui.resize(width, height);
        hub.resize(width, height);
        if (planet != null) planet.resize(width, height);
        menuCamera.viewportWidth = width;
        menuCamera.viewportHeight = height;
        menuCamera.update();
    }

    @Override
    public void pause() {
        if (failed || !initialized) return;
        releaseFire();
        releaseStick();
        ui.releaseAll();
        if (state == State.PLAY) go(State.PAUSE);
        savePreferences();
        saveProgress();
    }

    @Override
    public void dispose() {
        if (menuScene != null) menuScene.dispose();
        if (hub != null) hub.dispose();
        if (planet != null) planet.dispose();
        if (music != null) music.dispose();
        for (Sound s : weaponSounds) if (s != null) s.dispose();
        for (Sound s : new Sound[]{hitSfx, deathSfx, clickSfx, confirmSfx, levelUpSfx, victorySfx}) if (s != null) s.dispose();
        if (kit != null) kit.dispose();
        if (ui != null) ui.dispose();
    }
}