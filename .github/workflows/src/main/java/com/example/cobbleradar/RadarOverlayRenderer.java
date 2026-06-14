package com.example.cobbleradar;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

public class RadarOverlayRenderer implements HudRenderCallback {

    private static final int RADAR_RANGE = 30; // Distanza massima di rilevamento (in blocchi)
    private static final int MAX_DISPLAYED = 5; // Massimo numero di Pokémon mostrati contemporaneamente

    @Override
    public void onHudRender(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();

        // Evita il rendering se il mondo non è pronto o se l'HUD è nascosto (hideGui in Mojmap)
        if (client.player == null || client.level == null || client.options.hideGui) {
            return;
        }

        // Trova i Pokémon vicini
        List<PokemonEntity> nearbyPokemon = getNearbyPokemon(client);
        if (nearbyPokemon.isEmpty()) {
            return;
        }

        Font font = client.font;
        int screenWidth = guiGraphics.guiWidth();

        // Posizionamento iniziale sul lato destro dello schermo
        int x = screenWidth - 160;
        int y = 15;

        for (int i = 0; i < Math.min(nearbyPokemon.size(), MAX_DISPLAYED); i++) {
            PokemonEntity pokemonEntity = nearbyPokemon.get(i);
            Pokemon pokemon = pokemonEntity.getPokemon();

            // Usiamo il nome dell'entità di Minecraft
            String name = pokemonEntity.getDisplayName().getString();
            int level = pokemon.getLevel();

            // Otteniamo la vita direttamente dall'entità Minecraft
            int currentHp = (int) pokemonEntity.getHealth();
            int maxHp = (int) pokemonEntity.getMaxHealth();
            float hpPercent = (maxHp > 0) ? (float) currentHp / maxHp : 0f;

            // --- DISEGNO ELEMENTI GRAFICI (STILE COBBLEMON) ---

            // 1. Sfondo scuro del pannello
            guiGraphics.fill(x, y, x + 150, y + 36, 0xAA1A1A1A); // Sfondo grigio scuro semitrasparente

            // Bordo esterno del pannello
            guiGraphics.fill(x, y, x + 150, y + 1, 0xFF353535);   // Bordo superiore
            guiGraphics.fill(x, y + 35, x + 150, y + 36, 0xFF353535); // Bordo inferiore
            guiGraphics.fill(x, y, x + 1, y + 36, 0xFF353535);   // Bordo sinistro
            guiGraphics.fill(x + 149, y, x + 150, y + 36, 0xFF353535); // Bordo destro

            // 2. Nome del Pokémon e Livello
            String titleText = name + " [Lv." + level + "]";
            guiGraphics.drawString(font, Component.literal(titleText), x + 8, y + 6, 0xFFFFFFFF, false);

            // 3. Testo della salute numerica (es. "HP: 20/20")
            String hpText = "HP: " + currentHp + " / " + maxHp;
            guiGraphics.drawString(font, Component.literal(hpText), x + 8, y + 18, 0xFFBBBBBB, false);

            // 4. Barra della salute (sfondo della barra)
            guiGraphics.fill(x + 8, y + 28, x + 142, y + 31, 0xFF404040);

            // Colore dinamico della barra della salute
            int hpColor;
            if (hpPercent > 0.5f) {
                hpColor = 0xFF55FF55; // Verde se sopra il 50%
            } else if (hpPercent > 0.2f) {
                hpColor = 0xFFFFFF55; // Giallo se sopra il 20%
            } else {
                hpColor = 0xFFFF5555; // Rosso se sotto il 20%
            }

            // Calcolo larghezza barra salute proporzionale
            int barWidth = (int) (134 * hpPercent);
            guiGraphics.fill(x + 8, y + 28, x + 8 + barWidth, y + 31, hpColor);

            // Spazio verticale per il Pokémon successivo
            y += 42;
        }
    }

    private List<PokemonEntity> getNearbyPokemon(Minecraft client) {
        if (client.player == null || client.level == null) {
            return new ArrayList<>();
        }

        // Crea una bounding box intorno al giocatore per scansionare l'area
        AABB box = client.player.getBoundingBox().inflate(RADAR_RANGE);

        // Recupera direttamente ed esclusivamente i PokemonEntity vivi all'interno della box
        return client.level.getEntitiesOfClass(
                PokemonEntity.class,
                box,
                Entity::isAlive
        );
    }
}