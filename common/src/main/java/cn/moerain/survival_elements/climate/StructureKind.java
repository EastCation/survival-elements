package cn.moerain.survival_elements.climate;

/** The player-registered climate structures. */
public enum StructureKind {
    ICE_CELLAR("ice_cellar"),
    GREENHOUSE("greenhouse");

    private final String id;

    StructureKind(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static StructureKind byId(String id) {
        for (StructureKind kind : values()) {
            if (kind.id.equals(id)) {
                return kind;
            }
        }
        return null;
    }

    public static StructureKind byOrdinal(int ordinal) {
        StructureKind[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
    }
}
