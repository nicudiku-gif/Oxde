package com.cosmicmisfits.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Align;
import com.cosmicmisfits.game.CosmicMisfitsGame.State;
import java.util.Locale;

/** Every HUD and menu, laid out on the 720-unit canvas of {@link Ui}. */
final class Screens {
    private static final Color SHADE = new Color(.01f, .012f, .035f, .72f);
    private static final Color CLEAR = new Color(0, 0, 0, 0);
    private final CosmicMisfitsGame game;
    private final Ui ui;
    private final Color c = new Color();

    Screens(CosmicMisfitsGame game) {
        this.game = game;
        this.ui = game.ui;
    }

    private static Color a(Color color, float alpha) {
        return new Color(color.r, color.g, color.b, alpha);
    }

    /** Starfield and nebula behind the ship and menu. */
    void space() {
        float w = ui.width;
        ui.gradient(0, 0, w, Ui.HEIGHT, new Color(.030f, .016f, .060f, 1), new Color(.008f, .014f, .040f, 1));
        ui.additive(true);
        ui.glow(w * .72f, 520, 520, 300, new Color(.35f, .12f, .55f, .28f));
        ui.glow(w * .18f, 150, 420, 280, new Color(.08f, .30f, .55f, .22f));
        for (int i = 0; i < 150; i++) {
            float x = ((i * 977 % 1601) / 1601f * w + game.time * (1 + i % 3) * 2) % w;
            float y = (i * 613 % 719);
            float size = i % 11 == 0 ? 2.8f : 1.5f;
            float twinkle = .55f + .45f * MathUtils.sin(game.time * (1 + i % 4) + i);
            ui.rect(x, y, size, size, c.set(.8f, .88f, 1f, twinkle * (i % 11 == 0 ? 1f : .65f)));
            if (i % 37 == 0) ui.glow(x + 1, y + 1, 9, 9, c.set(.5f, .8f, 1f, .45f * twinkle));
        }
        ui.additive(false);
    }

    void draw(float dt, Vector3 tmp) {
        State state = game.state;
        float enter = MathUtils.clamp(game.stateTime * 6, 0, 1);
        switch (state) {
            case MENU: menu(); break;
            case HUB: hubHud(tmp); break;
            case MISSION: hubLabels(tmp); dim(enter); ui.alpha = enter; mission(); break;
            case LOADOUT: dim(enter); ui.alpha = enter; loadout(); break;
            case DEPLOY: deploy(); break;
            case RETURN: returning(); break;
            case PLAY: combatHud(); stick(); break;
            case PAUSE: combatHud(); ui.modal(); dim(1); ui.alpha = enter; pause(); break;
            case LEVELUP: ui.alpha = enter; dim(.34f * enter); levelUp(); break;
            case GAMEOVER: dim(1); ui.alpha = enter; result(false); break;
            case VICTORY: dim(1); ui.alpha = enter; result(true); break;
            case SETTINGS: dim(1); ui.alpha = enter; settings(); break;
            default: break;
        }
        ui.alpha = 1;
        if (game.confirmAction != null) confirmDialog();
    }

    private void dim(float amount) {
        ui.rect(0, 0, ui.width, Ui.HEIGHT, c.set(SHADE.r, SHADE.g, SHADE.b, SHADE.a * amount));
    }

    // ---- main menu ----

    private void menu() {
        float x = ui.left() + 36;
        ui.gradient(0, 0, ui.width * .6f, Ui.HEIGHT, a(Color.BLACK, .25f), a(Color.BLACK, .25f));
        ui.rect(x - 22, 372, 6, 250, Ui.CYAN);
        ui.text("COSMIC", x, 578, 96, Ui.TEXT, Align.left);
        ui.text("MISFITS", x, 484, 96, Ui.AMBER, Align.left);
        ui.text("ALIEN FRONTIER SURVIVAL", x + 4, 408, 25, Ui.CYAN, Align.left);
        ui.button("play", x, 228, 430, 112, "BOARD SHIP", "ENTER THE FLIGHT DECK", Ui.Style.PRIMARY, false, game::enterShip);
        ui.button("settings", x, 112, 430, 92, "SETTINGS", null, Ui.Style.NORMAL, false, () -> game.openSettings(State.MENU));
        minerals(ui.right(), ui.bottom() + 24, "MINERALS BANKED", game.lifetimeMinerals);
    }

    private void minerals(float rightX, float y, String label, int value) {
        float w = Math.max(250, ui.textWidth(label + "  " + value, 20) + 86);
        ui.plate(rightX - w, y - 28, w, 56, 14, Ui.PANEL, Ui.PANEL, a(Ui.CYAN, .45f), 2);
        ui.iconCrystal(rightX - w + 30, y, 16, Ui.CYAN);
        ui.text(label, rightX - w + 54, y, 20, Ui.MUTED, Align.left);
        ui.text(String.valueOf(value), rightX - 18, y, 26, Ui.TEXT, Align.right);
    }

    // ---- ship hub ----

    private void hubLabels(Vector3 tmp) {
        ShipHub hub = game.hub;
        for (ShipHub.Sign s : hub.signs) {
            if (!game.project(hub.camera, s.x, s.y, s.z, tmp)) continue;
            ui.text(s.text, tmp.x, tmp.y, 18, a(Ui.CYAN, .62f), Align.center);
        }
        ShipHub.Station near = hub.nearest();
        for (ShipHub.Station s : hub.stations) {
            boolean active = s == near && game.state == State.HUB;
            Color accent = active ? Ui.AMBER : Ui.CYAN;
            if (active && game.project(hub.camera, s.x, .1f, s.z, tmp)) {
                float cx = tmp.x, cy = tmp.y, pulse = 1 + MathUtils.sin(game.time * 5) * .05f;
                ui.additive(true);
                ui.glow(cx, cy, 150, 90, a(Ui.AMBER, .28f));
                ui.additive(false);
                for (int i = 0; i < 4; i++) {
                    float ang = game.time * 50 + i * 90;
                    ui.arc(cx, cy, 88 * pulse, 4, ang, 42, a(Ui.AMBER, .9f));
                }
            }
            if (!game.project(hub.camera, s.x, s.labelHeight, s.z, tmp) || tmp.y > ui.top() - 110) continue;
            float w = ui.textWidth(s.name, 20) + 40, y = tmp.y + MathUtils.sin(game.time * 2 + s.x) * 3;
            ui.plate(tmp.x - w / 2, y - 18, w, 36, 10, Ui.PANEL, Ui.PANEL, a(accent, .85f), 2);
            ui.text(s.name, tmp.x, y, 20, active ? Ui.AMBER : Ui.TEXT, Align.center);
            ui.triangle(tmp.x - 9, y - 23, tmp.x + 9, y - 23, tmp.x, y - 34, accent);
        }
    }

    private void hubHud(Vector3 tmp) {
        hubLabels(tmp);
        float left = ui.left(), top = ui.top(), right = ui.right();
        ui.panel(left, top - 92, 390, 92, Ui.CYAN);
        ui.circle(left + 30, top - 34, 7, Ui.GREEN);
        ui.text("FLIGHT DECK  ·  SECURE", left + 50, top - 34, 27, Ui.TEXT, Align.left);
        ui.text("Safe zone. No hostiles aboard.", left + 26, top - 68, 19, Ui.MUTED, Align.left);

        ui.button("menu", right - 176, top - 76, 176, 76, "MAIN MENU", null, Ui.Style.GHOST, false, game::toMenu);
        ui.button("gear", right - 264, top - 76, 76, 76, "", null, Ui.Style.GHOST, false, () -> game.openSettings(State.HUB));
        ui.iconGear(right - 226, top - 38, 19, Ui.TEXT);
        minerals(right - 280, top - 38, "BANK", game.lifetimeMinerals);
        toast(ui.width / 2, top - 130);

        ShipHub.Station near = game.hub.nearest();
        float bw = 340, bh = 128, bx = right - bw, by = ui.bottom() + 8;
        if (near != null) {
            String verb = near.kind == ShipHub.Kind.AIRLOCK ? (game.hub.airlockOpen ? "SEAL AIRLOCK" : "OPEN AIRLOCK") : near.name;
            ui.additive(true);
            ui.glow(bx + bw / 2, by + bh / 2, bw * .75f, bh, a(Ui.AMBER, .22f));
            ui.additive(false);
            ui.button("interact", bx, by, bw, bh, "INTERACT  [E]", "ВЗАИМОДЕЙСТВОВАТЬ · " + verb, Ui.Style.PRIMARY, false, game::interact);
        } else {
            ui.plate(bx, by, bw, 74, 16, a(Color.BLACK, .45f), a(Color.BLACK, .45f), a(Ui.CYAN, .25f), 2);
            ui.iconHand(bx + 42, by + 37, 18, a(Ui.MUTED, .8f));
            ui.text("APPROACH A TERMINAL", bx + 76, by + 37, 20, Ui.MUTED, Align.left);
        }
        float cx = ui.width / 2;
        ui.plate(cx - 150, ui.bottom(), 300, 62, 14, Ui.PANEL, Ui.PANEL, a(Ui.CYAN, .35f), 2);
        ui.iconWeapon(game.weapon, cx - 104, ui.bottom() + 31, 30, CosmicMisfitsGame.weaponColor(game.weapon));
        ui.fit(Sim.WEAPON_NAMES[game.weapon], cx - 58, ui.bottom() + 31, 20, 195, Ui.TEXT, Align.left);
        stick();
    }

    private void stick() {
        boolean held = game.joyPointer >= 0;
        float cx = held ? game.joyStartX : ui.left() + 112, cy = held ? game.joyStartY : ui.bottom() + 116;
        ui.circle(cx, cy, 82, a(Color.BLACK, held ? .38f : .26f));
        ui.ring(cx, cy, 82, 3, a(Ui.CYAN, held ? .85f : .45f));
        for (int i = 0; i < 4; i++) ui.arc(cx, cy, 70, 4, i * 90 - 9, 18, a(Ui.CYAN, .55f));
        float kx = cx + game.joyX * 56, ky = cy + game.joyY * 56;
        ui.circle(kx, ky, 34, a(Ui.CYAN_DIM, held ? .95f : .6f));
        ui.ring(kx, ky, 34, 3, a(Ui.CYAN, .95f));
    }

    private void toast(float cx, float y) {
        if (game.noticeTime <= 0 || game.notice.isEmpty()) return;
        float alpha = MathUtils.clamp(game.noticeTime * 2, 0, 1), w = Math.min(ui.width - 80, ui.textWidth(game.notice, 22) + 70);
        ui.plate(cx - w / 2, y - 24, w, 48, 14, a(Color.BLACK, .66f * alpha), a(Color.BLACK, .66f * alpha), a(Ui.CYAN, .6f * alpha), 2);
        ui.fit(game.notice, cx, y, 22, w - 30, a(Ui.TEXT, alpha), Align.center);
    }

    // ---- mission terminal ----

    private void mission() {
        float w = Math.min(1040, ui.width - 56), h = 620, x = (ui.width - w) / 2, y = 50;
        float slide = (1 - MathUtils.clamp(game.stateTime * 5, 0, 1)) * 30;
        y -= slide;
        ui.panel(x, y, w, h, Ui.AMBER);
        ui.text("MISSION TERMINAL  ·  PLANETFALL", x + 34, y + h - 40, 22, Ui.AMBER, Align.left);

        float art = w * .36f, ax = x + 34, ay = y + 156, ah = h - 232;
        ui.plate(ax, ay, art, ah, 20, new Color(.07f, .02f, .10f, 1), new Color(.02f, .03f, .09f, 1), a(Ui.VIOLET, .7f), 2);
        float px = ax + art / 2, py = ay + ah * .56f, r = Math.min(art, ah) * .3f;
        ui.additive(true);
        ui.glow(px, py, r * 1.8f, r * 1.8f, a(Ui.VIOLET, .55f));
        for (int i = 0; i < 24; i++) ui.rect(ax + 18 + (i * 71 % (int) (art - 36)), ay + 20 + (i * 137 % (int) (ah - 40)), 2, 2, a(Ui.TEXT, .7f));
        ui.additive(false);
        ui.circle(px, py, r, new Color(.36f, .14f, .34f, 1));
        ui.circle(px - r * .12f, py + r * .1f, r * .84f, new Color(.48f, .19f, .40f, 1));
        ui.circle(px - r * .34f, py + r * .28f, r * .2f, new Color(.30f, .11f, .30f, 1));
        ui.circle(px + r * .25f, py - r * .2f, r * .13f, new Color(.30f, .11f, .30f, 1));
        ui.circle(px - r * .1f, py - r * .5f, r * .09f, new Color(1f, .45f, .3f, 1));
        ui.ring(px, py, r * 1.3f, 2, a(Ui.CYAN, .5f));
        float orbit = game.time * 30;
        ui.circle(px + MathUtils.cosDeg(orbit) * r * 1.3f, py + MathUtils.sinDeg(orbit) * r * 1.3f, 6, Ui.CYAN);
        ui.text("VESPER-9", px, ay + 34, 30, Ui.TEXT, Align.center);

        float tx = ax + art + 34, tw = x + w - 34 - tx;
        ui.fit("CAVE OUTPOST", tx, y + h - 100, 46, tw, Ui.TEXT, Align.left);
        String[] story = {"A violet night world riddled with crystal seams.", "The outpost went silent. Its crawlers did not."};
        for (int i = 0; i < story.length; i++) ui.fit(story[i], tx, y + h - 154 - i * 30, 20, tw, Ui.MUTED, Align.left);
        ui.text("THREAT LEVEL", tx, y + h - 236, 19, Ui.CYAN, Align.left);
        for (int i = 0; i < 5; i++) {
            float bx = tx + 186 + i * 44;
            ui.plate(bx, y + h - 248, 36, 22, 7, i < 4 ? Ui.RED : a(Ui.MUTED, .25f), i < 4 ? Ui.AMBER : a(Ui.MUTED, .25f), CLEAR, 0);
        }
        ui.text("OBJECTIVES", tx, y + h - 290, 19, Ui.CYAN, Align.left);
        String[] goals = {"Survive 3 minutes of crawler waves", "Destroy the Extraction Guardian"};
        for (int i = 0; i < 2; i++) {
            ui.iconCrystal(tx + 8, y + h - 322 - i * 30, 9, Ui.AMBER);
            ui.fit(goals[i], tx + 28, y + h - 322 - i * 30, 20, tw - 28, Ui.TEXT, Align.left);
        }
        ui.text("REWARDS", tx, y + h - 396, 19, Ui.CYAN, Align.left);
        ui.fit("Minerals: 1 per kill or crystal, 20 per boss", tx, y + h - 426, 20, tw, Ui.TEXT, Align.left);

        float by = y + 30, gap = 16;
        float close = 170, load = Math.min(270, w * .27f), deployW = w - 68 - close - load - gap * 2;
        ui.button("close", x + 34, by, close, 104, "BACK", null, Ui.Style.GHOST, false, () -> game.go(State.HUB));
        ui.button("armory", x + 34 + close + gap, by, load, 104, "LOADOUT", Sim.WEAPON_NAMES[game.weapon], Ui.Style.NORMAL, false,
                () -> game.go(State.LOADOUT));
        ui.button("deploy", x + 34 + close + load + gap * 2, by, deployW, 104, "DEPLOY", "ВЫСАДИТЬСЯ", Ui.Style.PRIMARY, false, game::deploy);
    }

    // ---- armory ----

    private void loadout() {
        float w = Math.min(1060, ui.width - 56), h = 640, x = (ui.width - w) / 2, y = 40;
        ui.panel(x, y, w, h, Ui.CYAN);
        ui.text("ARMORY", x + 34, y + h - 44, 38, Ui.TEXT, Align.left);
        ui.text("Tap a weapon to equip it for the next drop", x + w - 34, y + h - 44, 19, Ui.MUTED, Align.right);
        float gap = 16, cw = (w - 68 - gap * 2) / 3, ch = 206;
        float[] damage = {.3f, .55f, .45f, .7f, 1f, .8f}, rate = {.85f, .45f, 1f, .4f, .2f, .55f};
        for (int i = 0; i < 6; i++) {
            int index = i;
            float cx = x + 34 + (i % 3) * (cw + gap), cy = y + h - 82 - ch - (i / 3) * (ch + gap);
            boolean selected = game.weapon == i;
            ui.button("w" + i, cx, cy, cw, ch, "", null, Ui.Style.NORMAL, selected, () -> game.selectWeapon(index));
            Color tint = CosmicMisfitsGame.weaponColor(i);
            ui.additive(true);
            ui.glow(cx + cw / 2, cy + ch - 62, cw * .4f, 52, a(tint, selected ? .38f : .18f));
            ui.additive(false);
            ui.iconWeapon(i, cx + cw / 2, cy + ch - 62, 66, selected ? Ui.TEXT : tint);
            ui.fit(Sim.WEAPON_NAMES[i], cx + cw / 2, cy + 90, 23, cw - 24, Ui.TEXT, Align.center);
            stat(cx + 22, cy + 56, cw - 44, "POWER", damage[i], Ui.AMBER);
            stat(cx + 22, cy + 28, cw - 44, "RATE", rate[i], Ui.CYAN);
            if (selected) {
                ui.plate(cx + cw - 118, cy + ch - 34, 108, 26, 8, Ui.GREEN, Ui.GREEN, CLEAR, 0);
                ui.text("EQUIPPED", cx + cw - 64, cy + ch - 21, 15, new Color(.02f, .1f, .08f, 1), Align.center);
            }
        }
        ui.button("done", x + w / 2 - 170, y + 20, 340, 84, "BACK TO DECK", null, Ui.Style.PRIMARY, false, () -> game.go(State.HUB));
    }

    private void stat(float x, float y, float w, String name, float value, Color color) {
        ui.text(name, x, y, 15, Ui.MUTED, Align.left);
        float bx = x + 70, bw = w - 70;
        ui.rect(bx, y - 5, bw, 10, a(Ui.MUTED, .2f));
        ui.rect(bx, y - 5, bw * value, 10, color);
    }

    // ---- settings ----

    private void settings() {
        float w = Math.min(860, ui.width - 56), h = 660, x = (ui.width - w) / 2, y = 30;
        ui.panel(x, y, w, h, Ui.CYAN);
        ui.text("SYSTEM SETTINGS", x + 34, y + h - 44, 36, Ui.TEXT, Align.left);
        float row = y + h - 136, step = 92, control = x + w - 34 - 470;
        stepper("music", "MUSIC", control, row, (int) Math.round(game.musicVol * 100) + "%", game.musicVol,
                () -> game.setMusic(game.musicVol - .1f), () -> game.setMusic(game.musicVol + .1f));
        row -= step;
        stepper("sfx", "SOUND EFFECTS", control, row, (int) Math.round(game.sfxVol * 100) + "%", game.sfxVol,
                () -> game.setSfx(game.sfxVol - .1f), () -> game.setSfx(game.sfxVol + .1f));
        row -= step;
        ui.text("GRAPHICS", x + 34, row, 24, Ui.TEXT, Align.left);
        String[] names = {"LOW", "MEDIUM", "HIGH"};
        for (int i = 0; i < 3; i++) {
            int q = i;
            ui.button("q" + i, control + i * 159, row - 38, 152, 76, names[i], null, Ui.Style.NORMAL, game.quality == i, () -> game.setQuality(q));
        }
        row -= step;
        ui.text("VIBRATION", x + 34, row, 24, Ui.TEXT, Align.left);
        ui.button("von", control, row - 38, 231, 76, "ON", null, Ui.Style.NORMAL, game.vibration, () -> {
            game.vibration = true;
            game.savePreferences();
        });
        ui.button("voff", control + 239, row - 38, 231, 76, "OFF", null, Ui.Style.NORMAL, !game.vibration, () -> {
            game.vibration = false;
            game.savePreferences();
        });
        row -= step;
        stepper("sens", "STICK SPEED", control, row, String.format(Locale.US, "%.1f", game.sensitivity), (game.sensitivity - .6f) / 1.2f,
                () -> sensitivity(-.2f), () -> sensitivity(.2f));
        ui.button("back", x + w / 2 - 170, y + 24, 340, 88, "DONE", null, Ui.Style.PRIMARY, false, game::closeSettings);
    }

    private void sensitivity(float change) {
        game.sensitivity = MathUtils.clamp(Math.round((game.sensitivity + change) * 10) / 10f, .6f, 1.8f);
        game.savePreferences();
    }

    private void stepper(String id, String label, float x, float y, String value, float amount, Runnable less, Runnable more) {
        float panelX = (ui.width - Math.min(860, ui.width - 56)) / 2;
        ui.text(label, panelX + 34, y, 24, Ui.TEXT, Align.left);
        ui.button(id + "-", x, y - 38, 88, 76, "-", null, Ui.Style.NORMAL, false, less);
        float bx = x + 108, bw = 254;
        for (int i = 0; i < 10; i++) {
            ui.rect(bx + i * (bw / 10), y - 20, bw / 10 - 5, 18, amount * 10 > i + .5f ? Ui.CYAN : a(Ui.MUTED, .22f));
        }
        ui.text(value, bx + bw / 2, y + 17, 20, Ui.TEXT, Align.center);
        ui.button(id + "+", x + 382, y - 38, 88, 76, "+", null, Ui.Style.NORMAL, false, more);
    }

    // ---- transitions ----

    private void deploy() {
        float t = MathUtils.clamp(game.stateTime / CosmicMisfitsGame.DEPLOY_TIME, 0, 1);
        float cover = t < .5f ? MathUtils.clamp(t * 4, 0, 1) : MathUtils.clamp((1 - t) * 2.6f, 0, 1);
        drop(cover, t, t < .55f ? "DROP POD LAUNCH" : "ENTERING ATMOSPHERE", "VESPER-9  ·  CAVE OUTPOST");
    }

    private void returning() {
        float t = MathUtils.clamp(game.stateTime / CosmicMisfitsGame.RETURN_TIME, 0, 1);
        drop(MathUtils.clamp(t * 3, 0, 1), t, "RETURNING TO SHIP", "Recovery beam locked");
    }

    private void drop(float cover, float t, String title, String subtitle) {
        float w = ui.width;
        ui.rect(0, 0, w, Ui.HEIGHT, c.set(.02f, .012f, .05f, cover));
        ui.alpha = cover;
        ui.additive(true);
        for (int i = 0; i < 70; i++) {
            float x = (i * 977 % 1601) / 1601f * w, y = Ui.HEIGHT - ((i * 431 % 720) + game.time * (900 + i % 5 * 260)) % 940 + 110;
            boolean down = game.state == State.RETURN;
            ui.line(x, down ? Ui.HEIGHT - y : y, x, (down ? Ui.HEIGHT - y : y) + 40 + i % 4 * 28, 2.5f, a(i % 7 == 0 ? Ui.AMBER : Ui.CYAN, .38f));
        }
        ui.glow(w / 2, 360, 330, 230, a(Ui.VIOLET, .4f));
        ui.additive(false);
        ui.text(title, w / 2, 418, 52, Ui.TEXT, Align.center);
        ui.text(subtitle, w / 2, 362, 23, Ui.CYAN, Align.center);
        float bw = Math.min(620, w - 120);
        ui.rect(w / 2 - bw / 2, 296, bw, 8, a(Ui.MUTED, .25f));
        ui.rect(w / 2 - bw / 2, 296, bw * t, 8, Ui.AMBER);
        ui.alpha = 1;
    }

    // ---- combat ----

    void combatEffects(Vector3 tmp) {
        Sim sim = game.sim;
        Planet planet = game.planet;
        ui.additive(true);
        if (game.project(planet.camera, 0, .1f, 0, tmp)) {
            ui.glow(tmp.x, tmp.y - 8, 210, 160, a(new Color(1f, .42f, .22f, 1), .20f));
            ui.glow(tmp.x, tmp.y, 74, 56, a(Color.WHITE, .18f));
        }
        // Crystal and pickup glow.
        for (Planet.Cluster k : planet.clusters) {
            float rx = Sim.delta(sim.x, k.x), rz = Sim.delta(sim.z, k.z);
            if (Math.abs(rx) > 24 || rz > 12 || rz < -24 || !game.project(planet.camera, rx, k.scale, rz, tmp)) continue;
            Color tint = k.color == 0 ? Ui.CYAN : k.color == 1 ? Ui.VIOLET : Ui.RED;
            ui.glow(tmp.x, tmp.y, 62 * k.scale, 48 * k.scale, a(tint, .30f));
        }
        for (Sim.Pickup p : sim.pickups) {
            float rx = Sim.delta(sim.x, p.x), rz = Sim.delta(sim.z, p.z);
            if (p.taken || Math.abs(rx) > 24 || Math.abs(rz) > 20 || !game.project(planet.camera, rx, .8f, rz, tmp)) continue;
            ui.glow(tmp.x, tmp.y, 30, 30, a(Ui.CYAN, .55f));
        }
        // Slow drifting spores give the air depth.
        for (int i = 0; i < 104 * game.fx.density; i++) {
            float wx = (i * 9.7f + game.time * (.3f + i % 3 * .2f)) % 44, wz = (i * 6.3f + game.time * .25f) % 30;
            float rx = Sim.delta(Sim.wrap(sim.x) % 44, wx) , rz = Sim.delta(Sim.wrap(sim.z) % 30, wz);
            rx = ((rx % 44) + 66) % 44 - 22;
            rz = ((rz % 30) + 45) % 30 - 18;
            if (!game.project(planet.camera, rx, 1.5f + i % 4, rz, tmp)) continue;
            float sparkle = .60f + .34f * MathUtils.sin(game.time * 2 + i);
            ui.glow(tmp.x, tmp.y, i % 7 == 0 ? 14 : 9, i % 7 == 0 ? 14 : 9,
                    a(i % 5 == 0 ? Ui.VIOLET : Ui.CYAN, sparkle));
            if (i % 3 == 0) ui.rect(tmp.x - 2, tmp.y - 2, 4, 4, a(Ui.CYAN, sparkle));
        }
        for (Sim.Shot s : sim.shots) {
            float rx = Sim.delta(sim.x, s.x), rz = Sim.delta(sim.z, s.z);
            if (!game.project(planet.camera, rx, 1.1f, rz, tmp)) continue;
            float hx = tmp.x, hy = tmp.y, len = s.type == 3 ? .09f : .045f;
            Color tint = CosmicMisfitsGame.weaponColor(s.type);
            float size = s.type == 4 ? 34 : s.type == 2 ? 38 : s.type == 5 ? 36 : 22;
            if (game.project(planet.camera, rx - s.vx * len, 1.1f, rz - s.vz * len, tmp)) ui.line(tmp.x, tmp.y, hx, hy, size * .28f, a(tint, .85f));
            ui.glow(hx, hy, size, size, a(tint, .9f));
            ui.glow(hx, hy, size * .35f, size * .35f, a(Color.WHITE, .95f));
        }
        for (Fx.Particle p : game.fx.particles) {
            float rx = Sim.delta(sim.x, p.x), rz = Sim.delta(sim.z, p.z), k = p.life / p.max;
            if (!game.project(planet.camera, rx, p.y, rz, tmp)) continue;
            if (p.ring) {
                float cx = tmp.x, cy = tmp.y, radius = p.size * (1 - k * k);
                if (!game.project(planet.camera, rx + radius, p.y, rz, tmp)) continue;
                float rpx = tmp.x - cx;
                for (int i = 0; i < 36; i++) {
                    float a1 = i * 10, a2 = a1 + 10;
                    ui.line(cx + MathUtils.cosDeg(a1) * rpx, cy + MathUtils.sinDeg(a1) * rpx * .8f,
                            cx + MathUtils.cosDeg(a2) * rpx, cy + MathUtils.sinDeg(a2) * rpx * .8f, 5 * k + 1, a(p.color, k));
                }
            } else {
                float size = p.size * 48 * (.35f + k * .65f);
                ui.glow(tmp.x, tmp.y, size, size, a(p.color, k));
            }
        }
        // Readable hostile silhouettes: a coloured aura under each enemy.
        for (Sim.Mob m : sim.mobs) {
            float rx = Sim.delta(sim.x, m.x), rz = Sim.delta(sim.z, m.z);
            if (!game.project(planet.camera, rx, .6f, rz, tmp)) continue;
            float size = 46 * m.scale * (m.boss ? 2.35f : 1);
            ui.glow(tmp.x, tmp.y, size, size * .72f, a(m.boss ? Ui.AMBER : Ui.RED, m.boss ? .42f : .17f));
            if (m.boss) ui.glow(tmp.x, tmp.y, size * .55f, size * .42f, a(Ui.RED, .32f));
            if (m.flash > 0) ui.glow(tmp.x, tmp.y + 20, size, size, a(Color.WHITE, m.flash * 5));
        }
        if (game.levelFlash > 0 && game.project(planet.camera, 0, .5f, 0, tmp)) {
            float k = game.levelFlash / 1.2f;
            ui.glow(tmp.x, tmp.y + 250, 30, 340, a(Ui.CYAN, k));
            ui.glow(tmp.x, tmp.y, 190, 130, a(Color.WHITE, k * .7f));
        }
        // Edge darkening keeps the eye on the centre.
        ui.additive(false);
        Color dark = a(new Color(.03f, 0, .06f, 1), .6f);
        ui.gradient(0, 0, ui.width, 150, dark, CLEAR);
        ui.gradient(0, Ui.HEIGHT - 140, ui.width, 140, CLEAR, dark);
        ui.quad(0, 0, dark, 0, Ui.HEIGHT, dark, 170, Ui.HEIGHT, CLEAR, 170, 0, CLEAR);
        ui.quad(ui.width - 170, 0, CLEAR, ui.width - 170, Ui.HEIGHT, CLEAR, ui.width, Ui.HEIGHT, dark, ui.width, 0, dark);
        float danger = Math.max(game.hurtFlash * 2.2f, sim.hp < 30 ? .25f + .15f * MathUtils.sin(game.time * 6) : 0);
        if (danger > 0) {
            Color red = a(Ui.RED, Math.min(.55f, danger));
            ui.gradient(0, 0, ui.width, 130, red, CLEAR);
            ui.gradient(0, Ui.HEIGHT - 130, ui.width, 130, CLEAR, red);
            ui.quad(0, 0, red, 0, Ui.HEIGHT, red, 130, Ui.HEIGHT, CLEAR, 130, 0, CLEAR);
            ui.quad(ui.width - 130, 0, CLEAR, ui.width - 130, Ui.HEIGHT, CLEAR, ui.width, Ui.HEIGHT, red, ui.width, 0, red);
        }
        for (Fx.Number n : game.fx.numbers) {
            float rx = Sim.delta(sim.x, n.x), rz = Sim.delta(sim.z, n.z);
            if (game.project(planet.camera, rx, n.y, rz, tmp)) ui.text(n.text, tmp.x, tmp.y, 22, a(n.color, Math.min(1, n.life * 2)), Align.center);
        }
    }

    private void minimap(float cx, float cy, float r) {
        Sim sim = game.sim;
        float range = 45;
        ui.circle(cx, cy, r + 8, a(Color.BLACK, .55f));
        Planet.Zone zone = Planet.ZONES[Planet.zoneAt(sim.x, sim.z)];
        ui.circle(cx, cy, r, c.set(zone.ground.r * .75f, zone.ground.g * .75f, zone.ground.b * .75f, .94f));
        ui.ring(cx, cy, r * .55f, 1.5f, a(Ui.TEXT, .12f));
        for (Planet.Prop p : game.planet.landmarks) dot(cx, cy, r, range, p.x, p.z, 6, Ui.AMBER);
        for (Planet.Cluster k : game.planet.clusters) dot(cx, cy, r, range, k.x, k.z, 2.2f, a(Ui.VIOLET, .8f));
        for (Sim.Pickup p : sim.pickups) if (!p.taken) dot(cx, cy, r, range, p.x, p.z, 2.6f, Ui.CYAN);
        for (Sim.Mob m : sim.mobs) {
            if (m.boss) {
                float dx = Sim.delta(sim.x, m.x), dz = Sim.delta(sim.z, m.z), len = (float) Math.sqrt(dx * dx + dz * dz);
                float k = Math.min(1, (r - 9) / Math.max(.01f, len / range * r));
                ui.iconSkull(cx + dx / range * r * k, cy - dz / range * r * k, 10, Ui.RED);
            } else dot(cx, cy, r, range, m.x, m.z, 3.2f, Ui.RED);
        }
        float yaw = sim.faceYaw, fx = MathUtils.sinDeg(yaw), fy = -MathUtils.cosDeg(yaw);
        ui.triangle(cx + fx * 11, cy + fy * 11, cx - fx * 6 - fy * 7, cy - fy * 6 + fx * 7, cx - fx * 6 + fy * 7, cy - fy * 6 - fx * 7, Ui.TEXT);
        ui.ring(cx, cy, r + 3, 6, a(Ui.AMBER, .9f));
        ui.arc(cx, cy, r + 11, 3, 20 + game.time * 8, 70, a(Ui.AMBER, .6f));
    }

    private void dot(float cx, float cy, float r, float range, float wx, float wz, float size, Color color) {
        float dx = Sim.delta(game.sim.x, wx) / range * r, dy = -Sim.delta(game.sim.z, wz) / range * r;
        if (dx * dx + dy * dy < (r - size) * (r - size)) ui.rect(cx + dx - size, cy + dy - size, size * 2, size * 2, color);
    }

    private void combatHud() {
        Sim sim = game.sim;
        float left = ui.left(), top = ui.top(), right = ui.right(), mid = ui.width / 2;
        float r = 82;
        minimap(left + r + 10, top - r - 8, r);
        ui.fit(Planet.ZONES[Planet.zoneAt(sim.x, sim.z)].name, left + r + 10, top - r * 2 - 40, 17, r * 2 + 10, Ui.MUTED, Align.center);

        float rx = left + r * 2 + 34, ry = top - 54;
        ui.plate(rx, ry, 126, 50, 12, Ui.PANEL, Ui.PANEL, a(Ui.CYAN, .4f), 2);
        ui.iconCrystal(rx + 26, ry + 25, 15, Ui.CYAN);
        ui.text(String.valueOf(sim.resources), rx + 50, ry + 25, 26, Ui.TEXT, Align.left);
        ui.plate(rx, ry - 58, 126, 50, 12, Ui.PANEL, Ui.PANEL, a(Ui.RED, .4f), 2);
        ui.iconSkull(rx + 26, ry - 33, 14, Ui.RED);
        ui.text(String.valueOf(sim.kills), rx + 50, ry - 33, 26, Ui.TEXT, Align.left);

        Sim.Mob boss = sim.activeBoss();
        boolean guardian = sim.extractionSpawned;
        float remain = Math.max(0, Sim.EXTRACTION_TIME - sim.elapsed);
        String goal = guardian ? "KILL THE EXTRACTION GUARDIAN" : "SURVIVE UNTIL THE GUARDIAN ARRIVES";
        String clock = guardian ? time(sim.elapsed) : time((float) Math.ceil(remain));
        float gw = Math.min(460, ui.width - 640);
        gw = Math.max(330, gw);
        ui.plate(mid - gw / 2, top - 72, gw, 72, 18, a(Color.BLACK, .55f), a(Color.BLACK, .55f), a(guardian ? Ui.RED : Ui.AMBER, .6f), 2);
        ui.fit(goal, mid, top - 24, 21, gw - 30, Ui.TEXT, Align.center);
        ui.text(clock + "   ·   WAVE " + sim.wave, mid, top - 52, 19, guardian ? Ui.RED : Ui.AMBER, Align.center);
        float below = top - 92;
        if (boss != null) {
            float bw = Math.min(520, gw + 80);
            ui.text(boss.extraction ? "EXTRACTION GUARDIAN" : "ELITE BOSS", mid, below, 19, Ui.RED, Align.center);
            bar(mid - bw / 2, below - 30, bw, 16, boss.hp / boss.maxHp, Ui.RED, Ui.AMBER);
            below -= 62;
        }
        toast(mid, below - 8);
        if (game.levelFlash > 0) ui.text("LEVEL UP!", mid, 490, 54, a(Ui.AMBER, Math.min(1, game.levelFlash * 2)), Align.center);

        ui.button("pause", right - 88, top - 88, 88, 88, "", null, Ui.Style.GHOST, false, () -> game.go(State.PAUSE));
        ui.iconPause(right - 44, top - 44, Ui.TEXT);

        // Bottom cluster: health above weapon and upgrade slots, XP along the very edge.
        float cw = Math.min(520, ui.width - 560), bottom = ui.bottom() + 14;
        cw = Math.max(440, cw);
        float cx = Math.max(mid - cw / 2, left + 230);
        bar(cx, bottom + 86, cw, 28, sim.hp / 100f, new Color(.75f, .08f, .14f, 1), new Color(1f, .35f, .30f, 1));
        ui.text("HP  " + (int) Math.ceil(sim.hp) + " / 100", cx + cw / 2, bottom + 100, 20, Ui.TEXT, Align.center);
        float main = cw - 3 * 92;
        Color tint = CosmicMisfitsGame.weaponColor(sim.weapon);
        ui.plate(cx, bottom, main - 8, 76, 14, Ui.PANEL, Ui.PANEL, a(tint, .9f), 2);
        ui.iconWeapon(sim.weapon, cx + 46, bottom + 46, 34, tint);
        ui.fit(Sim.WEAPON_NAMES[sim.weapon], cx + 88, bottom + 46, 19, main - 108, Ui.TEXT, Align.left);
        float ready = 1 - MathUtils.clamp(sim.fire / Math.max(.07f, Sim.WEAPON_INTERVALS[sim.weapon] * (sim.fireInterval / .23f)), 0, 1);
        ui.rect(cx + 14, bottom + 10, (main - 36) * ready, 6, tint);
        String ammo = sim.reloading(sim.weapon)
                ? "RELOADING  " + String.format(Locale.US, "%.1fs", sim.reloadRemaining[sim.weapon])
                : "AMMO  " + sim.ammo[sim.weapon] + " / " + Sim.MAGAZINE_SIZES[sim.weapon];
        ui.fit(ammo, cx + main / 2, bottom + 25, 14, main - 28,
                sim.reloading(sim.weapon) ? Ui.AMBER : Ui.CYAN, Align.center);
        slot(cx + main, bottom, "POWER", "×" + String.format(Locale.US, "%.1f", sim.damageMultiplier), Ui.AMBER);
        slot(cx + main + 92, bottom, "RATE", "×" + String.format(Locale.US, "%.1f", .23f / sim.fireInterval), Ui.CYAN);
        slot(cx + main + 184, bottom, "LEVEL", String.valueOf(sim.level), Ui.VIOLET);
        float xp = MathUtils.clamp(sim.xp / Math.max(1f, sim.xpNeeded()), 0, 1);
        ui.rect(0, 0, ui.width, 9, a(Color.BLACK, .7f));
        ui.rect(0, 0, ui.width * xp, 9, Ui.CYAN);
        if (game.state == State.PLAY) fireButton();
    }

    private void fireButton() {
        float x = game.fireButtonX(), y = game.fireButtonY();
        boolean pressed = game.firePressed();
        Color accent = pressed ? Ui.AMBER : Ui.CYAN;
        ui.circle(x, y, 66, a(Color.BLACK, .68f));
        ui.circle(x, y, 58, a(accent, pressed ? .5f : .20f));
        ui.ring(x, y, 62, 4, accent);
        ui.text("FIRE", x, y + 2, 25, Ui.TEXT, Align.center);
        ui.text("HOLD", x, y - 25, 13, accent, Align.center);
    }

    private void slot(float x, float y, String label, String value, Color accent) {
        ui.plate(x, y, 84, 76, 14, Ui.PANEL, Ui.PANEL, a(accent, .7f), 2);
        ui.text(value, x + 42, y + 47, 24, Ui.TEXT, Align.center);
        ui.text(label, x + 42, y + 19, 14, accent, Align.center);
    }

    private void bar(float x, float y, float w, float h, float value, Color from, Color to) {
        ui.plate(x - 4, y - 4, w + 8, h + 8, 10, a(Color.BLACK, .75f), a(Color.BLACK, .75f), a(to, .5f), 2);
        float fill = w * MathUtils.clamp(value, 0, 1);
        ui.quad(x, y, from, x, y + h, to, x + fill, y + h, to, x + fill, y, from);
        for (int i = 1; i < 10; i++) ui.rect(x + w * i / 10, y, 2, h, a(Color.BLACK, .35f));
    }

    private static String time(float seconds) {
        return String.format(Locale.US, "%02d:%02d", (int) seconds / 60, (int) seconds % 60);
    }

    // ---- overlays ----

    private void pause() {
        float w = 520, h = 660, x = (ui.width - w) / 2, y = 30;
        ui.panel(x, y, w, h, Ui.CYAN);
        ui.text("PAUSED", x + w / 2, y + h - 48, 42, Ui.TEXT, Align.center);
        float bx = x + 50, bw = w - 100, by = y + h - 188;
        ui.button("resume", bx, by, bw, 92, "RESUME", null, Ui.Style.PRIMARY, false, () -> game.go(State.PLAY));
        ui.button("psettings", bx, by -= 102, bw, 88, "SETTINGS", null, Ui.Style.NORMAL, false, () -> game.openSettings(State.PAUSE));
        ui.button("restart", bx, by -= 102, bw, 88, "RESTART", null, Ui.Style.NORMAL, false,
                () -> game.confirm("RESTART THIS DROP?", game::startRun));
        ui.button("ship", bx, by -= 102, bw, 88, "RETURN TO SHIP", null, Ui.Style.NORMAL, false,
                () -> game.confirm("ABANDON THE MISSION?", game::returnToShip));
        ui.button("pmenu", bx, by - 102, bw, 88, "MAIN MENU", null, Ui.Style.DANGER, false,
                () -> game.confirm("QUIT TO MAIN MENU?", game::toMenu));
    }

    private void confirmDialog() {
        ui.modal();
        dim(1);
        float w = 640, h = 320, x = (ui.width - w) / 2, y = 200;
        ui.panel(x, y, w, h, Ui.RED);
        ui.fit(game.confirmTitle, x + w / 2, y + h - 78, 34, w - 60, Ui.TEXT, Align.center);
        ui.text("Progress of this run will be lost. Banked minerals stay.", x + w / 2, y + h - 134, 19, Ui.MUTED, Align.center);
        ui.button("cancel", x + 40, y + 40, 270, 100, "CANCEL", null, Ui.Style.NORMAL, false, () -> game.confirmAction = null);
        ui.button("yes", x + w - 310, y + 40, 270, 100, "CONFIRM", null, Ui.Style.DANGER, false, () -> {
            Runnable action = game.confirmAction;
            game.confirmAction = null;
            if (action != null) action.run();
        });
    }

    private void levelUp() {
        Sim sim = game.sim;
        float w = ui.width;
        ui.text("LEVEL UP!", w / 2, 636, 54, Ui.AMBER, Align.center);
        ui.text("LEVEL " + sim.level + "  ·  CHOOSE ONE UPGRADE", w / 2, 582, 23, Ui.CYAN, Align.center);
        int next = (sim.weapon + 1) % 6;
        String[] titles = {"OVERCHARGE", "RAPID FIRE", "NEW WEAPON", "SUIT PATCH"};
        String[] details = {"+35% damage", "+25% fire rate", Sim.WEAPON_NAMES[next], "+30 health"};
        Color[] tints = {Ui.AMBER, Ui.CYAN, Ui.VIOLET, Ui.GREEN};
        float gap = 18, cw = Math.min(250, (w - 64 - gap * 3) / 4), ch = 258, x = (w - cw * 4 - gap * 3) / 2;
        for (int i = 0; i < 4; i++) {
            int choice = i;
            float cx = x + i * (cw + gap), rise = (1 - MathUtils.clamp(game.stateTime * 5 - i * .35f, 0, 1)) * 36, cy = 46 - rise;
            // A short delay stops a finger already on the screen from picking by accident.
            ui.button("up" + i, cx, cy, cw, ch, "", null, Ui.Style.NORMAL, false, game.stateTime > .45f ? () -> game.chooseUpgrade(choice) : null);
            ui.rect(cx + 20, cy + ch - 14, cw - 40, 5, tints[i]);
            float ix = cx + cw / 2, iy = cy + ch - 92;
            ui.additive(true);
            ui.glow(ix, iy, 100, 100, a(tints[i], .35f));
            ui.additive(false);
            ui.ring(ix, iy, 62, 3, tints[i]);
            if (i == 0) ui.iconCrystal(ix, iy, 36, tints[i]);
            else if (i == 1) for (int k = -1; k <= 1; k++) ui.triangle(ix + k * 24 - 14, iy + 24, ix + k * 24 + 14, iy, ix + k * 24 - 14, iy - 24, tints[i]);
            else if (i == 2) ui.iconWeapon(next, ix, iy, 44, tints[i]);
            else {
                ui.rect(ix - 11, iy - 34, 22, 68, tints[i]);
                ui.rect(ix - 34, iy - 11, 68, 22, tints[i]);
            }
            ui.fit(titles[i], ix, cy + 94, 24, cw - 24, Ui.TEXT, Align.center);
            ui.fit(details[i], ix, cy + 60, 18, cw - 24, tints[i], Align.center);
            ui.text("TAP TO INSTALL", ix, cy + 25, 14, Ui.MUTED, Align.center);
        }
    }

    private void result(boolean victory) {
        Sim sim = game.sim;
        float w = Math.min(900, ui.width - 56), h = 600, x = (ui.width - w) / 2, y = 60;
        ui.panel(x, y, w, h, victory ? Ui.GREEN : Ui.RED);
        ui.text(victory ? "MISSION COMPLETE" : "MISSION FAILED", x + w / 2, y + h - 66, 54, victory ? Ui.GREEN : Ui.RED, Align.center);
        ui.text(victory ? "The Extraction Guardian is down. Your ride is ready." : "Suit integrity lost. Recovery drone inbound.",
                x + w / 2, y + h - 124, 20, Ui.MUTED, Align.center);
        String[] labels = {"TIME SURVIVED", "ENEMIES DOWN", "LEVEL REACHED", "MINERALS", "REWARD"};
        String[] values = {time(sim.elapsed), String.valueOf(sim.kills), String.valueOf(sim.level), String.valueOf(sim.resources), String.valueOf(sim.reward())};
        float cw = (w - 68 - 4 * 12) / 5;
        for (int i = 0; i < 5; i++) {
            float cx = x + 34 + i * (cw + 12), cy = y + 250;
            ui.plate(cx, cy, cw, 150, 16, Ui.PANEL, new Color(.1f, .13f, .24f, .95f), a(i == 4 ? Ui.AMBER : Ui.CYAN, .6f), 2);
            ui.fit(values[i], cx + cw / 2, cy + 92, 40, cw - 16, i == 4 ? Ui.AMBER : Ui.TEXT, Align.center);
            ui.fit(labels[i], cx + cw / 2, cy + 34, 15, cw - 12, Ui.MUTED, Align.center);
        }
        float bw = (w - 68 - 32) / 3;
        boolean ready = game.stateTime > .6f;
        ui.button("rmenu", x + 34, y + 44, bw, 108, "MAIN MENU", null, Ui.Style.GHOST, false, ready ? game::toMenu : null);
        ui.button("again", x + 34 + bw + 16, y + 44, bw, 108, victory ? "DROP AGAIN" : "RETRY", null, Ui.Style.NORMAL, false,
                ready ? game::startRun : null);
        ui.button("home", x + 34 + (bw + 16) * 2, y + 44, bw, 108, "RETURN TO SHIP", null, Ui.Style.PRIMARY, false,
                ready ? game::returnToShip : null);
    }
}