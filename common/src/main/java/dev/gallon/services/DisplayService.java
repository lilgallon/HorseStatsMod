package dev.gallon.services;

import dev.gallon.domain.DisplayMinMax;
import dev.gallon.domain.GroupedKind;
import dev.gallon.domain.HorseStats;
import dev.gallon.domain.I18nKeys;
import dev.gallon.domain.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class DisplayService {

    /**
     * Vanilla's nine-sliced potion effect background, so the panel follows the active resource packs.
     */
    private static final Identifier PANEL_SPRITE = Identifier.withDefaultNamespace("container/inventory/effect_background");
    /**
     * Space between the container and the panel, like the potion effects in the player inventory.
     */
    public static final int PANEL_GAP = 2;
    private static final int PANEL_PADDING = 7;
    private static final int PANEL_LINE_HEIGHT = 10;

    private record PanelLine(@NotNull Component text, @NotNull List<Component> tooltip) {
    }

    /**
     * Renders the statistics of the mount whose inventory is open. The graphics pose must be relative to the top left
     * corner of the container, and so are the given mouse coordinates.
     *
     * @param containerWidth      width of the container's background image
     * @param availableRightWidth room left between the panel's position and the right edge of the screen
     */
    public static void displayContainerStats(
            @NotNull GuiGraphicsExtractor guiGraphics,
            @NotNull ModConfig config,
            @NotNull HorseStats stats,
            int containerWidth,
            int availableRightWidth,
            int containerMouseX,
            int containerMouseY
    ) {
        boolean panelDisplayed = config.getDisplayStatsInInventory() && displayStatsPanel(
                guiGraphics, config, stats, containerWidth + PANEL_GAP, availableRightWidth, containerMouseX, containerMouseY
        );

        // Without the panel, the statistics are still available by hovering the mount's name
        if (!panelDisplayed) {
            displayStatsInHoveringText(guiGraphics, config, stats, containerWidth, containerMouseX, containerMouseY);
        }
    }

    /**
     * Draws the statistics in a panel next to the right side of the container, like the potion effects next to the
     * player inventory, so that they never overlap the mount's name.
     *
     * @return false when the screen is too narrow to display the panel
     */
    private static boolean displayStatsPanel(
            @NotNull GuiGraphicsExtractor guiGraphics,
            @NotNull ModConfig config,
            @NotNull HorseStats stats,
            int x0,
            int availableWidth,
            int containerMouseX,
            int containerMouseY
    ) {
        Font font = Minecraft.getInstance().font;
        List<PanelLine> lines = buildPanelLines(config, stats);
        int textWidth = lines.stream().mapToInt(line -> font.width(line.text())).max().orElse(0);
        int width = textWidth + 2 * PANEL_PADDING;
        int height = lines.size() * PANEL_LINE_HEIGHT + 2 * PANEL_PADDING - 2;
        if (lines.isEmpty() || width > availableWidth) {
            return false;
        }

        final int y0 = 0;
        guiGraphics.blitSprite(GuiPipeline.TEXTURED, PANEL_SPRITE, x0, y0, width, height);

        for (int i = 0; i < lines.size(); i++) {
            PanelLine line = lines.get(i);
            int textY = y0 + PANEL_PADDING + i * PANEL_LINE_HEIGHT;
            guiGraphics.text(font, line.text(), x0 + PANEL_PADDING, textY, 0xFFFFFFFF);

            if (!line.tooltip().isEmpty() && posInRect(
                    containerMouseX, containerMouseY, x0, textY - 1, width, PANEL_LINE_HEIGHT - 1
            )) {
                drawHoveringText(guiGraphics, containerMouseX, containerMouseY, line.tooltip());
            }
        }

        return true;
    }

    private static @NotNull List<PanelLine> buildPanelLines(@NotNull ModConfig config, @NotNull HorseStats stats) {
        final boolean percentage = config.getDisplayStatsInPercentage();
        List<PanelLine> lines = new ArrayList<>();

        if (config.getGroupedStats() == GroupedKind.GROUPED) {
            // The details are not displayed, so they are available by hovering the grouped statistic
            lines.add(new PanelLine(
                    Component.literal(
                            I18n.get(I18nKeys.STATS) + ": " +
                                    getColorTextFormat(config, stats.getGroupedStats(), 0, 100) + stats.getGroupedStatsStr()
                    ),
                    buildDetailedStatsLines(config, stats)
            ));
        } else {
            lines.add(new PanelLine(
                    buildStatLine(config, I18nKeys.HEALTH, stats.health(), stats.minHealth(), stats.maxHealth(), stats.getHealthStr(percentage)),
                    percentage ? List.of() : buildStatDetails(
                            config.getColoredStats(),
                            I18n.get(I18nKeys.HEALTH) + " (" + I18n.get(I18nKeys.HEALTH) + "):",
                            stats.minHealth().toString(), stats.maxHealth().toString(),
                            I18n.get(I18nKeys.PLAYER) + ": 20"
                    )
            ));
            lines.add(new PanelLine(
                    buildStatLine(config, I18nKeys.JUMP_HEIGHT, stats.jumpHeight(), stats.minJumpHeight(), stats.maxJumpHeight(), stats.getJumpHeightStr(percentage)),
                    percentage ? List.of() : buildStatDetails(
                            config.getColoredStats(),
                            I18n.get(I18nKeys.JUMP_HEIGHT) + " (" + I18n.get(I18nKeys.BLOCKS) + "):",
                            stats.minJumpHeight().toString(), stats.maxJumpHeight().toString(),
                            I18n.get(I18nKeys.PLAYER) + ": 1.25"
                    )
            ));
            lines.add(new PanelLine(
                    buildStatLine(config, I18nKeys.SPEED, stats.speed(), stats.minSpeed(), stats.maxSpeed(), stats.getSpeedStr(percentage)),
                    percentage ? List.of() : buildStatDetails(
                            config.getColoredStats(),
                            I18n.get(I18nKeys.SPEED) + " (" + I18n.get(I18nKeys.METERS_PER_SECONDS) + "):",
                            stats.minSpeed().toString(), stats.maxSpeed().toString(),
                            I18n.get(I18nKeys.PLAYER) + ": 4.317 (" + I18n.get(I18nKeys.WALK) + ")",
                            I18n.get(I18nKeys.PLAYER) + ": 5.612 (" + I18n.get(I18nKeys.SPRINT) + ")",
                            I18n.get(I18nKeys.PLAYER) + ": 7.143 (" + I18n.get(I18nKeys.SPRINT) + "+" + I18n.get(I18nKeys.JUMP_HEIGHT) + ")"
                    )
            ));
            stats.slots().ifPresent(slots -> lines.add(new PanelLine(
                    buildStatLine(config, I18nKeys.SLOTS, slots, stats.minSlots(), stats.maxSlots(), stats.getSlotsStr(percentage)),
                    List.of()
            )));

            if (config.getGroupedStats() == GroupedKind.GROUPED_AND_INDIVIDUAL) {
                lines.add(new PanelLine(
                        Component.literal(
                                I18n.get(I18nKeys.OVERALL) + ": " +
                                        getColorTextFormat(config, stats.getGroupedStats(), 0, 100) + stats.getGroupedStatsStr()
                        ),
                        List.of()
                ));
            }
        }

        stats.owner().ifPresent(owner -> lines.add(new PanelLine(
                Component.literal(I18n.get(I18nKeys.OWNER) + ": " + owner),
                List.of()
        )));

        return lines;
    }

    private static void displayStatsInHoveringText(
            @NotNull GuiGraphicsExtractor guiGraphics,
            @NotNull ModConfig config,
            @NotNull HorseStats stats,
            int containerWidth,
            int containerMouseX,
            int containerMouseY
    ) {
        // This represents a rectangle that contains all the header of the container (horse name)
        final int RX = 3;
        final int RY = 3;
        final int RW = containerWidth - 6;
        final int RH = 14;

        if (posInRect(containerMouseX, containerMouseY, RX, RY, RW, RH)) {
            drawHoveringText(guiGraphics, containerMouseX, containerMouseY, buildDetailedStatsLines(config, stats));
        }
    }

    private static @NotNull List<Component> buildDetailedStatsLines(@NotNull ModConfig config, @NotNull HorseStats stats) {
        final boolean percentage = config.getDisplayStatsInPercentage();
        List<Component> textLines = new ArrayList<>();
        textLines.add(buildStatLine(config, I18nKeys.HEALTH, stats.health(), stats.minHealth(), stats.maxHealth(), stats.getHealthStr(percentage)));
        textLines.add(buildStatLine(config, I18nKeys.JUMP_HEIGHT, stats.jumpHeight(), stats.minJumpHeight(), stats.maxJumpHeight(), stats.getJumpHeightStr(percentage)));
        textLines.add(buildStatLine(config, I18nKeys.SPEED, stats.speed(), stats.minSpeed(), stats.maxSpeed(), stats.getSpeedStr(percentage)));
        stats.slots().ifPresent(slots -> textLines.add(
                buildStatLine(config, I18nKeys.SLOTS, slots, stats.minSlots(), stats.maxSlots(), stats.getSlotsStr(percentage))
        ));
        stats.owner().ifPresent(owner -> textLines.add(
                Component.literal(I18n.get(I18nKeys.OWNER) + ": " + owner)
        ));
        return textLines;
    }

    private static @NotNull List<Component> buildStatDetails(
            boolean coloredStats,
            @NotNull String title,
            @NotNull String min,
            @NotNull String max,
            @NotNull String... notes
    ) {
        List<Component> textLines = new ArrayList<>();
        textLines.add(Component.literal(title));
        textLines.add(Component.literal(
                (coloredStats ? ChatFormatting.RED.toString() : "") + I18n.get(I18nKeys.MIN) + ": " + min
        ));
        textLines.add(Component.literal(
                (coloredStats ? ChatFormatting.GREEN.toString() : "") + I18n.get(I18nKeys.MAX) + ": " + max
        ));
        for (String note : notes) {
            textLines.add(Component.literal(note));
        }
        return textLines;
    }

    public static Component buildOverlayMessage(@NotNull ModConfig config, @NotNull HorseStats stats) {
        final DisplayMinMax displayMinMax = config.getDisplayStatsInPercentage() ? DisplayMinMax.DISABLED : config.getDisplayMinMax();
        final boolean displayMin = displayMinMax == DisplayMinMax.MIN_AND_MAX || displayMinMax == DisplayMinMax.MIN_ONLY;
        final boolean displayMax = displayMinMax == DisplayMinMax.MIN_AND_MAX || displayMinMax == DisplayMinMax.MAX_ONLY;
        final String red = config.getColoredStats() ? ChatFormatting.RED.toString() : "";
        final String green = config.getColoredStats() ? ChatFormatting.GREEN.toString() : "";
        final String reset = config.getColoredStats() ? ChatFormatting.RESET.toString() : "";

        switch (config.getGroupedStats()) {
            case GroupedKind.GROUPED :
            default:
                return Component.literal(
                I18n.get(I18nKeys.STATS) + ": " +
                        getColorTextFormat(config, stats.getGroupedStats(),0, 100) + stats.getGroupedStatsStr() +
                        reset + " " + (stats.owner().isEmpty() ? "" : (
                                I18n.get(I18nKeys.OWNER) + ": " + stats.owner().get()
                        ))
                );
            case GroupedKind.INDIVIDUAL :
                return Component.literal(
                    I18n.get(I18nKeys.HEALTH) + ": " +
                            (displayMin ? (red + stats.minHealth() + reset + "/") : "") +
                            getColorTextFormat(config, stats.health(), stats.minHealth(), stats.maxHealth()) + stats.getHealthStr(config.getDisplayStatsInPercentage()) +
                            (displayMax ? (reset + "/" + green + stats.maxHealth()) : "") +
                            reset + " " +
                            I18n.get(I18nKeys.JUMP_HEIGHT) + ": " +
                            (displayMin ? (red + stats.minJumpHeight() + reset + "/") : "") +
                            getColorTextFormat(config, stats.jumpHeight(), stats.minJumpHeight(), stats.maxJumpHeight()) + stats.getJumpHeightStr(config.getDisplayStatsInPercentage()) +
                            (displayMax ? (reset + "/" + green + stats.maxJumpHeight()) : "") +
                            reset + " " +
                            I18n.get(I18nKeys.SPEED) + ": " +
                            (displayMin ? (red + stats.minSpeed() + reset + "/") : "") +
                            getColorTextFormat(config, stats.speed(), stats.minSpeed(), stats.maxSpeed()) + stats.getSpeedStr(config.getDisplayStatsInPercentage()) +
                            (displayMax ? (reset + "/" + green + stats.maxSpeed()) : "") +
                            reset + " " +
                            (stats.slots().isEmpty() ? "" : (
                                    I18n.get(I18nKeys.SLOTS) + ": " +
                                            (displayMin ? (red + stats.minSlots() + reset + "/") : "") +
                                            getColorTextFormat(config, stats.slots().get(), stats.minSlots(), stats.maxSlots()) + stats.getSlotsStr(config.getDisplayStatsInPercentage()) +
                                            (displayMax ? (reset + "/" + green + stats.maxSlots()) : "")
                            )) + reset + " " +
                            (stats.owner().isEmpty() ? "" : (
                                    I18n.get(I18nKeys.OWNER) + ": " + stats.owner().get()
                            ))
                );
            case GroupedKind.GROUPED_AND_INDIVIDUAL :
                return Component.literal(
                    I18n.get(I18nKeys.HEALTH) + ": " +
                            (displayMin ? (red + stats.minHealth() + reset + "/") : "") +
                            getColorTextFormat(config, stats.health(), stats.minHealth(), stats.maxHealth()) + stats.getHealthStr(config.getDisplayStatsInPercentage()) +
                            (displayMax ? (reset + "/" + green + stats.maxHealth()) : "") +
                            reset + " " +
                            I18n.get(I18nKeys.JUMP_HEIGHT) + ": " +
                            (displayMin ? (red + stats.minJumpHeight() + reset + "/") : "") +
                            getColorTextFormat(config, stats.jumpHeight(), stats.minJumpHeight(), stats.maxJumpHeight()) + stats.getJumpHeightStr(config.getDisplayStatsInPercentage()) +
                            (displayMax ? (reset + "/" + green + stats.maxJumpHeight()) : "") +
                            reset + " " +
                            I18n.get(I18nKeys.SPEED) + ": " +
                            (displayMin ? (red + stats.minSpeed() + reset + "/") : "") +
                            getColorTextFormat(config, stats.speed(), stats.minSpeed(), stats.maxSpeed()) + stats.getSpeedStr(config.getDisplayStatsInPercentage()) +
                            (displayMax ? (reset + "/" + green + stats.maxSpeed()) : "") +
                            reset +
                            (stats.slots().isEmpty() ? "" : (
                                    " " + I18n.get(I18nKeys.SLOTS) + ": " +
                                            (displayMin ? (red + stats.minSlots() + reset + "/") : "") +
                                            getColorTextFormat(config, stats.slots().get(), stats.minSlots(), stats.maxSlots()) + stats.getSlotsStr(config.getDisplayStatsInPercentage()) +
                                            (displayMax ? (reset + "/" + green + stats.maxSlots()) : "")
                            )) + reset + " " +
                            (stats.owner().isEmpty() ? "" : (
                                    I18n.get(I18nKeys.OWNER) + ": " + stats.owner().get()
                            )) +
                            reset + " " +
                            I18n.get(I18nKeys.OVERALL) + ": " +
                            getColorTextFormat(config, stats.getGroupedStats(),0, 100) + stats.getGroupedStatsStr()
                );
        }
    }

    /**
     * @return one line per statistic, from top to bottom, to be displayed above the mount's head
     */
    public static List<Component> buildAboveHeadLines(@NotNull ModConfig config, @NotNull HorseStats stats) {
        final boolean percentage = config.getDisplayStatsInPercentage();
        List<Component> lines = new ArrayList<>();

        if (config.getGroupedStats() == GroupedKind.GROUPED) {
            lines.add(Component.literal(
                    I18n.get(I18nKeys.STATS) + ": " +
                            getColorTextFormat(config, stats.getGroupedStats(), 0, 100) + stats.getGroupedStatsStr()
            ));
            return lines;
        }

        lines.add(buildStatLine(config, I18nKeys.HEALTH, stats.health(), stats.minHealth(), stats.maxHealth(), stats.getHealthStr(percentage)));
        lines.add(buildStatLine(config, I18nKeys.JUMP_HEIGHT, stats.jumpHeight(), stats.minJumpHeight(), stats.maxJumpHeight(), stats.getJumpHeightStr(percentage)));
        lines.add(buildStatLine(config, I18nKeys.SPEED, stats.speed(), stats.minSpeed(), stats.maxSpeed(), stats.getSpeedStr(percentage)));
        stats.slots().ifPresent(slots -> lines.add(
                buildStatLine(config, I18nKeys.SLOTS, slots, stats.minSlots(), stats.maxSlots(), stats.getSlotsStr(percentage))
        ));

        if (config.getGroupedStats() == GroupedKind.GROUPED_AND_INDIVIDUAL) {
            lines.add(Component.literal(
                    I18n.get(I18nKeys.OVERALL) + ": " +
                            getColorTextFormat(config, stats.getGroupedStats(), 0, 100) + stats.getGroupedStatsStr()
            ));
        }

        return lines;
    }

    private static Component buildStatLine(
            @NotNull ModConfig config,
            @NotNull String labelKey,
            double value,
            @NotNull Number min,
            @NotNull Number max,
            @NotNull String valueStr
    ) {
        // no min max when using percentage, it makes no sense
        final DisplayMinMax displayMinMax = config.getDisplayStatsInPercentage() ? DisplayMinMax.DISABLED : config.getDisplayMinMax();
        final boolean displayMin = displayMinMax == DisplayMinMax.MIN_AND_MAX || displayMinMax == DisplayMinMax.MIN_ONLY;
        final boolean displayMax = displayMinMax == DisplayMinMax.MIN_AND_MAX || displayMinMax == DisplayMinMax.MAX_ONLY;
        final String red = config.getColoredStats() ? ChatFormatting.RED.toString() : "";
        final String green = config.getColoredStats() ? ChatFormatting.GREEN.toString() : "";
        final String reset = config.getColoredStats() ? ChatFormatting.RESET.toString() : "";

        return Component.literal(
                I18n.get(labelKey) + ": " +
                        (displayMin ? (red + min + reset + "/") : "") +
                        getColorTextFormat(config, value, min.doubleValue(), max.doubleValue()) + valueStr +
                        (displayMax ? (reset + "/" + green + max) : "")
        );
    }

    public static void renderOverlayMessage(
            @NotNull GuiGraphicsExtractor guiGraphics,
            @NotNull Component message,
            int remainingTicks
    ) {
        float time = remainingTicks - guiGraphics.deltaTracker().getGameTimeDeltaPartialTick(false);
        int alpha = Math.min(255, (int) (time * 255.0F / 20.0F));
        if (alpha <= 0) {
            return;
        }

        var font = Minecraft.getInstance().font;
        int width = font.width(message);

        guiGraphics.nextStratum();
        guiGraphics.pose().pushMatrix();
        try {
            guiGraphics.pose().translate(guiGraphics.guiWidth() / 2, guiGraphics.guiHeight() - 68);
            guiGraphics.textWithBackdrop(
                    font,
                    message,
                    -width / 2,
                    -4,
                    width,
                    alpha << 24 | 0xFFFFFF
            );
        } finally {
            guiGraphics.pose().popMatrix();
        }
    }

    private static void drawHoveringText(GuiGraphicsExtractor guiGraphics, int x, int y, List<Component> textLines) {
        // Deferred tooltips are extracted after the container pose has been restored.
        // Convert the local hover position to scaled screen coordinates while it is still available.
        Vector2f screenPosition = guiGraphics.pose().transformPosition(x, y, new Vector2f());
        guiGraphics.setTooltipForNextFrame(
                Minecraft.getInstance().font,
                textLines,
                Optional.empty(),
                Math.round(screenPosition.x),
                Math.round(screenPosition.y)
        );
    }

    /**
     * @param val the value
     * @param min the min possible value
     * @param max the max possible value
     * @return a ChatFormatting color according to the percentage of val in min/max
     */
    private static ChatFormatting getColorTextFormat(double val, double min, double max) {
        double p = getPercentage(val, min, max);

        if (p <= 25) {
            return ChatFormatting.RED;
        } else if (p > 25 && p <= 50) {
            return ChatFormatting.GOLD;
        } else if (p > 50 && p <= 75) {
            return ChatFormatting.YELLOW;
        } else {
            return ChatFormatting.GREEN;
        }
    }

    private static String getColorTextFormat(ModConfig config, double val, double min, double max) {
        return config.getColoredStats() ? getColorTextFormat(val, min, max).toString() : "";
    }

    /**
     * Basic percentage function
     *
     * @param val the value
     * @param min the min possible value
     * @param max the max possible value
     * @return the percentage (0<=x<=100)
     */
    private static double getPercentage(double val, double min, double max) {
        if (min == max) {
            return 100;
        }
        return 100d * (val - min) / (max - min);
    }

    /**
     * @param px x position to test
     * @param py y position to test
     * @param rx x position of rect
     * @param ry y position of rect
     * @param rw width of rect
     * @param rh height of rect
     * @return true if the given position is in the given rectangle
     */
    private static boolean posInRect(int px, int py, int rx, int ry, int rw, int rh) {
        // These multiplications are here to match the rectangle drawn by calling AbstractGui.fillRect(a, b, c, d, col)
        // The rectangle given is multiplied by the gui scale to match the rectangle that would be drawn with the
        // same parameters.
        // When creating a rectangle, I use the fillRect function to visualize the rectangle. Then I use this function
        // to check if the mouse is inside or not. This multiplication prevents doing a lot more when calling this
        // function. Just ignore that, act like if it worked as intended. It's a little hack.
        return (px >= rx && px <= rx + rw) && (py >= ry && py <= ry + rh);
    }
}
