package dev.ander507.chalkline.store;

/** A file that cannot be imported. The message is a translation key. */
public final class ExchangeException extends Exception {
    ExchangeException(String reason) {
        super("chalkline.import.error." + reason);
    }

    public String key() {
        return getMessage();
    }
}
