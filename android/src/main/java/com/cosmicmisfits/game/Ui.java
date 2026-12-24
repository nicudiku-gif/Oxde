package com.cosmicmisfits.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/**
 * The single design system for every screen. Coordinates are virtual units on a 720-unit-high
 * canvas, so sizes stay physically consistent across resolutions; width follows the aspect ratio.
 * Buttons register their rectangle while drawing, so what you see is exactly what you can touch.
 */
final class Ui implements Disposable {
    static final Color CYAN = new Color(.30f, .88f, 1f, 1f);
    static final Color CYAN_DIM = new Color(.16f, .46f, .60f, 1f);
    static final Color AMBER = new Color(1f, .66f, .22f, 1f);
    static final Color RED = new Color(1f, .28f, .30f, 1f);
    static final Color GREEN = new Color(.34f, .95f, .62f, 1f);
    static final Color VIOLET = new Color(.66f, .46f, 1f, 1f);
    static final Color TEXT = new Color(.93f, .97f, 1f, 1f);
    static final Color MUTED = new Color(.60f, .70f, .82f, 1f);
    static final Color PANEL = new Color(.035f, .055f, .105f, .92f);

    enum Style { NORMAL, PRIMARY, DANGER, GHOST }

    private static final class Hit {
        String id;
        float x, y, w, h;
        Runnable action;
    }

    final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font;
    private final float fontScaleBase;
    private final GlyphLayout layout = new GlyphLayout();
    private final Texture white, glow;
    private final TextureRegion whiteRegion;
    private final float[] v = new float[20];
    private final Array<Hit> hits = new Array<>();
    private final Color tmp = new Color(), tmp2 = new Color();

    float scale = 1, width = 1280, safeLeft, safeRight, safeTop, safeBottom, alpha = 1, time;
    static final float HEIGHT = 720;
    private String pressedId;
    private int pressedPointer = -1;

    Ui() {
        Pixmap p = new Pixmap(2, 2, Pixmap.Format.RGBA8888);
        p.setColor(Color.WHITE);
        p.fill();
        white = new Texture(p);
        p.dispose();
        whiteRegion = new TextureRegion(white);
        glow = radial(128, 2.2f);
        // Prefer the custom Russo atlas, but never crash if its files were not packaged.
        if (Gdx.files.internal("fonts/russo.png").exists()
                && Gdx.files.internal("fonts/russo.fnt").exists()) {
            Texture atlas = new Texture(Gdx.files.internal("fonts/russo.png"), true);
            atlas.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
            font = new BitmapFont(Gdx.files.internal("fonts/russo.fnt"), new TextureRegion(atlas), false);
            font.setOwnsTexture(true);
            fontScaleBase = 34f;
        } else {
            font = new BitmapFont();
            fontScaleBase = 10f;
            Gdx.app.log("COSMIC MISFITS", "Russo font assets missing; using built-in fallback font.");
        }
        font.setUseIntegerPositions(false);
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    static Texture radial(int size, float falloff) {
        Pixmap p = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = (x + .5f) / size * 2 - 1, dy = (y + .5f) / size * 2 - 1;
                float a = (float) Math.pow(Math.max(0, 1 - Math.sqrt(dx * dx + dy * dy)), falloff);
                p.drawPixel(x, y, Color.rgba8888(1, 1, 1, a));
            }
        }
        Texture t = new Texture(p);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        p.dispose();
        return t;
    }

    void resize(int screenW, int screenH) {
        if (screenW <= 0 || screenH <= 0) return;
        scale = screenH / HEIGHT;
        width = screenW / scale;
        safeLeft = Gdx.graphics.getSafeInsetLeft() / scale;
        safeRight = Gdx.graphics.getSafeInsetRight() / scale;
        safeTop = Gdx.graphics.getSafeInsetTop() / scale;
        safeBottom = Gdx.graphics.getSafeInsetBottom() / scale;
        batch.getProjectionMatrix().setToOrtho2D(0, 0, width, HEIGHT);
    }

    float left() { return safeLeft + 24; }
    float right() { return width - safeRight - 24; }
    float top() { return HEIGHT - safeTop - 18; }
    float bottom() { return safeBottom + 18; }

    void begin(float dt) {
        time += dt;
        hits.clear();
        alpha = 1;
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        batch.enableBlending();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.begin();
    }

    void end() { batch.end(); }

    void additive(boolean on) {
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, on ? GL20.GL_ONE : GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    /** Removes buttons drawn so far; used under modal panels. */
    void modal() { hits.clear(); }

    private float bits(Color c) {
        return tmp2.set(c.r, c.g, c.b, c.a * alpha).toFloatBits();
    }

    private void vertex(int i, float x, float y, float color) {
        v[i * 5] = x;
        v[i * 5 + 1] = y;
        v[i * 5 + 2] = color;
        v[i * 5 + 3] = .5f;
        v[i * 5 + 4] = .5f;
    }

    void quad(float x1, float y1, Color c1, float x2, float y2, Color c2, float x3, float y3, Color c3, float x4, float y4, Color c4) {
        vertex(0, x1, y1, bits(c1));
        vertex(1, x2, y2, bits(c2));
        vertex(2, x3, y3, bits(c3));
        vertex(3, x4, y4, bits(c4));
        batch.draw(white, v, 0, 20);
    }

    void rect(float x, float y, float w, float h, Color c) {
        quad(x, y, c, x, y + h, c, x + w, y + h, c, x + w, y, c);
    }

    void gradient(float x, float y, float w, float h, Color bottom, Color top) {
        quad(x, y, bottom, x, y + h, top, x + w, y + h, top, x + w, y, bottom);
    }

    void line(float x1, float y1, float x2, float y2, float thickness, Color c) {
        float dx = x2 - x1, dy = y2 - y1, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < .001f) return;
        float nx = -dy / len * thickness / 2, ny = dx / len * thickness / 2;
        quad(x1 + nx, y1 + ny, c, x2 + nx, y2 + ny, c, x2 - nx, y2 - ny, c, x1 - nx, y1 - ny, c);
    }

    void triangle(float x1, float y1, float x2, float y2, float x3, float y3, Color c) {
        quad(x1, y1, c, x2, y2, c, x3, y3, c, x3, y3, c);
    }

    void circle(float cx, float cy, float r, Color c) {
        int n = 32;
        for (int i = 0; i < n; i += 2) {
            float a = i * 360f / n, b = (i + 1) * 360f / n, d = (i + 2) * 360f / n;
            quad(cx, cy, c, cx + MathUtils.cosDeg(a) * r, cy + MathUtils.sinDeg(a) * r, c,
                    cx + MathUtils.cosDeg(b) * r, cy + MathUtils.sinDeg(b) * r, c,
                    cx + MathUtils.cosDeg(d) * r, cy + MathUtils.sinDeg(d) * r, c);
        }
    }

    void ring(float cx, float cy, float r, float thickness, Color c) {
        arc(cx, cy, r, thickness, 0, 360, c);
    }

    void arc(float cx, float cy, float r, float thickness, float start, float sweep, Color c) {
        int n = Math.max(4, (int) (Math.abs(sweep) / 9));
        for (int i = 0; i < n; i++) {
            float a = start + sweep * i / n, b = start + sweep * (i + 1) / n;
            line(cx + MathUtils.cosDeg(a) * r, cy + MathUtils.sinDeg(a) * r,
                    cx + MathUtils.cosDeg(b) * r, cy + MathUtils.sinDeg(b) * r, thickness, c);
        }
    }

    void glow(float cx, float cy, float rx, float ry, Color c) {
        batch.setColor(c.r, c.g, c.b, c.a * alpha);
        batch.draw(glow, cx - rx, cy - ry, rx * 2, ry * 2);
        batch.setColor(Color.WHITE);
    }

    /** Chamfered equipment plate: top-left and bottom-right corners are cut. */
    void plate(float x, float y, float w, float h, float cut, Color fillBottom, Color fillTop, Color border, float thickness) {
        Color mid = tmp.set(fillBottom).lerp(fillTop, cut / Math.max(1, h));
        Color midLow = new Color(mid), midHigh = new Color(fillTop).lerp(fillBottom, cut / Math.max(1, h));
        quad(x, y + cut, midLow, x, y + h - cut, midHigh, x + w, y + h - cut, midHigh, x + w, y + cut, midLow);
        quad(x + cut, y + h - cut, midHigh, x + cut, y + h, fillTop, x + w, y + h, fillTop, x + w, y + h - cut, midHigh);
        triangle(x, y + h - cut, x + cut, y + h, x + cut, y + h - cut, midHigh);
        quad(x, y, fillBottom, x, y + cut, midLow, x + w - cut, y + cut, midLow, x + w - cut, y, fillBottom);
        triangle(x + w - cut, y, x + w - cut, y + cut, x + w, y + cut, midLow);
        if (thickness <= 0) return;
        line(x, y, x, y + h - cut, thickness, border);
        line(x, y + h - cut, x + cut, y + h, thickness, border);
        line(x + cut, y + h, x + w, y + h, thickness, border);
        line(x + w, y + h, x + w, y + cut, thickness, border);
        line(x + w, y + cut, x + w - cut, y, thickness, border);
        line(x + w - cut, y, x, y, thickness, border);
    }

    void panel(float x, float y, float w, float h, Color accent) {
        plate(x, y, w, h, 24, new Color(.025f, .035f, .075f, .94f), new Color(.065f, .085f, .155f, .94f),
                new Color(accent.r, accent.g, accent.b, .55f), 2);
        rect(x + 24, y + h - 3, Math.min(150, w * .3f), 5, accent);
        rect(x + w - 70, y + 8, 46, 3, new Color(accent.r, accent.g, accent.b, .5f));
    }

    float textWidth(String s, float size) {
        font.getData().setScale(size / fontScaleBase * .66f);
        layout.setText(font, s);
        return layout.width;
    }

    /** Draws text vertically centred on y. size is roughly the capital height times 1.4. */
    void text(String s, float x, float y, float size, Color c, int align) {
        font.getData().setScale(size / fontScaleBase * .66f);
        layout.setText(font, s);
        float tx = align == Align.center ? x - layout.width / 2 : align == Align.right ? x - layout.width : x;
        float ty = y + layout.height / 2;
        font.setColor(0, 0, 0, .55f * c.a * alpha);
        font.draw(batch, s, tx + 1.5f, ty - 1.5f);
        font.setColor(c.r, c.g, c.b, c.a * alpha);
        font.draw(batch, s, tx, ty);
    }

    /** Text that shrinks to fit a maximum width. */
    void fit(String s, float x, float y, float size, float maxWidth, Color c, int align) {
        float w = textWidth(s, size);
        text(s, x, y, w > maxWidth ? size * maxWidth / w : size, c, align);
    }

    boolean pressed(String id) { return id.equals(pressedId); }

    void hit(String id, float x, float y, float w, float h, Runnable action) {
        Hit hit = new Hit();
        hit.id = id;
        hit.x = x;
        hit.y = y;
        hit.w = w;
        hit.h = h;
        hit.action = action;
        hits.add(hit);
    }

    /** Button plate. Pass a null action for the disabled state. */
    void button(String id, float x, float y, float w, float h, String label, String sub, Style style, boolean selected, Runnable action) {
        boolean down = pressed(id), disabled = action == null;
        Color accent = style == Style.PRIMARY ? AMBER : style == Style.DANGER ? RED : CYAN;
        float inset = down ? 3 : 0;
        float bx = x + inset, by = y + inset, bw = w - inset * 2, bh = h - inset * 2;
        Color low, high, border;
        if (disabled) {
            low = new Color(.08f, .09f, .12f, .8f);
            high = new Color(.12f, .13f, .17f, .8f);
            border = new Color(.3f, .34f, .4f, .6f);
        } else if (style == Style.PRIMARY) {
            low = down ? new Color(.95f, .55f, .12f, 1) : new Color(.55f, .24f, .05f, .96f);
            high = down ? new Color(1f, .75f, .25f, 1) : new Color(.86f, .46f, .10f, .96f);
            border = new Color(1f, .83f, .45f, 1);
        } else {
            low = down ? new Color(accent.r * .45f, accent.g * .45f, accent.b * .5f, .98f) : new Color(.035f, .055f, .11f, style == Style.GHOST ? .7f : .94f);
            high = down ? new Color(accent.r * .65f, accent.g * .65f, accent.b * .7f, .98f)
                    : selected ? new Color(accent.r * .28f, accent.g * .3f, accent.b * .38f, .96f) : new Color(.085f, .125f, .215f, style == Style.GHOST ? .7f : .94f);
            border = new Color(accent.r, accent.g, accent.b, selected || down ? 1f : .5f);
        }
        if (style == Style.PRIMARY && !disabled) {
            additive(true);
            glow(x + w / 2, y + h / 2, w * .68f, h * 1.05f, new Color(1f, .45f, .1f, .16f + .07f * MathUtils.sin(time * 3)));
            additive(false);
        }
        plate(bx, by, bw, bh, Math.min(16, h * .28f), low, high, border, selected ? 3 : 2);
        if (!disabled && style != Style.PRIMARY) rect(bx + 1, by + bh * .22f, 4, bh * .5f, accent);
        Color textColor = disabled ? MUTED : TEXT;
        float size = Math.min(30, h * .36f);
        if (sub == null) {
            fit(label, x + w / 2, y + h / 2, size, w - 28, textColor, Align.center);
        } else {
            fit(label, x + w / 2, y + h * .63f, size, w - 28, textColor, Align.center);
            fit(sub, x + w / 2, y + h * .28f, size * .66f, w - 24,
                    style == Style.PRIMARY ? new Color(1f, .93f, .8f, 1) : MUTED, Align.center);
        }
        if (!disabled) hit(id, x, y, w, h, action);
    }

    boolean touchDown(float sx, float sy, int pointer) {
        float x = sx / scale, y = HEIGHT - sy / scale;
        for (int i = hits.size - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x && x <= h.x + h.w && y >= h.y && y <= h.y + h.h) {
                pressedId = h.id;
                pressedPointer = pointer;
                return true;
            }
        }
        return false;
    }

    /** Runs the button's action if the finger is still on it. */
    boolean touchUp(float sx, float sy, int pointer) {
        if (pointer != pressedPointer || pressedId == null) return false;
        float x = sx / scale, y = HEIGHT - sy / scale;
        String id = pressedId;
        pressedId = null;
        pressedPointer = -1;
        for (int i = hits.size - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.id.equals(id) && x >= h.x - 8 && x <= h.x + h.w + 8 && y >= h.y - 8 && y <= h.y + h.h + 8) {
                h.action.run();
                return true;
            }
        }
        return true;
    }

    void releaseAll() {
        pressedId = null;
        pressedPointer = -1;
    }

    // ---- icons, drawn from the same primitives so they match the line weight everywhere ----

    void iconPause(float cx, float cy, Color c) {
        rect(cx - 11, cy - 13, 8, 26, c);
        rect(cx + 3, cy - 13, 8, 26, c);
    }

    void iconGear(float cx, float cy, float r, Color c) {
        ring(cx, cy, r * .55f, r * .28f, c);
        for (int i = 0; i < 8; i++) {
            float a = i * 45;
            line(cx + MathUtils.cosDeg(a) * r * .65f, cy + MathUtils.sinDeg(a) * r * .65f,
                    cx + MathUtils.cosDeg(a) * r, cy + MathUtils.sinDeg(a) * r, r * .28f, c);
        }
    }

    void iconCrystal(float cx, float cy, float s, Color c) {
        quad(cx, cy - s, c, cx - s * .6f, cy - s * .1f, c, cx, cy + s, TEXT, cx + s * .6f, cy - s * .1f, c);
    }

    void iconSkull(float cx, float cy, float s, Color c) {
        circle(cx, cy + s * .15f, s * .8f, c);
        rect(cx - s * .45f, cy - s * .9f, s * .9f, s * .6f, c);
        Color hole = new Color(.04f, .05f, .09f, 1);
        circle(cx - s * .32f, cy + s * .1f, s * .22f, hole);
        circle(cx + s * .32f, cy + s * .1f, s * .22f, hole);
    }

    void iconHand(float cx, float cy, float s, Color c) {
        ring(cx, cy, s, s * .14f, c);
        ring(cx, cy, s * .55f, s * .12f, c);
        circle(cx, cy, s * .2f, c);
    }

    /** Side-view silhouette of each of the six weapons. s is half the icon width. */
    void iconWeapon(int type, float cx, float cy, float s, Color c) {
        float u = s / 10f;
        if (type == 0) {
            rect(cx - 8 * u, cy - u, 12 * u, 3.4f * u, c);
            rect(cx + 4 * u, cy, 6 * u, 1.3f * u, c);
            quad(cx - 10 * u, cy - 2.5f * u, c, cx - 10 * u, cy + 1.5f * u, c, cx - 8 * u, cy + 2 * u, c, cx - 7 * u, cy - u, c);
            quad(cx - 2 * u, cy - 5 * u, c, cx - u, cy - u, c, cx + 1.5f * u, cy - u, c, cx + u, cy - 5 * u, c);
        } else if (type == 1) {
            rect(cx - 5 * u, cy, 15 * u, 1.3f * u, c);
            rect(cx - 5 * u, cy - 2 * u, 13 * u, 1.3f * u, c);
            rect(cx + u, cy - 3.2f * u, 4.5f * u, 2.2f * u, c);
            quad(cx - 10 * u, cy - 4 * u, c, cx - 10 * u, cy - u, c, cx - 5 * u, cy + 1.5f * u, c, cx - 5 * u, cy - 2 * u, c);
        } else if (type == 2) {
            rect(cx - 7 * u, cy - u, 11 * u, 3 * u, c);
            rect(cx + 4 * u, cy - .5f * u, 3 * u, 2 * u, c);
            circle(cx - 3 * u, cy - 3 * u, 2.4f * u, c);
            triangle(cx + 7 * u, cy + .5f * u, cx + 10 * u, cy + 3.5f * u, cx + 10 * u, cy - 2.5f * u, c);
        } else if (type == 3) {
            rect(cx - 8 * u, cy - u, 10 * u, 3 * u, c);
            for (int i = 0; i < 3; i++) rect(cx + (2.6f + i * 2) * u, cy - 1.8f * u, u, 4.6f * u, c);
            rect(cx + 2 * u, cy, 8 * u, u, c);
            rect(cx - 6 * u, cy - 4 * u, 2.5f * u, 3 * u, c);
        } else if (type == 4) {
            rect(cx - 9 * u, cy - 1.5f * u, 15 * u, 4.5f * u, c);
            triangle(cx + 6 * u, cy - 2.5f * u, cx + 6 * u, cy + 4 * u, cx + 10 * u, cy + .75f * u, c);
            rect(cx - 2 * u, cy - 5 * u, 2.5f * u, 3.5f * u, c);
            rect(cx - 9.8f * u, cy - 2.3f * u, 1.5f * u, 6 * u, c);
        } else {
            rect(cx - 8 * u, cy - 2 * u, 9 * u, 5 * u, c);
            circle(cx + 3 * u, cy + .5f * u, 3 * u, c);
            rect(cx + 5 * u, cy + 1.8f * u, 5 * u, 1.3f * u, c);
            rect(cx + 5 * u, cy - 2.2f * u, 5 * u, 1.3f * u, c);
            rect(cx - 5 * u, cy - 5 * u, 2.5f * u, 3 * u, c);
        }
    }

    @Override
    public void dispose() {
        batch.dispose();
        font.dispose();
        white.dispose();
        glow.dispose();
    }
}