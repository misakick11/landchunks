package me.landchunks;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.event.server.MapInitializeEvent;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.util.ArrayList;

/** 땅 지도 아이템을 만들고, 서버가 다시 켜져도 지도에 땅 그림이 이어지게 합니다. */
public final class LandMap implements Listener {
    private final LandPlugin plugin;
    private final LandData data;
    private final TeamManager teams;
    private final IntrusionTracker tracker;
    private int mapId;

    public LandMap(LandPlugin plugin, LandData data, TeamManager teams, IntrusionTracker tracker) {
        this.plugin = plugin;
        this.data = data;
        this.teams = teams;
        this.tracker = tracker;
        this.mapId = plugin.getConfig().getInt("mapId", -1);
    }

    /** 땅 지도 아이템 (처음 한 번만 새 지도를 만들고 이후엔 같은 지도를 씁니다) */
    public ItemStack createItem() {
        MapView view = mapId >= 0 ? Bukkit.getMap(mapId) : null;
        if (view == null) {
            World world = Bukkit.getWorld(LandPlugin.WORLD);
            if (world == null) {
                world = Bukkit.getWorlds().get(0);
            }
            view = Bukkit.createMap(world);
            mapId = view.getId();
            plugin.getConfig().set("mapId", mapId);
            plugin.saveConfig();
        }
        setup(view);

        ItemStack item = new ItemStack(Material.FILLED_MAP);
        MapMeta meta = (MapMeta) item.getItemMeta();
        meta.setMapView(view);
        meta.displayName(Component.text("땅 지도"));
        item.setItemMeta(meta);
        return item;
    }

    private void setup(MapView view) {
        for (MapRenderer r : new ArrayList<>(view.getRenderers())) {
            view.removeRenderer(r);
        }
        view.addRenderer(new LandMapRenderer(data, teams, tracker));
        view.setTrackingPosition(false);
        view.setUnlimitedTracking(false);
    }

    /** 서버를 껐다 켜면 렌더러가 사라지므로, 우리 지도가 불러와질 때 다시 붙입니다 */
    @EventHandler
    public void onMapInit(MapInitializeEvent event) {
        if (mapId >= 0 && event.getMap().getId() == mapId) {
            setup(event.getMap());
        }
    }
}
