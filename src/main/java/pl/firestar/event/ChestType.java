package pl.firestar.event;

import java.util.List;

/** Typy skrzynek eventowych. */
public enum ChestType {
    CANDY("slodyczy", "chest_candy", "skrzynka_slodyczy", "bg_candy"),
    SANTA("mikolaj", "chest_santa", "skrzynia_mikolaja", "bg_santa");

    public final String id, model, itemId, bg;
    ChestType(String id, String model, String itemId, String bg) {
        this.id = id; this.model = model; this.itemId = itemId; this.bg = bg;
    }
    public String path(String k) { return "skrzynki." + id + "." + k; }
    public String name(FireStarEvent p) { return p.getConfig().getString(path("nazwa"), id); }
    public List<String> desc(FireStarEvent p) { return p.getConfig().getStringList(path("opis")); }
    public int cost(FireStarEvent p) { return p.getConfig().getInt(path("cena"), 1); }
    /** CustomModelData prezentu w resource packu (przedmiot PAPER). */
    public int cmd(FireStarEvent p, boolean open) {
        int def = this == CANDY ? 4103 : 4101;
        return p.getConfig().getInt(path(open ? "model-otwarty" : "model-zamkniety"), open ? def + 10 : def);
    }
    public double scale(FireStarEvent p) { return p.getConfig().getDouble(path("skala"), 1.2); }
    public static ChestType byId(String s) {
        for (ChestType t : values()) if (t.id.equalsIgnoreCase(s)) return t;
        return null;
    }
}
