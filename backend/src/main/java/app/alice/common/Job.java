package app.alice.common;

/** Work that runs outside a request. Started as {@code java -jar alice-backend.jar --alice.job=<name>} (D-14). */
public interface Job {

    String name();

    /**
     * Must be safe to repeat, also after a crash halfway.
     *
     * @return how many things failed. Anything but 0 makes the process exit with an error
     */
    int run();
}
