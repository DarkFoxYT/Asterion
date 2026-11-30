package net.krodark.asterion.mixin;

import com.meekdev.amnetic.client.light.LightSettings;
import com.meekdev.amnetic.client.render.CameraSnapshot;
import com.meekdev.amnetic.client.render.NativeScreenProgram;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.meekdev.amnetic.client.light.internal.NativeDeferredLighting", remap = false)
abstract class NativeDeferredLightingMixin {
    @Shadow private NativeScreenProgram program;

    @Inject(method = "bindSettings", at = @At("TAIL"))
    private void asterion$preserveSceneLight(CameraSnapshot camera, LightSettings settings,
            int lightCount, boolean volumetric, int frame, CallbackInfo callback) {
        // The surface pass multiplies the captured terrain color by this uniform.
        program.setFloat("SceneAmbient", settings.sceneAmbient());
    }
}
