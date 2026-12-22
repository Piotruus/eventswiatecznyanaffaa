package pl.firestar.event;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pomocnicze funkcje tekstowe (kolory &, placeholdery {klucz}). */
public final class Txt {
    private static final LegacyComponentSerializer LS = LegacyComponentSerializer.builder().character('&').hexColors().build();
    private Txt() {}

    public static Component c(String s) {
        return LS.deserialize(s == null ? "" : s).decoration(TextDecoration.ITALIC, false);
    }
    public static String rep(String s, Object... kv) {
        if (s == null) return "";
        for (int i = 0; i + 1 < kv.length; i += 2) s = s.replace("{" + kv[i] + "}", String.valueOf(kv[i + 1]));
        return s;
    }
    private static final String PLAIN = "abcdefghijklmnopqrstuvwxyząćęłńóśźż";
    private static final String SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢᴀᴄᴇʟɴᴏꜱᴢᴢ";
    /** Zamienia litery na kapitaliki (ᴛᴀᴋᴀ ᴄᴢᴄɪᴏɴᴋᴀ), nie ruszając kodów kolorów. */
    public static String small(String s) {
        StringBuilder o = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '&' && i + 1 < s.length()) {
                int len = s.charAt(i + 1) == '#' ? Math.min(8, s.length() - i) : 2;
                o.append(s, i, i + len); i += len - 1; continue;
            }
            int k = PLAIN.indexOf(Character.toLowerCase(ch));
            o.append(k >= 0 ? SMALL.charAt(k) : ch);
        }
        return o.toString();
    }
    public static Component c(String s, Object... kv) { return c(rep(s, kv)); }
    public static List<Component> list(List<String> l, Object... kv) {
        List<Component> out = new ArrayList<>();
        if (l != null) for (String s : l) out.add(c(rep(s, kv)));
        return out;
    }
    public static String num(double d) {
        if (d == Math.rint(d)) return String.valueOf((long) d);
        return String.format(Locale.forLanguageTag("pl-PL"), "%.1f", d);
    }
    public static String pct(double d) {
        return String.format(Locale.forLanguageTag("pl-PL"), "%.2f", d).replaceAll(",?0+$", "") + "%";
    }
    /** Pasek zdrowia z kolorem zależnym od procentu. */
    public static String bar(double frac, int len) {
        frac = Math.max(0, Math.min(1, frac));
        int full = (int) Math.round(frac * len);
        String col = frac > .6 ? "&a" : frac > .3 ? "&e" : "&c";
        return col + "█".repeat(full) + "&8" + "█".repeat(len - full);
    }
}
