package com.example.uhctoolkit;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.border.WorldBorder;
import org.lwjgl.glfw.GLFW;

public class UhcToolkitClient implements ClientModInitializer {

    private static KeyBinding sprintToggleKey;
    private static KeyBinding overlayToggleKey;

    private static boolean sprintToggled = false;
    private static boolean overlayEnabled = true;

    @Override
    public void onInitializeClient() {
        sprintToggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.uhctoolkit.sprint_toggle", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_V, "category.uhctoolkit"));
        overlayToggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.uhctoolkit.overlay_toggle", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_U, "category.uhctoolkit"));

        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
        HudRenderCallback.EVENT.register(this::renderOverlay);
    }

    private void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        while (sprintToggleKey.wasPressed()) {
            sprintToggled = !sprintToggled;
            if (!sprintToggled) {
                client.options.sprintKey.setPressed(false);
            }
            player.sendMessage(Text.literal("Sprint toggle: " + (sprintToggled ? "§aLIGADO" : "§cDESLIGADO")), true);
        }
        while (overlayToggleKey.wasPressed()) {
            overlayEnabled = !overlayEnabled;
            player.sendMessage(Text.literal("Overlay UHC: " + (overlayEnabled ? "§aLIGADO" : "§cDESLIGADO")), true);
        }

        // Equivalente a segurar a tecla de sprint: o jogo corre sozinho ao andar para frente.
        if (sprintToggled) {
            client.options.sprintKey.setPressed(true);
        }
    }

    private void renderOverlay(DrawContext ctx, net.minecraft.client.render.RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.options.hudHidden || !overlayEnabled) return;

        int x = 4;
        int y = 4;
        int line = 11;

        float hp = p.getHealth();
        float abs = p.getAbsorptionAmount();
        ctx.drawTextWithShadow(mc.textRenderer,
                String.format("Vida: %.1f §6(+%.1f)", hp, abs), x, y, 0xFF5555);
        y += line;

        int gapples = p.getInventory().count(Items.GOLDEN_APPLE)
                + p.getInventory().count(Items.ENCHANTED_GOLDEN_APPLE);
        ctx.drawTextWithShadow(mc.textRenderer, "Gapples: " + gapples, x, y, 0xFFAA00);
        y += line;

        ctx.drawTextWithShadow(mc.textRenderer,
                String.format("XYZ: %d / %d / %d", (int) p.getX(), (int) p.getY(), (int) p.getZ()),
                x, y, 0xFFFFFF);
        y += line;

        ctx.drawTextWithShadow(mc.textRenderer,
                "Direção: " + p.getHorizontalFacing().asString().toUpperCase()
                        + String.format(" (%.0f°)", MathHelper.wrapDegrees(p.getYaw())),
                x, y, 0xAAAAAA);
        y += line;

        WorldBorder border = mc.world.getWorldBorder();
        double dist = border.getDistanceInsideBorder(p);
        ctx.drawTextWithShadow(mc.textRenderer,
                String.format("Borda: %.0f blocos (tam. %.0f)", Math.max(dist, 0), border.getSize()),
                x, y, dist < 50 ? 0xFF5555 : 0x55FF55);
        y += line;

        // Cronômetro da borda: só aparece enquanto ela está encolhendo/expandindo.
        long lerpMs = border.getSizeLerpTime();
        if (lerpMs > 0) {
            long secs = lerpMs / 1000L;
            ctx.drawTextWithShadow(mc.textRenderer,
                    String.format("Borda -> %.0f em %02d:%02d",
                            border.getSizeLerpTarget(), secs / 60, secs % 60),
                    x, y, 0xFFAA00);
            y += line;
        }

        // Kills (estatística vanilla de jogadores mortos; depende do servidor sincronizar).
        int kills = p.getStatHandler().getStat(Stats.CUSTOM.getOrCreateStat(Stats.PLAYER_KILLS));
        ctx.drawTextWithShadow(mc.textRenderer, "Kills: " + kills, x, y, 0xFF5555);
        y += line;

        if (mc.getNetworkHandler() != null) {
            ctx.drawTextWithShadow(mc.textRenderer,
                    "Jogadores: " + mc.getNetworkHandler().getPlayerList().size(), x, y, 0x55FFFF);
            y += line;
            var entry = mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
            if (entry != null) {
                ctx.drawTextWithShadow(mc.textRenderer, "Ping: " + entry.getLatency() + " ms", x, y, 0xFFFF55);
                y += line;
            }
        }

        ctx.drawTextWithShadow(mc.textRenderer,
                "Sprint toggle: " + (sprintToggled ? "ON" : "OFF"), x, y,
                sprintToggled ? 0x55FF55 : 0xAAAAAA);
        y += line;

        // Indicador visual de crit (só informa; você que bate).
        boolean critReady = !p.isOnGround() && p.fallDistance > 0.0F && !p.isClimbing()
                && !p.isTouchingWater() && !p.hasVehicle() && !p.isSprinting()
                && !p.hasStatusEffect(StatusEffects.BLINDNESS);
        if (critReady) {
            int cx = ctx.getScaledWindowWidth() / 2 + 12;
            int cy = ctx.getScaledWindowHeight() / 2 - 4;
            ctx.drawTextWithShadow(mc.textRenderer, "CRIT", cx, cy, 0xFF55FF);
        }
    }
}
