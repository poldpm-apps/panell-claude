package cat.poldpm.xaticlaut;

/** Qui et parla en veu alta. */
interface Parlador {
    /** Ho diu ara, tallant el que estigués dient. */
    void diu(String text);

    /** Ho diu quan acabi el que està dient. */
    void afegeix(String text);
    void calla();
    void tanca();
}
