package rw.pdtop;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Remembers every player's numbers so offline players still show on the board. */
final class Store {
    static final class Rec {
        UUID id;
        String name;
        long kills;
        long play;
        double money;
    }

    private static final Statistic PLAY = find("PLAY_TIME", "PLAY_ONE_MINUTE");
    private final PDTop pl;
    private final File file;
    private final Map<UUID, Rec> map = new HashMap<>();
    private final ArrayDeque<OfflinePlayer> queue = new ArrayDeque<>();
    private Object eco;
    private Method bal;

    Store(PDTop pl) {
        this.pl = pl;
        this.file = new File(pl.getDataFolder(), "data.yml");
    }

    private static Statistic find(String... names) {
        for (String n : names) {
            try {
                return Statistic.valueOf(n);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return Statistic.PLAYER_KILLS;
    }

    void load() {
        ConfigurationSection s = YamlConfiguration.loadConfiguration(file).getConfigurationSection("players");
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            try {
                Rec r = new Rec();
                r.id = UUID.fromString(k);
                r.name = s.getString(k + ".name", "?");
                r.kills = s.getLong(k + ".kills");
                r.play = s.getLong(k + ".play");
                r.money = s.getDouble(k + ".money");
                map.put(r.id, r);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Rec r : map.values()) {
            String k = "players." + r.id;
            y.set(k + ".name", r.name);
            y.set(k + ".kills", r.kills);
            y.set(k + ".play", r.play);
            y.set(k + ".money", r.money);
        }
        try {
            pl.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException e) {
            pl.getLogger().warning("Could not save data.yml: " + e.getMessage());
        }
    }

    private double money(OfflinePlayer p, double old) {
        try {
            if (eco == null) {
                var reg = Bukkit.getServicesManager().getRegistration(Class.forName("net.milkbowl.vault.economy.Economy"));
                if (reg == null) return old;
                eco = reg.getProvider();
                bal = eco.getClass().getMethod("getBalance", OfflinePlayer.class);
            }
            return ((Number) bal.invoke(eco, p)).doubleValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return old;
        }
    }

    boolean skip(String name) {
        if (name == null) return true;
        for (String pre : pl.getConfig().getStringList("settings.excluded-name-prefixes")) if (name.startsWith(pre)) return true;
        return false;
    }

    void update(OfflinePlayer p) {
        if (skip(p.getName())) return;
        Rec r = map.computeIfAbsent(p.getUniqueId(), k -> new Rec());
        r.id = p.getUniqueId();
        r.name = p.getName();
        try {
            r.kills = p.getStatistic(Statistic.PLAYER_KILLS);
            r.play = p.getStatistic(PLAY);
        } catch (RuntimeException ignored) {
        }
        r.money = money(p, r.money);
    }

    void refreshOnline() {
        for (Player p : Bukkit.getOnlinePlayers()) update(p);
    }

    /** Old players that joined before this plugin existed. */
    void queueImport() {
        for (OfflinePlayer p : Bukkit.getOfflinePlayers()) if (p.getName() != null && !map.containsKey(p.getUniqueId())) queue.add(p);
    }

    void pump() {
        int n = pl.getConfig().getInt("settings.import-per-tick", 20);
        while (n-- > 0 && !queue.isEmpty()) update(queue.poll());
    }

    List<Rec> all() {
        return new ArrayList<>(map.values());
    }
            }
