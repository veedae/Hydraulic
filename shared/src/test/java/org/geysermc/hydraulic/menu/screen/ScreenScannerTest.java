package org.geysermc.hydraulic.menu.screen;

import net.kyori.adventure.key.Key;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.geysermc.hydraulic.entity.TestMod;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ScreenScannerTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void findsTheBackgroundButNotWhatDependsOnTheMenu() {
        ScreenScanner scanner = new ScreenScanner(TestMod.context(), LoggerFactory.getLogger("test"));

        ScreenBackground.Image background = new ScreenBackground.Image(
                Key.key("hydraulic_test_mod", "gui/container/machine.png"), 0, 0, 176, 166, 0, 0, 176, 166, 256, 256
        );
        assertEquals(
                new ScreenBackground(176, 166, List.of(background)),
                scanner.background("org.geysermc.hydraulic.fabric.test.menu.MachineMenu", null)
        );
    }

    @Test
    void hasNoBackgroundForMenusWithoutAScreen() {
        ScreenScanner scanner = new ScreenScanner(TestMod.context(), LoggerFactory.getLogger("test"));

        assertNull(scanner.background("org.geysermc.hydraulic.fabric.test.menu.StorageMenu", null));
    }

    @Test
    void drawsPartsOfTexturesWithAHigherResolution() {
        BufferedImage texture = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        texture.setRGB(20, 40, 0xFFFF0000);
        ScreenBackground.Image image = new ScreenBackground.Image(Key.key("texture"), 5, 5, 8, 8, 10, 20, 8, 8, 256, 256);

        BufferedImage drawn = new ScreenBackground(100, 50, List.of(image)).draw(key -> texture);

        assertEquals(200, drawn.getWidth());
        assertEquals(0xFFFF0000, drawn.getRGB(10, 10));
    }

    @Test
    void drawsWhatSticksOutOfTheScreen() {
        BufferedImage texture = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        texture.setRGB(0, 0, 0xFFFF0000);
        ScreenBackground.Image tab = new ScreenBackground.Image(Key.key("texture"), -20, 10, 20, 20, 0, 0, 20, 20, 256, 256);
        ScreenBackground background = new ScreenBackground(100, 50, List.of(tab));

        assertEquals(new Rectangle(-20, 0, 120, 50), background.area());
        assertEquals(0xFFFF0000, background.draw(key -> texture).getRGB(0, 10));
    }

    @Test
    void hasNoBackgroundWithoutTextures() {
        ScreenBackground.Image image = new ScreenBackground.Image(Key.key("texture"), 0, 0, 8, 8, 0, 0, 8, 8, 256, 256);

        assertNull(new ScreenBackground(100, 50, List.of(image)).draw(key -> null));
    }
}
