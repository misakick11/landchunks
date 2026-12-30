package me.landchunks;

import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.world.StructureGrowEvent;

import java.util.List;

/** 청크 하나에서 일어난 일이 다른 청크로 넘어가지 못하게 막습니다. */
public final class IsolationListener implements Listener {
    private final String worldName;

    public IsolationListener(String worldName) {
        this.worldName = worldName;
    }

    private boolean mine(World w) {
        return w != null && w.getName().equals(worldName);
    }

    private static boolean differ(Block a, Block b) {
        return (a.getX() >> 4) != (b.getX() >> 4) || (a.getZ() >> 4) != (b.getZ() >> 4);
    }

    /** 물, 용암이 옆 청크로 흐르는 것 (드래곤 알 이동도 포함) */
    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        if (mine(e.getBlock().getWorld()) && differ(e.getBlock(), e.getToBlock())) {
            e.setCancelled(true);
        }
    }

    /** 불, 잔디, 균사체, 버섯 등이 옆 청크로 번지는 것 */
    @EventHandler(ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent e) {
        if (mine(e.getBlock().getWorld()) && differ(e.getSource(), e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /** 불이 옆 청크로 옮겨붙는 것 */
    @EventHandler(ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        Block source = e.getIgnitingBlock();
        if (source != null && mine(e.getBlock().getWorld()) && differ(source, e.getBlock())) {
            e.setCancelled(true);
        }
    }

    /** 묘목이 자랄 때 옆 청크로 삐져나가는 가지/잎 제거 */
    @EventHandler(ignoreCancelled = true)
    public void onGrow(StructureGrowEvent e) {
        if (!mine(e.getLocation().getWorld())) {
            return;
        }
        Block origin = e.getLocation().getBlock();
        e.getBlocks().removeIf(state -> differ(origin, state.getBlock()));
    }

    /** 피스톤이 블록을 옆 청크로 밀어내는 것 */
    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (mine(e.getBlock().getWorld()) && crosses(e.getBlock(), e.getBlocks(), e.getDirection())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        if (mine(e.getBlock().getWorld())
                && crosses(e.getBlock(), e.getBlocks(), e.getDirection().getOppositeFace())) {
            e.setCancelled(true);
        }
    }

    private boolean crosses(Block piston, List<Block> moved, BlockFace dir) {
        if (differ(piston, piston.getRelative(dir))) {
            return true;
        }
        for (Block b : moved) {
            if (differ(b, b.getRelative(dir))) {
                return true;
            }
        }
        return false;
    }
}
