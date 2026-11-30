package net.krodark.asterion.port.client;

import java.lang.reflect.Method;

/** Optional shader APIs; never change the player's selected pack or saved settings. */
public final class ShaderCompatibility {
    private static final Probe IRIS = iris();
    private static final Probe OPTIFINE = optifine();
    private static final boolean DISTANT_HORIZONS = present("com.seibel.distanthorizons.api.DhApi");
    private static final Probe VIVECRAFT = vivecraft();
    private static boolean irisPipelineChanging;
    private static boolean resetIrisTargets;
    private ShaderCompatibility() {}

    public static boolean externalShadersActive() {
        return IRIS.active() || OPTIFINE.active();
    }

    public static boolean vrActive() {
        return VIVECRAFT.active();
    }

    public static boolean usesExternalWorldRendering() {
        // Iris reports no active pack during teardown. Keep world passes suspended
        // until the next render frame can discard their old targets.
        return resetIrisTargets || vrActive() || externalShadersActive();
    }

    public static void irisPipelineDestroyed() {
        irisPipelineChanging = true;
        resetIrisTargets = true;
    }

    public static void irisPipelinePrepared() {
        irisPipelineChanging = false;
    }

    public static boolean takeIrisTargetReset() {
        if (irisPipelineChanging || !resetIrisTargets) return false;
        resetIrisTargets = false;
        return true;
    }

    public static boolean canIsolateMazeShaders() {
        // These renderers use Iris's pipeline for LOD rendering or stereo passes.
        return !DISTANT_HORIZONS && !vrActive();
    }

    private static boolean present(String className) {
        try {
            Class.forName(className, false, ShaderCompatibility.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError absent) {
            return false;
        }
    }

    private static Probe vivecraft() {
        try {
            Class<?> api = Class.forName("org.vivecraft.api.client.VRClientAPI");
            return new Probe(api.getMethod("instance").invoke(null), api.getMethod("isVRActive"));
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return new Probe(null, null);
        }
    }

    private static Probe iris() {
        for (String prefix : new String[]{"net.irisshaders.iris", "net.coderbot.iris"}) {
            try {
                Class<?> type = Class.forName(prefix + ".api.v0.IrisApi");
                return new Probe(type.getMethod("getInstance").invoke(null), type.getMethod("isShaderPackInUse"));
            } catch (ClassNotFoundException absent) { }
            catch (ReflectiveOperationException failure) { return new Probe(null, null, true); }
        }
        return new Probe(null, null);
    }

    private static Probe optifine() {
        try { return new Probe(null, Class.forName("net.optifine.Config").getMethod("isShaders")); }
        catch (ClassNotFoundException absent) { return new Probe(null, null); }
        catch (ReflectiveOperationException failure) { return new Probe(null, null, true); }
    }

    private record Probe(Object owner, Method query, boolean fallback) {
        Probe(Object owner, Method query) { this(owner, query, false); }
        boolean active() {
            if (query == null) return fallback;
            try { return (Boolean) query.invoke(owner); }
            catch (ReflectiveOperationException failure) { return true; }
        }
    }
}
