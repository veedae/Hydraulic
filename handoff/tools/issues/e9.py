def ed(p,*r):
    s=open(p).read()
    for a,b in r:
        assert a in s,(p,a); s=s.replace(a,b,1)
    open(p,'w').write(s)
ed('test/src/main/java/org/geysermc/hydraulic/fabric/test/client/HydraulicTestModClient.java',('''GolemRenderer::new);
''','''GolemRenderer::new);
        // Mods can replace how vanilla's entities look too
        EntityRendererRegistry.register(EntityTypes.CAVE_SPIDER, SpiderRenderer::new);
'''),('import org.geysermc','import net.minecraft.client.renderer.entity.SpiderRenderer;\nimport net.minecraft.world.entity.EntityTypes;\nimport org.geysermc'))
ed('shared/src/test/java/org/geysermc/hydraulic/entity/EntityScannerTest.java',('    @Test\n    void customRender','''    @Test
    void leavesVanillaEntitiesAlone() {
        assertEquals(Set.of("critter", "golem"), entities.keySet());
    }

    @Test
    void customRender'''),('import java.util.Map;','import java.util.Map;\nimport java.util.Set;'))
