package org.geysermc.hydraulic.renderer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.entity.EntityLookup;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.entity.LevelEntityGetterAdapter;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.ticks.BlackholeTickAccess;
import net.minecraft.world.ticks.LevelTickAccess;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * A level that is only there for renderers and entities to look at. It has a single block, time stands still and it is always bright.
 */
public final class RendererLevel extends Level {
    private final MinecraftServer server;
    private final LevelEntityGetter<Entity> entities = new LevelEntityGetterAdapter<>(
            new EntityLookup<>(), new EntitySectionStorage<>(Entity.class, _ -> Visibility.HIDDEN));
    private BlockEntity entity;

    /**
     * @param server the server, whose own levels don't have to be loaded yet
     */
    public RendererLevel(@NotNull MinecraftServer server) {
        super(server.getWorldData().overworldData(), Level.OVERWORLD, server.registryAccess(),
                server.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(BuiltinDimensionTypes.OVERWORLD), true, false, 0, 0);
        this.server = server;
    }

    /**
     * Replaces the block in the level.
     *
     * @param entity the block entity of the block
     */
    void show(@NotNull BlockEntity entity) {
        this.entity = entity;
        entity.setLevel(this);
    }

    private boolean isShown(@NotNull BlockPos pos) {
        return this.entity != null && this.entity.getBlockPos().equals(pos);
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return this.isShown(pos) ? this.entity.getBlockState() : Blocks.AIR.defaultBlockState();
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return this.getBlockState(pos).getFluidState();
    }

    @Override
    @Nullable
    public BlockEntity getBlockEntity(BlockPos pos) {
        return this.isShown(pos) ? this.entity : null;
    }

    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        return MAX_BRIGHTNESS;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int darkening) {
        return MAX_BRIGHTNESS;
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return LevelLightEngine.EMPTY;
    }

    @Override
    public long getGameTime() {
        return 0;
    }

    @Override
    public long getOverworldClockTime() {
        return 0;
    }

    @Override
    public long getDefaultClockTime() {
        return 0;
    }

    @Override
    public RandomSource getRandom() {
        return RandomSource.create(0); // Blocks have to look the same after a restart
    }

    @Override
    public Holder<Biome> getBiome(BlockPos pos) {
        return this.getUncachedNoiseBiome(0, 0, 0);
    }

    @Override
    public Holder<Biome> getUncachedNoiseBiome(int quartX, int quartY, int quartZ) {
        return this.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS);
    }

    @Override
    public boolean setBlock(BlockPos pos, BlockState state, int flags, int limit) {
        return false;
    }

    @Override
    public boolean removeBlock(BlockPos pos, boolean movedByPiston) {
        return false;
    }

    @Override
    public boolean isLoaded(BlockPos pos) {
        return true;
    }

    @Override
    public boolean hasChunk(int chunkX, int chunkZ) {
        return true;
    }

    @Override
    public void blockEntityChanged(BlockPos pos) {
    }

    @Override
    public FeatureFlagSet enabledFeatures() {
        return this.server.getWorldData().enabledFeatures();
    }

    @Override
    public RecipeAccess recipeAccess() {
        return this.server.getRecipeManager();
    }

    @Override
    public ClockManager clockManager() {
        return this.server.clockManager();
    }

    @Override
    public TickRateManager tickRateManager() {
        return this.server.tickRateManager();
    }

    @Override
    public Scoreboard getScoreboard() {
        return this.server.getScoreboard();
    }

    @Override
    public EnvironmentAttributeSystem environmentAttributes() {
        return EnvironmentAttributeSystem.builder().build();
    }

    @Override
    public RespawnData getRespawnData() {
        return RespawnData.DEFAULT;
    }

    @Override
    public WorldBorder getWorldBorder() {
        return new WorldBorder();
    }

    @Override
    public LevelTickAccess<Block> getBlockTicks() {
        return BlackholeTickAccess.emptyLevelList();
    }

    @Override
    public LevelTickAccess<Fluid> getFluidTicks() {
        return BlackholeTickAccess.emptyLevelList();
    }

    @Override
    public List<? extends Player> players() {
        return List.of();
    }

    @Override
    public Collection<EnderDragonPart> dragonParts() {
        return List.of();
    }

    @Override
    public int getSeaLevel() {
        return 0;
    }

    @Override
    public String gatherChunkSourceStats() {
        return "";
    }

    @Override
    public ChunkSource getChunkSource() {
        throw new UnsupportedOperationException("There are no chunks");
    }

    @Override
    protected LevelEntityGetter<Entity> getEntities() {
        return this.entities;
    }

    @Override
    @Nullable
    public Entity getEntity(int id) {
        return null;
    }

    @Override
    @Nullable
    public MapItemSavedData getMapData(MapId id) {
        return null;
    }

    @Override
    public void setRespawnData(RespawnData respawnData) {
    }

    @Override
    public void sendBlockUpdated(BlockPos pos, BlockState oldState, BlockState newState, int flags) {
    }

    @Override
    public void destroyBlockProgress(int id, BlockPos pos, int progress) {
    }

    @Override
    public void levelEvent(@Nullable Entity source, int type, BlockPos pos, int data) {
    }

    @Override
    public void gameEvent(Holder<GameEvent> event, Vec3 position, GameEvent.Context context) {
    }

    @Override
    public void playSeededSound(@Nullable Entity except, double x, double y, double z, Holder<SoundEvent> sound, SoundSource source, float volume, float pitch, long seed) {
    }

    @Override
    public void playSeededSound(@Nullable Entity except, Entity entity, Holder<SoundEvent> sound, SoundSource source, float volume, float pitch, long seed) {
    }

    @Override
    public void explode(@Nullable Entity source, @Nullable DamageSource damageSource, @Nullable ExplosionDamageCalculator calculator,
                        double x, double y, double z, float radius, boolean fire, ExplosionInteraction interaction,
                        ParticleOptions smallParticles, ParticleOptions largeParticles, WeightedList<ExplosionParticleInfo> blockParticles, Holder<SoundEvent> sound) {
    }
}
