package io.github.artynova.mediaworks.client.projection;

import io.github.artynova.mediaworks.Mediaworks;
import io.github.artynova.mediaworks.logic.projection.AstralPosition;
import io.github.artynova.mediaworks.logic.projection.AstralProjectionServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = Mediaworks.ID, value = Dist.CLIENT)
public final class AstralProjectionClient {
    private static Marker camera;
    private static LocalPlayer body;
    private static ClientInput savedInput;
    private static Ambience ambience;

    private AstralProjectionClient() {}

    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(AstralProjectionServer.Sync.TYPE, (message, context) -> {
            var position = message.position();
            if (position.isPresent()) sync(position.get());
            else end();
        });
    }

    private static void sync(AstralPosition position) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        if (body != minecraft.player || camera == null) {
            end();
            body = minecraft.player;
            savedInput = body.input;
            body.input = new ClientInput();
            camera = new Marker(EntityTypes.MARKER, minecraft.level);
            minecraft.setCameraEntity(camera);
            ambience = new Ambience();
            minecraft.getSoundManager().play(ambience);
            body.sendOverlayMessage(Component.translatable("mediaworks.message.projection",
                minecraft.options.keyInventory.getTranslatedKeyMessage()));
        }
        camera.snapTo(position.coordinates().add(0, body.getEyeHeight(), 0), position.yaw(), position.pitch());
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (camera == null) return;
        var minecraft = Minecraft.getInstance();
        if (minecraft.player != body || minecraft.level != camera.level() || !body.isAlive()) {
            end();
            return;
        }
        if (minecraft.gui.screen() != null) return;
        var keys = minecraft.options;
        var horizontal = Vec3.directionFromRotation(0, camera.getYRot());
        var strafe = new Vec3(horizontal.z, 0, -horizontal.x);
        int forward = (keys.keyUp.isDown() ? 1 : 0) - (keys.keyDown.isDown() ? 1 : 0);
        int sideways = (keys.keyLeft.isDown() ? 1 : 0) - (keys.keyRight.isDown() ? 1 : 0);
        int up = (keys.keyJump.isDown() ? 1 : 0) - (keys.keyShift.isDown() ? 1 : 0);
        var motion = horizontal.scale(forward).add(strafe.scale(sideways)).add(0, up, 0);
        var next = camera.position().add(motion.normalize().scale(keys.keySprint.isDown() ? .5 : .25));
        camera.setOldPosAndRot();
        camera.setPos(next);
        ClientPacketDistributor.sendToServer(new AstralProjectionServer.Move(
            new AstralPosition(next.subtract(0, body.getEyeHeight(), 0), camera.getYRot(), camera.getXRot())));
    }

    public static boolean isDissociated() {
        var minecraft = Minecraft.getInstance();
        return camera != null && body == minecraft.player && minecraft.getCameraEntity() == camera;
    }

    public static boolean turn(double yaw, double pitch) {
        if (camera == null) return false;
        camera.turn(yaw, pitch);
        return true;
    }

    @SubscribeEvent
    public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (camera == null) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isUseItem()) ClientPacketDistributor.sendToServer(new AstralProjectionServer.Input(false));
    }

    @SubscribeEvent
    public static void inventory(ScreenEvent.Opening event) {
        if (camera == null || !(event.getNewScreen() instanceof InventoryScreen)) return;
        event.setCanceled(true);
        ClientPacketDistributor.sendToServer(new AstralProjectionServer.Input(true));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { end(); }

    private static void end() {
        if (camera == null) return;
        var minecraft = Minecraft.getInstance();
        body.input = savedInput;
        if (ambience != null) minecraft.getSoundManager().stop(ambience);
        ambience = null;
        if (minecraft.getCameraEntity() == camera) minecraft.setCameraEntity(minecraft.player);
        body = null;
        savedInput = null;
        camera = null;
    }

    private static final class Ambience extends AbstractTickableSoundInstance {
        private Ambience() {
            super(AstralProjectionServer.AMBIENCE.get(), SoundSource.AMBIENT, RandomSource.create());
            looping = true;
            relative = true;
        }

        @Override
        public void tick() {
            if (camera == null || body.isRemoved()) stop();
        }
    }
}
