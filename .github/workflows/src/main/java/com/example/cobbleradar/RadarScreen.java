package com.example.cobbleradar;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.client.CobblemonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

public class RadarScreen extends Screen {

    private static int guiX = 100;
    private static int guiY = 100;
    private static boolean initialized = false;
    private static int scrollOffset = 0;

    private static final int WIDTH = 200;
    private static final int HEIGHT = 180;
    private static final int RADAR_RANGE = 40;

    private boolean dragging = false;
    private double dragStartX = 0;
    private double dragStartY = 0;

    private List<PokemonEntity> cachedPokemon = new ArrayList<>();

    public RadarScreen() {
        super(Component.literal("CobbleRadar Menu"));
    }

    @Override
    protected void init() {
        if (!initialized) {
            guiX = (this.width - WIDTH) / 2;
            guiY = (this.height - HEIGHT) / 2;
            initialized = true;
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fill(0, 0, this.width, this.height, 0x44000000);

        Minecraft client = this.minecraft;
        if (client == null || client.player == null || client.level == null) return;

        cachedPokemon = getNearbyPokemon(client);

        drawRadarWindow(guiGraphics, this.font, mouseX, mouseY, true, cachedPokemon, scrollOffset);

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    public static void drawRadarWindow(GuiGraphics guiGraphics, Font font, int mouseX, int mouseY, boolean interactive, List<PokemonEntity> pokemonList, int offset) {
        guiGraphics.fill(guiX, guiY + 20, guiX + WIDTH, guiY + HEIGHT, 0xDD151515);

        guiGraphics.fill(guiX, guiY, guiX + WIDTH, guiY + 20, 0xFF252525);
        guiGraphics.fill(guiX, guiY + 19, guiX + WIDTH, guiY + 20, 0xFF3E3E3E);
        guiGraphics.drawString(font, Component.literal("CobbleRadar Radar"), guiX + 8, guiY + 6, 0xFFFFAA00, false);

        guiGraphics.fill(guiX, guiY, guiX + 1, guiY + HEIGHT, 0xFF353535);
        guiGraphics.fill(guiX + WIDTH - 1, guiY, guiX + WIDTH, guiY + HEIGHT, 0xFF353535);
        guiGraphics.fill(guiX, guiY, guiX + WIDTH, guiY + 1, 0xFF353535);
        guiGraphics.fill(guiX, guiY + HEIGHT - 1, guiX + WIDTH, guiY + HEIGHT, 0xFF353535);

        if (pokemonList.isEmpty()) {
            guiGraphics.drawCenteredString(font, Component.literal("Nessun Pokémon vicino"), guiX + WIDTH / 2, guiY + HEIGHT / 2, 0xFF888888);
            return;
        }

        int maxScroll = Math.max(0, pokemonList.size() - 4);
        int currentOffset = Math.min(offset, maxScroll);

        int startY = guiY + 20;
        for (int i = 0; i < 4; i++) {
            int index = currentOffset + i;
            if (index >= pokemonList.size()) break;

            PokemonEntity pokemonEntity = pokemonList.get(index);
            Pokemon pokemon = pokemonEntity.getPokemon();

            int rowY = startY + (i * 40);

            double distance = pokemonEntity.distanceTo(Minecraft.getInstance().player);
            String distanceText = String.format("%.1fm", distance);

            guiGraphics.fill(guiX + 2, rowY + 2, guiX + WIDTH - 6, rowY + 38, 0x33FFFFFF);

            boolean isTargeted = CobbleRadarClient.targetedPokemonUuid != null && CobbleRadarClient.targetedPokemonUuid.equals(pokemonEntity.getUUID());
            if (isTargeted) {
                guiGraphics.fill(guiX + 2, rowY + 2, guiX + WIDTH - 6, rowY + 3, 0xFFFF0000);
                guiGraphics.fill(guiX + 2, rowY + 37, guiX + WIDTH - 6, rowY + 38, 0xFFFF0000);
                guiGraphics.fill(guiX + 2, rowY + 2, guiX + 3, rowY + 38, 0xFFFF0000);
                guiGraphics.fill(guiX + WIDTH - 7, rowY + 2, guiX + WIDTH - 6, rowY + 38, 0xFFFF0000);
            }

            try {
                InventoryScreen.renderEntityInInventoryFollowsMouse(
                        guiGraphics,
                        guiX - 10,
                        rowY - 5,
                        guiX + 52,
                        rowY + 45,
                        15,
                        0f, 0f, 0.0f,
                        pokemonEntity
                );
            } catch (Exception e) {
                e.printStackTrace();
            }

            String speciesNameLower = pokemon.getSpecies().getName().toLowerCase();
            String name = Component.translatable("cobblemon.species." + speciesNameLower + ".name").getString();

            boolean isWeak = hasWeaknessToSelected(pokemonEntity);
            String titleText = name + " [Lv." + pokemon.getLevel() + "]";
            if (isWeak) {
                titleText += " §c[DEBOLE]";
            }

            guiGraphics.drawString(font, Component.literal(titleText), guiX + 42, rowY + 5, isTargeted ? 0xFFFF3333 : 0xFFFFFFFF, false);

            guiGraphics.drawString(font, Component.literal(distanceText), guiX + WIDTH - 45 - (pokemonList.size() > 4 ? 6 : 0), rowY + 5, 0xFFFFAA00, false);

            int currentHp = (int) pokemonEntity.getHealth();
            int maxHp = (int) pokemonEntity.getMaxHealth();
            float hpPercent = (maxHp > 0) ? (float) currentHp / maxHp : 0f;

            String hpText = "HP: " + currentHp + " / " + maxHp;
            guiGraphics.drawString(font, Component.literal(hpText), guiX + 42, rowY + 15, 0xFFBBBBBB, false);

            guiGraphics.fill(guiX + 42, rowY + 26, guiX + WIDTH - 12, rowY + 29, 0xFF404040);
            int hpColor = hpPercent > 0.5f ? 0xFF55FF55 : (hpPercent > 0.2f ? 0xFFFFFF55 : 0xFFFF5555);
            int barWidth = (int) ((WIDTH - 54) * hpPercent);
            guiGraphics.fill(guiX + 42, rowY + 26, guiX + 42 + barWidth, rowY + 29, hpColor);
        }

        if (pokemonList.size() > 4) {
            int scrollbarHeight = HEIGHT - 20;
            guiGraphics.fill(guiX + WIDTH - 4, guiY + 20, guiX + WIDTH - 1, guiY + HEIGHT, 0xFF151515);

            int thumbHeight = Math.max(10, (scrollbarHeight * 4) / pokemonList.size());
            int maxThumbTravel = scrollbarHeight - thumbHeight;
            int thumbY = guiY + 20 + (currentOffset * maxThumbTravel) / maxScroll;

            guiGraphics.fill(guiX + WIDTH - 4, thumbY, guiX + WIDTH - 1, thumbY + thumbHeight, 0xFF555555);
        }
    }

    private static String stripNamespace(String typeName) {
        if (typeName == null) return "";
        int colonIndex = typeName.indexOf(':');
        if (colonIndex != -1) {
            return typeName.substring(colonIndex + 1);
        }
        return typeName;
    }

    private static boolean hasWeaknessToSelected(PokemonEntity targetEntity) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return false;

        Pokemon targetPokemon = targetEntity.getPokemon();
        if (targetPokemon == null) return false;

        try {
            Object partyObj = CobblemonClient.INSTANCE.getStorage().getParty();
            if (partyObj == null) return false;

            int selectedIndex = -1;

            // 1. Cerca indice selezionato
            for (java.lang.reflect.Method m : partyObj.getClass().getMethods()) {
                String name = m.getName().toLowerCase();
                if (m.getParameterCount() == 0 && (name.equals("getselected") || name.equals("getselectedslot") || name.equals("getselectedindex") || name.contains("select"))) {
                    try {
                        Object res = m.invoke(partyObj);
                        if (res instanceof Number) {
                            selectedIndex = ((Number) res).intValue();
                            break;
                        }
                    } catch (Exception ignored) {}
                }
            }

            if (selectedIndex < 0 || selectedIndex >= 6) {
                Class<?> currentClass = partyObj.getClass();
                while (currentClass != null && currentClass != Object.class) {
                    for (java.lang.reflect.Field f : currentClass.getDeclaredFields()) {
                        String name = f.getName().toLowerCase();
                        if (name.contains("select") || name.contains("slot") || name.contains("index")) {
                            try {
                                f.setAccessible(true);
                                Object res = f.get(partyObj);
                                if (res instanceof Number) {
                                    selectedIndex = ((Number) res).intValue();
                                    break;
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                    if (selectedIndex >= 0 && selectedIndex < 6) break;
                    currentClass = currentClass.getSuperclass();
                }
            }

            if (selectedIndex < 0 || selectedIndex >= 6) {
                selectedIndex = 0;
            }

            // 2. Recupero del Pokémon in modo totalmente dinamico senza cast pericolosi
            Pokemon selectedPokemon = null;

            // Tentativo 1: Iterable diretto
            if (partyObj instanceof Iterable) {
                int i = 0;
                for (Object p : (Iterable<?>) partyObj) {
                    if (i == selectedIndex && p instanceof Pokemon) {
                        selectedPokemon = (Pokemon) p;
                        break;
                    }
                    i++;
                }
            }

            // Tentativo 2: Metodo get(int)
            if (selectedPokemon == null) {
                for (java.lang.reflect.Method m : partyObj.getClass().getMethods()) {
                    if (m.getParameterCount() == 1 && (m.getParameterTypes()[0] == int.class || m.getParameterTypes()[0] == Integer.class) && m.getReturnType() == Pokemon.class) {
                        try {
                            selectedPokemon = (Pokemon) m.invoke(partyObj, selectedIndex);
                            if (selectedPokemon != null) break;
                        } catch (Exception ignored) {}
                    }
                }
            }

            // Tentativo 3: Metodo che restituisce lista/iterable
            if (selectedPokemon == null) {
                for (java.lang.reflect.Method m : partyObj.getClass().getMethods()) {
                    if (m.getParameterCount() == 0 && (Iterable.class.isAssignableFrom(m.getReturnType()) || java.util.Collection.class.isAssignableFrom(m.getReturnType()))) {
                        try {
                            Object listObj = m.invoke(partyObj);
                            if (listObj instanceof Iterable) {
                                int i = 0;
                                for (Object p : (Iterable<?>) listObj) {
                                    if (i == selectedIndex && p instanceof Pokemon) {
                                        selectedPokemon = (Pokemon) p;
                                        break;
                                    }
                                    i++;
                                }
                            }
                            if (selectedPokemon != null) break;
                        } catch (Exception ignored) {}
                    }
                }
            }

            if (selectedPokemon == null) return false;

            // 3. Recupero del moveset
            Object movesetObj = null;
            for (java.lang.reflect.Method m : selectedPokemon.getClass().getMethods()) {
                String mName = m.getName().toLowerCase();
                if (m.getParameterCount() == 0 && (mName.equals("getmoves") || mName.equals("getmoveset") || mName.equals("getmoveslist") || mName.contains("moves"))) {
                    try {
                        movesetObj = m.invoke(selectedPokemon);
                        if (movesetObj != null) break;
                    } catch (Exception ignored) {}
                }
            }

            if (movesetObj == null) return false;

            Iterable<?> movesList = null;
            if (movesetObj instanceof Iterable) {
                movesList = (Iterable<?>) movesetObj;
            } else {
                for (java.lang.reflect.Method m : movesetObj.getClass().getMethods()) {
                    if (m.getParameterCount() == 0 && (m.getReturnType() == List.class || m.getReturnType() == java.util.Collection.class || Iterable.class.isAssignableFrom(m.getReturnType()))) {
                        try {
                            movesList = (Iterable<?>) m.invoke(movesetObj);
                            if (movesList != null) break;
                        } catch (Exception ignored) {}
                    }
                }
            }

            if (movesList == null) return false;

            // 4. Analisi delle mosse
            for (Object activeMove : movesList) {
                if (activeMove == null) continue;

                ElementalType moveType = null;

                // Ricerca sicura di attributi contenenti "type"
                for (java.lang.reflect.Method m : activeMove.getClass().getMethods()) {
                    if (m.getParameterCount() == 0 && m.getName().toLowerCase().contains("type")) {
                        try {
                            Object res = m.invoke(activeMove);
                            if (res instanceof ElementalType) {
                                moveType = (ElementalType) res;
                                break;
                            }
                        } catch (Exception ignored) {}
                    }
                }

                if (moveType == null) {
                    try {
                        java.lang.reflect.Method getTemplate = activeMove.getClass().getMethod("getTemplate");
                        Object template = getTemplate.invoke(activeMove);
                        if (template != null) {
                            for (java.lang.reflect.Method tm : template.getClass().getMethods()) {
                                if (tm.getParameterCount() == 0 && tm.getName().toLowerCase().contains("type")) {
                                    try {
                                        Object res = tm.invoke(template);
                                        if (res instanceof ElementalType) {
                                            moveType = (ElementalType) res;
                                            break;
                                        }
                                    } catch (Exception ignored) {}
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                }

                if (moveType == null) continue;

                // Recupero del nome del tipo di attacco
                String attackTypeName = stripNamespace(moveType.getName().toLowerCase());

                // Recupero sicuro e corretto dell'Iterable dei tipi
                Iterable<ElementalType> targetTypesIterable = targetPokemon.getTypes();
                List<ElementalType> targetTypes = new ArrayList<>();
                if (targetTypesIterable != null) {
                    for (ElementalType type : targetTypesIterable) {
                        targetTypes.add(type);
                    }
                }

                if (targetTypes.isEmpty()) continue;

                // Tipo primario e calcolo efficacia
                String targetPrimaryName = stripNamespace(targetTypes.get(0).getName().toLowerCase());
                float multiplier = getEffectivenessMultiplier(attackTypeName, targetPrimaryName);

                // Se ha un secondo tipo
                if (targetTypes.size() > 1) {
                    String targetSecondaryName = stripNamespace(targetTypes.get(1).getName().toLowerCase());
                    multiplier *= getEffectivenessMultiplier(attackTypeName, targetSecondaryName);
                }

                if (multiplier > 1.0f) {
                    return true;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 265) {
            cycleSelectedPokemon(-1);
            return true;
        } else if (keyCode == 264) {
            cycleSelectedPokemon(1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void cycleSelectedPokemon(int direction) {
        try {
            Object partyObj = CobblemonClient.INSTANCE.getStorage().getParty();
            if (partyObj == null) return;

            int selectedIndex = -1;
            java.lang.reflect.Method setSelectedMethod = null;

            for (java.lang.reflect.Method m : partyObj.getClass().getMethods()) {
                String name = m.getName().toLowerCase();
                if (m.getParameterCount() == 0 && (name.equals("getselected") || name.equals("getselectedslot") || name.equals("getselectedindex") || name.contains("select"))) {
                    try {
                        Object res = m.invoke(partyObj);
                        if (res instanceof Number) {
                            selectedIndex = ((Number) res).intValue();
                        }
                    } catch (Exception ignored) {}
                }
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == int.class && (name.equals("setselected") || name.equals("setselectedslot") || name.equals("setselectedindex") || name.contains("select"))) {
                    setSelectedMethod = m;
                }
            }

            if (selectedIndex < 0 || selectedIndex >= 6) {
                for (java.lang.reflect.Field f : partyObj.getClass().getDeclaredFields()) {
                    String name = f.getName().toLowerCase();
                    if (name.equals("selected") || name.equals("selectedslot") || name.equals("selectedindex")) {
                        f.setAccessible(true);
                        Object res = f.get(partyObj);
                        if (res instanceof Number) {
                            selectedIndex = ((Number) res).intValue();
                            break;
                        }
                    }
                }
            }

            if (selectedIndex >= 0 && selectedIndex < 6) {
                int newIndex = selectedIndex;
                for (int i = 0; i < 6; i++) {
                    newIndex = (newIndex + direction + 6) % 6;

                    Pokemon p = null;
                    if (partyObj instanceof Iterable) {
                        int idx = 0;
                        for (Object item : (Iterable<?>) partyObj) {
                            if (idx == newIndex && item instanceof Pokemon) {
                                p = (Pokemon) item;
                                break;
                            }
                            idx++;
                        }
                    }
                    if (p == null) {
                        for (java.lang.reflect.Method m : partyObj.getClass().getMethods()) {
                            if (m.getParameterCount() == 1 && (m.getParameterTypes()[0] == int.class || m.getParameterTypes()[0] == Integer.class) && m.getReturnType() == Pokemon.class) {
                                try {
                                    p = (Pokemon) m.invoke(partyObj, newIndex);
                                    if (p != null) break;
                                } catch (Exception ignored) {}
                            }
                        }
                    }
                    if (p == null) {
                        for (java.lang.reflect.Method m : partyObj.getClass().getMethods()) {
                            if (m.getParameterCount() == 0 && (Iterable.class.isAssignableFrom(m.getReturnType()) || java.util.Collection.class.isAssignableFrom(m.getReturnType()))) {
                                try {
                                    Object listObj = m.invoke(partyObj);
                                    if (listObj instanceof Iterable) {
                                        int idx = 0;
                                        for (Object item : (Iterable<?>) listObj) {
                                            if (idx == newIndex && item instanceof Pokemon) {
                                                p = (Pokemon) item;
                                                break;
                                            }
                                            idx++;
                                        }
                                    }
                                    if (p != null) break;
                                } catch (Exception ignored) {}
                            }
                        }
                    }

                    if (p != null) {
                        break;
                    }
                }

                if (newIndex != selectedIndex) {
                    if (setSelectedMethod != null) {
                        setSelectedMethod.invoke(partyObj, newIndex);
                    } else {
                        for (java.lang.reflect.Field f : partyObj.getClass().getDeclaredFields()) {
                            String name = f.getName().toLowerCase();
                            if (name.equals("selected") || name.equals("selectedslot") || name.equals("selectedindex")) {
                                f.setAccessible(true);
                                f.set(partyObj, newIndex);
                                break;
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static float getEffectivenessMultiplier(String attackType, String targetType) {
        if (attackType == null || targetType == null) return 1.0f;
        attackType = attackType.toLowerCase();
        targetType = targetType.toLowerCase();

        if (attackType.equals(targetType)) return 0.5f;

        switch (attackType) {
            case "normal":
                if (targetType.equals("rock") || targetType.equals("steel")) return 0.5f;
                if (targetType.equals("ghost")) return 0.0f;
                break;
            case "fire":
                if (targetType.equals("grass") || targetType.equals("ice") || targetType.equals("bug") || targetType.equals("steel")) return 2.0f;
                if (targetType.equals("fire") || targetType.equals("water") || targetType.equals("rock") || targetType.equals("dragon")) return 0.5f;
                break;
            case "water":
                if (targetType.equals("fire") || targetType.equals("ground") || targetType.equals("rock")) return 2.0f;
                if (targetType.equals("water") || targetType.equals("grass") || targetType.equals("dragon")) return 0.5f;
                break;
            case "grass":
                if (targetType.equals("water") || targetType.equals("ground") || targetType.equals("rock")) return 2.0f;
                if (targetType.equals("fire") || targetType.equals("grass") || targetType.equals("poison") || targetType.equals("flying") || targetType.equals("bug") || targetType.equals("dragon") || targetType.equals("steel")) return 0.5f;
                break;
            case "electric":
                if (targetType.equals("water") || targetType.equals("flying")) return 2.0f;
                if (targetType.equals("electric") || targetType.equals("grass") || targetType.equals("dragon")) return 0.5f;
                if (targetType.equals("ground")) return 0.0f;
                break;
            case "ice":
                if (targetType.equals("grass") || targetType.equals("ground") || targetType.equals("flying") || targetType.equals("dragon")) return 2.0f;
                if (targetType.equals("fire") || targetType.equals("water") || targetType.equals("ice") || targetType.equals("steel")) return 0.5f;
                break;
            case "fighting":
                if (targetType.equals("normal") || targetType.equals("ice") || targetType.equals("rock") || targetType.equals("dark") || targetType.equals("steel")) return 2.0f;
                if (targetType.equals("poison") || targetType.equals("flying") || targetType.equals("psychic") || targetType.equals("bug") || targetType.equals("fairy")) return 0.5f;
                if (targetType.equals("ghost")) return 0.0f;
                break;
            case "poison":
                if (targetType.equals("grass") || targetType.equals("fairy")) return 2.0f;
                if (targetType.equals("poison") || targetType.equals("ground") || targetType.equals("rock") || targetType.equals("ghost")) return 0.5f;
                if (targetType.equals("steel")) return 0.0f;
                break;
            case "ground":
                if (targetType.equals("fire") || targetType.equals("electric") || targetType.equals("poison") || targetType.equals("rock") || targetType.equals("steel")) return 2.0f;
                if (targetType.equals("grass") || targetType.equals("bug")) return 0.5f;
                if (targetType.equals("flying")) return 0.0f;
                break;
            case "flying":
                if (targetType.equals("grass") || targetType.equals("fighting") || targetType.equals("bug")) return 2.0f;
                if (targetType.equals("electric") || targetType.equals("rock") || targetType.equals("steel")) return 0.5f;
                break;
            case "psychic":
                if (targetType.equals("fighting") || targetType.equals("poison")) return 2.0f;
                if (targetType.equals("psychic") || targetType.equals("steel")) return 0.5f;
                if (targetType.equals("dark")) return 0.0f;
                break;
            case "bug":
                if (targetType.equals("grass") || targetType.equals("psychic") || targetType.equals("dark")) return 2.0f;
                if (targetType.equals("fire") || targetType.equals("fighting") || targetType.equals("poison") || targetType.equals("flying") || targetType.equals("ghost") || targetType.equals("steel") || targetType.equals("fairy")) return 0.5f;
                break;
            case "rock":
                if (targetType.equals("fire") || targetType.equals("ice") || targetType.equals("flying") || targetType.equals("bug")) return 2.0f;
                if (targetType.equals("fighting") || targetType.equals("ground") || targetType.equals("steel")) return 0.5f;
                break;
            case "ghost":
                if (targetType.equals("psychic") || targetType.equals("ghost")) return 2.0f;
                if (targetType.equals("dark")) return 0.5f;
                if (targetType.equals("normal")) return 0.0f;
                break;
            case "dragon":
                if (targetType.equals("dragon")) return 2.0f;
                if (targetType.equals("steel")) return 0.5f;
                if (targetType.equals("fairy")) return 0.0f;
                break;
            case "dark":
                if (targetType.equals("psychic") || targetType.equals("ghost")) return 2.0f;
                if (targetType.equals("fighting") || targetType.equals("dark") || targetType.equals("fairy")) return 0.5f;
                break;
            case "steel":
                if (targetType.equals("ice") || targetType.equals("rock") || targetType.equals("fairy")) return 2.0f;
                if (targetType.equals("fire") || targetType.equals("water") || targetType.equals("electric") || targetType.equals("steel")) return 0.5f;
                break;
            case "fairy":
                if (targetType.equals("fighting") || targetType.equals("dragon") || targetType.equals("dark")) return 2.0f;
                if (targetType.equals("fire") || targetType.equals("poison") || targetType.equals("steel")) return 0.5f;
                break;
        }
        return 1.0f;
    }

    public static List<PokemonEntity> getNearbyPokemon(Minecraft client) {
        if (client.player == null || client.level == null) {
            return new ArrayList<>();
        }

        AABB box = client.player.getBoundingBox().inflate(RADAR_RANGE);
        List<PokemonEntity> entities = new ArrayList<>(client.level.getEntitiesOfClass(
                PokemonEntity.class,
                box,
                Entity::isAlive
        ));

        entities.sort((p1, p2) -> Double.compare(p1.distanceTo(client.player), p2.distanceTo(client.player)));
        return entities;
    }

    public static int getScrollOffset() {
        return scrollOffset;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (mouseX >= guiX && mouseX <= guiX + WIDTH && mouseY >= guiY && mouseY <= guiY + 20) {
                dragging = true;
                dragStartX = mouseX - guiX;
                dragStartY = mouseY - guiY;
                return true;
            }

            int startY = guiY + 20;
            for (int i = 0; i < 4; i++) {
                int index = scrollOffset + i;
                if (index >= cachedPokemon.size()) break;

                int rowY = startY + (i * 40);
                if (mouseX >= guiX + 2 && mouseX <= guiX + WIDTH - 6 && mouseY >= rowY + 2 && mouseY <= rowY + 38) {
                    PokemonEntity selected = cachedPokemon.get(index);
                    if (CobbleRadarClient.targetedPokemonUuid != null && CobbleRadarClient.targetedPokemonUuid.equals(selected.getUUID())) {
                        CobbleRadarClient.targetedPokemonUuid = null;
                    } else {
                        CobbleRadarClient.targetedPokemonUuid = selected.getUUID();
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            dragging = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging) {
            guiX = (int) (mouseX - dragStartX);
            guiY = (int) (mouseY - dragStartY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (cachedPokemon.size() <= 4) return false;

        int maxScroll = cachedPokemon.size() - 4;
        if (scrollY > 0) {
            scrollOffset = Math.max(0, scrollOffset - 1);
        } else if (scrollY < 0) {
            scrollOffset = Math.min(maxScroll, scrollOffset + 1);
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}