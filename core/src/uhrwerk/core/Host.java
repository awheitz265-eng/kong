package uhrwerk.core;

/** Services the platform provides to the game. */
public interface Host {
    int loadInt(String key, int def);
    void saveInt(String key, int value);
    /** kind: 0 light tick, 1 medium, 2 heavy. */
    void haptic(int kind);
}
