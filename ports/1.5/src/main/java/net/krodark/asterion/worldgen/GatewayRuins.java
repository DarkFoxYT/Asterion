package net.krodark.asterion.worldgen;

import java.util.Arrays;
import net.krodark.asterion.Asterion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.levelgen.Heightmap;

 
public final class GatewayRuins {
    private GatewayRuins() {}

    public static BlockPos findDrySite(ServerLevel level, BlockPos origin) {
        if (isCandidate(level, origin.getX(), origin.getZ())) return origin;
        for (int radius = 32; radius <= 4096; radius += radius < 256 ? 32 : radius < 1024 ? 128 : 256) {
            for (int direction = 0; direction < 16; direction++) {
                double angle = direction * Math.PI / 8.0;
                int x = origin.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = origin.getZ() + (int) Math.round(Math.sin(angle) * radius);
                if (isCandidate(level, x, z)) return new BlockPos(x, 0, z);
            }
        }
        return null;
    }

    private static boolean isCandidate(ServerLevel level, int x, int z) {
        if (!level.getWorldBorder().isWithinBounds(new BlockPos(x - 8, 0, z - 8))
                || !level.getWorldBorder().isWithinBounds(new BlockPos(x + 8, 0, z + 8))) return false;
        if (isFootprintLoaded(level, x, z)) return isDryFootprint(level, x, z);
        if (!isDryColumn(level, x, z)) return false;
        for (int dx = -8; dx <= 8; dx += 8) {
            for (int dz = -8; dz <= 8; dz += 8) {
                if ((dx != 0 || dz != 0) && !isDryColumn(level, x + dx, z + dz)) return false;
            }
        }
        return true;
    }

    private static boolean isFootprintLoaded(ServerLevel level, int x, int z) {
        for (int chunkX = (x - 8) >> 4; chunkX <= (x + 8) >> 4; chunkX++) {
            for (int chunkZ = (z - 8) >> 4; chunkZ <= (z + 8) >> 4; chunkZ++) {
                if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) return false;
            }
        }
        return true;
    }

    private static boolean isDryColumn(ServerLevel level, int x, int z) {
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null) return isDrySurface(level, x, z);

        // Noise and height queries do not generate chunks while looking for land.
        var chunks = level.getChunkSource();
        var generator = chunks.getGenerator();
        int quartX = QuartPos.fromBlock(x), quartZ = QuartPos.fromBlock(z);
        if (level.getUncachedNoiseBiome(quartX, QuartPos.fromBlock(generator.getSeaLevel()), quartZ)
                .is(BiomeTags.IS_OCEAN)) return false;
        int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, chunks.randomState());
        return surface > level.getMinBuildHeight()
                && surface == generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, chunks.randomState());
    }

    public static boolean isDryFootprint(ServerLevel level, int x, int z) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (!isDrySurface(level, x + dx, z + dz)) return false;
            }
        }
        return true;
    }

    private static boolean isDrySurface(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        if (y < level.getMinBuildHeight()) return false;
        BlockPos surface = new BlockPos(x, y, z);
        return level.getFluidState(surface).isEmpty() && !level.getBiome(surface).is(BiomeTags.IS_OCEAN);
    }

    public static int surface(ServerLevel level, int x, int z) {
        int[] heights = new int[25];
        int index = 0;
        for (int dx = -6; dx <= 6; dx += 3) for (int dz = -6; dz <= 6; dz += 3)
            heights[index++] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
        Arrays.sort(heights);
        return Math.min(level.getMaxBuildHeight() - 12, heights[heights.length / 2]);
    }

    public static void build(ServerLevel level, int x, int y, int z) {
        build(level, x, y, z, 3);
    }

    public static void build(ServerLevel level, int x, int y, int z, int rim) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
            int edge = Math.max(Math.abs(dx), Math.abs(dz));
            if (Math.abs(dx) + Math.abs(dz) > 13 || edge < rim) continue;
            long hash = CatacombLayout.hash(level.getSeed(), x + dx, z + dz);
            boolean path = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
            Block paving = edge == rim || edge == 7 ? Asterion.SHADED_SHALE_BRICKS
                    : path ? Asterion.ANCIENT_STONE
                    : edge == 8 && Math.floorMod(hash, 5) == 0 ? Asterion.ANCIENT_MOSS
                    : edge >= 7 ? Asterion.SHALE_BRICKS : Asterion.ANCIENT_BRICKS;
            level.setBlock(pos.set(x + dx, y - 1, z + dz), paving.defaultBlockState(), 2);
             
            for (int support = y - 2; support > level.getMinBuildHeight(); support--) {
                pos.set(x + dx, support, z + dz);
                if (level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)
                        && level.getFluidState(pos).isEmpty()) break;
                level.setBlock(pos, Asterion.SHADED_SHALE.defaultBlockState(), 2);
            }
            if (edge == rim) {
                boolean entry = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
                level.setBlock(pos.set(x + dx, y, z + dz), (entry ? Asterion.SHADED_SHALE_BRICK_SLAB
                        : Asterion.SHADED_SHALE_BRICK_WALL).defaultBlockState(), 2);
            } else if (edge == 8 && (Math.abs(dx) <= 2 || Math.abs(dz) <= 2)) {
                Direction face = dx == 8 ? Direction.WEST : dx == -8 ? Direction.EAST
                        : dz == 8 ? Direction.NORTH : Direction.SOUTH;
                level.setBlock(pos.set(x + dx, y - 1, z + dz), Asterion.ANCIENT_STONE_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, face), 2);
            } else if (edge == 8 && Math.floorMod(hash, 4) != 0) {
                level.setBlock(pos.set(x + dx, y, z + dz), Asterion.SHADED_SHALE_BRICK_SLAB.defaultBlockState(), 2);
            }
        }
         
        for (int side : new int[]{-1, 1}) {
            for (int rise = 0; rise < 6; rise++) for (int depth = 0; depth < 2; depth++)
                level.setBlock(new BlockPos(x + side * 5, y + rise, z - 5 + depth),
                        (rise == 0 || rise == 4 ? Asterion.SHADED_SHALE_BRICKS : Asterion.ANCIENT_BRICKS).defaultBlockState(), 2);
            level.setBlock(new BlockPos(x + side * 4, y + 5, z - 5), Asterion.ANCIENT_BRICK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, side < 0 ? Direction.EAST : Direction.WEST), 2);
            for (int dz = -2; dz <= 3; dz++) {
                int height = dz < 0 ? 3 : dz == 0 ? 2 : 1;
                for (int rise = 0; rise < height; rise++)
                    level.setBlock(new BlockPos(x + side * 6, y + rise, z + dz), Asterion.ANCIENT_BRICKS.defaultBlockState(), 2);
            }
        }
        for (int side : new int[]{-1, 1}) {
             
            for (int dz = -6; dz <= -4; dz++)
                level.setBlock(new BlockPos(x + side * 5, y, z + dz), Asterion.SHADED_SHALE_BRICKS.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x + side * 5, y + 1, z - 6), Asterion.ANCIENT_STONE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.SOUTH), 2);
            for (int dx = 4; dx <= 6; dx++)
                level.setBlock(new BlockPos(x + side * dx, y + 4, z - 5), Asterion.SHADED_SHALE_BRICK_SLAB.defaultBlockState(), 2);
            for (int dz = -2; dz <= 3; dz++) {
                int top = dz < 0 ? 3 : dz == 0 ? 2 : 1;
                level.setBlock(new BlockPos(x + side * 6, y + top, z + dz), Asterion.ANCIENT_STONE_SLAB.defaultBlockState(), 2);
            }
        }
        for (int dx = -3; dx <= 3; dx++)
            level.setBlock(new BlockPos(x + dx, y + 6, z - 5), Asterion.SHADED_SHALE_BRICKS.defaultBlockState(), 2);
        level.setBlock(new BlockPos(x, y + 7, z - 5), Asterion.ANCIENT_BRICK_SLAB.defaultBlockState(), 2);
    }
}
