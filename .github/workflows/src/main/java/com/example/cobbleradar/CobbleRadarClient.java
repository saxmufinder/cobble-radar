package com.example.cobbleradar;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;
import java.util.UUID;

public class CobbleRadarClient implements ClientModInitializer {

    public static KeyMapping openGuiKey;
    public static KeyMapping toggleHudKey;

    public static boolean hudVisible = true;
    public static UUID targetedPokemonUuid = null;

    @Override
    public void onInitializeClient() {
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.cobbleradar.open",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_O,
                "category.cobbleradar"
        ));

        toggleHudKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.cobbleradar.toggle_hud",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_H,
                "category.cobbleradar"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null || client.player == null) return;

            while (openGuiKey.consumeClick()) {
                if (client.screen instanceof RadarScreen) {
                    client.setScreen(null);
                } else {
                    client.setScreen(new RadarScreen());
                }
            }

            while (toggleHudKey.consumeClick()) {
                hudVisible = !hudVisible;
                client.player.displayClientMessage(
                        Component.literal("HUD Radar: " + (hudVisible ? "§aVISIBILE" : "§cNASCORTO")),
                        true
                );
            }
        });

        HudRenderCallback.EVENT.register((guiGraphics, deltaTracker) -> {
            if (!hudVisible) return;
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.level == null || client.options.hideGui) return;

            if (client.screen instanceof RadarScreen) return;

            List<PokemonEntity> cachedPokemon = RadarScreen.getNearbyPokemon(client);
            RadarScreen.drawRadarWindow(guiGraphics, client.font, 0, 0, false, cachedPokemon, RadarScreen.getScrollOffset());
        });

        WorldRenderEvents.LAST.register(context -> {
            if (targetedPokemonUuid == null) return;
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || client.player == null) return;

            Entity target = null;
            for (Entity e : client.level.entitiesForRendering()) {
                if (e.getUUID().equals(targetedPokemonUuid)) {
                    target = e;
                    break;
                }
            }

            if (target == null || !target.isAlive() || target.distanceTo(client.player) > 100) {
                targetedPokemonUuid = null;
                return;
            }

            long time = System.currentTimeMillis();
            float pulse = (float) (Math.sin(time * 0.005) * 0.5 + 0.5);
            int r = (int) (150 + 105 * pulse);

            Vec3 cameraPos = context.camera().getPosition();
            double startX = 0;
            double startY = -0.4;
            double startZ = 0;

            double endX = target.getX() - cameraPos.x;
            double endY = target.getY() + (target.getBbHeight() / 2.0) - cameraPos.y;
            double endZ = target.getZ() - cameraPos.z;

            PoseStack poseStack = context.matrixStack();
            poseStack.pushPose();

            // Usiamo RenderType.lines() per tracer line e evidenziamento box 3D
            VertexConsumer buffer = context.consumers().getBuffer(RenderType.lines());
            Matrix4f matrix = poseStack.last().pose();

            // Disegna Tracer Line
            buffer.addVertex(matrix, (float) startX, (float) startY, (float) startZ)
                    .setColor(r, 0, 0, 255)
                    .setNormal(0, 1, 0);
            buffer.addVertex(matrix, (float) endX, (float) endY, (float) endZ)
                    .setColor(r, 0, 0, 255)
                    .setNormal(0, 1, 0);

            // Disegna Box 3D di evidenziamento attorno al Pokemon
            AABB rawBox = target.getBoundingBox();
            AABB renderBox = rawBox.move(-cameraPos.x, -cameraPos.y, -cameraPos.z);
            draw3DBox(poseStack, buffer, renderBox, r, 0, 0, 180);

            poseStack.popPose();

            // Testo fluttuante sopra la testa del Pokemon per mostrare la distanza in tempo reale
            double textX = target.getX() - cameraPos.x;
            double textY = target.getY() + target.getBbHeight() - cameraPos.y;
            double textZ = target.getZ() - cameraPos.z;
            String distStr = String.format("%.1fm", target.distanceTo(client.player));

            renderFloatingText(poseStack, context.consumers(), distStr, textX, textY, textZ, 0xFFFFAA00);
        });
    }

    private static void draw3DBox(PoseStack poseStack, VertexConsumer buffer, AABB box, int r, int g, int b, int a) {
        Matrix4f matrix = poseStack.last().pose();

        float minX = (float) box.minX;
        float minY = (float) box.minY;
        float minZ = (float) box.minZ;
        float maxX = (float) box.maxX;
        float maxY = (float) box.maxY;
        float maxZ = (float) box.maxZ;

        // Bottom face
        addLine(buffer, matrix, minX, minY, minZ, maxX, minY, minZ, r, g, b, a);
        addLine(buffer, matrix, maxX, minY, minZ, maxX, minY, maxZ, r, g, b, a);
        addLine(buffer, matrix, maxX, minY, maxZ, minX, minY, maxZ, r, g, b, a);
        addLine(buffer, matrix, minX, minY, maxZ, minX, minY, minZ, r, g, b, a);

        // Top face
        addLine(buffer, matrix, minX, maxY, minZ, maxX, maxY, minZ, r, g, b, a);
        addLine(buffer, matrix, maxX, maxY, minZ, maxX, maxY, maxZ, r, g, b, a);
        addLine(buffer, matrix, maxX, maxY, maxZ, minX, maxY, maxZ, r, g, b, a);
        addLine(buffer, matrix, minX, maxY, maxZ, minX, maxY, minZ, r, g, b, a);

        // Pillars
        addLine(buffer, matrix, minX, minY, minZ, minX, maxY, minZ, r, g, b, a);
        addLine(buffer, matrix, maxX, minY, minZ, maxX, maxY, minZ, r, g, b, a);
        addLine(buffer, matrix, maxX, minY, maxZ, maxX, maxY, maxZ, r, g, b, a);
        addLine(buffer, matrix, minX, minY, maxZ, minX, maxY, maxZ, r, g, b, a);
    }

    private static void addLine(VertexConsumer buffer, Matrix4f matrix, float x1, float y1, float z1, float x2, float y2, float z2, int r, int g, int b, int a) {
        buffer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, a).setNormal(0, 1, 0);
        buffer.addVertex(matrix, x2, y2, z2).setColor(r, g, b, a).setNormal(0, 1, 0);
    }

    private static void renderFloatingText(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource consumers, String text, double x, double y, double z, int color) {
        Minecraft client = Minecraft.getInstance();
        Font font = client.font;

        poseStack.pushPose();
        poseStack.translate(x, y + 0.3, z); // un po' sopra la testa del pokemon

        // Rotazione billboard
        poseStack.mulPose(client.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(-0.025f, -0.025f, 0.025f);

        Matrix4f textMatrix = poseStack.last().pose();
        float width = -font.width(text) / 2.0f;

        font.drawInBatch(
                text,
                width, 0,
                color,
                false,
                textMatrix,
                consumers,
                Font.DisplayMode.NORMAL,
                0,
                15728880
        );

        poseStack.popPose();
    }
}