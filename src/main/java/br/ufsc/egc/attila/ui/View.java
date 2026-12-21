package br.ufsc.egc.attila.ui;

import javafx.scene.Node;

/** Tela exibida na área de conteúdo da janela principal. */
public interface View {

    Node node();

    /** Título da tela (anunciado e mostrado no cabeçalho da página). */
    String title();

    /** Chamado sempre que a tela é exibida. */
    default void onShow() {
    }

    /** Chamado antes de sair da tela; devolve {@code false} para cancelar a navegação. */
    default boolean onLeave() {
        return true;
    }

    /** Atalho Ctrl+S. */
    default void save() {
    }

    /** Atalho Ctrl+N. */
    default void createNew() {
    }

    /** Atalho Ctrl+F. */
    default void focusSearch() {
    }

    /** Atalho Ctrl+P. */
    default void print() {
    }
}
