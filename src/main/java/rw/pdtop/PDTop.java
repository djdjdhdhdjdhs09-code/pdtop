package rw.pdtop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class PDTop extends JavaPlugin implements Listener {
    private Store store;
    private Board board;
    private int sec;

    Store store() {
        return store;
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        store = new Store(this);
        board = new Board(this);
        store.load();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskLater(this, () -> {
            store.refreshOnline();
            store.queueImport();
            board.spawn();
        }, 40L);
        getServer().getScheduler().runTaskTimer(this, store::pump, 60L, 1L);
        getServer().getScheduler().runTaskTimer(this, () -> board.watch(), 100L, 2L);
        getServer().getScheduler().runTaskTimer(this, () -> {
            if (++sec % Math.max(5, getConfig().getInt("settings.refresh-seconds", 30)) == 0) {
                store.refreshOnline();
                store.save();
                board.render();
            }
            board.tick();
        }, 100L, 20L);
    }

    @Override
    public void onDisable() {
        if (store != null) {
            store.refreshOnline();
            store.save();
        }
        if (board != null) board.remove();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        store.update(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        store.update(e.getPlayer());
    }

    private void say(CommandSender s, String t, boolean ok) {
        s.sendMessage(Component.text("[PD.TOP] ", NamedTextColor.LIGHT_PURPLE).append(Component.text(t, ok ? NamedTextColor.GREEN : NamedTextColor.RED)));
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        if (!s.hasPermission("pdtop.admin")) return true;
        String sub = a.length == 0 ? "" : a[0].toLowerCase();
        switch (sub) {
            case "set" -> {
                if (!(s instanceof Player p)) {
                    say(s, "Players only.", false);
                    return true;
                }
                Location at = p.getEyeLocation();
                getConfig().set("board.world", at.getWorld().getName());
                getConfig().set("board.x", at.getX());
                getConfig().set("board.y", at.getY());
                getConfig().set("board.z", at.getZ());
                saveConfig();
                board.spawn();
                say(s, "Board placed here.", true);
            }
            case "remove" -> {
                board.disable();
                say(s, "Board removed.", true);
              }
            }
            case "skip" -> board.skip();
            case "reload" -> {
                reloadConfig();
                store.refreshOnline();
                board.spawn();
                say(s, "Reloaded.", true);
            }
            default -> say(s, "/pdtop set | remove | skip | reload", true);
        }
        return true;
    }
                      }
