package codeworld.curriculum;

/** The nine sectors of the game world, in curriculum order. */
public enum Sector {
    RAIL_YARD(1, "rail", "Rendezőpályaudvar"),
    DISPATCH(2, "dispatch", "Diszpécserközpont"),
    WAREHOUSE(3, "warehouse", "Raktárváros"),
    POST_OFFICE(4, "post", "Postahivatal"),
    FOREST(5, "forest", "Erdő"),
    ARCHIVE(6, "archive", "Archívum"),
    DRAFTING_OFFICE(7, "drafting", "Tervezőiroda"),
    SIGNAL_TOWER(8, "signal", "Jeltorony"),
    VAULT(9, "vault", "Trezor");

    private final int number;
    private final String key;
    private final String huName;

    Sector(int number, String key, String huName) {
        this.number = number;
        this.key = key;
        this.huName = huName;
    }

    /** 1-based sector number. */
    public int number() {
        return number;
    }

    /** Short ASCII key used in i18n keys and asset paths. */
    public String key() {
        return key;
    }

    /** Hungarian sector name as written in the curriculum matrix. */
    public String huName() {
        return huName;
    }
}
