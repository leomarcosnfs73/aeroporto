package com.aeroporto.aircraft;

/**
 * Comandos do piloto num tick. forward/back/left/right vêm das teclas de movimento (W/S/A/D por padrão);
 * os demais das teclas do mod (Numpad 5/8/4/6 por padrão, como no GTA V).
 */
public record AircraftInput(boolean forward, boolean back, boolean left, boolean right,
                            boolean pitchUp, boolean pitchDown, boolean rollLeft, boolean rollRight) {
    public static final AircraftInput NONE = new AircraftInput(false, false, false, false, false, false, false, false);

    public float yaw() {
        return (right ? 1 : 0) - (left ? 1 : 0);
    }

    /** Positivo = nariz para baixo (inclina para frente). */
    public float pitch() {
        return (pitchDown ? 1 : 0) - (pitchUp ? 1 : 0);
    }

    /** Positivo = rola/inclina para a direita. */
    public float roll() {
        return (rollRight ? 1 : 0) - (rollLeft ? 1 : 0);
    }
}
