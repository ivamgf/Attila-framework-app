package br.ufsc.egc.attila.domain.model;

/** Utilitários de normalização de texto do domínio. */
public final class Texts {

    private Texts() {
    }

    /** Remove espaços nas pontas; texto vazio vira {@code null}. */
    public static String clean(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }

    public static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public static String orEmpty(String s) {
        return s == null ? "" : s;
    }
}
