package com.cosmicmisfits.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.shaders.DepthShader;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.Locale;
import net.mgsx.gltf.loaders.glb.GLBLoader;
import net.mgsx.gltf.loaders.gltf.GLTFLoader;
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneAsset;
import net.mgsx.gltf.scene3d.shaders.PBRShaderConfig;
import net.mgsx.gltf.scene3d.shaders.PBRShaderProvider;

/** Shared asset cache plus the few generated meshes and textures (floors, crystals, decals). */
final class Kit implements Disposable {
    /** PBR shader variants sized for this game's actual mobile light budget. */
    static net.mgsx.gltf.scene3d.scene.SceneManager mobileSceneManager(int maxBones, int directionalLights, int pointLights) {
        PBRShaderConfig color = PBRShaderProvider.createDefaultConfig();
        color.numBones = maxBones;
        color.numDirectionalLights = directionalLights;
        color.numPointLights = pointLights;
        color.numSpotLights = 0;
        DepthShader.Config depth = PBRShaderProvider.createDefaultDepthConfig();
        depth.numBones = maxBones;
        return new net.mgsx.gltf.scene3d.scene.SceneManager(
                PBRShaderProvider.createDefault(color),
                PBRShaderProvider.createDefaultDepth(depth));
    }

    private final HashMap<String, SceneAsset> assets = new HashMap<>();
    private final Array<Disposable> owned = new Array<>();
    final Texture soft = own(Ui.radial(64, 1.3f));

    <T extends Disposable> T own(T resource) {
        owned.add(resource);
        return resource;
    }

    SceneAsset asset(String path) {
        SceneAsset asset = assets.get(path);
        if (asset == null) {
            FileHandle file = Gdx.files.internal(path);
            asset = path.toLowerCase(Locale.ROOT).endsWith(".glb") ? new GLBLoader().load(file) : new GLTFLoader().load(file);
            assets.put(path, asset);
        }
        return asset;
    }

    Scene scene(String path) {
        return new Scene(asset(path).scene);
    }

    Scene ship(String name) {
        return scene("models/ship/" + name + ".glb");
    }

    static Scene place(Scene scene, float x, float y, float z, float yaw, float sx, float sy, float sz) {
        scene.modelInstance.transform.setToTranslation(x, y, z).rotate(Vector3.Y, yaw).scale(sx, sy, sz);
        return scene;
    }

    static Material matte(Color color) {
        return new Material(PBRColorAttribute.createBaseColorFactor(color),
                PBRFloatAttribute.createMetallic(.1f), PBRFloatAttribute.createRoughness(.85f));
    }

    static Material glowing(Color color) {
        Material m = matte(color);
        m.set(ColorAttribute.createEmissive(color));
        return m;
    }

    static Material surface(Texture texture, Color tint, float metallic, float roughness) {
        return new Material(PBRTextureAttribute.createBaseColorTexture(texture),
                PBRColorAttribute.createBaseColorFactor(tint),
                PBRFloatAttribute.createMetallic(metallic), PBRFloatAttribute.createRoughness(roughness));
    }

    Model box(float w, float h, float d, Material material) {
        return own(new ModelBuilder().createBox(w, h, d, material, Usage.Position | Usage.Normal));
    }

    /** Horizontal textured slab top, UVs in world units divided by {@code tile}. */
    Model floor(float x0, float z0, float x1, float z1, float tile, Material material) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        MeshPartBuilder part = mb.part("floor", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.TextureCoordinates, material);
        part.rect(
                new MeshPartBuilder.VertexInfo().setPos(x0, 0, z1).setNor(0, 1, 0).setUV(x0 / tile, z1 / tile),
                new MeshPartBuilder.VertexInfo().setPos(x1, 0, z1).setNor(0, 1, 0).setUV(x1 / tile, z1 / tile),
                new MeshPartBuilder.VertexInfo().setPos(x1, 0, z0).setNor(0, 1, 0).setUV(x1 / tile, z0 / tile),
                new MeshPartBuilder.VertexInfo().setPos(x0, 0, z0).setNor(0, 1, 0).setUV(x0 / tile, z0 / tile));
        return own(mb.end());
    }

    /** Flat soft disc used for contact shadows and floor light pools. */
    Model decal(Color color, boolean additive) {
        Material m = new Material(PBRTextureAttribute.createBaseColorTexture(soft),
                PBRColorAttribute.createBaseColorFactor(additive ? new Color(0, 0, 0, color.a) : color),
                new BlendingAttribute(true, GL20.GL_SRC_ALPHA, additive ? GL20.GL_ONE : GL20.GL_ONE_MINUS_SRC_ALPHA, 1f),
                new DepthTestAttribute(GL20.GL_LEQUAL, false),
                IntAttribute.createCullFace(GL20.GL_NONE),
                PBRFloatAttribute.createMetallic(0), PBRFloatAttribute.createRoughness(1));
        if (additive) {
            m.set(ColorAttribute.createEmissive(color), PBRTextureAttribute.createEmissiveTexture(soft));
        }
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        MeshPartBuilder part = mb.part("decal", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.TextureCoordinates, m);
        part.rect(
                new MeshPartBuilder.VertexInfo().setPos(-1, 0, 1).setNor(0, 1, 0).setUV(0, 1),
                new MeshPartBuilder.VertexInfo().setPos(1, 0, 1).setNor(0, 1, 0).setUV(1, 1),
                new MeshPartBuilder.VertexInfo().setPos(1, 0, -1).setNor(0, 1, 0).setUV(1, 0),
                new MeshPartBuilder.VertexInfo().setPos(-1, 0, -1).setNor(0, 1, 0).setUV(0, 0));
        return own(mb.end());
    }

    static ModelInstance instance(Model model, float x, float y, float z, float sx, float sz) {
        ModelInstance i = new ModelInstance(model);
        i.transform.setToTranslation(x, y, z).scale(sx, 1, sz);
        return i;
    }

    /** A cluster of faceted hexagonal shards, self-lit so it reads in the dark. */
    Model crystal(Color color) {
        Material m = matte(new Color(color).mul(.65f, .65f, .65f, 1));
        m.set(ColorAttribute.createEmissive(new Color(color).mul(.6f, .6f, .6f, 1)));
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        MeshPartBuilder part = mb.part("shards", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal, m);
        float[][] shards = {{0, 0, 1.8f, .34f, 0, 0}, {.42f, .15f, 1.1f, .22f, .35f, .1f}, {-.38f, .2f, .9f, .2f, -.4f, .15f}, {.05f, -.4f, .7f, .18f, .05f, -.45f}};
        Vector3 a = new Vector3(), b = new Vector3(), c = new Vector3(), n = new Vector3(), tip = new Vector3();
        for (float[] s : shards) {
            tip.set(s[0] + s[4] * s[2], s[2], s[1] + s[5] * s[2]);
            for (int i = 0; i < 6; i++) {
                float r0 = i * 60, r1 = (i + 1) * 60;
                a.set(s[0] + MathUtils.cosDeg(r0) * s[3], 0, s[1] + MathUtils.sinDeg(r0) * s[3]);
                b.set(s[0] + MathUtils.cosDeg(r1) * s[3], 0, s[1] + MathUtils.sinDeg(r1) * s[3]);
                Vector3 a2 = new Vector3(a).lerp(tip, .72f).add(MathUtils.cosDeg(r0) * s[3] * .6f, 0, MathUtils.sinDeg(r0) * s[3] * .6f);
                Vector3 b2 = new Vector3(b).lerp(tip, .72f).add(MathUtils.cosDeg(r1) * s[3] * .6f, 0, MathUtils.sinDeg(r1) * s[3] * .6f);
                n.set(a2).sub(a).crs(c.set(b).sub(a)).nor();
                if (n.dot(a.x - s[0], 0, a.z - s[1]) < 0) n.scl(-1);
                part.rect(b, a, a2, b2, n);
                part.triangle(
                        new MeshPartBuilder.VertexInfo().setPos(a2).setNor(n),
                        new MeshPartBuilder.VertexInfo().setPos(tip).setNor(n),
                        new MeshPartBuilder.VertexInfo().setPos(b2).setNor(n));
            }
        }
        return own(mb.end());
    }

    interface Pixel { int rgba(int x, int y); }

    Texture texture(int size, Pixel pixel) {
        Pixmap p = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) p.drawPixel(x, y, pixel.rgba(x, y));
        Texture t = new Texture(p, true);
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        t.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        p.dispose();
        return own(t);
    }

    @Override
    public void dispose() {
        for (Disposable d : owned) d.dispose();
        owned.clear();
        for (SceneAsset asset : assets.values()) asset.dispose();
        assets.clear();
    }
}