package org.geysermc.hydraulic.compat;

import net.kyori.adventure.key.Key;
import org.geysermc.hydraulic.pack.ModAssets;
import org.junit.jupiter.api.Test;
import team.unnamed.creative.ResourcePack;
import team.unnamed.creative.item.CompositeItemModel;
import team.unnamed.creative.item.ReferenceItemModel;
import team.unnamed.creative.model.Model;
import team.unnamed.creative.model.ModelTexture;
import team.unnamed.creative.model.ModelTextures;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SophisticatedBackpacksTest {
    @Test
    void putsThePartsTogether() {
        ModelTexture clips = ModelTexture.ofKey(Key.key("sophisticatedbackpacks:block/iron_clips"));
        ResourcePack pack = ResourcePack.resourcePack();
        pack.model(Model.model().key(Key.key("sophisticatedbackpacks:block/backpack")).build());
        pack.model(Model.model()
                .key(Key.key("sophisticatedbackpacks:block/iron_backpack"))
                .textures(ModelTextures.builder().variables(Map.of("clips", clips)).build())
                .build());

        ResourcePack generated = ResourcePack.resourcePack();
        SophisticatedBackpacks.generate("iron_backpack", new ModAssets(List.of(), Map.of(), pack), generated);

        Model pouch = generated.model(Key.key("sophisticatedbackpacks:block/iron_backpack/front_pouch"));
        assertEquals(Key.key("sophisticatedbackpacks:block/backpack_front_pouch"), pouch.parent());
        assertEquals(clips, pouch.textures().variables().get("clips"));

        // Every part has a model for each direction
        Key key = Key.key("sophisticatedbackpacks:iron_backpack");
        assertEquals(9 * 4, generated.blockState(key).multipart().size());

        CompositeItemModel item = (CompositeItemModel) generated.item(key).model();
        assertEquals(
                List.of("base", "straps", "left_pouch", "right_pouch", "front_pouch"),
                item.models().stream().map(model -> ((ReferenceItemModel) model).model().value().replace("block/iron_backpack/", "")).toList()
        );
    }
}
