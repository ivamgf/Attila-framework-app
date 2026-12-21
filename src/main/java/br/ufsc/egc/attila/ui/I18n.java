package br.ufsc.egc.attila.ui;

import br.ufsc.egc.attila.domain.exception.DomainException;
import br.ufsc.egc.attila.domain.validation.ValidationException;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/** Textos externalizados da interface (RNF10). Português do Brasil é o padrão. */
public final class I18n {

    private static final String BUNDLE = "br.ufsc.egc.attila.i18n.messages";
    private static ResourceBundle bundle = load(Locale.forLanguageTag("pt-BR"));
    private static Locale locale = Locale.forLanguageTag("pt-BR");

    private I18n() {
    }

    public static void setLanguage(String tag) {
        locale = Locale.forLanguageTag(tag == null ? "pt-BR" : tag);
        bundle = load(locale);
    }

    public static Locale locale() {
        return locale;
    }

    private static ResourceBundle load(Locale l) {
        return ResourceBundle.getBundle(BUNDLE, l, ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT));
    }

    public static String t(String key, Object... args) {
        String pattern;
        try {
            pattern = bundle.getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
        return args.length == 0 ? pattern : new MessageFormat(pattern, locale).format(args);
    }

    public static boolean has(String key) {
        return bundle.containsKey(key);
    }

    /** Mensagem amigável para uma exceção. */
    public static String error(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && !(root instanceof DomainException)) {
            root = root.getCause();
        }
        if (root instanceof ValidationException) {
            return t("error.validation");
        }
        if (root instanceof DomainException d && has(d.messageKey())) {
            return t(d.messageKey()) + (d.getMessage() == null ? "" : "\n" + d.getMessage());
        }
        return t("error.unexpected") + "\n" + (root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage());
    }
}
