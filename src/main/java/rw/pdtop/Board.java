package rw.pdtop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** The text board in the world. */
final class Board {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final PDTop pl;
    private TextDisplay disp;
    private int index;
    private int left;
    private boolean wanted;

    Board(PDTop pl) {
        this.pl = pl;
    }

    void spawn() {
        remove();
        FileConfiguration c = pl.getConfig();
        World w = Bukkit.getWorld(c.getString("board.world", ""));
        if (w == null) return;
        Location at = new Location(w, c.getDouble("board.x"), c.getDouble("board.y"), c.getDouble("board.z"));
        w.addPluginChunkTicket(at.getBlockX() >> 4, at.getBlockZ() >> 4, pl);
        float s = (float) c.getDouble("board.scale", 2.0);
        disp = w.spawn(at, TextDisplay.class, e -> {
            e.setPersistent(false);
            e.addScoreboardTag("pdtop");
            e.setBillboard(Display.Billboard.VERTICAL);
            e.setAlignment(TextDisplay.TextAlignment.LEFT);
            e.setViewRange((float) c.getDouble("board.view-range", 4.0));
            e.setBackgroundColor(bg(c.getString("board.background", "#B0000000")));
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f()));
        });
        wanted = true;
        index = 0;
        left = 0;
        render();
    }

    /** /pdtop remove: take it away and do not bring it back. */
    void disable() {
        wanted = false;
        remove();
    }

    void remove() {
        if (disp != null) disp.remove();
        disp = null;
        for (World w : Bukkit.getWorlds()) for (TextDisplay t : w.getEntitiesByClass(TextDisplay.class)) if (t.getScoreboardTags().contains("pdtop")) t.remove();
    }

    private static Color bg(String hex) {
        try {
            return Color.fromARGB((int) Long.parseLong(hex.replace("#", ""), 16));
        } catch (RuntimeException e) {
            return Color.fromARGB(176, 0, 0, 0);
        }
    }

    /** Brings the board back at once if a clear plugin (or anything) removed it. */
    void watch() {
        if (!wanted || exists() || Bukkit.getWorld(pl.getConfig().getString("board.world", "")) == null) return;
        int keep = index;
        spawn();
        index = keep;
        render();
    }

    boolean exists() {
        return disp != null && disp.isValid();
    }

    /** called every second */
    void tick() {
        if (!exists()) return;
        List<Map<?, ?>> bs = pl.getConfig().getMapList("boards");
        if (bs.isEmpty()) return;
        if (--left <= 0) {
            index = (index + 1) % bs.size();
            render();
        }
    }

    void skip() {
        left = 0;
        tick();
    }

    void render() {
        if (!exists()) return;
        List<Map<?, ?>> bs = pl.getConfig().getMapList("boards");
        if (bs.isEmpty()) return;
        if (index >= bs.size()) index = 0;
        Map<?, ?> b = bs.get(index);
        left = Math.max(3, num(b.get("seconds"), 15));
        String type = String.valueOf(b.get("type"));
        String vc = String.valueOf(b.get("value-color") == null ? "#FFD263" : b.get("value-color"));
        double min = num(b.get("minimum"), 1);
        List<Store.Rec> rows = new ArrayList<>();
        for (Store.Rec r : pl.store().all()) if (value(r, type) >= min) rows.add(r);
        rows.sort(Comparator.comparingDouble((Store.Rec r) -> value(r, type)).reversed());
        int size = pl.getConfig().getInt("settings.top-size", 10);
        StringBuilder sb = new StringBuilder(String.valueOf(b.get("title"))).append('\n').append(pl.getConfig().getString("board.separator", "<#555555>────────────────")).append('\n');
        List<String> rc = pl.getConfig().getStringList("board.rank-colors");
        String def = pl.getConfig().getString("board.default-rank-color", "#aaaaaa");
        for (int i = 0; i < size; i++) {
            String col = i < rc.size() ? rc.get(i) : def;
            boolean top = i < 3;
            sb.append('<').append(col).append('>').append(top ? "<b>" : "").append(i + 1).append(". ");
            if (i < rows.size()) {
                Store.Rec r = rows.get(i);
                boolean on = Bukkit.getPlayer(r.id) != null;
                String nameFmt = pl.getConfig().getString(on ? "board.online-name" : "board.offline-name", "<white><name>");
                sb.append(nameFmt.replace("<name>", r.name)).append(top ? "</b>" : "").append(" <dark_gray>» <").append(vc).append('>').append(Fmt.value(type, value(r, type)));
            } else {
                sb.append("<dark_gray>---");
            }
            sb.append('\n');
        }
        String foot = pl.getConfig().getString("board.footer", "");
        if (!foot.isEmpty()) sb.append(foot);
        String font = pl.getConfig().getString("board.font", "minecraft:default");
        Component text = MM.deserialize(font.isEmpty() ? sb.toString() : "<font:" + font + ">" + sb);
        disp.text(text);
    }

    private static double value(Store.Rec r, String type) {
        return switch (type) {
            case "playtime" -> r.play;
            case "money" -> r.money;
            default -> r.kills;
        };
    }

    private static int num(Object o, int d) {
        return o instanceof Number n ? n.intValue() : d;
    }
            }
