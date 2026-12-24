package com.cosmicmisfits.game;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.profiling.GLProfiler;

/** Low-rate Android frame and GL counters for like-for-like ship/planet profiling. */
final class RuntimeProfiler {
    private static final long REPORT_INTERVAL_NS = 2_000_000_000L;

    private GLProfiler gl;
    private long windowStart = System.nanoTime();
    private long frameNs, maxFrameNs, updateNs, actorUpdateNs, sceneUpdateNs, sceneRenderNs;
    private long drawCalls, shaderSwitches, textureBindings, vertices;
    private int frames, renderables, animated, shadowDecals, lights;

    void start() {
        if (!BuildConfig.DEBUG || Gdx.app.getType() != Application.ApplicationType.Android) return;
        gl = new GLProfiler(Gdx.graphics);
        gl.enable();
    }

    void frame(CosmicMisfitsGame.State state, long frameTimeNs, long updateTimeNs,
               long actorTimeNs, long managerUpdateNs, long managerRenderNs, int visibleRenderables,
               int animatedObjects, int visibleShadowDecals, int activeLights) {
        long now = System.nanoTime();
        frames++;
        frameNs += frameTimeNs;
        maxFrameNs = Math.max(maxFrameNs, frameTimeNs);
        updateNs += updateTimeNs;
        actorUpdateNs += actorTimeNs;
        sceneUpdateNs += managerUpdateNs;
        sceneRenderNs += managerRenderNs;
        renderables = visibleRenderables;
        animated = animatedObjects;
        shadowDecals = visibleShadowDecals;
        lights = activeLights;
        if (gl != null) {
            drawCalls += gl.getDrawCalls();
            shaderSwitches += gl.getShaderSwitches();
            textureBindings += gl.getTextureBindings();
            vertices += Math.round(gl.getVertexCount().total);
            gl.reset();
        }
        long elapsed = now - windowStart;
        if (elapsed < REPORT_INTERVAL_NS) return;
        float seconds = elapsed / 1_000_000_000f;
        float count = Math.max(1, frames);
        Gdx.app.log("CM_PROFILE", String.format(
                "state=%s fps=%.1f frame_ms_avg=%.2f frame_ms_max=%.2f update_ms_avg=%.2f actor_update_ms_avg=%.2f "
                        + "manager_update_ms_avg=%.3f manager_render_cpu_ms_avg=%.2f "
                        + "draws_per_frame=%.1f shader_switches_per_frame=%.1f "
                        + "texture_bindings_per_frame=%.1f vertices_per_frame=%.0f "
                        + "renderables=%d animated=%d shadow_decals=%d lights=%d",
                state.name(), frames / seconds, frameNs / count / 1_000_000f,
                maxFrameNs / 1_000_000f, updateNs / count / 1_000_000f, actorUpdateNs / count / 1_000_000f,
                sceneUpdateNs / count / 1_000_000f, sceneRenderNs / count / 1_000_000f,
                drawCalls / count, shaderSwitches / count, textureBindings / count,
                vertices / count, renderables, animated, shadowDecals, lights));
        windowStart = now;
        frameNs = maxFrameNs = updateNs = actorUpdateNs = sceneUpdateNs = sceneRenderNs = 0;
        drawCalls = shaderSwitches = textureBindings = vertices = 0;
        frames = 0;
    }
}