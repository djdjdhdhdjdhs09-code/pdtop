package rw.pdtop;

/** Number formatting: 1,234 / 15.2k / 1.25M, time and money. */
final class Fmt {
    private Fmt() {
    }

    static String value(String type, double v) {
        return switch (type) {
            case "playtime" -> time((long) v / 20);
            case "money" -> "$" + compact(v);
            default -> compact(v);
        };
    }

    static String compact(double v) {
        if (v < 10000) return String.format("%,.0f", v);
        String[] suf = {"k", "M", "B", "T"};
        int i = -1;
        while (v >= 1000 && i < 3) {
            v /= 1000;
            i++;
        }
        return String.format("%.2f", v).replaceAll("\\.?0+$", "") + suf[i];
    }

    static String time(long s) {
        long d = s / 86400, h = s % 86400 / 3600, m = s % 3600 / 60;
        if (d > 0) return d + "d, " + h + "h";
        if (h > 0) return h + "h, " + m + "m";
        return m + "m";
    }
              }
