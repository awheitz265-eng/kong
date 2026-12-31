package uhrwerk.core;

final class Input {
    boolean left, right, up, down, jump;
    /** Edge flags, cleared after one simulation step has seen them. */
    boolean jumpPressed, slowPressed;
}
