package cat.poldpm.xaticlaut;

/** Qui t'escolta i ho passa a text. */
interface Escoltador {
    interface Resultat {
        /** El que has dit, i per quin micròfon s'ha sentit. */
        void text(String text, String via);

        /** No s'ha entès res. «avis» és el que cal dir-te. */
        void error(String avis);

        /** El primer micròfon no ha anat i se'n prova un altre: cal tornar-ho a dir. */
        default void tornaHoADir() { }
    }

    void escolta(Resultat r);
    void atura();
}
