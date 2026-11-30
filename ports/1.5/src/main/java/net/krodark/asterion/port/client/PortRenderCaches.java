package net.krodark.asterion.port.client;

/** Release owned render caches at renderer reload/disconnect/shutdown boundaries. */
public final class PortRenderCaches {
    private static net.minecraft.client.multiplayer.ClientLevel level;
    private PortRenderCaches() { }
    public static void tick(net.minecraft.client.multiplayer.ClientLevel current) {
        if (level != current) {
            clear();
            level = current;
        }
    }
    public static void clear() {
        PortEmissiveQueue.clearCaches();
        PortEmissiveBuffer.clearCaches();
        PortTextureFrameCache.clearAll();
        resetWorldTargets();
    }

    public static void resetWorldTargets() {
        com.meekdev.amnetic.client.post.internal.PostEffectRegistry.INSTANCE.invalidatePipelineCaches();
        PortPostBuffers.clearCaches();
        PortDimensionEffects.clearCameraCache();
        com.meekdev.amnetic.client.pipeline.internal.LayerSystem.INSTANCE.dispose();
    }
}
